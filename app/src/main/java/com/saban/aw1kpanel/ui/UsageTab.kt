package com.saban.aw1kpanel.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.saban.aw1kpanel.R
import com.saban.aw1kpanel.data.TrafficDay
import com.saban.aw1kpanel.data.UsageData
import com.saban.aw1kpanel.data.UsageDay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.roundToInt

private val AYLAR = listOf("Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık")
private val GUNLER = listOf("Pazartesi", "Salı", "Çarşamba", "Perşembe", "Cuma", "Cumartesi", "Pazar")

/** İndirme + yükleme (bayt). */
internal data class Use(val rx: Long, val tx: Long) {
    val total get() = rx + tx
}

private fun formatBytes(b: Long): String = when {
    b >= (1L shl 30) -> "%.2f GB".format(b / 1073741824.0)
    b >= (1L shl 20) -> "%.1f MB".format(b / 1048576.0)
    b >= 1024L -> "%.0f KB".format(b / 1024.0)
    else -> "$b B"
}

@Composable
internal fun UsageTab(usage: UsageData?, trafficDays: List<TrafficDay> = emptyList()) {
    if (usage == null) {
        LazyColumn(contentPadding = PaddingValues(vertical = 12.dp)) {
            item {
                SectionCard {
                    Text("Kayıt servisi kurulu değil", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Günlük, haftalık ve aylık veri için modemde küçük bir kayıt betiği çalışmalı. " +
                            "Kurulum için projedeki router/aw1k-usage-setup.sh dosyasını modemde çalıştır, " +
                            "birkaç dakika sonra bu sekme dolmaya başlar.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        return
    }

    val today = runCatching { LocalDate.parse(usage.today) }.getOrDefault(LocalDate.now())
    val byDate: Map<LocalDate, UsageDay> = usage.days.mapNotNull { d ->
        runCatching { LocalDate.parse(d.date) }.getOrNull()?.let { it to d }
    }.toMap()

    fun sum(from: LocalDate, to: LocalDate): Use {
        val l = byDate.filterKeys { !it.isBefore(from) && !it.isAfter(to) }.values
        return Use(l.sumOf { it.rx }, l.sumOf { it.tx })
    }

    val day = sum(today, today)
    val week = sum(today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)), today)
    val month = sum(today.withDayOfMonth(1), today)

    // Bugün dahil son 12 ay. Modem 400 günlük kayıt tutar; kayıt daha yeniyse ilk kayıtlı günden sayılır.
    val yearFrom = today.minusYears(1).plusDays(1)
    val year = sum(yearFrom, today)
    val firstDay = byDate.keys.filter { !it.isAfter(today) }.minOrNull() ?: today

    val bars = (13 downTo 0).map { i -> today.minusDays(i.toLong()).let { d -> d to Use(byDate[d]?.rx ?: 0L, byDate[d]?.tx ?: 0L) } }
    var picked by remember { mutableStateOf<LocalDate?>(null) }
    val selected = picked?.takeIf { p -> bars.any { it.first == p } } ?: today

    val months = byDate.entries
        .groupBy { YearMonth.from(it.key) }
        .toSortedMap(reverseOrder())
        .entries
        .take(12)
        .map { (ym, e) -> Triple(ym, Use(e.sumOf { it.value.rx }, e.sumOf { it.value.tx }), e.size) }

    // Geçen ayın aynı günleri; o ayın başı kayıtlı değilse kıyas yanıltır, gösterilmez.
    val lastMonth = today.minusMonths(1)
    val before = if (byDate.containsKey(lastMonth.withDayOfMonth(1))) sum(lastMonth.withDayOfMonth(1), lastMonth).total else 0L

    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionCard(brush = HeaderBrush) {
                Text("Bugün", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                ValueUnit(formatBytes(day.total), 42)
                Spacer(Modifier.height(10.dp))
                SplitBar(day, 1f, 10.dp)
                Spacer(Modifier.height(10.dp))
                DownUp(day, labels = true)
                Spacer(Modifier.height(16.dp))
                ButtonPair(
                    first = { m -> PeriodTile("Bu hafta", week, m) },
                    second = { m -> PeriodTile("Bu ay", month, m) },
                    need = 270.dp,
                )
                Spacer(Modifier.height(10.dp))
                YearTile(year, maxOf(yearFrom, firstDay), today, full = !firstDay.isAfter(yearFrom))
            }
        }
        item {
            SectionCard {
                Text("Son 14 gün", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(14.dp))
                DayChart(bars, selected) { picked = it }
                if (bars.any { it.second.total > chartTop(bars.map { b -> b.second.total }) }) {
                    Spacer(Modifier.height(8.dp))
                    Text("Kesik çubuk ölçeğe sığmayan gündür, değeri üstünde yazar.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                HorizontalDivider(Modifier.padding(vertical = 14.dp), color = MaterialTheme.colorScheme.outlineVariant)
                DayDetail(selected, today, Use(byDate[selected]?.rx ?: 0L, byDate[selected]?.tx ?: 0L), trafficDays.firstOrNull { it.day == selected.toString() })
            }
        }
        item {
            SectionCard {
                Text("Aylar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(14.dp))
                if (months.isEmpty()) Text("Henüz kayıt yok", color = MaterialTheme.colorScheme.onSurfaceVariant)
                val max = (months.maxOfOrNull { it.second.total } ?: 0L).coerceAtLeast(1L)
                var open by remember { mutableStateOf(false) }
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    (if (open) months else months.take(3)).forEach { (ym, u, n) ->
                        MonthRow(ym, u, n, max, if (ym == YearMonth.from(today) && before > 0) before else null)
                    }
                }
                if (months.size > 3) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { open = !open }.padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (open) "Daha az göster" else "Önceki ${months.size - 3} ayı göster",
                            style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold,
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            painterResource(R.drawable.ic_chevron), null, tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp).rotate(if (open) -90f else 90f),
                        )
                    }
                }
            }
        }
        item {
            Text(
                "VPN dahil modemin gerçek mobil kullanımıdır, kayıt betiği kurulduğu günden beri sayılır. " +
                    "VPN / Direkt dökümü KediRay sayacından gelir, toplamla birebir tutmayabilir.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
        }
    }
}

@Composable
private fun PeriodTile(label: String, u: Use, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        ValueUnit(formatBytes(u.total), 21)
    }
}

/** Son 1 yılın toplamı. [full] değilse kayıt bir yıldan yenidir, başlangıç günü yazılır. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun YearTile(u: Use, from: LocalDate, today: LocalDate, full: Boolean) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val days = (today.toEpochDay() - from.toEpochDay() + 1).coerceAtLeast(1)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text("Son 1 yıl", style = MaterialTheme.typography.labelMedium, color = soft)
        ValueUnit(formatBytes(u.total), 21)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DownUp(u, modifier = Modifier.padding(end = 12.dp))
            Text("günde ort. ${formatBytes(u.total / days)}", style = MaterialTheme.typography.bodyMedium, color = soft)
        }
        if (!full) Text(
            "Kayıt ${from.dayOfMonth} ${AYLAR[from.monthValue - 1]} ${from.year} tarihinde başladı, toplam o günden beridir.",
            style = MaterialTheme.typography.bodySmall, color = soft,
        )
    }
}

/** İndirme / yükleme payını gösteren çubuk; [fraction] dolu kısmın genişliği. */
@Composable
private fun SplitBar(u: Use, fraction: Float, height: Dp, a: Color = MaterialTheme.colorScheme.primary, b: Color = MaterialTheme.colorScheme.tertiary) {
    Box(Modifier.fillMaxWidth().height(height).clip(CircleShape).background(MaterialTheme.colorScheme.surfaceVariant)) {
        if (u.total > 0) {
            Row(Modifier.fillMaxWidth(fraction.coerceIn(0.02f, 1f)).fillMaxHeight().clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                if (u.rx > 0) Box(Modifier.weight(u.rx.toFloat()).fillMaxHeight().background(a))
                if (u.tx > 0) Box(Modifier.weight(u.tx.toFloat()).fillMaxHeight().background(b))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DownUp(u: Use, labels: Boolean = false, modifier: Modifier = Modifier) {
    FlowRow(modifier, horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Amount(R.drawable.ic_down, MaterialTheme.colorScheme.primary, if (labels) "İndirme" else null, u.rx)
        Amount(R.drawable.ic_up, MaterialTheme.colorScheme.tertiary, if (labels) "Yükleme" else null, u.tx)
    }
}

@Composable
private fun Amount(icon: Int, color: Color, label: String?, bytes: Long) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(icon), if (label == null) (if (icon == R.drawable.ic_down) "İndirme" else "Yükleme") else null, tint = color, modifier = Modifier.size(15.dp))
        Spacer(Modifier.width(4.dp))
        if (label != null) Text("$label ", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(formatBytes(bytes), style = MaterialTheme.typography.bodyMedium, fontWeight = if (label != null) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MonthRow(ym: YearMonth, u: Use, days: Int, max: Long, before: Long?) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("${AYLAR[ym.monthValue - 1]} ${ym.year}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp))
            ValueUnit(formatBytes(u.total), 19)
        }
        SplitBar(u, u.total.toFloat() / max, 8.dp)
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DownUp(u, modifier = Modifier.padding(end = 12.dp))
            Text("günde ort. ${formatBytes(u.total / days.coerceAtLeast(1))}", style = MaterialTheme.typography.bodyMedium, color = soft)
        }
        if (before != null) {
            val pct = ((u.total - before) * 100.0 / before).roundToInt()
            Text(
                when {
                    pct > 0 -> "Geçen ayın aynı günlerine göre %$pct fazla"
                    pct < 0 -> "Geçen ayın aynı günlerine göre %${-pct} az"
                    else -> "Geçen ayın aynı günleriyle aynı"
                },
                style = MaterialTheme.typography.bodySmall, color = soft,
            )
        }
    }
}

/** Seçilen gün: toplam, indirme/yükleme ve (KediRay sayacında varsa) VPN / Direkt dökümü. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DayDetail(date: LocalDate, today: LocalDate, u: Use, k: TrafficDay?) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.align(Alignment.CenterVertically).padding(end = 8.dp)) {
                Text("${date.dayOfMonth} ${AYLAR[date.monthValue - 1]}", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(if (date == today) "Bugün" else GUNLER[date.dayOfWeek.value - 1], style = MaterialTheme.typography.bodySmall, color = soft)
            }
            ValueUnit(formatBytes(u.total), 24)
        }
        DownUp(u, labels = true)
        if (k != null) {
            val vpn = Use(k.vpnRx, k.vpnTx)
            val dir = Use(k.dirRx, k.dirTx)
            Spacer(Modifier.height(2.dp))
            PathRow("VPN", vpn, vpn.total + dir.total)
            PathRow("Direkt", dir, vpn.total + dir.total)
        } else {
            Text("Bu gün için VPN / Direkt dökümü yok (KediRay son 30 günü tutar).", style = MaterialTheme.typography.bodySmall, color = soft)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PathRow(label: String, u: Use, all: Long) {
    val pct = if (all > 0) (u.total * 100.0 / all).roundToInt() else 0
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)).padding(horizontal = 14.dp, vertical = 11.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("$label  %$pct", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(end = 8.dp))
            Text(formatBytes(u.total), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        DownUp(u)
    }
}

// ---- Günlük grafik --------------------------------------------------------

/** Ölçeğin üst sınırı. Tek bir gün ötekilerin 2,5 katını aşarsa ölçek ikinci güne göre kurulur, o gün kesik çizilir. */
private fun chartTop(v: List<Long>): Long {
    val s = v.sortedDescending()
    val first = s.getOrElse(0) { 0L }
    val second = s.getOrElse(1) { 0L }
    return if (v.count { it > 0 } >= 4 && first > second * 2.5) (second * 1.4).toLong() else first.coerceAtLeast(1L)
}

/** Üst sınıra en çok dört çizgi sığdıran yuvarlak aralık (1, 2, 5 katları; GB ya da MB). */
private fun gridStep(top: Long): Pair<Long, Pair<Long, String>> {
    val unit = if (top >= (1L shl 30)) (1L shl 30) to "GB" else (1L shl 20) to "MB"
    val raw = top.toDouble() / unit.first / 4
    val p = 10.0.pow(floor(log10(raw.coerceAtLeast(0.25))))
    val n = listOf(1, 2, 5, 10).first { it * p >= raw } * p
    return (n.coerceAtLeast(1.0) * unit.first).toLong() to unit
}

@Composable
private fun DayChart(values: List<Pair<LocalDate, Use>>, selected: LocalDate, onSelect: (LocalDate) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val family = MaterialTheme.typography.bodySmall.fontFamily
    // Sütun genişliği sabit olduğundan gün ve ölçek yazıları telefonun yazı boyutuyla büyümez.
    fun style(size: Dp, color: Color, w: FontWeight) = TextStyle(
        fontSize = with(density) { size.toSp() }, color = color, fontWeight = w, fontFamily = family,
    )
    val axis = style(11.dp, scheme.onSurfaceVariant, FontWeight.Normal)
    val peakText = style(12.dp, scheme.onSurface, FontWeight.Bold)
    val top = chartTop(values.map { it.second.total })
    val (step, unit) = gridStep(top)
    val axisW = 44.dp

    BoxWithConstraints(Modifier.fillMaxWidth().height(212.dp)) {
        val numSize = ((maxWidth - axisW) / values.size * 0.62f).coerceIn(8.dp, 12.dp)
        val num = style(numSize, scheme.onSurfaceVariant, FontWeight.Medium)
        val numSel = style(numSize, scheme.onSurface, FontWeight.Bold)
        Canvas(Modifier.fillMaxSize()) {
            val left = axisW.toPx()
            val headroom = 22.dp.toPx()
            val base = size.height - 28.dp.toPx()
            val plot = base - headroom
            val slot = (size.width - left) / values.size
            val bw = (slot * 0.62f).coerceAtMost(26.dp.toPx())

            // Seçili günün zemini
            values.indexOfFirst { it.first == selected }.takeIf { it >= 0 }?.let { i ->
                drawRoundRect(
                    scheme.surfaceVariant, Offset(left + slot * i + 0.5.dp.toPx(), headroom - 4.dp.toPx()),
                    Size(slot - 1.dp.toPx(), size.height - headroom + 4.dp.toPx()), CornerRadius(8.dp.toPx()),
                )
            }
            // Ölçek çizgileri
            var g = 0L
            while (g <= top) {
                val y = base - plot * g / top
                drawLine(scheme.outlineVariant, Offset(left, y), Offset(size.width, y), 1.dp.toPx())
                val t = measurer.measure(if (g == 0L) "0" else "${g / unit.first} ${unit.second}", axis, maxLines = 1)
                drawText(t, topLeft = Offset(0f, y - t.size.height / 2f))
                g += step
            }
            values.forEachIndexed { i, (date, u) ->
                val cx = left + slot * (i + 0.5f)
                val x = cx - bw / 2
                val cut = u.total > top
                if (u.total > 0) {
                    val h = (plot * (u.total.toFloat() / top).coerceAtMost(1f)).coerceAtLeast(3.dp.toPx())
                    val up = h * u.tx / u.total
                    val r = CornerRadius(minOf(6.dp.toPx(), bw / 2, h / 2))
                    val z = CornerRadius(minOf(2.dp.toPx(), h / 2))
                    val shape = Path().apply { addRoundRect(RoundRect(Rect(x, base - h, x + bw, base), r, r, z, z)) }
                    clipPath(shape) {
                        drawRect(scheme.primary, Offset(x, base - h), Size(bw, h))
                        drawRect(scheme.tertiary, Offset(x, base - h), Size(bw, up))
                        // Kesik işareti: çubuk ölçeğe sığmıyor.
                        if (cut) {
                            val y = base - h * 0.72f
                            val d = 4.dp.toPx()
                            val bg = if (date == selected) scheme.surfaceVariant else scheme.surface
                            for (k in 0..1) drawLine(bg, Offset(x - 2, y + d + k * 2 * d), Offset(x + bw + 2, y - d + k * 2 * d), 3.dp.toPx())
                        }
                    }
                }
                if (cut) {
                    val t = measurer.measure(formatBytes(u.total), peakText, maxLines = 1)
                    drawText(t, topLeft = Offset((cx - t.size.width / 2f).coerceIn(left, size.width - t.size.width), 0f))
                }
                val t = measurer.measure(date.dayOfMonth.toString(), if (date == selected) numSel else num, maxLines = 1)
                drawText(t, topLeft = Offset(cx - t.size.width / 2f, base + 7.dp.toPx()))
            }
        }
        Row(Modifier.fillMaxSize().padding(start = axisW)) {
            values.forEach { (date, u) ->
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(8.dp)).clickable { onSelect(date) }.semantics {
                        contentDescription = "${date.dayOfMonth} ${AYLAR[date.monthValue - 1]}, ${formatBytes(u.total)}"
                        this.selected = date == selected
                    },
                )
            }
        }
    }
}
