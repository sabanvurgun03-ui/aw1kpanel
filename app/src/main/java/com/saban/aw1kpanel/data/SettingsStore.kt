package com.saban.aw1kpanel.data

import android.content.Context

data class AppSettings(
    /** 0 = sistemi izle, 1 = açık, 2 = koyu */
    val themeMode: Int = 0,
    /** Seçili özel/yerleşik tema kimliği; boşsa themeMode geçerlidir. */
    val themeId: String = "",
    val customThemes: List<ThemeDef> = emptyList(),
    val vpnAlert: Boolean = false,
    /** Yeni SMS gelince bildirim (arka plan servisi modemi yoklar). */
    val smsAlert: Boolean = false,
    /** VPN sayfasında hangi bölümler görünsün. */
    val showXray: Boolean = true,
    val showKedi: Boolean = true,
    /** Cihaz listesinde IP ve MAC adresleri gizli mi. */
    val hideDeviceData: Boolean = true,
    /** Band kilidi sayfası şifreli mi. */
    val bandLockProtected: Boolean = false,
    /** VPN profillerinde sunucu adresleri gizli mi. */
    val hideVpnData: Boolean = true,
    /** Anonim kullanım sayısı izni: -1 = sorulmadı (hiçbir şey gönderilmez), 1 = evet, 0 = hayır. */
    val statsConsent: Int = -1,
)

/** Hassas olmayan uygulama ayarları (tema, uyarılar). */
class SettingsStore(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load() = AppSettings(
        themeMode = prefs.getInt("theme", 0),
        themeId = prefs.getString("theme_id", "") ?: "",
        customThemes = themesFromJson(prefs.getString("custom_themes", null)),
        vpnAlert = prefs.getBoolean("vpn_alert", false),
        smsAlert = prefs.getBoolean("sms_alert", false),
        showXray = prefs.getBoolean("show_xray", true),
        showKedi = prefs.getBoolean("show_kedi", true),
        hideDeviceData = prefs.getBoolean("hide_device_data", true),
        bandLockProtected = prefs.getString("band_pw_hash", null) != null,
        hideVpnData = prefs.getBoolean("hide_vpn_data", true),
        statsConsent = prefs.getInt("stats_consent", -1),
    )

    private fun hash(salt: String, pw: String): String =
        java.security.MessageDigest.getInstance("SHA-256")
            .digest((salt + pw).toByteArray()).joinToString("") { "%02x".format(it) }

    /** Girilen şifre kayıtlı şifreyse true. */
    fun checkBandPassword(pw: String): Boolean {
        val h = prefs.getString("band_pw_hash", null) ?: return false
        val salt = prefs.getString("band_pw_salt", "") ?: ""
        return hash(salt, pw) == h
    }

    fun setBandPassword(pw: String) {
        val salt = java.util.UUID.randomUUID().toString()
        prefs.edit().putString("band_pw_salt", salt).putString("band_pw_hash", hash(salt, pw)).apply()
    }

    fun clearBandPassword() {
        prefs.edit().remove("band_pw_salt").remove("band_pw_hash").apply()
    }

    fun setTheme(mode: Int) {
        prefs.edit().putInt("theme", mode).putString("theme_id", "").apply()
    }

    fun setThemeId(id: String) {
        prefs.edit().putString("theme_id", id).apply()
    }

    fun saveCustomThemes(list: List<ThemeDef>) {
        prefs.edit().putString("custom_themes", themesToJson(list)).apply()
    }

    fun setSmsAlert(on: Boolean) {
        // Açılırken mevcut mesajlar için bildirim yağmasın: son görülen zamanı sıfırla, ilk yoklamada güncellenir
        val e = prefs.edit().putBoolean("sms_alert", on).putLong("sms_last_ts", 0L)
        prefs.all.keys.filter { it.startsWith(SEEN) }.forEach { e.remove(it) }
        e.apply()
    }

    /** Bu modemde bildirimi verilmiş SMS'ler; null = henüz yoklanmadı. */
    fun smsSeen(host: String): Set<String>? =
        prefs.getString(SEEN + host, null)?.split('\n')?.filter { it.isNotEmpty() }?.toCollection(LinkedHashSet())

    fun setSmsSeen(host: String, keys: Collection<String>) {
        prefs.edit().putString(SEEN + host, keys.toList().takeLast(300).joinToString("\n")).apply()
    }

    /** Bu modemde sohbeti açılıp okunmuş SMS'ler (listedeki sayı için); null = henüz hiç kaydedilmedi. */
    fun smsRead(host: String): Set<String>? =
        prefs.getString(READ + host, null)?.split('\n')?.filter { it.isNotEmpty() }?.toCollection(LinkedHashSet())

    fun addSmsRead(host: String, keys: Collection<String>): Set<String> {
        val all = (smsRead(host).orEmpty() - keys.toSet() + keys).toList().takeLast(1000)
        prefs.edit().putString(READ + host, all.joinToString("\n")).apply()
        return all.toSet()
    }

    /** 0.74 ve öncesinin kaydı: en son bildirilen SMS'in zamanı. Yalnız ilk geçişte okunur. */
    var smsLastTs: Long
        get() = prefs.getLong("sms_last_ts", 0L)
        set(v) { prefs.edit().putLong("sms_last_ts", v).apply() }

    fun setVpnAlert(on: Boolean) {
        prefs.edit().putBoolean("vpn_alert", on).apply()
    }

    fun setHideDeviceData(on: Boolean) {
        prefs.edit().putBoolean("hide_device_data", on).apply()
    }

    fun setHideVpnData(on: Boolean) {
        prefs.edit().putBoolean("hide_vpn_data", on).apply()
    }

    fun setShowXray(on: Boolean) {
        prefs.edit().putBoolean("show_xray", on).apply()
    }

    fun setShowKedi(on: Boolean) {
        prefs.edit().putBoolean("show_kedi", on).apply()
    }

    /** Kullanıcı VPN'i uygulamadan kendisi kapattıysa kopma uyarısı verilmez. */
    var vpnManualOff: Boolean
        get() = prefs.getBoolean("vpn_manual_off", false)
        set(value) {
            prefs.edit().putBoolean("vpn_manual_off", value).apply()
        }

    // ---- İzinli anonim kullanım sayacı -------------------------------------------------

    var statsConsent: Int
        get() = prefs.getInt("stats_consent", -1)
        private set(value) {
            prefs.edit().putInt("stats_consent", value).apply()
        }

    /** Rastgele kurulum kimliği; yalnızca izin verilince oluşturulur, izin geri alınınca silinir. */
    val statsId: String
        get() {
            val cur = prefs.getString("stats_id", null)
            if (cur != null) return cur
            val b = ByteArray(12).also { java.security.SecureRandom().nextBytes(it) }
            val id = b.joinToString("") { "%02x".format(it) }
            prefs.edit().putString("stats_id", id).apply()
            return id
        }

    var statsLastPing: String
        get() = prefs.getString("stats_last", "") ?: ""
        set(value) {
            prefs.edit().putString("stats_last", value).apply()
        }

    fun saveStatsConsent(yes: Boolean) {
        statsConsent = if (yes) 1 else 0
        if (!yes) prefs.edit().remove("stats_id").remove("stats_last").apply()
    }

    private companion object {
        const val SEEN = "sms_seen_"
        const val READ = "sms_read_"
    }
}
