package com.saban.aw1kpanel.ui

import com.saban.aw1kpanel.R
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.Icon
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.clickable
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saban.aw1kpanel.data.KediNode
import com.saban.aw1kpanel.data.KediPing
import com.saban.aw1kpanel.data.ModemState
import com.saban.aw1kpanel.data.SystemState
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

// ---- Ortak parçalar ------------------------------------------------------

/** Sinyal yüzdesinin sözlü karşılığı ve rengi. */
@Composable
private fun signalLevel(p: Int?): Pair<String, Color> = when {
    p == null -> "Ölçülmedi" to MaterialTheme.colorScheme.onSurfaceVariant
    p >= 80 -> "Çok iyi" to Good
    p >= 60 -> "İyi" to Good
    p >= 40 -> "Orta" to Warn
    p >= 20 -> "Zayıf" to Bad
    else -> "Çok zayıf" to Bad
}

/**
 * Sinyal kadranı: çentikler [percent] kadar yanar; renk sinyalin iyi / orta / zayıf oluşuna göre değişir.
 * Son yanan çentik uzundur (ibre gibi), ortada yüzde ve durum yazar.
 */
@Composable
private fun SignalDial(percent: Int?, size: Dp) {
    val scheme = MaterialTheme.colorScheme
    val (word, target) = signalLevel(percent)
    val color by animateColorAsState(target, tween(700), label = "sinyalRengi")
    val f by animateFloatAsState((percent ?: 0).coerceIn(0, 100) / 100f, tween(900), label = "sinyal")
    val off = scheme.onSurface.copy(alpha = 0.13f)
    // Yazı ölçeği büyütülse de yazılar kadranın içinde kalsın: boyutlar dp'ye bağlı.
    val density = androidx.compose.ui.platform.LocalDensity.current
    fun fixed(v: Float) = with(density) { (size * v).toSp() }
    Box(
        Modifier.size(size).clearAndSetSemantics {
            contentDescription = if (percent == null) "Sinyal ölçülmedi" else "Sinyal yüzde $percent, $word"
        },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val n = 31
            val r = this.size.minDimension / 2
            val w = r * 0.075f
            val lit = if (f <= 0f) 0 else (f * n).roundToInt().coerceIn(1, n)
            for (i in 0 until n) {
                val a = Math.toRadians(135.0 + 270.0 * i / (n - 1))
                val dir = Offset(cos(a).toFloat(), sin(a).toFloat())
                val outer = r - w / 2
                val inner = r * if (i == lit - 1) 0.70f else 0.80f
                // başa doğru hafif soluklaşır, uçta tam renk
                val c = if (i < lit) color.copy(alpha = 0.45f + 0.55f * (i + 1) / lit) else off
                drawLine(c, center + dir * inner, center + dir * outer, w, StrokeCap.Round)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                percent?.let { "%$it" } ?: "—",
                style = MaterialTheme.typography.titleLarge,
                fontSize = fixed(0.235f), lineHeight = fixed(0.27f),
                fontWeight = FontWeight.ExtraBold, maxLines = 1,
            )
            Text(
                word,
                style = MaterialTheme.typography.labelMedium,
                fontSize = fixed(0.115f), lineHeight = fixed(0.15f),
                fontWeight = FontWeight.SemiBold, color = color, maxLines = 1,
            )
        }
        Text(
            "sinyal",
            style = MaterialTheme.typography.labelSmall,
            fontSize = fixed(0.1f), lineHeight = fixed(0.12f),
            color = scheme.onSurfaceVariant, maxLines = 1,
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}

private fun homeTech(m: ModemState): String =
    if (m.carriers > 1 && m.networkMode.uppercase().startsWith("LTE") && !m.networkMode.contains("-A")) {
        "LTE-A (${m.carriers}CA)"
    } else {
        m.networkMode
    }

private fun homeRate(b: Long): String = when {
    b >= 1_048_576 -> "%.1f MB/s".format(b / 1_048_576.0)
    b >= 1024 -> "%.1f KB/s".format(b / 1024.0)
    else -> "$b B/s"
}

private fun homeDuration(s: Long): String = durFull(s)

// ---- 1) Modem kartı --------------------------------------------------------

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun HomeModemCard(m: ModemState, error: String?, linkAction: String?, rx: List<Float>, tx: List<Float>) {
    val scheme = MaterialTheme.colorScheme
    val (statusText, statusColor) = when {
        linkAction != null -> linkAction to Warn
        error != null -> "Bağlantı sorunu" to Bad
        m.connected -> "Normal" to Good
        else -> "Bağlı değil" to Bad
    }
    SectionCard(brush = HeaderBrush) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    m.operatorName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                BigStatus(statusText, statusColor)
                androidx.compose.foundation.layout.FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KPill(homeTech(m))
                    if (m.cells.isNotEmpty()) KPill(m.cells.joinToString(" + ") { it.band })
                }
            }
            Spacer(Modifier.width(10.dp))
            SignalDial(m.signalPercent, 108.dp)
        }
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = Bad, modifier = Modifier.padding(top = 6.dp))
        }
        Spacer(Modifier.height(14.dp))
        KDivider()
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LiveRate("İndirme", m.rxRate, R.drawable.ic_down, scheme.primary, Modifier.weight(1f))
            LiveRate("Yükleme", m.txRate, R.drawable.ic_up, scheme.tertiary, Modifier.weight(1f))
        }
        LiveChart(rx, tx, Modifier.fillMaxWidth().padding(top = 8.dp).height(54.dp), floor = 100_000f)
        m.connSeconds?.takeIf { it > 0 }?.let {
            Text(
                "Bağlantı süresi ${durFull(it)}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

@Composable
internal fun LiveRate(label: String, value: String, icon: Int, tint: Color, modifier: Modifier) {
    Column(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        ValueUnit(value, 21)
    }
}

/** Hız testi + yeniden bağlan / yeniden başlat kısayolları. */
@Composable
internal fun HomeQuickActions(onRedial: () -> Unit, onReboot: () -> Unit, busy: Boolean, onSpeedTest: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = onSpeedTest, modifier = Modifier.fillMaxWidth().height(50.dp)) {
            Icon(painterResource(R.drawable.ic_nav_speed), null, Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
            Text("Hız testi", fontWeight = FontWeight.SemiBold)
        }
        LinkButtons(onRedial, onReboot, busy)
    }
}

// ---- 2) Sistem -------------------------------------------------------------

@Composable
internal fun HomeSystemCard(s: SystemState?, d: com.saban.aw1kpanel.data.SysDetails?, temperature: String) {
    var details by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        KGroupLabel("Sistem")
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            val cpu = s?.cpuPercent
            StatCard(
                "CPU", cpu?.let { "%$it" } ?: "—", Modifier.weight(1f).fillMaxHeight(),
                bar = (cpu ?: 0) / 100f, barColor = loadColor(cpu ?: 0), sub = s?.let { "Yük %.2f".format(it.load1) } ?: "Okunuyor…",
            )
            StatCard(
                "Bellek", s?.let { "%${it.memPercent}" } ?: "—", Modifier.weight(1f).fillMaxHeight(),
                bar = (s?.memPercent ?: 0) / 100f, barColor = loadColor(s?.memPercent ?: 0),
                sub = s?.let { "${it.memUsed / 1_048_576} / ${it.memTotal / 1_048_576} MB" } ?: "Okunuyor…",
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatCard("Sıcaklık", temperature.ifBlank { "—" }, Modifier.weight(1f).fillMaxHeight())
            StatCard("Çalışma süresi", s?.let { durFull(it.uptimeSeconds, 2) } ?: "—", Modifier.weight(1f).fillMaxHeight())
        }
        if (d != null) {
            TextButton(onClick = { details = !details }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(if (details) "Sistem ayrıntılarını gizle" else "Sistem ayrıntıları")
            }
            androidx.compose.animation.AnimatedVisibility(visible = details) { SectionCard { SysDetailsBlock(d) } }
        }
    }
}

private fun mb(b: Long): String = when {
    b >= 1L shl 30 -> "%.1f GB".format(b / 1073741824.0)
    else -> "%.1f MB".format(b / 1048576.0)
}

@Composable
private fun SysDetailsBlock(d: com.saban.aw1kpanel.data.SysDetails) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KTile("RAM kullanılan", mb(d.memUsed), Modifier.weight(1f), sub = "toplam ${mb(d.memTotal)}",
                bar = if (d.memTotal > 0) d.memUsed.toFloat() / d.memTotal else null, barColor = loadColor(if (d.memTotal > 0) (d.memUsed * 100 / d.memTotal).toInt() else 0),
                pct = if (d.memTotal > 0) (d.memUsed * 100 / d.memTotal).toInt() else null)
            KTile("RAM önbellek", mb(d.cached), Modifier.weight(1f), sub = "gerektiğinde boşalır")
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val cf = if (d.conn != null && d.connMax != null && d.connMax > 0) d.conn.toFloat() / d.connMax else null
            KTile(
                "Bağlantılar", d.conn?.toString() ?: "—", Modifier.weight(1f),
                sub = d.connMax?.let { "en çok $it" },
                bar = cf, barColor = loadColor(((cf ?: 0f) * 100).toInt()),
            )
            val rf = if (d.rootFree != null && d.rootTotal != null && d.rootTotal > 0) 1f - d.rootFree.toFloat() / d.rootTotal else null
            KTile(
                "Depolama (boş)", d.rootFree?.let { mb(it) } ?: "—", Modifier.weight(1f),
                sub = d.rootTotal?.let { "toplam ${mb(it)}" },
                bar = rf, barColor = loadColor(((rf ?: 0f) * 100).toInt()),
                pct = rf?.let { (it * 100).toInt() },
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tf = if (d.tmpFree != null && d.tmpTotal != null && d.tmpTotal > 0) 1f - d.tmpFree.toFloat() / d.tmpTotal else null
            KTile(
                "Geçici bellek (boş)", d.tmpFree?.let { mb(it) } ?: "—", Modifier.weight(1f),
                sub = d.tmpTotal?.let { "toplam ${mb(it)}" },
                bar = tf, barColor = loadColor(((tf ?: 0f) * 100).toInt()),
                pct = tf?.let { (it * 100).toInt() },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(scheme.surfaceVariant.copy(alpha = 0.45f))
                .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            listOf(
                "Yazılım" to d.release,
                "Çekirdek" to d.kernel,
                "Model" to d.model,
                "İşlemci" to d.cpu,
            ).filter { it.second != null }.forEachIndexed { i, (k, v) ->
                if (i > 0) KDivider()
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(k, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant, modifier = Modifier.width(88.dp))
                    Text(
                        v!!,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.End,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

private fun loadColor(p: Int): Color = when {
    p < 60 -> Good
    p < 85 -> Warn
    else -> Bad
}

// ---- 3) VPN kartı --------------------------------------------------------

/**
 * Ana sayfa VPN kartı: durum + canlı hız, sunucu seçimi ve ping. Düzenleme / silme / ekleme VPN sekmesinde kalır.
 * KediRay kuruluysa onun sunucuları, değilse xDivine-Ray profilleri listelenir.
 */
@Composable
internal fun HomeVpnCard(state: UiState, vm: PanelViewModel, onOpenVpn: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val k = state.kediray
    val v = state.vpn
    val connected = v?.connected == true
    val count = k?.nodes?.count { it.enabled } ?: state.profiles.size
    var open by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    SectionCard {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onOpenVpn),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val c = if (connected) Good else if (v == null) scheme.onSurfaceVariant else Bad
            IconTile(R.drawable.ic_nav_vpn, c, c.copy(alpha = 0.16f), 46.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    listOfNotNull(v?.provider ?: "VPN", v?.profileName?.takeIf { connected && it.isNotBlank() && it != "—" }).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Text(
                    when { v == null -> "Durum okunamadı"; connected -> "Bağlı"; else -> "Bağlı değil" },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = c, maxLines = 1,
                )
                if (connected) {
                    Text(
                        "↓ ${homeRate(v!!.downlinkRate)}  ↑ ${homeRate(v.uplinkRate)}",
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (connected) KPill(durFull(v!!.uptimeSeconds, 2), scheme.onSurfaceVariant)
            Icon(painterResource(R.drawable.ic_chevron), "VPN sayfasını aç", tint = scheme.onSurfaceVariant, modifier = Modifier.padding(start = 4.dp).size(20.dp))
        }
        if (count > 0) {
            Spacer(Modifier.height(10.dp))
            FilledTonalButton(onClick = { open = !open }, modifier = Modifier.fillMaxWidth().height(44.dp)) {
                Text(if (open) "Sunucuları gizle" else "Sunucu değiştir ($count)")
            }
        }
        if (!open) return@SectionCard

        // Sunucu seçimi + ping
        if (k != null) {
            val nodes = k.nodes.filter { it.enabled }
            if (nodes.isNotEmpty()) {
                val allBusy = "all" in state.kediPinging
                SectionHeader("Sunucu", if (allBusy) "Ölçülüyor…" else "Tümünü test et", !allBusy) { vm.pingKedi(null) }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    nodes.forEach { n ->
                        ServerRow(
                            name = n.name,
                            tags = listOf(n.protocol, n.network).filter { it.isNotEmpty() }.joinToString(" · "),
                            active = n.section == k.activeSection,
                            ping = state.kediPings[n.section],
                            busy = allBusy || n.section in state.kediPinging,
                            onPick = { vm.useKediNode(n.section, n.name) },
                            onPing = { vm.pingKedi(n.section) },
                        )
                    }
                }
            }
        } else if (state.profiles.isNotEmpty()) {
            SectionHeader("Profil", null, false) {}
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.profiles.forEach { p ->
                    val ping = state.pings[p.id]
                    ServerRow(
                        name = p.name,
                        tags = listOf(p.proto, p.network).filter { it.isNotEmpty() }.joinToString(" · "),
                        active = p.id == state.activeProfileId,
                        ping = ping?.let { KediPing(null, it.ms) } ?: null,
                        busy = p.id in state.pinging,
                        onPick = { vm.connectProfile(p.id) },
                        onPing = { vm.pingProfile(p.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String, action: String?, enabled: Boolean, onAction: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        if (action != null) TextButton(onClick = onAction, enabled = enabled) { Text(action) }
    }
}

/** Dokununca o sunucuya geçer; sağdaki rozete dokununca ping ölçer. */
@Composable
private fun ServerRow(
    name: String,
    tags: String,
    active: Boolean,
    ping: KediPing?,
    busy: Boolean,
    onPick: () -> Unit,
    onPing: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val bg by animateColorAsState(
        if (active) scheme.primary.copy(alpha = 0.16f) else scheme.surfaceVariant.copy(alpha = 0.45f),
        tween(250), label = "satirBg",
    )
    Surface(
        onClick = onPick,
        enabled = !active,
        shape = RoundedCornerShape(18.dp),
        color = bg,
        border = if (active) BorderStroke(1.5.dp, scheme.primary) else null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Seçim göstergesi
            Box(
                Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(if (active) scheme.primary else Color.Transparent)
                    .border(2.dp, if (active) scheme.primary else scheme.outline, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (active) Text("✓", fontSize = 12.sp, color = scheme.onPrimary, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (tags.isNotEmpty()) {
                    Text(tags, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                }
            }
            PingPill(ping, busy, onPing)
        }
    }
}

/** Ping rozeti: dokununca ölçer; ağ gecikmesi <60 ms yeşil, <150 sarı, üstü kırmızı. */
@Composable
internal fun PingPill(p: KediPing?, busy: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val ms = p?.rttMs ?: p?.tunnelMs
    val (text, color) = when {
        busy -> "…" to scheme.onSurfaceVariant
        p == null -> "Ping" to scheme.primary
        ms == null -> "Hata" to Bad
        ms < 60 || (p.rttMs == null && ms < 150) -> "$ms ms" to Good
        ms < 150 || (p.rttMs == null && ms < 400) -> "$ms ms" to Warn
        else -> "$ms ms" to Bad
    }
    Surface(
        onClick = onClick,
        enabled = !busy,
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f),
        modifier = Modifier.padding(start = 8.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}
