package com.saban.aw1kpanel.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.togetherWith
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.snap
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.AnimatedContent
import android.Manifest
import android.app.Activity
import android.os.SystemClock
import android.widget.Toast
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import com.saban.aw1kpanel.R
import androidx.compose.runtime.saveable.rememberSaveable
import com.saban.aw1kpanel.data.SystemState
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.saban.aw1kpanel.data.AppSettings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.saban.aw1kpanel.data.Device
import com.saban.aw1kpanel.data.ModemState
import com.saban.aw1kpanel.data.SignalItem
import com.saban.aw1kpanel.data.VpnState
import com.saban.aw1kpanel.data.WifiNetwork
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Alt çubuktaki sayfalar; kalanlar "Daha fazla" sayfasından açılır (numaralar PAGES sırasına göredir). */
private const val P_MORE = 14
private val TABS = listOf(0, 1, 5, 4, P_MORE)
private val MORE_GROUPS: List<Pair<String, List<Int>>> = listOf(
    "Ağ" to listOf(2, 3, 13),
    "Veri" to listOf(8, 9, 12),
    "Sistem" to listOf(6, 7, 10, 11),
)

private val PAGES = listOf("Ana sayfa", "Wi-Fi", "Ağ", "Band kilidi", "Cihaz", "VPN", "Güncelleme", "Günlük", "Veri", "Modemdata", "Ayarlar", "Hakkında", "SMS", "Hız testi", "Daha fazla")
private val PAGE_ICONS = listOf(
    R.drawable.ic_nav_home, R.drawable.ic_nav_wifi, R.drawable.ic_nav_network, R.drawable.ic_nav_band, R.drawable.ic_nav_devices,
    R.drawable.ic_nav_vpn, R.drawable.ic_nav_update, R.drawable.ic_nav_log, R.drawable.ic_nav_data, R.drawable.ic_nav_modemdata, R.drawable.ic_nav_settings,
    R.drawable.ic_nav_info, R.drawable.ic_nav_sms, R.drawable.ic_nav_speed, R.drawable.ic_nav_more,
)

/** Alttaki yüzen gezinme çubuğu: seçili sayfanın simgesi hap zeminde durur. */
@Composable
private fun BottomBar(page: Int, vpnOn: Boolean, updateReady: Boolean, onPick: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val active = if (page in TABS) page else P_MORE
    Box(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp).padding(top = 4.dp, bottom = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(26.dp))
                .background(scheme.surface)
                .border(1.dp, scheme.outlineVariant, RoundedCornerShape(26.dp))
                .padding(horizontal = 4.dp, vertical = 6.dp)
                .selectableGroup(),
        ) {
            TABS.forEach { p ->
                val on = p == active
                val label = when (p) { 0 -> "Ana"; else -> PAGES[p] }
                val pill by animateColorAsState(if (on) scheme.primary.copy(alpha = 0.22f) else Color.Transparent, tween(220), label = "hap")
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .selectable(selected = on, role = androidx.compose.ui.semantics.Role.Tab) { onPick(p) }
                        .padding(vertical = 5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Box(
                            Modifier.width(50.dp).height(28.dp).clip(RoundedCornerShape(14.dp)).background(pill),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(painterResource(PAGE_ICONS[p]), null, tint = if (on) scheme.primary else scheme.onSurfaceVariant, modifier = Modifier.size(21.dp))
                        }
                        val dot = when {
                            p == 5 && vpnOn -> Good
                            p == P_MORE && updateReady -> Warn
                            else -> null
                        }
                        if (dot != null) Box(Modifier.padding(end = 9.dp, top = 2.dp).size(7.dp).clip(CircleShape).background(dot))
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        fontSize = with(LocalDensity.current) { 11.dp.toSp() },   // dar çubukta sistem yazı ölçeğiyle taşmasın
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (on) scheme.onSurface else scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
            }
        }
    }
}

/** "Daha fazla": alt çubukta olmayan sayfalar gruplu kutular hâlinde + çıkış. */
@Composable
internal fun MoreTab(updateReady: Boolean, onOpen: (Int) -> Unit, onLogout: () -> Unit) {
    val conf = androidx.compose.ui.platform.LocalConfiguration.current
    val narrow = isNarrow(conf.screenWidthDp.dp, 340.dp)
    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        MORE_GROUPS.forEach { (title, pages) ->
            item { KGroupLabel(title) }
            val cols = if (narrow || pages.size == 4) 2 else 3
            items(pages.chunked(cols)) { row ->
                Row(Modifier.fillMaxWidth().height(androidx.compose.foundation.layout.IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { p -> MoreTile(p, wide = cols == 2 && !narrow, badge = p == 6 && updateReady, Modifier.weight(1f)) { onOpen(p) } }
                    if (row.size < cols) Spacer(Modifier.weight((cols - row.size).toFloat()))
                }
            }
        }
        item {
            DangerButton("Oturumu kapat", onLogout, Modifier.fillMaxWidth().padding(top = 8.dp).height(50.dp), icon = R.drawable.ic_nav_logout)
        }
    }
}

@Composable
private fun MoreTile(page: Int, wide: Boolean, badge: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val label: @Composable () -> Unit = {
        Text(
            PAGES[page],
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
        if (badge) Text("Yeni sürüm", style = MaterialTheme.typography.labelSmall, color = Good)
    }
    androidx.compose.material3.Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier.fillMaxHeight(),
    ) {
        if (wide) {
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconTile(PAGE_ICONS[page], size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column { label() }
            }
        } else {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                IconTile(PAGE_ICONS[page], size = 40.dp)
                Column { label() }
            }
        }
    }
}

@Composable
fun MainScreen(state: UiState, settings: AppSettings, vm: PanelViewModel) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = remember { SnackbarHostState() }
    val owner = LocalLifecycleOwner.current
    // Alt sayfaların geldiği yer; geri tuşu buraya döner.
    var trail by rememberSaveable { mutableStateOf(arrayListOf<Int>()) }
    val go: (Int) -> Unit = { p ->
        if (p != page) {
            trail = if (p in TABS) arrayListOf() else ArrayList(trail.filter { it != p } + page)
            page = p
        }
    }
    val back: () -> Unit = {
        page = trail.lastOrNull() ?: 0
        trail = ArrayList(trail.dropLast(1))
    }
    // Ana sayfa grafiği: modemin 2 sn'de bir okunan hızı (bit/sn); sayfa değişse de birikir.
    val rxHist = remember { mutableStateListOf<Float>() }
    val txHist = remember { mutableStateListOf<Float>() }
    val latestModem by rememberUpdatedState(state.modem)
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(2000)
                rxHist.add(rateToBits(latestModem.rxRate)); txHist.add(rateToBits(latestModem.txRate))
                while (rxHist.size > CHART_POINTS) rxHist.removeAt(0)
                while (txHist.size > CHART_POINTS) txHist.removeAt(0)
            }
        }
    }

    // Ekran görünürken modemi düzenli sorgula, arka plana geçince dur.
    LaunchedEffect(owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            coroutineScope {
                launch { while (true) { vm.refreshModem(); delay(2000) } }
                launch { while (true) { vm.refreshSystem(); delay(3000) } }
                launch { delay(1500); while (true) { vm.refreshVpn(); delay(2000) } }
                launch { while (true) { vm.refreshSlow(); delay(10000) } }
            }
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.consumeMessage()
        }
    }

    // SMS bildirimine dokunuldu: SMS sayfasına geç, sohbet üstünde açılır.
    LaunchedEffect(state.smsOpen) { if (state.smsOpen != null) go(12) }

    // Alt sayfadan gelinen yere, sekmeden ana sayfaya döner; ana sayfadayken uygulamadan çıkar.
    BackHandler(enabled = page != 0) { back() }
    // Ana sayfada: ilk geri uyarı verir, 2 sn içinde ikinci geri uygulamadan çıkar.
    val backCtx = LocalContext.current
    var lastBack by remember { mutableLongStateOf(0L) }
    BackHandler(enabled = page == 0) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastBack < 2000) (backCtx as? Activity)?.finish()
        else { lastBack = now; Toast.makeText(backCtx, "Çıkmak için tekrar geri tuşuna bas", Toast.LENGTH_SHORT).show() }
    }

    val routerName = state.routers.firstOrNull { it.id == state.activeRouterId }?.name

    val vpnOn = state.vpn?.connected == true || state.kediray?.running == true
    val scheme = MaterialTheme.colorScheme
    val glow = ActionColor.copy(alpha = if (scheme.background.luminance() < 0.5f) 0.20f else 0.10f)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        containerColor = scheme.background,
        bottomBar = {
            // Klavye açıkken yer kaplamasın.
            if (WindowInsets.ime.getBottom(LocalDensity.current) == 0) BottomBar(page, vpnOn, state.appUpdate.newer, go)
        },
        modifier = Modifier.fillMaxSize(),
    ) { pad ->
        Box(
            Modifier
                .fillMaxSize()
                .drawBehind {
                    val c = androidx.compose.ui.geometry.Offset(size.width * 0.92f, 40.dp.toPx())
                    val r = 230.dp.toPx()
                    drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), c, r), r, c)
                }
                .padding(pad),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (page in TABS) {
                        KediLogo(42.dp)
                    } else {
                        androidx.compose.material3.Surface(
                            onClick = back,
                            shape = RoundedCornerShape(14.dp),
                            color = scheme.surface,
                            border = androidx.compose.foundation.BorderStroke(1.dp, scheme.outlineVariant),
                            modifier = Modifier.size(44.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(painterResource(R.drawable.ic_back), "Geri", tint = scheme.onSurface, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        AnimatedContent(
                            targetState = page,
                            transitionSpec = {
                                (slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 2 } + fadeIn(tween(240))) togetherWith
                                    (slideOutVertically(tween(200)) { -it / 2 } + fadeOut(tween(140))) using
                                    SizeTransform(clip = true) { _, _ -> snap() }
                            },
                            label = "baslik",
                        ) { p -> Text(PAGES[p], style = MaterialTheme.typography.titleLarge, maxLines = 1) }
                        (routerName ?: state.modem.modemName.takeIf { it.isNotBlank() && it != "—" })?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
                AnimatedContent(
                    targetState = page,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    transitionSpec = {
                        val dir = if (targetState > initialState) 1 else -1
                        (slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { (it * 0.18f).toInt() * dir } +
                            fadeIn(tween(280, delayMillis = 60))) togetherWith
                            (slideOutHorizontally(tween(240, easing = FastOutSlowInEasing)) { -(it * 0.18f).toInt() * dir } +
                                fadeOut(tween(160))) using
                            SizeTransform(clip = false) { _, _ -> snap() }
                    },
                    label = "sayfa",
                ) { p ->
                    when (p) {
                        0 -> HomeTab(state, vm, rxHist, txHist, onOpen = go)
                        1 -> WifiTab(state, settings, vm)
                        2 -> NetworkTab(
                            state.modem, state.netDetails, state.vpn, state.vpnProfileId != null,
                            vm::setVpn, vm::redial, vm::rebootRouter, state.linkAction,
                            onSpeedTest = { go(13) },
                        )
                        3 -> BandLockTab(state, settings, vm)
                        4 -> DevicesTab(state, settings, vm)
                        5 -> VpnTab(state, settings, vm)
                        6 -> UpdateTab(state, vm)
                        7 -> LogTab(state, vm)
                        8 -> UsageTab(state.usage, state.trafficDays)
                        9 -> ModemdataTab(state, vm)
                        10 -> SettingsTab(state, settings, vm)
                        12 -> SmsTab(state, vm)
                        13 -> SpeedTab(state, vm)
                        P_MORE -> MoreTab(state.appUpdate.newer, go, vm::logout)
                        else -> AboutTab(state.kediray)
                    }
                }
            }
        }
    }
    // Tam ekran: sayfanın ve alt çubuğun üstünde açılır.
    if (page == 12) state.smsThread?.let { SmsThreadScreen(it, state, vm, snackbar) }
    state.editor?.let { ed ->
        ProfileEditor(ed, saving = state.editorSaving, saveError = state.editorError, onSave = vm::saveEditor, onClose = vm::closeEditor)
    }
    state.wifiEditor?.let { d ->
        WifiEditor(
            d, state.wifiOptions,
            others = state.wifi.filter { it.radio == d.radio && it.section != d.section && it.enabled }.map { it.ssid },
            saving = state.wifiSaving, error = state.wifiError,
            onSave = vm::saveWifi, onClose = vm::closeWifiEditor,
        )
    }
}

/** "12.00 Kbps" -> bit/sn; okunamazsa 0. */
internal fun rateToBits(s: String): Float {
    val m = Regex("([\\d.,]+)\\s*([KMG]?)b", RegexOption.IGNORE_CASE).find(s) ?: return 0f
    val n = m.groupValues[1].replace(',', '.').toFloatOrNull() ?: return 0f
    return n * when (m.groupValues[2].uppercase()) { "K" -> 1e3f; "M" -> 1e6f; "G" -> 1e9f; else -> 1f }
}

// ---- Ana sayfa -----------------------------------------------------------

@Composable
private fun HomeTab(state: UiState, vm: PanelViewModel, rx: List<Float>, tx: List<Float>, onOpen: (Int) -> Unit) {
    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { HomeModemCard(state.modem, state.modemError, state.linkAction, rx, tx) }
        item { HomeQuickActions(vm::redial, vm::rebootRouter, busy = state.linkAction != null) { onOpen(13) } }
        item { HomeVpnCard(state, vm) { onOpen(5) } }
        item { HomeSystemCard(state.system, state.sysDetails, state.modem.temperature) }
    }
}

private fun fmtNetBytes(b: Long): String = when {
    b >= (1L shl 30) -> "%.2f GB".format(b / 1073741824.0)
    b >= (1L shl 20) -> "%.1f MB".format(b / 1048576.0)
    b >= 1024L -> "%.0f KB".format(b / 1024.0)
    else -> "$b B"
}

/** "LTE-A (2CA)" gibi: birden fazla taşıyıcı varsa LTE'ye -A ve CA sayısı eklenir. */
private fun technology(m: ModemState): String =
    if (m.carriers > 1 && m.networkMode.uppercase().startsWith("LTE") && !m.networkMode.contains("-A")) {
        "LTE-A (${m.carriers}CA)"
    } else {
        m.networkMode
    }

// ---- Ağ sekmesi ----------------------------------------------------------

@Composable
private fun NetworkTab(
    modem: ModemState,
    net: com.saban.aw1kpanel.data.NetDetails?,
    vpn: VpnState?,
    vpnProfileKnown: Boolean,
    onVpnToggle: (Boolean) -> Unit,
    onRedial: () -> Unit,
    onReboot: () -> Unit,
    linkAction: String? = null,
    onSpeedTest: () -> Unit = {},
) {
    var confirmVpnOff by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Bağlantı özeti
        item {
            SectionCard(brush = HeaderBrush) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            modem.operatorName + if (modem.country.isNotBlank() && modem.country != "—") " · ${modem.country}" else "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        BigStatus(
                            linkAction ?: if (modem.connected) "Bağlandı" else "Bağlı değil",
                            if (linkAction != null) Warn else if (modem.connected) Good else Bad,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    KPill(technology(modem))
                }
                Spacer(Modifier.height(14.dp))
                KDivider()
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PlainStat("↓ Alındı", modem.recvBytes?.let { fmtNetBytes(it) } ?: "—", Modifier.weight(1f))
                    PlainStat("↑ Gönderildi", modem.sentBytes?.let { fmtNetBytes(it) } ?: "—", Modifier.weight(1f))
                    PlainStat("Süre", modem.connSeconds?.let { durFull(it, 2) } ?: "—", Modifier.weight(1f))
                }
            }
        }
        item {
            SectionCard { KNavRow("Hız testi", "Modemin internet hızını ölç, sonuçları sakla", onSpeedTest, icon = R.drawable.ic_nav_speed) }
        }
        // Modem
        item {
            SectionCard {
                KHeader(
                    "Modem", modem.modemName, icon = R.drawable.ic_modem,
                    trailing = { ValueUnit(modem.temperature, 21) },
                )
                Spacer(Modifier.height(14.dp))
                LinkButtons(onRedial, onReboot, busy = linkAction != null)
            }
        }

        // İnternet (WAN) bağlantısı
        net?.wan?.let { w -> item { WanCard(w) } }

        // Taşıyıcılar (PCC / SCC)
        if (modem.cells.isNotEmpty()) item { KGroupLabel("Taşıyıcılar") }
        items(modem.cells) { cell -> CellCard(cell) }

        // Sinyal özeti
        if (modem.signal.isNotEmpty()) {
            item {
                SectionCard {
                    KHeader("Sinyal", "Modemin ölçtüğü değerler", icon = R.drawable.ic_nav_network)
                    Spacer(Modifier.height(12.dp))
                    modem.signal.chunked(2).forEach { pair ->
                        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            pair.forEach { s ->
                                KTile(
                                    s.label,
                                    "${s.value} ${s.unit}".trim(),
                                    Modifier.weight(1f),
                                    bar = s.fraction,
                                    barColor = kQualityColor(s.fraction),
                                )
                            }
                            if (pair.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // VPN
        item {
            SectionCard {
                KHeader(
                    title = "VPN" + (vpn?.provider?.let { " · $it" } ?: ""),
                    subtitle = when {
                        vpn == null -> "Durum okunamadı"
                        vpn.connected -> "Bağlı · ${vpn.profileName}"
                        else -> "Bağlı değil"
                    },
                    subtitleColor = when {
                        vpn == null -> MaterialTheme.colorScheme.onSurfaceVariant
                        vpn.connected -> Good
                        else -> Bad
                    },
                    icon = R.drawable.ic_nav_vpn,
                    trailing = if (vpn != null) {
                        {
                            Switch(
                                checked = vpn.connected,
                                enabled = vpn.connected || vpnProfileKnown,
                                onCheckedChange = { on -> if (on) onVpnToggle(true) else confirmVpnOff = true },
                            )
                        }
                    } else null,
                )
                if (vpn != null && vpn.connected) {
                    Spacer(Modifier.height(12.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KTile("Süre", durFull(vpn.uptimeSeconds, 2), Modifier.weight(1f))
                        KTile("↓ İndirme", formatRate(vpn.downlinkRate), Modifier.weight(1f))
                        KTile("↑ Yükleme", formatRate(vpn.uplinkRate), Modifier.weight(1f))
                    }
                }
                vpn?.fault?.let {
                    Spacer(Modifier.height(8.dp))
                    Text(it, style = MaterialTheme.typography.bodySmall, color = Bad)
                }
            }
        }

        // Arayüzler
        if (net != null && net.ifaces.isNotEmpty()) item { IfacesCard(net.ifaces) }

    }

    if (confirmVpnOff) {
        AlertDialog(
            onDismissRequest = { confirmVpnOff = false },
            title = { Text("VPN kapatılsın mı?") },
            text = { Text("Modemin VPN üzerinden geçen trafiği kesilir veya doğrudan çıkar.") },
            confirmButton = {
                TextButton(onClick = { onVpnToggle(false); confirmVpnOff = false }) { Text("Kapat") }
            },
            dismissButton = {
                TextButton(onClick = { confirmVpnOff = false }) { Text("Vazgeç") }
            },
        )
    }
}

/** "Yeniden bağlan" ve "Yeniden başlat" düğmeleri, onay pencereleriyle. */
@Composable
internal fun LinkButtons(onRedial: () -> Unit, onReboot: () -> Unit, busy: Boolean) {
    var confirmReboot by remember { mutableStateOf(false) }
    var confirmRedial by remember { mutableStateOf(false) }
    ButtonPair({ m ->
        FilledTonalButton(onClick = { confirmRedial = true }, enabled = !busy, modifier = m.height(46.dp)) {
            Icon(painterResource(R.drawable.ic_refresh), null, Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("Yeniden bağlan", maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }, { m ->
        DangerButton("Yeniden başlat", { confirmReboot = true }, m.height(46.dp), icon = R.drawable.ic_power, enabled = !busy)
    })
    if (confirmReboot) {
        AlertDialog(
            onDismissRequest = { confirmReboot = false },
            title = { Text("Modem yeniden başlatılsın mı?") },
            text = { Text("Tüm bağlantılar (internet, Wi-Fi, VPN) 2-3 dakika kesilir. Uygulama modem açılınca yeniden bağlanır.") },
            confirmButton = {
                TextButton(onClick = { onReboot(); confirmReboot = false }) { Text("Yeniden başlat", color = Bad) }
            },
            dismissButton = { TextButton(onClick = { confirmReboot = false }) { Text("Vazgeç") } },
        )
    }

    if (confirmRedial) {
        AlertDialog(
            onDismissRequest = { confirmRedial = false },
            title = { Text("Yeniden bağlanılsın mı?") },
            text = { Text("Mobil veri bağlantısı birkaç saniyeliğine kesilir.") },
            confirmButton = {
                TextButton(onClick = { onRedial(); confirmRedial = false }) { Text("Evet") }
            },
            dismissButton = {
                TextButton(onClick = { confirmRedial = false }) { Text("Vazgeç") }
            },
        )
    }
}

/** İnternet bağlantısı: IP, ağ geçidi, DNS, protokol, arayüz ve süre. */
@Composable
private fun WanCard(w: com.saban.aw1kpanel.data.WanInfo) {
    SectionCard {
        KHeader(
            title = "İnternet bağlantısı",
            subtitle = "${w.iface} · ${w.device.uppercase()}",
            icon = R.drawable.ic_signal,
            trailing = { if (w.up) KPill("Çevrimiçi", Good, dot = true) else KPill("Kapalı", Bad, dot = true) },
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KTile("IPv4 adresi", w.ipv4 ?: "—", Modifier.weight(1f))
            KTile("Ağ geçidi", w.gateway ?: "—", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KTile("Protokol", w.proto.uppercase().ifEmpty { "—" }, Modifier.weight(1f))
            KTile("Süre", w.uptime?.let { durFull(it, 2) } ?: "—", Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        KTile("DNS sunucuları", w.dns.joinToString(", ").ifEmpty { "—" }, Modifier.fillMaxWidth())
        if (w.ipv6 != null) {
            Spacer(Modifier.height(8.dp))
            KTile("IPv6 adresi", w.ipv6, Modifier.fillMaxWidth())
        }
    }
}

/** Ağ arayüzleri: açık olanlar üstte, yeşil nokta + cihaz adı + protokol + IP. */
@Composable
private fun IfacesCard(list: List<com.saban.aw1kpanel.data.IfaceRow>) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    val active = list.count { it.up }
    SectionCard {
        KHeader(
            title = "Arayüzler",
            subtitle = "Modemin ağ arayüzleri",
            icon = R.drawable.ic_modem,
            trailing = { KPill("$active/${list.size} aktif", if (active > 0) Good else scheme.onSurfaceVariant) },
        )
        Spacer(Modifier.height(8.dp))
        val shown = if (open) list else list.take(4)
        shown.forEachIndexed { i, r ->
            if (i > 0) KDivider()
            Row(Modifier.fillMaxWidth().padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(if (r.up) Good else scheme.outline))
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(r.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text(
                        listOf(r.device, r.proto).filter { it.isNotEmpty() }.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Text(
                    r.ipv4 ?: if (r.up) "" else "kapalı",
                    style = MaterialTheme.typography.labelMedium,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        if (list.size > 4) {
            TextButton(onClick = { open = !open }) { Text(if (open) "Daha az göster ▴" else "Tümünü göster (${list.size}) ▾") }
        }
    }
}

/** Bir taşıyıcı: üstte rol + bant, ortada renkli sinyal kutuları, altta hücre kimlikleri. */
@Composable
private fun CellCard(cell: com.saban.aw1kpanel.data.CellRow) {
    fun num(s: String) = s.replace(',', '.').trim().toFloatOrNull()
    val rsrp = num(cell.rsrp)
    val rsrq = num(cell.rsrq)
    val sinr = num(cell.sinr)
    val rssi = num(cell.rssi)
    val qRsrp = kQuality(rsrp, -120f, -75f)
    val qRsrq = kQuality(rsrq, -20f, -5f)
    val qSinr = kQuality(sinr, -3f, 22f)
    val qRssi = kQuality(rssi, -100f, -55f)
    val overall = listOfNotNull(qRsrp, qSinr, qRsrq).let { if (it.isEmpty()) null else it.average().toFloat() }
    SectionCard {
        KHeader(
            title = cell.band,
            subtitle = if (cell.role.startsWith("PCC")) "Ana taşıyıcı (PCC)" else "Ek taşıyıcı (${cell.role})",
            icon = R.drawable.ic_signal,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (cell.bandwidth.isNotBlank() && cell.bandwidth != "—") KPill(cell.bandwidth)
                    overall?.let {
                        KPill(
                            when {
                                it >= 0.6f -> "İyi"
                                it >= 0.3f -> "Orta"
                                else -> "Zayıf"
                            },
                            kQualityColor(it),
                            dot = true,
                        )
                    }
                }
            },
        )
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KTile("RSRP", unit(cell.rsrp, "dBm"), Modifier.weight(1f), kQualityColor(qRsrp), bar = qRsrp, barColor = kQualityColor(qRsrp))
            KTile("SINR", unit(cell.sinr, "dB"), Modifier.weight(1f), kQualityColor(qSinr), bar = qSinr, barColor = kQualityColor(qSinr))
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            KTile("RSRQ", unit(cell.rsrq, "dB"), Modifier.weight(1f), kQualityColor(qRsrq), bar = qRsrq, barColor = kQualityColor(qRsrq))
            KTile("RSSI", unit(cell.rssi, "dBm"), Modifier.weight(1f), kQualityColor(qRssi), bar = qRssi, barColor = kQualityColor(qRssi))
        }
        Text(
            "PCI ${cell.pci}  ·  EARFCN ${cell.earfcn}",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 10.dp, start = 2.dp),
        )
    }
}

private fun unit(v: String, u: String) = if (v.isBlank() || v == "—") "—" else "$v $u"

private fun formatRate(bytesPerSec: Long): String = when {
    bytesPerSec >= 1_048_576 -> "%.1f MB/s".format(bytesPerSec / 1_048_576.0)
    bytesPerSec >= 1024 -> "%.1f KB/s".format(bytesPerSec / 1024.0)
    else -> "$bytesPerSec B/s"
}

private fun formatUptime(s: Long): String = durFull(s)

// ---- Ayarlar sekmesi -----------------------------------------------------

@Composable
private fun SettingsTab(state: UiState, settings: AppSettings, vm: PanelViewModel) {
    val context = LocalContext.current
    var pendingSms by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            if (pendingSms) vm.setSmsAlert(true) else vm.setVpnAlert(true)
            pendingSms = false
        } else {
            pendingSms = false
            vm.showMessage("Bildirim izni verilmediği için uyarı açılamadı")
        }
    }

    var showThemes by rememberSaveable { mutableStateOf(false) }
    val curName = (com.saban.aw1kpanel.data.BUILTIN_THEMES + settings.customThemes)
        .firstOrNull { it.id == settings.themeId }?.name
        ?: when (settings.themeMode) { 1 -> "Açık"; 2 -> "Koyu"; else -> "Sistem" }

    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item { KGroupLabel("Modemler") }
        item { RoutersCard(state, vm) }
        item { KGroupLabel("Güvenlik") }
        item { BandPasswordCard(settings, vm) }
        item { KGroupLabel("Görünüm ve VPN") }
        item {
            SectionCard {
                KNavRow("Görünüm", "Tema: $curName · açık/koyu, hazır temalar ya da kendi renklerin", { showThemes = true }, icon = R.drawable.ic_palette)
                KDivider()
                KSwitchRow("KediRay bölümü", "VPN sayfasında KediRay kartlarını göster", settings.showKedi, vm::setShowKedi)
                KDivider()
                KSwitchRow("xDivine-Ray bölümü", "VPN sayfasında xDivine-Ray profillerini göster", settings.showXray, vm::setShowXray)
            }
            if (showThemes) ThemesDialog(settings, vm) { showThemes = false }
        }
        item { KGroupLabel("Bildirim ve gizlilik") }
        item {
            SectionCard {
                KSwitchRow(
                    "VPN kopma uyarısı",
                    "VPN bağlıyken kopunca bildirim gönderir. Telefon modemin Wi-Fi ağındayken çalışır.",
                    settings.vpnAlert,
                    { on ->
                        val needsPermission = on &&
                            Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        if (needsPermission) {
                            pendingSms = false
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else vm.setVpnAlert(on)
                    },
                )
                KDivider()
                KSwitchRow(
                    "Yeni SMS bildirimi",
                    "SIM'e SMS gelince bildirim gönderir (istenmeyen filtresine uyanlar hariç). Telefon modemin Wi-Fi ağındayken çalışır.",
                    settings.smsAlert,
                    { on ->
                        val needsPermission = on &&
                            Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        if (needsPermission) {
                            pendingSms = true
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else vm.setSmsAlert(on)
                    },
                )
                KDivider()
                KSwitchRow(
                    "Geliştirmeye yardımcı ol",
                    "Günde en çok bir kez rastgele kurulum kimliği, uygulama sürümü ve adı gönderilir. Modem adresin, şifren, sunucuların, cihazların ve trafiğin gönderilmez.",
                    settings.statsConsent == 1,
                    { vm.setStatsConsent(it) },
                )
            }
        }
        item {
            Text(
                "AW1K Panel v$APP_VERSION",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}
