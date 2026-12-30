package com.saban.aw1kpanel.watch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.os.Build
import android.os.IBinder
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
import com.saban.aw1kpanel.data.SmsText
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
            if (intent?.action == ACTION_REPLY) showReply(intent, "Gönderilemedi: uygulamayı açıp yeniden dene")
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

    /** SIM'e son yoklamadan beri gelen mesajları bildirir (spam filtresine uyanlar hariç). İlk yoklama yalnızca başlangıç noktasını kaydeder. */
    private suspend fun checkSms(repo: PanelRepository, settings: SettingsStore, host: String) {
        try {
            val inbox = repo.smsInbox()
            val last = settings.smsLastTs
            if (last == 0L) {
                settings.smsLastTs = inbox.maxOfOrNull { it.timestamp } ?: 1L
                return
            }
            val fresh = inbox.filter { it.timestamp > last }.sortedBy { it.timestamp }
            if (fresh.isEmpty()) return
            val rules = try { repo.smsFilter().rules } catch (e: CancellationException) { throw e } catch (e: Exception) { SmsRules() }
            for (m in fresh) {
                if (SmsMatcher.reason(rules, m.sender, m.text) == null) notifySms(m, host)
            }
            settings.smsLastTs = fresh.maxOf { it.timestamp }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // qmodem yok ya da modem meşgul: bir sonraki yoklamada tekrar denenir
        }
    }

    /** [status]: yanıtın durumu (gönderiliyor, gönderildi, hata); [canReply] kapalıyken yanıt kutusu çıkmaz. */
    private fun notifySms(m: SmsMessage, host: String, status: String? = null, canReply: Boolean = true) {
        val id = SMS_ID_BASE + (m.timestamp % 1_000_000L).toInt()
        val b = Notification.Builder(this, CH_SMS)
            .setSmallIcon(android.R.drawable.ic_dialog_email)
            .setContentTitle(m.sender.ifEmpty { "Yeni SMS" })
            .setContentText(status ?: m.text)
            .setStyle(Notification.BigTextStyle().bigText(if (status == null) m.text else m.text + "\n\n" + status))
            .setAutoCancel(true)
            .setOnlyAlertOnce(status != null)
            .setContentIntent(openSms(id, m))
        // Adla gelen mesajlar (banka, operatör) yanıtlanamaz.
        if (canReply && SmsText.isNumber(m.sender)) b.addAction(replyAction(id, m, host))
        getSystemService(NotificationManager::class.java).notify(id, b.build())
    }

    // ---- Bildirimden yanıt ----------------------------------------------

    private fun replyAction(id: Int, m: SmsMessage, host: String): Notification.Action {
        val intent = Intent(this, VpnWatchService::class.java)
            .setAction(ACTION_REPLY)
            .putExtra(EXTRA_SENDER, m.sender)
            .putExtra(EXTRA_TIME, m.timestamp)
            .putExtra(EXTRA_TEXT, m.text)
            .putExtra(EXTRA_HOST, host)
        // Yazılan metni sistem bu niyete eklediği için değiştirilebilir olmalı; istek kodu mesaja özel.
        val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        val pi = PendingIntent.getForegroundService(this, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or mutable)
        return Notification.Action.Builder(Icon.createWithResource(this, R.drawable.ic_nav_sms), "Yanıtla", pi)
            .addRemoteInput(RemoteInput.Builder(KEY_REPLY).setLabel("Yanıt yaz (en çok ${SmsText.MAX} karakter)").build())
            .apply { if (Build.VERSION.SDK_INT >= 31) setAuthenticationRequired(true) }
            .build()
    }

    private fun showReply(intent: Intent, status: String?, canReply: Boolean = true) {
        val m = SmsMessage(
            emptyList(),
            intent.getStringExtra(EXTRA_SENDER).orEmpty(),
            intent.getLongExtra(EXTRA_TIME, 0L),
            intent.getStringExtra(EXTRA_TEXT).orEmpty(),
        )
        notifySms(m, intent.getStringExtra(EXTRA_HOST).orEmpty(), status, canReply)
    }

    private fun reply(intent: Intent) {
        val text = SmsText.plain(RemoteInput.getResultsFromIntent(intent)?.getCharSequence(KEY_REPLY)?.toString().orEmpty())
        if (text.isEmpty()) {
            showReply(intent, null)
            return
        }
        replying.incrementAndGet()
        // Gönderilirken yanıt kutusu kalkar: aynı mesaj iki kez gitmesin.
        showReply(intent, "Sen: $text\nGönderiliyor…", canReply = false)
        replyScope.launch {
            val result = try {
                val conn = CredentialStore(applicationContext).load()
                when {
                    conn == null -> "Gönderilemedi: uygulamada oturum açık değil"
                    conn.host != intent.getStringExtra(EXTRA_HOST) -> "Gönderilemedi: bu mesaj başka bir modeme gelmişti"
                    else -> {
                        val repo = PanelRepository(UbusClient())
                        repo.login(conn)
                        sendReply(repo, intent.getStringExtra(EXTRA_SENDER).orEmpty(), text)
                    }
                }
            } catch (e: UbusException) {
                "Gönderilemedi: ${e.message}"
            } catch (e: Exception) {
                "Gönderilemedi: modeme ulaşılamıyor"
            }
            showReply(intent, "Sen: $text\n$result")
            replying.decrementAndGet()
        }
    }

    private suspend fun sendReply(repo: PanelRepository, number: String, text: String): String = try {
        repo.smsSend(number, text)
        "Gönderildi"
    } catch (e: SocketTimeoutException) {
        "Modem yanıt vermedi, mesaj gitmiş olabilir"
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

    /** Bildirime dokununca o mesajı açar. İstek kodu mesaja özel: aynı olsaydı bildirimler birbirinin mesajını açardı. */
    private fun openSms(id: Int, m: SmsMessage): PendingIntent = PendingIntent.getActivity(
        this,
        id,
        MainActivity.smsIntent(this, SmsRef(m.timestamp, m.sender)),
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

    private companion object {
        const val CH_WATCH = "watch_min"
        const val CH_INFO = "vpn_info"
        const val CH_ALERT = "vpn_alert"
        const val CH_SMS = "sms"
        const val ONGOING_ID = 1
        const val ALERT_ID = 2
        const val RECOVERED_ID = 3
        const val SMS_ID_BASE = 1000
        const val ACTION_REPLY = "com.saban.aw1kpanel.SMS_REPLY"
        const val KEY_REPLY = "reply"
        const val EXTRA_SENDER = "sender"
        const val EXTRA_TIME = "time"
        const val EXTRA_TEXT = "text"
        const val EXTRA_HOST = "host"
    }
}
