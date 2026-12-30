package com.saban.aw1kpanel.data

data class Connection(val host: String, val user: String, val password: String)

data class SignalItem(
    val label: String,
    val value: String,
    val unit: String,
    val fraction: Float?,
)

data class ModemState(
    val operatorName: String = "—",
    val networkMode: String = "—",
    val connected: Boolean = false,
    val rxRate: String = "—",
    val txRate: String = "—",
    val signal: List<SignalItem> = emptyList(),
    val modemName: String = "—",
    val temperature: String = "—",
    /** RSRP, SINR ve RSRQ'dan hesaplanan 0-100 arası kalite; ölçüm yoksa null. */
    val signalPercent: Int? = null,
    /** Taşıyıcı birleştirme sayısı (LTE-A için); bilinmiyorsa 1. */
    val carriers: Int = 1,
    val country: String = "—",
    /** Mobil bağlantının süresi (sn), gönderilen ve alınan bayt; bilinmiyorsa null. */
    val connSeconds: Long? = null,
    val sentBytes: Long? = null,
    val recvBytes: Long? = null,
    val cells: List<CellRow> = emptyList(),
)

/** Bir taşıyıcının (PCC / SCC) hücre bilgisi. */
data class CellRow(
    val role: String,
    val band: String,
    val bandwidth: String,
    val pci: String,
    val earfcn: String,
    val rssi: String,
    val rsrp: String,
    val rsrq: String,
    val sinr: String,
)

data class WifiNetwork(
    val section: String,
    val ssid: String,
    val radio: String,
    val enabled: Boolean,
    val encryption: String,
)

data class Device(
    val hostname: String,
    val ip: String,
    val mac: String,
    /** KediRay yönü: vpn | direct | block (kayıt yoksa varsayılan). */
    val mode: String = "vpn",
    /** Wi-Fi'de bağlı kalma süresi (sn); bilinmiyorsa null (kablolu vb.). */
    val connectedSecs: Long? = null,
)

/** Bir cihazın bugünkü toplam (indirme + yükleme) veri kullanımı; KediRay sayaçlarından. */
/** [rx] cihaza gelen (indirme), [tx] cihazdan giden (yükleme) bugünkü bayt; [bytes] ikisinin toplamı. */
data class DeviceShare(val name: String, val ip: String, val bytes: Long, val rx: Long = 0L, val tx: Long = 0L, val mac: String = "")

/** Bir günün KediRay sayacı: VPN ve direkt çıkan trafik (indirme/yükleme). */
data class TrafficDay(val day: String, val vpnRx: Long, val vpnTx: Long, val dirRx: Long, val dirTx: Long)

/** `kediray stats` çıktısından: cihaz payları + son 30 günün VPN/direkt dökümü. */
data class KediStats(val shares: DeviceShares, val days: List<TrafficDay>)

/**
 * Cihaz payları: bağlı cihazlar + ağdan ayrılmış cihazların bugünkü toplamı. [left] ayrılanların tek tek dökümüdür
 * (KediRay 1.22.3+); eski sürümde boş gelir, yalnızca toplam bilinir.
 */
data class DeviceShares(
    val devices: List<DeviceShare>,
    val othersBytes: Long,
    val othersRx: Long = 0L,
    val othersTx: Long = 0L,
    val left: List<DeviceShare> = emptyList(),
)

data class VpnState(
    val connected: Boolean,
    val profileName: String,
    val profileId: String,
    val uptimeSeconds: Long,
    val uplinkRate: Long,
    val downlinkRate: Long,
    val fault: String?,
    /** Hangi VPN çalışıyor: "xDivine-Ray" (xwrt) ya da "KediRay". */
    val provider: String = "xDivine-Ray",
)

data class VpnProfile(
    val id: String,
    val name: String,
    val proto: String,
    val address: String,
    val port: Int,
    val network: String,
    val security: String,
    val sni: String,
)

data class UsageDay(val date: String, val rx: Long, val tx: Long)

/** Modemdeki kayıt betiğinin verdiği günlük kullanım. [today] modemin kendi tarihidir. */
data class UsageData(val today: String, val days: List<UsageDay>)

data class Router(
    val id: String,
    val name: String,
    val host: String,
    val user: String,
    val password: String,
)

data class SystemState(
    /** /proc/stat örneklerinden hesaplanır; ilk ölçümde null. */
    val cpuPercent: Int?,
    val load1: Float,
    val memPercent: Int,
    val memUsed: Long,
    val memTotal: Long,
    val uptimeSeconds: Long,
)

data class ModemdataItem(
    val key: String,
    val label: String,
    val value: String,
    val unit: String,
    val fraction: Float?,
    val extra: String,
)

data class ModemdataGroup(val title: String, val items: List<ModemdataItem>)

/** Bir Wi-Fi ağının (wifi-iface) ve bağlı olduğu radyonun (wifi-device) düzenlenebilir alanları. */
data class WifiDetail(
    val section: String,
    val ssid: String,
    val key: String,
    val encryption: String,
    val hidden: Boolean,
    val isolate: Boolean,
    val radio: String,
    val band: String,
    val channel: String,
    val htmode: String,
    val txpower: String,
    val country: String,
)

/** Radyonun bildirdiği seçenekler; okunamayan liste boş kalır. */
data class WifiOptions(
    val channels: List<Int> = emptyList(),
    val htmodes: List<String> = emptyList(),
    val powers: List<Int> = emptyList(),
)

/** VPN profili ping sonucu; [ms] null ise başarısız. */
data class PingResult(val ms: Int?)

/**
 * KediRay düğümü ölçümü (`kediray ping`): [tunnelMs] tünelden tam web isteği (ölçüm adresi; null/eksi = ulaşılamadı),
 * [rttMs] modemden sunucuya TCP bağlantı süresi (null = ölçülemedi).
 */
data class KediPing(val tunnelMs: Int?, val rttMs: Int?)

data class KediNode(
    val section: String,
    val name: String,
    val protocol: String,
    val address: String,
    val port: String,
    val network: String,
    val tls: String,
    val enabled: Boolean,
    /** uci'deki ham `remarks` (sıralama anahtarı için). */
    val rawName: String = "",
    /** KediRay listesindeki gerçek sıra (ekranda aktif sunucu başa alınır). */
    val order: Int = 0,
)

data class KediState(
    val running: Boolean,
    val enabled: Boolean,
    val uptimeSeconds: Long,
    val uplinkRate: Long,
    val downlinkRate: Long,
    val nodes: List<KediNode>,
    /** KediRay'in şu an kullandığı sunucunun bölüm adı (main.node ya da otomatik seçilen). */
    val activeSection: String? = null,
    /** Modemdeki KediRay paneli sürümü (`kediray version --json`); okunamazsa null. */
    val version: String? = null,
    /** Xray çekirdeği sürümü; okunamazsa null. */
    val core: String? = null,
) {
    val activeNode: String get() = (nodes.firstOrNull { it.section == activeSection } ?: nodes.firstOrNull { it.enabled } ?: nodes.firstOrNull())?.name ?: "KediRay"
}

/** Wi-Fi'ye bağlı bir istemci (hostapd). */
data class WifiClient(
    val mac: String,
    val section: String,
    val ssid: String,
    val band: String,
    val signal: Int,
    val rxBytes: Long,
    val txBytes: Long,
    val rxMbps: Int,
    val txMbps: Int,
    val secs: Long?,
)

/** Misafir Wi-Fi durumu (aw1k eklentisi). */
data class GuestWifi(
    val exists: Boolean,
    val enabled: Boolean = false,
    val ssid: String = "",
    val key: String = "",
)

/** Band kilidi: bir teknolojinin (UMTS / LTE / NR / NR_NSA) seçilebilir ve şu an kilitli bantları. */
data class BandGroup(
    val available: List<Pair<String, String>>,
    val locked: Set<String>,
)

/** `kediray selfupdate log` çıktısı. */
data class UpdateLog(val status: String, val steps: Int, val label: String, val log: String)

/** GitHub'da yeni KediRay sürümü var mı (`kediray update check --json`). */
/** Kurulumdan sonra bir kez gösterilen "güncelleme yüklendi" bilgisi (`kediray update whatsnew`). */
data class WhatsNew(val from: String, val to: String, val changes: List<String>)

data class UpdateCheck(val ok: Boolean, val current: String, val latest: String, val newer: Boolean, val error: String)

/** `kediray logs` çıktısındaki tek satır. level: error | warn | info | debug. */
data class LogEntry(
    val id: Long,
    val time: String,
    val level: String,
    val comp: String,
    val text: String,
    val raw: String,
    val title: String?,
    val fix: String?,
)

/** Aynı hataların gruplanmış hali (sayaç + ne yapmalı). */
data class LogError(
    val comp: String,
    val title: String?,
    val fix: String?,
    val count: Int,
    val last: String,
    val text: String,
)

data class LogData(val entries: List<LogEntry>, val errors: List<LogError>)

/** İnternet (WAN) arayüzü: varsayılan rotası olan ve açık olan arayüz. */
data class WanInfo(
    val iface: String,
    val device: String,
    val proto: String,
    val up: Boolean,
    val uptime: Long?,
    val ipv4: String?,
    val ipv6: String?,
    val gateway: String?,
    val dns: List<String>,
)

/** `network.interface dump` satırı. */
data class IfaceRow(val name: String, val device: String, val proto: String, val up: Boolean, val ipv4: String?)

data class NetDetails(val wan: WanInfo?, val ifaces: List<IfaceRow>)

/** Ana sayfa Sistem kartındaki "Detaylar": bellek, bağlantı, depolama ve sürüm bilgileri (bayt). */
data class SysDetails(
    val memUsed: Long,
    val memTotal: Long,
    val cached: Long,
    val conn: Int?,
    val connMax: Int?,
    val rootFree: Long?,
    val rootTotal: Long?,
    val tmpFree: Long?,
    val tmpTotal: Long?,
    val release: String?,
    val kernel: String?,
    val model: String?,
    val cpu: String?,
)

/** Gelen kutusundaki bir SMS. Uzun mesajlar parçalı gelir; aynı gönderen ve saatteki parçalar birleştirilir ([indexes] hepsini tutar). */
data class SmsMessage(
    val indexes: List<Int>,
    val sender: String,
    val timestamp: Long,
    val text: String,
    /** Uzun mesajın bütün parçaları geldi mi. */
    val complete: Boolean = true,
)

/** Bildirimden açılacak mesaj; SIM'deki sıra numarası değişebildiği için saat + gönderenle bulunur. */
data class SmsRef(val timestamp: Long, val sender: String) {
    fun matches(m: SmsMessage) = m.timestamp == timestamp && m.sender == sender
}

/** SMS spam filtresi kuralları (modemde /etc/aw1k-sms.json). */
data class SmsRules(
    val enabled: Boolean = false,
    /** Kelimeyle yakalanan mesajın göndericisi de engellenir. */
    val autoBlock: Boolean = true,
    val keywords: List<String> = emptyList(),
    val blocked: List<String> = emptyList(),
    /** Bu göndericilerin mesajına hiç dokunulmaz. */
    val allow: List<String> = emptyList(),
)

/** Filtrenin sildiği bir mesajın kaydı (modemin belleğinde, son 50). */
data class SmsFilterLogEntry(val time: Long, val sender: String, val reason: String, val text: String)

data class SmsFilterState(val rules: SmsRules, val log: List<SmsFilterLogEntry>, val ucode: Boolean)

data class SmsFilterHit(val sender: String, val reason: String, val text: String, val timestamp: Long)

/** `aw1k-smsfilter --dry|--run` sonucu. */
data class SmsRunResult(
    val ok: Boolean,
    val dry: Boolean,
    val skipped: String?,
    val scanned: Int,
    val deleted: Int,
    val blocked: List<String>,
    val matched: List<SmsFilterHit>,
    val error: String?,
)

/** Modemdeki aw1k-smsfilter ile aynı eşleştirme: büyük/küçük harf ve Türkçe harf farkı yok. */
object SmsMatcher {
    private val tr = mapOf(
        'ı' to 'i', 'İ' to 'i', 'ş' to 's', 'Ş' to 's', 'ğ' to 'g', 'Ğ' to 'g',
        'ü' to 'u', 'Ü' to 'u', 'ö' to 'o', 'Ö' to 'o', 'ç' to 'c', 'Ç' to 'c',
    )
    private val spaces = Regex("\\s+")

    fun fold(s: String): String {
        val b = StringBuilder(s.length)
        for (c in s) b.append(tr[c] ?: c)
        return b.toString().lowercase(java.util.Locale.ROOT).replace(spaces, " ").trim()
    }

    /** Filtre açıkken bu mesaj silinecek mi? Silinecekse nedeni, değilse null. */
    fun reason(rules: SmsRules, sender: String, text: String): String? {
        if (!rules.enabled) return null
        val s = fold(sender)
        if (rules.allow.any { fold(it) == s }) return null
        if (rules.blocked.any { fold(it) == s }) return "engelli gönderen"
        val t = fold(text)
        for (k in rules.keywords) {
            val kw = fold(k)
            if (kw.length >= 3 && t.contains(kw)) return "kelime: $k"
        }
        return null
    }
}
