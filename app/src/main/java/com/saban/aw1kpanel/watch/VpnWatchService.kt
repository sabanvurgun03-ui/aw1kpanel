package com.saban.aw1kpanel.watch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.core.app.RemoteInput
import androidx.core.app.ServiceCompat
import com.saban.aw1kpanel.MainActivity
import com.saban.aw1kpanel.R
import com.saban.aw1kpanel.data.Connection
import com.saban.aw1kpanel.data.CredentialStore
import com.saban.aw1kpanel.data.PanelRepository
import com.saban.aw1kpanel.data.SettingsStore
import com.saban.aw1kpanel.data.SmsMatcher
import com.saban.aw1kpanel.data.SmsMessage
import com.saban.aw1kpanel.data.SmsRef
import com.saban.aw1kpanel.data.SmsRules
import com.saban.aw1kpanel.data.SentSms
import com.saban.aw1kpanel.data.SentSmsStore
import com.saban.aw1kpanel.data.SmsText
import com.saban.aw1kpanel.data.SmsThreads
import com.saban.aw1kpanel.data.SmsTime
import com.saban.aw1kpanel.data.UbusClient
import com.saban.aw1kpanel.data.UbusException
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * VPN bağlıyken kopmasını izleyen ve yeni SMS gelince bildirim veren ön plan servisi.
 * Modemin xwrt durumunu 20 saniyede bir sorar; üst üste iki kez "bağlı değil" görürse uyarı verir.
 * SMS bildirimi açıksa SIM'i yaklaşık dakikada bir yoklar; spam filtresine uyan mesajlar bildirilmez.
 * Telefon modemin ağında değilse sessizce yeniden dener.
 */
class VpnWatchService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    // Bildirimden yazılan yanıtlar: servis dursa da yarım kalmasın diye ayrı.
    private val replyScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val replying = AtomicInteger(0)
    private val partial = HashMap<String, Long>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        createChannels()
        try {
            ServiceCompat.startForeground(
                this,
                ONGOING_ID,
                ongoing("Arka planda çalışıyor"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
            )
        } catch (e: Exception) {
            if (intent?.action == ACTION_REPLY) showReply(intent, System.currentTimeMillis(), "(gönderilemedi: uygulamayı açıp yeniden dene)")
            stopSelf()
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_REPLY) reply(intent)
        if (job == null) job = scope.launch { watch() }
        return START_STICKY
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private suspend fun watch() {
        val creds = CredentialStore(applicationContext)
        val settings = SettingsStore(applicationContext)
        val repo = PanelRepository(UbusClient())
        var loggedIn = false
        var wasConnected = false
        var downPolls = 0
        var alerted = false
        var current: Connection? = null
        var lastSms = 0L

        while (currentCoroutineContext().isActive) {
            val conn = creds.load()
            val conf = settings.load()
            if (conn == null || !(conf.vpnAlert || conf.smsAlert)) {
                while (replying.get() > 0) delay(300)
                stopSelf()
                return
            }
            if (conn != current) {
                // Modem değişti ya da bilgiler güncellendi: yeniden giriş yap, sayaçları sıfırla.
                current = conn
                loggedIn = false
                wasConnected = false
                downPolls = 0
                alerted = false
            }
            var wait = 20_000L
            try {
                if (!loggedIn) {
                    repo.login(conn)
                    loggedIn = true
                }
                val vpn = if (conf.vpnAlert) repo.vpnState() else null
                if (vpn != null) {
                    if (vpn.connected) {
                        if (alerted) {
                            notifyRecovered()
                            alerted = false
                        }
                        wasConnected = true
                        downPolls = 0
                        settings.vpnManualOff = false
                    } else if (settings.vpnManualOff) {
                        wasConnected = false
                        downPolls = 0
                    } else if (wasConnected) {
                        downPolls++
                        if (downPolls >= 2 && !alerted) {
                            notifyDropped()
                            alerted = true
                        }
                    }
                    update(if (vpn.connected) "VPN bağlı · ${vpn.profileName}" else "VPN bağlı değil")
                }
                if (conf.smsAlert && System.currentTimeMillis() - lastSms >= 45_000L) {
                    lastSms = System.currentTimeMillis()
                    checkSms(repo, settings, conn.host)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Modeme ulaşılamıyor (telefon başka ağda olabilir); daha seyrek dene.
                loggedIn = false
                wait = 60_000L
            }
            delay(wait)
        }
    }

    /** SIM'deki yeni mesajları bildirir (spam filtresine uyanlar hariç). İlk yoklama yalnızca başlangıç noktasını kaydeder. */
    private suspend fun checkSms(repo: PanelRepository, settings: SettingsStore, host: String) {
        try {
            val inbox = repo.smsInbox()
            val seen = settings.smsSeen(host)
            if (seen == null) {
                // İlk yoklama; eski sürümden geçişte onun bildirdikleri görülmüş sayılır.
                val last = settings.smsLastTs
                val old = inbox.filter { last == 0L || it.timestamp <= last }
                settings.setSmsSeen(host, old.map(::smsKey))
                if (old.size == inbox.size) return
            }
            val known = settings.smsSeen(host).orEmpty()
            val fresh = inbox.filter { smsKey(it) !in known && !waitForParts(it) }.sortedBy { it.timestamp }
            if (fresh.isEmpty()) return
            val rules = try { repo.smsFilter().rules } catch (e: CancellationException) { throw e } catch (e: Exception) { SmsRules() }
            for (m in fresh) {
                if (SmsMatcher.reason(rules, m.sender, m.text) == null && SmsThreads.openKey != SmsThreads.key(m.sender)) notifySms(m, host)
            }
            settings.setSmsSeen(host, known + fresh.map(::smsKey))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // qmodem yok ya da modem meşgul: bir sonraki yoklamada tekrar denenir
        }
    }

    private fun smsKey(m: SmsMessage) = "${m.sender}|${m.timestamp}|${m.indexes.joinToString(",")}"

    /** Uzun mesajın eksik parçaları için en çok 3 dakika beklenir, sonra gelen kadarı bildirilir. */
    private fun waitForParts(m: SmsMessage): Boolean {
        if (m.complete) return false
        val now = SystemClock.elapsedRealtime()
        return now - partial.getOrPut("${m.sender}|${m.timestamp}") { now } < 180_000L
    }

    // ---- SMS bildirimi: gönderen başına tek bildirim ----------------------

    private val me: Person by lazy { Person.Builder().setName("Sen").build() }

    private fun activeStyle(id: Int): NotificationCompat.MessagingStyle? =
        getSystemService(NotificationManager::class.java).activeNotifications.firstOrNull { it.id == id }
            ?.let { NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(it.notification) }

    /** Aynı gönderenin bildirimi duruyorsa mesaj ona eklenir. */
    private fun notifySms(m: SmsMessage, host: String) {
        val old = activeStyle(smsId(m.sender))?.messages.orEmpty()
        val who = Person.Builder().setName(SmsThreads.title(m.sender)).setKey(SmsThreads.key(m.sender)).build()
        val msg = NotificationCompat.MessagingStyle.Message(m.text, SmsTime.toEpoch(m.timestamp) * 1000, who)
        postSms(m.sender, m.timestamp, host, old + msg)
    }

    /** [quiet]: yanıt durumu güncellemesi, ses çıkarmaz; [canReply] kapalıyken yanıt kutusu çıkmaz. */
    private fun postSms(
        sender: String,
        time: Long,
        host: String,
        messages: List<NotificationCompat.MessagingStyle.Message>,
        quiet: Boolean = false,
        canReply: Boolean = true,
    ) {
        val id = smsId(sender)
        val style = NotificationCompat.MessagingStyle(me)
        messages.takeLast(20).forEach { style.addMessage(it) }
        val b = NotificationCompat.Builder(this, CH_SMS)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setStyle(style)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setOnlyAlertOnce(quiet)
            .setContentIntent(openSms(id, sender, time))
        // Adla gelen mesajlar (banka, operatör) yanıtlanamaz.
        if (canReply && SmsText.isNumber(sender)) b.addAction(replyAction(id, sender, time, host))
        getSystemService(NotificationManager::class.java).notify(id, b.build())
    }

    // ---- Bildirimden yanıt ----------------------------------------------

    private fun replyAction(id: Int, sender: String, time: Long, host: String): NotificationCompat.Action {
        val intent = Intent(this, VpnWatchService::class.java)
            .setAction(ACTION_REPLY)
            .putExtra(EXTRA_SENDER, sender)
            .putExtra(EXTRA_TIME, time)
            .putExtra(EXTRA_HOST, host)
        // Yazılan metni sistem bu niyete eklediği için değiştirilebilir olmalı; istek kodu gönderene özel.
        val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val pi = PendingIntent.getForegroundService(this, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
        return NotificationCompat.Action.Builder(R.drawable.ic_nav_sms, "Yanıtla", pi)
            .addRemoteInput(RemoteInput.Builder(KEY_REPLY).setLabel("Yanıt yaz (en çok ${SmsText.MAX} karakter)").build())
            .setAuthenticationRequired(true)
            .setSemanticAction(NotificationCompat.Action.SEMANTIC_ACTION_REPLY)
            .setShowsUserInterface(false)
            .build()
    }

    /** Bildirimdeki sohbete yanıtı ekler; aynı yanıtın önceki durumu ("gönderiliyor") varsa yerine yazar. */
    private fun showReply(intent: Intent, at: Long, line: String?, canReply: Boolean = true) {
        val sender = intent.getStringExtra(EXTRA_SENDER).orEmpty()
        val kept = activeStyle(smsId(sender))?.messages.orEmpty().filterNot { it.person == null && it.timestamp == at }
        val mine = line?.let { NotificationCompat.MessagingStyle.Message(it, at, null as Person?) }
        postSms(sender, intent.getLongExtra(EXTRA_TIME, 0L), intent.getStringExtra(EXTRA_HOST).orEmpty(), kept + listOfNotNull(mine), quiet = true, canReply = canReply)
    }

    private fun reply(intent: Intent) {
        val text = SmsText.plain(RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_REPLY)?.toString().orEmpty())
        val at = System.currentTimeMillis()
        if (text.isEmpty()) {
            showReply(intent, at, null)
            return
        }
        replying.incrementAndGet()
        // Gönderilirken yanıt kutusu kalkar: aynı mesaj iki kez gitmesin.
        showReply(intent, at, "$text\n(gönderiliyor…)", canReply = false)
        replyScope.launch {
            val error = try {
                val conn = CredentialStore(applicationContext).load()
                when {
                    conn == null -> "gönderilemedi: uygulamada oturum açık değil"
                    conn.host != intent.getStringExtra(EXTRA_HOST) -> "gönderilemedi: bu mesaj başka bir modeme gelmişti"
                    else -> {
                        val repo = PanelRepository(UbusClient())
                        repo.login(conn)
                        sendReply(repo, conn.host, intent.getStringExtra(EXTRA_SENDER).orEmpty(), text)
                    }
                }
            } catch (e: UbusException) {
                "gönderilemedi: ${e.message}"
            } catch (e: Exception) {
                "gönderilemedi: modeme ulaşılamıyor"
            }
            showReply(intent, at, if (error == null) text else "$text\n($error)")
            replying.decrementAndGet()
        }
    }

    /** Hata yoksa null. */
    private suspend fun sendReply(repo: PanelRepository, host: String, number: String, text: String): String? = try {
        repo.smsSend(number, text)
        SentSmsStore(applicationContext).add(SentSms(host, SmsText.number(number), SmsTime.now(), text, confirmed = true))
        null
    } catch (e: SocketTimeoutException) {
        "modem yanıt vermedi, mesaj gitmiş olabilir"
    }

    // ---- Bildirimler ----------------------------------------------------

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        // Eski "VPN izleme" kanalı (LOW) yerine en sessiz kanal: durum çubuğunda ikon yok, panelde küçük
        nm.deleteNotificationChannel("vpn_watch")
        nm.createNotificationChannel(
            NotificationChannel(CH_WATCH, "Arka plan izleme", NotificationManager.IMPORTANCE_MIN),
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_INFO, "VPN bilgi", NotificationManager.IMPORTANCE_LOW),
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_ALERT, "VPN uyarıları", NotificationManager.IMPORTANCE_HIGH),
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_SMS, "Yeni SMS", NotificationManager.IMPORTANCE_HIGH),
        )
    }

    private fun openApp(): PendingIntent = PendingIntent.getActivity(
        this,
        0,
        Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    /** Bildirime dokununca o sohbeti açar. İstek kodu gönderene özel: aynı olsaydı bildirimler birbirinin sohbetini açardı. */
    private fun openSms(id: Int, sender: String, time: Long): PendingIntent = PendingIntent.getActivity(
        this,
        id,
        MainActivity.smsIntent(this, SmsRef(time, sender)),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    private fun ongoing(text: String): Notification =
        Notification.Builder(this, CH_WATCH)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("AW1K Panel")
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(openApp())
            .build()

    private fun update(text: String) {
        getSystemService(NotificationManager::class.java).notify(ONGOING_ID, ongoing(text))
    }

    private fun notifyDropped() {
        val n = Notification.Builder(this, CH_ALERT)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("VPN bağlantısı koptu")
            .setContentText("Modem VPN'e bağlı değil. Uygulamayı açıp yeniden bağlanabilirsin.")
            .setAutoCancel(true)
            .setContentIntent(openApp())
            .build()
        getSystemService(NotificationManager::class.java).notify(ALERT_ID, n)
    }

    private fun notifyRecovered() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.cancel(ALERT_ID)
        val n = Notification.Builder(this, CH_INFO)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("VPN yeniden bağlandı")
            .setAutoCancel(true)
            .setTimeoutAfter(15_000)
            .build()
        nm.notify(RECOVERED_ID, n)
    }

    companion object {
        /** Gönderene özel bildirim numarası; sohbet uygulamada açılınca bununla kaldırılır. */
        fun smsId(sender: String): Int = 1000 + (SmsThreads.key(sender).hashCode() and 0xFFFFFF)

        private const val CH_WATCH = "watch_min"
        private const val CH_INFO = "vpn_info"
        private const val CH_ALERT = "vpn_alert"
        private const val CH_SMS = "sms"
        private const val ONGOING_ID = 1
        private const val ALERT_ID = 2
        private const val RECOVERED_ID = 3
        private const val ACTION_REPLY = "com.saban.aw1kpanel.SMS_REPLY"
        private const val KEY_REPLY = "reply"
        private const val EXTRA_SENDER = "sender"
        private const val EXTRA_TIME = "time"
        private const val EXTRA_HOST = "host"
    }
}
