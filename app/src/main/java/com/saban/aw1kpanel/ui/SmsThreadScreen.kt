package com.saban.aw1kpanel.ui

import android.app.NotificationManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.saban.aw1kpanel.R
import com.saban.aw1kpanel.data.SmsBubble
import com.saban.aw1kpanel.data.SmsMatcher
import com.saban.aw1kpanel.data.SmsRules
import com.saban.aw1kpanel.data.SmsText
import com.saban.aw1kpanel.data.SmsThread
import com.saban.aw1kpanel.data.SmsThreads
import com.saban.aw1kpanel.data.SmsTime
import com.saban.aw1kpanel.watch.VpnWatchService
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

private val HOUR: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("tr"))
private val SHORT_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

private fun day(ts: Long): LocalDate = SmsTime.local(ts).toLocalDate()

private fun dayLabel(d: LocalDate, f: DateTimeFormatter): String = when (d) {
    LocalDate.now() -> "Bugün"
    LocalDate.now().minusDays(1) -> "Dün"
    else -> f.format(d)
}

/** Listede: bugünse saat, değilse gün. */
private fun rowTime(ts: Long): String =
    if (day(ts) == LocalDate.now()) HOUR.format(SmsTime.local(ts)) else dayLabel(day(ts), SHORT_DAY)

/** Numara için kişi simgesi, adla gelenler için baş harf. */
@Composable
private fun Avatar(sender: String, size: Int = 46) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.size(size.dp).clip(CircleShape).background(scheme.primary.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
        val c = sender.firstOrNull { it.isLetter() }
        if (c == null) {
            Icon(painterResource(R.drawable.ic_nav_sms), null, tint = scheme.primary, modifier = Modifier.size((size * 0.46f).dp))
        } else {
            Text(c.uppercase(), color = scheme.primary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Sohbet listesindeki satır; sağdaki sayı okunmamış gelen mesajlardır. */
@Composable
internal fun SmsThreadRow(t: SmsThread, unread: Int, filtered: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(t.sender)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        SmsThreads.title(t.sender),
                        style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(rowTime(t.last.timestamp), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant, maxLines = 1)
                }
                Spacer(Modifier.size(3.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        (if (t.last.sent != null) "Sen: " else "") + t.last.text.replace('\n', ' '),
                        style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    if (unread > 0) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "$unread",
                            style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = scheme.primary,
                            modifier = Modifier.clip(CircleShape).background(scheme.primary.copy(alpha = 0.18f)).padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                if (filtered) Text("Filtreye uyan mesaj var, modem yakında silecek", style = MaterialTheme.typography.bodySmall, color = Bad)
            }
        }
    }
}

/** Tek kişiyle sohbet: gelenler solda, gönderilenler sağda, altta yazma kutusu. */
@Composable
internal fun SmsThreadScreen(key: String, state: UiState, vm: PanelViewModel, snackbar: SnackbarHostState) {
    val scheme = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    val thread = remember(key, state.sms, state.smsSent) { SmsThreads.build(state.sms.orEmpty(), state.smsSent).firstOrNull { it.key == key } }
    val items = remember(thread) { thread?.items.orEmpty().asReversed() }
    val rules = state.smsFilter?.rules ?: SmsRules()
    var ask by remember { mutableStateOf<Ask?>(null) }
    var text by rememberSaveable(key) { mutableStateOf("") }
    val list = rememberLazyListState()
    val close = { vm.openSmsThread(null) }
    BackHandler { close() }

    // Sohbet ekrandayken bildirimi kalkar, yenisi de gösterilmez.
    LifecycleResumeEffect(key) {
        SmsThreads.openKey = key
        ctx.getSystemService(NotificationManager::class.java).cancel(VpnWatchService.smsId(key))
        onPauseOrDispose { SmsThreads.openKey = null }
    }
    LifecycleResumeEffect(thread) {
        thread?.let { vm.markSmsRead(it.receivedKeys) }
        onPauseOrDispose { }
    }
    LaunchedEffect(items.firstOrNull()) { if (items.isNotEmpty()) list.scrollToItem(0) }

    Surface(Modifier.fillMaxSize(), color = scheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 720.dp).fillMaxSize().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        onClick = close, shape = RoundedCornerShape(14.dp), color = scheme.surface,
                        border = BorderStroke(1.dp, scheme.outlineVariant), modifier = Modifier.size(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(painterResource(R.drawable.ic_back), "Geri", tint = scheme.onSurface, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    // Dar ekranda yer numaraya kalsın
                    if (LocalConfiguration.current.screenWidthDp >= 360) {
                        Avatar(thread?.sender ?: key, 40)
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        SmsThreads.title(thread?.sender ?: key),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                    )
                    if (thread != null) {
                        Spacer(Modifier.width(6.dp))
                        HeadButton("Göndereni engelle", R.drawable.ic_block, scheme.onSurface, !state.smsBusy) {
                            ask = Ask(
                                "Gönderen engellensin mi?",
                                "\"${thread.sender}\" engelli listeye eklenir, SIM'deki mesajları silinir ve yenileri modem tarafından silinir. Filtre açık olmalı.",
                                "Engelle ve sil",
                            ) { vm.blockSmsSender(thread.sender, thread.indexes); close() }
                        }
                        Spacer(Modifier.width(6.dp))
                        HeadButton("Sohbeti sil", R.drawable.ic_delete, Bad, !state.smsBusy) {
                            ask = Ask("Sohbet silinsin mi?", "${thread.items.size} mesaj silinir, geri getirilemez.", "Sil") { vm.deleteSmsBubbles(thread.items); close() }
                        }
                    }
                }
                BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                    val maxBubble = maxWidth * 0.82f
                    if (items.isEmpty()) {
                        Text(
                            state.smsError ?: if (state.sms == null || state.smsOpen != null) "Yükleniyor…" else "Bu sohbette mesaj yok.",
                            color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.Center),
                        )
                    }
                    LazyColumn(
                        state = list, reverseLayout = true, modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.Bottom),
                    ) {
                        // Ters liste: sıradaki öğe bir önceki (daha eski) mesajdır.
                        itemsIndexed(items) { i, b ->
                            Column(Modifier.fillMaxWidth()) {
                                val d = day(b.timestamp)
                                if (i == items.lastIndex || day(items[i + 1].timestamp) != d) DayChip(dayLabel(d, DAY))
                                Bubble(
                                    b, Modifier.widthIn(max = maxBubble),
                                    reason = b.received?.let { SmsMatcher.reason(rules, it.sender, it.text) },
                                    busy = state.smsBusy,
                                    onCopy = { copyText(ctx, b.text) },
                                    onDelete = { ask = Ask("Bu mesaj silinsin mi?", "Silinen mesaj geri getirilemez.", "Sil") { vm.deleteSmsBubbles(listOf(b)) } },
                                )
                                if (b.sent?.confirmed == true) {
                                    Text(
                                        "Gönderildi",
                                        style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant,
                                        modifier = Modifier.align(Alignment.End).padding(top = 3.dp, end = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                SnackbarHost(snackbar)
                if (SmsText.isNumber(key)) {
                    Composer(text, { text = it }, state.smsBusy) { vm.sendSms(key, text) { text = "" } }
                } else {
                    Text(
                        "Bu gönderen numara kullanmadığı için yanıt yazılamaz.",
                        style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 14.dp),
                    )
                }
            }
        }
    }
    ask?.let { AskDialog(it) { ask = null } }
}

/** Başlıktaki simge düğmesi (geri düğmesiyle aynı biçim). */
@Composable
private fun HeadButton(label: String, icon: Int, tint: Color, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick, enabled = enabled, shape = RoundedCornerShape(14.dp), color = scheme.surface,
        border = BorderStroke(1.dp, scheme.outlineVariant), modifier = Modifier.size(44.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(painterResource(icon), label, tint = if (enabled) tint else tint.copy(alpha = 0.4f), modifier = Modifier.size(21.dp))
        }
    }
}

@Composable
private fun DayChip(label: String) {
    val scheme = MaterialTheme.colorScheme
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
        Text(
            label, style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant,
            modifier = Modifier.clip(CircleShape).background(scheme.surfaceVariant).padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

/** Mesaj balonu; dokununca Kopyala / Sil açılır. */
@Composable
private fun Bubble(b: SmsBubble, modifier: Modifier, reason: String?, busy: Boolean, onCopy: () -> Unit, onDelete: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val mine = b.sent != null
    val fg = if (mine) OnAction else scheme.onSurface
    var menu by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Box {
            val shape = RoundedCornerShape(18.dp, 18.dp, if (mine) 5.dp else 18.dp, if (mine) 18.dp else 5.dp)
            Column(
                modifier
                    .clip(shape)
                    .background(if (mine) ActionColor else scheme.surfaceVariant)
                    .clickable(onClickLabel = "Seçenekler") { menu = true }
                    .padding(horizontal = 13.dp, vertical = 8.dp),
            ) {
                Text(b.text, style = MaterialTheme.typography.bodyMedium, color = fg)
                if (reason != null) Text("Filtreye uyuyor ($reason): modem yakında silecek.", style = MaterialTheme.typography.bodySmall, color = Bad)
                Text(
                    HOUR.format(SmsTime.local(b.timestamp)),
                    style = MaterialTheme.typography.labelSmall, color = fg.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.End).padding(top = 2.dp),
                )
            }
            DropdownMenu(
                expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(20.dp),
                containerColor = scheme.surface, border = BorderStroke(1.dp, scheme.outlineVariant),
            ) {
                Column(Modifier.width(200.dp).padding(horizontal = 6.dp)) {
                    KMenuItem("Kopyala", R.drawable.ic_copy) { menu = false; onCopy() }
                    KMenuItem("Sil", R.drawable.ic_delete, enabled = !busy, danger = true) { menu = false; onDelete() }
                }
            }
        }
    }
}

@Composable
private fun Composer(text: String, onText: (String) -> Unit, busy: Boolean, onSend: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val size = SmsText.length(SmsText.plain(text))
    val tooLong = size > SmsText.MAX
    val ready = size > 0 && !tooLong && !busy
    Column(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            OutlinedTextField(
                value = text, onValueChange = onText, placeholder = { Text("SMS yaz") },
                shape = RoundedCornerShape(26.dp), maxLines = 4, isError = tooLong, modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            Box(
                Modifier.padding(bottom = 3.dp).size(50.dp).clip(CircleShape)
                    .background(if (ready || busy) ActionColor else scheme.surfaceVariant)
                    .clickable(enabled = ready, onClickLabel = "Gönder", onClick = onSend),
                contentAlignment = Alignment.Center,
            ) {
                if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = OnAction, strokeWidth = 2.dp)
                else Icon(painterResource(R.drawable.ic_send), "Gönder", tint = if (ready) OnAction else scheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
            }
        }
        if (text.isNotEmpty()) {
            Text(
                "$size / ${SmsText.MAX} · Türkçe harfler sade gider (ç → c), emoji gitmez",
                style = MaterialTheme.typography.labelSmall, color = if (tooLong) MaterialTheme.colorScheme.error else scheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp),
            )
        }
    }
}
