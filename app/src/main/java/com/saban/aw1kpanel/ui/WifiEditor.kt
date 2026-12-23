package com.saban.aw1kpanel.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.saban.aw1kpanel.R
import com.saban.aw1kpanel.data.WifiDetail
import com.saban.aw1kpanel.data.WifiOptions

private val ENCRYPTIONS = listOf(
    "psk2" to "WPA2",
    "sae-mixed" to "WPA2/WPA3",
    "sae" to "WPA3",
    "psk-mixed" to "WPA/WPA2",
    "none" to "Şifresiz",
)

private fun encNote(e: String): String? = when (e) {
    "psk2" -> "Hemen her cihazla çalışır."
    "sae-mixed" -> "Yeni cihazlar WPA3, eskiler WPA2 ile bağlanır."
    "sae" -> "En güçlüsü; eski cihazlar bağlanamayabilir."
    "psk-mixed" -> "Yalnızca çok eski cihazlar için; güvenliği zayıftır."
    "none" -> "Yakındaki herkes şifresiz bağlanabilir."
    else -> null
}

private val HT = Regex("^(EHT|HE|VHT|HT)(\\d+)$")
private val GENS = listOf("HT" to "Wi-Fi 4", "VHT" to "Wi-Fi 5", "HE" to "Wi-Fi 6", "EHT" to "Wi-Fi 7")

private fun modeLabel(m: String): String {
    val g = HT.find(m) ?: return m.ifEmpty { "Varsayılan" }
    return GENS.first { it.first == g.groupValues[1] }.second + " · " + g.groupValues[2] + " MHz"
}

internal fun bandLabel(b: String) = when (b) { "2g" -> "2.4 GHz"; "5g" -> "5 GHz"; "6g" -> "6 GHz"; else -> b }

private fun channelLabel(c: String) = if (c == "auto") "Otomatik" else c
private fun powerLabel(p: String) = if (p.isEmpty()) "Varsayılan" else "$p dBm"

/** Wi-Fi ağı ve radyo ayarları (tam ekran). [others]: aynı radyoyu kullanan diğer ağların adları. */
@Composable
internal fun WifiEditor(
    initial: WifiDetail,
    options: WifiOptions?,
    others: List<String>,
    saving: Boolean,
    error: String?,
    onSave: (WifiDetail) -> Unit,
    onClose: () -> Unit,
) {
    var ssid by rememberSaveable { mutableStateOf(initial.ssid) }
    var key by rememberSaveable { mutableStateOf(initial.key) }
    var showKey by rememberSaveable { mutableStateOf(false) }
    var enc by rememberSaveable { mutableStateOf(initial.encryption) }
    var hidden by rememberSaveable { mutableStateOf(initial.hidden) }
    var isolate by rememberSaveable { mutableStateOf(initial.isolate) }
    var channel by rememberSaveable { mutableStateOf(initial.channel) }
    var htmode by rememberSaveable { mutableStateOf(initial.htmode) }
    var txpower by rememberSaveable { mutableStateOf(initial.txpower) }
    var country by rememberSaveable { mutableStateOf(initial.country) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }

    val scheme = MaterialTheme.colorScheme
    val needsKey = enc != "none"
    val keyOk = !needsKey || key.length in 8..63 || key == initial.key && enc == initial.encryption
    val ssidOk = ssid.isNotBlank() && ssid.trim().toByteArray().size <= 32
    val countryOk = country.isEmpty() || country.length == 2

    val edited = initial.copy(
        ssid = if (ssid == initial.ssid) ssid else ssid.trim(), key = key, encryption = enc, hidden = hidden, isolate = isolate,
        channel = channel.trim(), htmode = htmode.trim(), txpower = txpower.trim(), country = country.trim().uppercase(),
    )
    val changes = buildList {
        if (edited.ssid != initial.ssid) add("Ağ adı: ${edited.ssid}")
        if (needsKey && key != initial.key) add("Şifre değişti")
        if (enc != initial.encryption) add("Güvenlik: " + (ENCRYPTIONS.firstOrNull { it.first == enc }?.second ?: enc))
        if (hidden != initial.hidden) add(if (hidden) "Ağ adı gizlenecek" else "Ağ adı görünür olacak")
        if (isolate != initial.isolate) add("İstemci yalıtımı: " + if (isolate) "açık" else "kapalı")
        if (edited.channel != initial.channel) add("Kanal: ${channelLabel(edited.channel)}")
        if (edited.htmode != initial.htmode) add("Genişlik: ${modeLabel(edited.htmode)}")
        if (edited.txpower != initial.txpower) add("Verici gücü: ${powerLabel(edited.txpower)}")
        if (edited.country != initial.country.uppercase()) add("Ülke: ${edited.country.ifEmpty { "boş" }}")
    }
    val valid = ssidOk && keyOk && countryOk && channel.isNotBlank() && changes.isNotEmpty() && !saving
    val close = { if (changes.isEmpty()) onClose() else discard = true }
    BackHandler { if (!saving) close() }

    Surface(Modifier.fillMaxSize(), color = scheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp)) {
                // Başlık
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = close, enabled = !saving, shape = RoundedCornerShape(14.dp), color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outlineVariant), modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_back), "Kapat", tint = scheme.onSurface, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Wi-Fi ayarları", style = MaterialTheme.typography.titleLarge, maxLines = 1)
                        Text(
                            listOf(initial.ssid, bandLabel(initial.band)).filter { it.isNotEmpty() }.joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1,
                        )
                    }
                }

                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    // Ağ
                    SectionCard {
                        KHeader("Ağ", "Cihazların göreceği ad ve şifre", icon = R.drawable.ic_nav_wifi)
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            ssid, { ssid = it }, label = { Text("Ağ adı") }, singleLine = true, isError = !ssidOk,
                            supportingText = if (ssidOk) null else ({ Text(if (ssid.isBlank()) "Ağ adı boş olamaz" else "Ağ adı çok uzun") }),
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                        )
                        if (needsKey) {
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                key, { key = it }, label = { Text("Şifre") }, singleLine = true, isError = !keyOk,
                                supportingText = if (keyOk) null else ({ Text("8-63 karakter olmalı (şu an ${key.length})") }),
                                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                                trailingIcon = { TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Gizle" else "Göster") } },
                                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        KSwitchRow("Ağ adını gizle", "Ağ listelerde görünmez, adı elle yazılır", hidden, { hidden = it })
                        KDivider()
                        KSwitchRow("İstemci yalıtımı", "Açıkken bu Wi-Fi ağındaki cihazlar birbirine erişemez, internet etkilenmez", isolate, { isolate = it })
                    }

                    // Güvenlik
                    SectionCard {
                        KHeader("Güvenlik", encNote(enc), icon = R.drawable.ic_nav_vpn)
                        Spacer(Modifier.height(12.dp))
                        Choices(ENCRYPTIONS + if (ENCRYPTIONS.none { it.first == initial.encryption }) listOf(initial.encryption to initial.encryption) else emptyList(), enc) { enc = it }
                        if (enc == "none" || enc == "psk-mixed") {
                            Text(encNote(enc)!!, style = MaterialTheme.typography.bodySmall, color = Warn, modifier = Modifier.padding(top = 10.dp))
                        }
                    }

                    // Yayın
                    SectionCard {
                        KHeader(
                            "Yayın" + if (initial.band.isNotEmpty()) " · ${bandLabel(initial.band)}" else "",
                            if (others.isEmpty()) "Kanal, genişlik ve güç" else "Bu ayarlar şu ağları da etkiler: ${others.joinToString()}",
                            icon = R.drawable.ic_signal,
                            trailing = if (options == null) ({ CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }) else null,
                        )
                        Spacer(Modifier.height(14.dp))
                        RadioFields(initial, options, channel, { channel = it }, htmode, { htmode = it }, txpower, { txpower = it })
                        Spacer(Modifier.height(14.dp))
                        OutlinedTextField(
                            country, { v -> country = v.filter { it.isLetterOrDigit() }.take(2).uppercase(java.util.Locale.ROOT) },
                            label = { Text("Ülke kodu") }, singleLine = true, isError = !countryOk,
                            supportingText = { Text("İzin verilen kanalları ve gücü belirler. Türkiye: TR") },
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                // Sabit alt düğmeler
                if (error != null) Text(error, color = Bad, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(onClick = close, enabled = !saving, modifier = Modifier.weight(1f).height(50.dp)) { Text("Vazgeç") }
                    Button(onClick = { confirm = true }, enabled = valid, modifier = Modifier.weight(1.4f).height(50.dp)) {
                        if (saving) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Uygulanıyor…", maxLines = 1)
                        } else {
                            Text(if (changes.isEmpty()) "Uygula" else "Uygula (${changes.size})", fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Uygulansın mı?") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    changes.forEach { Text("• $it", color = scheme.onSurface, fontWeight = FontWeight.Medium) }
                    Spacer(Modifier.height(4.dp))
                    Text("Wi-Fi yeniden başlar, bağlı cihazların (telefonun dahil) bağlantısı kısa süre kesilir.")
                    if (edited.ssid != initial.ssid || key != initial.key || enc != initial.encryption) {
                        Text("Cihazların ağa yeni bilgilerle yeniden bağlanması gerekir.")
                    }
                }
            },
            confirmButton = { TextButton(onClick = { confirm = false; onSave(edited) }) { Text("Uygula") } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Vazgeç") } },
        )
    }
    if (discard) {
        AlertDialog(
            onDismissRequest = { discard = false },
            title = { Text("Değişiklikler silinsin mi?") },
            text = { Text("Yaptığın ${changes.size} değişiklik uygulanmadı.") },
            confirmButton = { TextButton(onClick = { discard = false; onClose() }) { Text("Sil ve çık") } },
            dismissButton = { TextButton(onClick = { discard = false }) { Text("Düzenlemeye dön") } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Choices(items: List<Pair<String, String>>, selected: String, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (v, l) -> KToggle(l, v == selected, { onPick(v) }) }
    }
}

@Composable
private fun FieldLabel(text: String, value: String? = null) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (value != null) Text(value, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
    }
}

/** Kanal / Wi-Fi sürümü / genişlik / güç. Modem bir seçeneğin listesini vermezse o alan elle yazılır. */
@Composable
private fun RadioFields(
    initial: WifiDetail, options: WifiOptions?,
    channel: String, onChannel: (String) -> Unit,
    htmode: String, onHtmode: (String) -> Unit,
    txpower: String, onTxpower: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val soft = MaterialTheme.typography.bodySmall
    val shape = RoundedCornerShape(16.dp)

    if (options == null) {
        Text("Modemin kanal ve güç seçenekleri okunuyor…", style = soft, color = scheme.onSurfaceVariant)
        return
    }

    // Kanal
    val channels = options.channels
    if (channels.isEmpty()) {
        OutlinedTextField(channel, onChannel, label = { Text("Kanal (auto ya da numara)") }, singleLine = true, shape = shape, modifier = Modifier.fillMaxWidth())
    } else {
        FieldLabel("Kanal", channelLabel(channel))
        val all = (channels.map { "$it" } + initial.channel).filter { it != "auto" }.distinct().sortedBy { it.toIntOrNull() ?: 999 }
        KToggle("Otomatik", channel == "auto", { onChannel("auto") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        // Eşit boyda kutular; sütun sayısı genişliğe ve yazı ölçeğine göre.
        BoxWithConstraints {
            val cols = (maxWidth / (58.dp * LocalDensity.current.fontScale)).toInt().coerceIn(3, 10)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                all.chunked(cols).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { c -> KToggle(c, c == channel, { onChannel(c) }, modifier = Modifier.weight(1f)) }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
        if (initial.band == "5g" && channel.toIntOrNull() in 52..144) {
            Text("Bu kanalda modem önce radar denetimi yapar; yayın birkaç dakika geç başlayabilir.", style = soft, color = Warn, modifier = Modifier.padding(top = 8.dp))
        }
    }
    Spacer(Modifier.height(16.dp))

    // Sürüm + genişlik
    val cur = HT.find(htmode)
    val modes = (options.htmodes.filter { it == initial.htmode || !(initial.band == "2g" && it.startsWith("VHT")) } + initial.htmode)
        .distinct().mapNotNull { m -> HT.find(m)?.let { it.groupValues[1] to it.groupValues[2].toInt() } }
    if (options.htmodes.isEmpty() || cur == null) {
        OutlinedTextField(htmode, onHtmode, label = { Text("Kanal genişliği (HT20, HE40, HE80…)") }, singleLine = true, shape = shape, modifier = Modifier.fillMaxWidth())
    } else {
        val gen = cur.groupValues[1]
        val width = cur.groupValues[2].toInt()
        FieldLabel("Wi-Fi sürümü")
        Choices(GENS.filter { g -> modes.any { it.first == g.first } }, gen) { g ->
            val w = modes.filter { it.first == g }.map { it.second }
            onHtmode(g + (w.filter { it <= width }.maxOrNull() ?: w.min()))
        }
        Spacer(Modifier.height(16.dp))
        FieldLabel("Kanal genişliği")
        Choices(modes.filter { it.first == gen }.map { it.second }.distinct().sorted().map { "$gen$it" to "$it MHz" }, htmode, onHtmode)
        Text("Geniş kanal daha hızlıdır; kalabalık yerde dar kanal daha kararlı olur.", style = soft, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
    Spacer(Modifier.height(16.dp))

    // Güç
    val powers = options.powers
    if (powers.size < 2) {
        OutlinedTextField(txpower, onTxpower, label = { Text("Verici gücü (dBm, boş = varsayılan)") }, singleLine = true, shape = shape, modifier = Modifier.fillMaxWidth())
    } else {
        val p = txpower.toIntOrNull()
        FieldLabel("Verici gücü", powerLabel(txpower))
        Row(verticalAlignment = Alignment.CenterVertically) {
            KToggle("Varsayılan", txpower.isEmpty(), { onTxpower("") })
            Spacer(Modifier.width(14.dp))
            val idx = if (p == null) powers.lastIndex else powers.indices.minBy { kotlin.math.abs(powers[it] - p) }
            Slider(
                value = idx.toFloat(),
                onValueChange = { onTxpower("${powers[Math.round(it).coerceIn(powers.indices)]}") },
                valueRange = 0f..powers.lastIndex.toFloat(),
                colors = SliderDefaults.colors(thumbColor = ActionColor, activeTrackColor = ActionColor, inactiveTrackColor = scheme.surfaceVariant),
                modifier = Modifier.weight(1f),
            )
        }
        if (p != null && p > powers.last()) {
            Text("Kayıtlı değer $p dBm, modemin bildirdiği en yüksek değer ${powers.last()} dBm.", style = soft, color = scheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
        }
    }
}
