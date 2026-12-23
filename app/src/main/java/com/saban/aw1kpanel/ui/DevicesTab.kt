package com.saban.aw1kpanel.ui

import androidx.compose.foundation.layout.Box
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import kotlinx.coroutines.delay
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.saban.aw1kpanel.R
import com.saban.aw1kpanel.data.AppSettings
import com.saban.aw1kpanel.data.Device

private fun fmtDuration(s: Long): String = durFull(s)

private fun devRate(b: Float): String = when {
    b >= 1_048_576f -> "%.1f MB/s".format(b / 1_048_576f)
    b >= 1024f -> "%.0f KB/s".format(b / 1024f)
    else -> "%.0f B/s".format(b)
}

private fun devBytes(b: Long): String = when {
    b >= 1L shl 30 -> "%.2f GB".format(b / 1073741824.0)
    b >= 1L shl 20 -> "%.1f MB".format(b / 1048576.0)
    else -> "${b / 1024} KB"
}

@Composable
private fun DevPill(text: String, color: Color) {
    Box(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(color.copy(alpha = 0.14f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.Medium)
    }
}

/** Cihaz kartının altındaki anlık veri kutusu: gerçek Wi-Fi sayaçları ve bugünkü KediRay kullanımı. */
@Composable
private fun LiveBox(client: com.saban.aw1kpanel.data.WifiClient?, rate: Pair<Float, Float>?, todayBytes: Long?) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(scheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(12.dp),
    ) {
        Text("Anlık veri", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        if (client != null) {
            val sig = when {
                client.signal >= -67 -> Good
                client.signal >= -80 -> Warn
                else -> Bad
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DevPill("↓ " + (rate?.let { devRate(it.first) } ?: "…"), scheme.primary)
                DevPill("↑ " + (rate?.let { devRate(it.second) } ?: "…"), scheme.primary)
                // 0 = modem sinyali vermedi (bilinmiyor): yanlış "0 dBm" gösterme.
                if (client.signal != 0) DevPill("${client.signal} dBm", sig)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "${client.band} · bağlantı hızı ↓${client.rxMbps}/↑${client.txMbps} Mb/sn · bu oturumda ↓${devBytes(client.txBytes)} ↑${devBytes(client.rxBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        } else if (rate != null) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DevPill("↓ " + devRate(rate.first), scheme.primary)
                DevPill("↑ " + devRate(rate.second), scheme.primary)
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Kablolu ya da Wi-Fi dışı bağlantı: sinyal bilgisi yok.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        } else {
            Text(
                "Anlık hız ölçülüyor ya da bu cihaz için KediRay sayacı yok.",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
        if (todayBytes != null) {
            Spacer(Modifier.height(4.dp))
            Text(
                "Bugün KediRay üzerinden: ${devBytes(todayBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun DevicesTab(state: UiState, settings: AppSettings, vm: PanelViewModel) {
    var revealed by remember { mutableStateOf(setOf<String>()) }
    var blockTarget by remember { mutableStateOf<Device?>(null) }
    // Açık kart: null = henüz seçilmedi (ilk cihaz açık), "" = hepsi kapalı.
    var openKey by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(state.devices.isNotEmpty()) {
        if (openKey == null) openKey = state.devices.firstOrNull()?.let { it.mac + it.ip }
    }
    val owner = LocalLifecycleOwner.current

    // Sayfa görünürken Wi-Fi istemci sayaçlarını 3 sn'de bir okuyup anlık hızı hesapla.
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                vm.refreshWifiClients()
                delay(3000)
            }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            val vpnN = state.devices.count { it.mode == "vpn" }
            val directN = state.devices.count { it.mode == "direct" }
            val blockN = state.devices.count { it.mode == "block" || it.mac.uppercase() in state.blocked }
            SectionCard(brush = HeaderBrush) {
                BigStatus("${state.devices.size} cihaz", MaterialTheme.colorScheme.onSurface, dot = false)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlainStat("VPN", "$vpnN", Modifier.weight(1f), big = true)
                    PlainStat("Direkt", "$directN", Modifier.weight(1f), big = true)
                    PlainStat("Engelli", "$blockN", Modifier.weight(1f), big = true)
                }
                Spacer(Modifier.height(8.dp))
                KDivider()
                KSwitchRow("IP ve MAC adreslerini gizle", null, settings.hideDeviceData, vm::setHideDeviceData)
            }
        }
        if (state.devices.isEmpty()) item { Text("Bağlı cihaz bulunamadı.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
        state.shares?.let { s -> item { DeviceShareCard(s) } }
        items(state.devices, key = { it.mac + it.ip }) { d ->
            val blocked = d.mac.uppercase() in state.blocked
            val show = !settings.hideDeviceData || d.mac in revealed
            val key = d.mac + d.ip
            val open = openKey == key
            val client = state.wifiClients.firstOrNull { c -> c.mac.equals(d.mac, true) }
            val rate = state.ipRates[d.ip] ?: state.deviceRates[d.mac.uppercase()]
            SectionCard {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { openKey = if (open) "" else key },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconTile(
                        if (blocked) R.drawable.ic_block else if (client != null) R.drawable.ic_phone else R.drawable.ic_nav_devices,
                        if (blocked) Bad else MaterialTheme.colorScheme.primary,
                        if (blocked) Bad.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            d.hostname.ifEmpty { "(adsız cihaz)" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull(client?.band?.takeIf { it.isNotBlank() }, rate?.let { "↓ ${devRate(it.first)}" }, if (show) d.ip else maskIp(d.ip)).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    when {
                        blocked -> KPill("Engelli", Bad)
                        d.mode == "direct" -> KPill("Direkt", Warn)
                        d.mode == "block" -> KPill("İnternetsiz", Bad)
                        else -> KPill("VPN")
                    }
                }
                if (open) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "MAC " + if (show) d.mac else maskMac(d.mac),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    if (settings.hideDeviceData) {
                        TextButton(onClick = { revealed = if (d.mac in revealed) revealed - d.mac else revealed + d.mac }) { Text(if (show) "Gizle" else "Göster") }
                    }
                }
                Text(
                    "Bağlı süre: " + ((state.wifiClients.firstOrNull { c -> c.mac.equals(d.mac, true) }?.secs ?: d.connectedSecs)?.let { fmtDuration(it) } ?: "—"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                LiveBox(
                    client = state.wifiClients.firstOrNull { c -> c.mac.equals(d.mac, true) },
                    rate = state.ipRates[d.ip] ?: state.deviceRates[d.mac.uppercase()],
                    todayBytes = state.shares?.devices?.firstOrNull { it.ip == d.ip }?.bytes,
                )
                Spacer(Modifier.height(8.dp))
                Text("İnternet yönü", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("vpn" to "VPN", "direct" to "Direkt", "block" to "İnternetsiz").forEach { (m, label) ->
                        KToggle(label, d.mode == m, { if (d.mode != m) vm.setDeviceMode(d, m) }, modifier = Modifier.weight(if (m == "block") 1.35f else 1f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    when (d.mode) {
                        "direct" -> "İnternete VPN'siz, kendi hattından çıkar."
                        "block" -> "Wi-Fi'ye bağlı kalır ama internete çıkamaz."
                        else -> "İnternete VPN sunucusu üzerinden çıkar."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                if (blocked) {
                    OutlinedButton(onClick = { vm.blockDevice(d, false) }) { Text("Wi-Fi'ye tekrar izin ver") }
                    Text(
                        "Bu cihaz Wi-Fi'ye bağlanamıyor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Bad,
                    )
                } else {
                    DangerButton("Wi-Fi'den engelle", { blockTarget = d }, Modifier.fillMaxWidth().height(46.dp))
                    Text(
                        "Cihaz Wi-Fi ağına hiç bağlanamaz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                }
            }
        }
    }

    blockTarget?.let { d ->
        AlertDialog(
            onDismissRequest = { blockTarget = null },
            title = { Text("Wi-Fi'den engellensin mi?") },
            text = {
                Text(
                    "\"${d.hostname.ifEmpty { "Cihaz" }}\" Wi-Fi ağlarına bağlanamaz hale gelir. " +
                        "Wi-Fi birkaç saniye yeniden başlar ve bağlı herkesin bağlantısı kısa süre kesilir. " +
                        "Kablolu cihazlar bu yöntemle engellenemez; onlar için İnternet yönünü \"İnternetsiz\" yap.",
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.blockDevice(d, true); blockTarget = null }) { Text("Engelle", color = Bad) }
            },
            dismissButton = { TextButton(onClick = { blockTarget = null }) { Text("Vazgeç") } },
        )
    }
}
