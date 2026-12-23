package com.saban.aw1kpanel.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.saban.aw1kpanel.R
import com.saban.aw1kpanel.data.DeviceShares

private class ShareRow(val key: String, val name: String, val note: String?, val use: Use, val color: Color)

private fun shareBytes(b: Long): String = when {
    b >= (1L shl 30) -> "%.2f GB".format(b / 1073741824.0)
    b >= (1L shl 20) -> "%.1f MB".format(b / 1048576.0)
    b >= 1024L -> "%.0f KB".format(b / 1024.0)
    else -> "$b B"
}

private fun sharePct(b: Long, total: Long): String {
    val p = b * 100.0 / total
    return if (p < 1) "<%1" else "%${Math.round(p)}"
}

/** Renk yuvası IP sırasına göre verilir, böylece cihazın rengi sıralama değişince oynamaz. */
private fun ipKey(ip: String): Long =
    ip.split('.').fold(0L) { acc, p -> acc * 256 + (p.toLongOrNull() ?: 0L) }

private val ShareLight = listOf(0xFF2A78D6, 0xFFEB6834, 0xFF1BAF7A, 0xFFEDA100, 0xFFE87BA4).map { Color(it) }
private val ShareDark = listOf(0xFF3987E5, 0xFFD95926, 0xFF199E70, 0xFFC98500, 0xFFD55181).map { Color(it) }
private val ShareOther = Color(0xFF898781)

/**
 * Bugünkü verinin cihazlara dağılımı. En çok kullanan 5 cihaz ayrı renkte, geri kalan tek satırdadır. Ağdan ayrılmış
 * cihazlar modem dökümünü verirse adıyla, vermezse toplam olarak "Ağdan ayrılanlar" satırında görünür.
 */
@Composable
internal fun DeviceShareCard(shares: DeviceShares) {
    val scheme = MaterialTheme.colorScheme
    val palette = if (scheme.background.luminance() < 0.5f) ShareDark else ShareLight

    // Bağlı cihazın bugün kullandığı eski IP'si de "ayrılan" gelir: aynı MAC ise cihazın kendisine eklenir.
    val online = shares.devices.map { d ->
        val old = if (d.mac.isEmpty()) emptyList() else shares.left.filter { it.mac == d.mac }
        d.copy(bytes = d.bytes + old.sumOf { it.bytes }, rx = d.rx + old.sumOf { it.rx }, tx = d.tx + old.sumOf { it.tx })
    }
    val macs = shares.devices.map { it.mac }.filter { it.isNotEmpty() }.toSet()
    val gone = shares.left.filter { it.mac !in macs }
    val sorted = (online.map { it to true } + gone.map { it to false }).filter { it.first.bytes > 0 }.sortedByDescending { it.first.bytes }
    val top = sorted.take(5)
    val tail = sorted.drop(5).map { it.first }
    val unnamed = Use(
        (shares.othersRx - shares.left.sumOf { it.rx }).coerceAtLeast(0L),
        (shares.othersTx - shares.left.sumOf { it.tx }).coerceAtLeast(0L),
    )
    val rest = Use(tail.sumOf { it.rx } + unnamed.rx, tail.sumOf { it.tx } + unnamed.tx)
    val slotOf = top.sortedBy { ipKey(it.first.ip) }.mapIndexed { i, d -> d.first.ip to i }.toMap()
    val rows = top.map { (d, on) -> ShareRow(d.ip, d.name, if (on) null else "Ağdan ayrıldı", Use(d.rx, d.tx), palette[slotOf[d.ip] ?: 0]) } +
        (if (rest.total > 0) listOf(
            if (tail.isEmpty()) ShareRow("*", "Ağdan ayrılanlar", "Bugün bağlanıp çıkan cihazlar", rest, ShareOther)
            else ShareRow("*", "Diğer cihazlar", null, rest, ShareOther),
        ) else emptyList())
    val total = rows.sumOf { it.use.total }
    var sel by remember { mutableStateOf<String?>(null) }
    val cur = sel?.takeIf { s -> rows.any { it.key == s } }

    SectionCard {
        CardTitle(R.drawable.ic_nav_data, "Bugünkü veri payı")
        Spacer(Modifier.height(10.dp))
        if (total <= 0L) {
            Text("Bugün henüz trafik yok.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
            return@SectionCard
        }
        ValueUnit(shareBytes(total), 32)
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth().height(16.dp).clip(CircleShape), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            rows.forEach { r ->
                // Çok küçük paylar da ince bir çizgi olarak görünsün.
                Box(
                    Modifier.weight((r.use.total.toFloat() / total).coerceAtLeast(0.006f)).fillMaxHeight()
                        .alpha(if (cur == null || cur == r.key) 1f else 0.35f)
                        .background(r.color)
                        .clickable(onClickLabel = r.name) { sel = if (cur == r.key) null else r.key },
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        rows.forEach { r ->
            val open = cur == r.key
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (open) scheme.surfaceVariant.copy(alpha = 0.6f) else Color.Transparent)
                    .clickable { sel = if (open) null else r.key }
                    .padding(horizontal = 8.dp, vertical = 9.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(12.dp).background(r.color, CircleShape))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            r.name.replace("-", "-\u200B"), // uzun ad kelime ortasından değil tireden bölünsün
                            maxLines = if (open) 4 else 2, overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
                        )
                        if (r.note != null) Text(r.note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.End, modifier = Modifier.widthIn(min = 72.dp)) {
                        Text(shareBytes(r.use.total), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(sharePct(r.use.total, total), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, textAlign = TextAlign.End)
                    }
                }
                if (open) DownUp(r.use, labels = true, modifier = Modifier.padding(start = 24.dp, top = 8.dp))
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "İndirme ve yüklemeyi ayrı görmek için cihaza dokun.",
            style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}
