package com.saban.aw1kpanel.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.saban.aw1kpanel.R

/*
 * 0.65 görünümünün ortak katmanı: yazı tipleri, ana düğme/anahtar renkleri, kart ve grafik parçaları.
 * Bu paketteki Button / FilledTonalButton / Switch, Material karşılıklarının yerine geçer; böylece
 * bütün sayfalar aynı görünür (sayfalarda material3'ten ayrıca import edilmemeli).
 */

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** Başlıklar ve büyük rakamlar. */
internal val Display = FontFamily(
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

private fun TextStyle.inter() = copy(fontFamily = Inter, letterSpacing = 0.sp)
private fun TextStyle.display() = copy(fontFamily = Display, fontWeight = FontWeight.Bold, letterSpacing = (-0.2).sp)

internal val AppTypography: Typography = Typography().run {
    copy(
        displayLarge = displayLarge.display(), displayMedium = displayMedium.display(), displaySmall = displaySmall.display(),
        headlineLarge = headlineLarge.display(), headlineMedium = headlineMedium.display(), headlineSmall = headlineSmall.display(),
        titleLarge = titleLarge.display(),
        titleMedium = titleMedium.inter(), titleSmall = titleSmall.inter(),
        bodyLarge = bodyLarge.inter(), bodyMedium = bodyMedium.inter(), bodySmall = bodySmall.inter(),
        labelLarge = labelLarge.inter(), labelMedium = labelMedium.inter(), labelSmall = labelSmall.inter(),
    )
}

// ---- Düğmeler ------------------------------------------------------------

@Composable
internal fun Button(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = RoundedCornerShape(50),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.Button(
    onClick = onClick, modifier = modifier, enabled = enabled, shape = shape, contentPadding = contentPadding,
    colors = ButtonDefaults.buttonColors(containerColor = ActionColor, contentColor = OnAction),
    content = content,
)

@Composable
internal fun FilledTonalButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    content: @Composable RowScope.() -> Unit,
) = androidx.compose.material3.FilledTonalButton(
    onClick = onClick, modifier = modifier, enabled = enabled, shape = RoundedCornerShape(50), contentPadding = contentPadding,
    colors = ButtonDefaults.filledTonalButtonColors(
        containerColor = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ),
    content = content,
)

/** Kırmızı çerçeveli, geri alınması zor işler için düğme. */
@Composable
internal fun DangerButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, icon: Int? = null, enabled: Boolean = true) =
    androidx.compose.material3.OutlinedButton(
        onClick = onClick, modifier = modifier, enabled = enabled, shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, Bad.copy(alpha = 0.5f)),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Bad),
    ) {
        if (icon != null) {
            Icon(painterResource(icon), null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }

@Composable
internal fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) = androidx.compose.material3.Switch(
    checked = checked, onCheckedChange = onCheckedChange, modifier = modifier, enabled = enabled,
    colors = SwitchDefaults.colors(
        checkedTrackColor = ActionColor,
        checkedThumbColor = OnAction,
        uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
        uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
        uncheckedBorderColor = Color.Transparent,
    ),
)

/** Yazı ölçeği hesaba katılınca yan yana iki öğeye yetecek yer var mı? */
@Composable
internal fun isNarrow(width: Dp, need: Dp): Boolean = width / androidx.compose.ui.platform.LocalDensity.current.fontScale < need

/** İki düğmeyi yan yana, dar ekranda ya da büyük yazıda alt alta dizer. */
@Composable
internal fun ButtonPair(first: @Composable (Modifier) -> Unit, second: @Composable (Modifier) -> Unit, need: Dp = 300.dp) {
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (isNarrow(maxWidth, need)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { first(Modifier.fillMaxWidth()); second(Modifier.fillMaxWidth()) }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { first(Modifier.weight(1f)); second(Modifier.weight(1f)) }
        }
    }
}

// ---- Kartlar -------------------------------------------------------------

/** Tüm kartların ortak kutusu. [brush] verilirse zemin onunla boyanır (öne çıkan kart). */
@Composable
internal fun SectionCard(brush: Brush? = null, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Surface(
        shape = shape,
        color = scheme.surface,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, scheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            Modifier.then(if (brush != null) Modifier.background(brush) else Modifier).padding(16.dp),
            content = content,
        )
    }
}

/** Sayfa zemininde duran küçük kart: etiket + büyük değer. */
@Composable
internal fun StatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = Color.Unspecified,
    icon: Int? = null,
    bar: Float? = null,
    barColor: Color = MaterialTheme.colorScheme.primary,
    sub: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surface)
            .border(1.dp, scheme.outlineVariant, RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) {
                Icon(painterResource(icon), null, tint = if (valueColor == Color.Unspecified) scheme.primary else valueColor, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(5.dp))
            }
            Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        ValueUnit(value, 21, color = valueColor)
        if (bar != null) {
            Box(Modifier.padding(vertical = 3.dp).fillMaxWidth().height(6.dp).clip(CircleShape).background(scheme.surfaceVariant)) {
                Box(Modifier.fillMaxWidth(bar.coerceIn(0.02f, 1f)).height(6.dp).clip(CircleShape).background(barColor))
            }
        }
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** "12.00 Kbps" gibi değeri büyük rakam + küçük birim olarak yazar; başka biçimleri olduğu gibi bırakır. */
@Composable
internal fun ValueUnit(value: String, size: Int, modifier: Modifier = Modifier, color: Color = Color.Unspecified) {
    val m = Regex("^([\\d.,]+) (\\S+)$").find(value.trim())
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Text(
        buildAnnotatedString {
            if (m == null) append(value) else {
                append(m.groupValues[1])
                withStyle(SpanStyle(fontSize = (size * 0.62f).sp, color = soft, fontWeight = FontWeight.Bold)) { append(" " + m.groupValues[2]) }
            }
        },
        fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = size.sp, lineHeight = (size * 1.25f).sp,
        letterSpacing = (-0.3).sp, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = modifier,
    )
}

/** Kart içinde kutusuz bilgi: küçük etiket, altında değer. */
@Composable
internal fun PlainStat(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Color.Unspecified, big: Boolean = false) {
    Column(modifier) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (big) ValueUnit(value, 20, color = valueColor)
        else Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = valueColor, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Yumuşak köşeli kare zeminde simge. */
@Composable
internal fun IconTile(
    icon: Int,
    tint: Color = MaterialTheme.colorScheme.primary,
    background: Color = MaterialTheme.colorScheme.surfaceVariant,
    size: Dp = 44.dp,
) {
    Box(Modifier.size(size).clip(RoundedCornerShape(size * 0.32f)).background(background), contentAlignment = Alignment.Center) {
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(size * 0.5f))
    }
}

/** Renkli nokta + büyük durum yazısı ("Normal", "Bağlı"). */
@Composable
internal fun BigStatus(text: String, color: Color, modifier: Modifier = Modifier, dot: Boolean = true) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        if (dot) {
            val t = rememberInfiniteTransition(label = "durum")
            val a by t.animateFloat(0.10f, 0.30f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "durumA")
            Box(Modifier.size(18.dp).clip(CircleShape).drawBehind { drawCircle(color.copy(alpha = a)) }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
            }
            Spacer(Modifier.width(8.dp))
        }
        // Sığmazsa kelimeyi bölmek yerine yazıyı küçült.
        var fs by remember(text) { mutableStateOf(27f) }
        Text(
            text, color = color, fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = fs.sp, lineHeight = (fs * 1.2f).sp,
            letterSpacing = (-0.5).sp, maxLines = if (' ' in text) 2 else 1, overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (it.hasVisualOverflow && fs > 15f) fs -= 2f },
        )
    }
}

// ---- Canlı hız grafiği ---------------------------------------------------

internal const val CHART_POINTS = 60

/** Son hız örnekleri: dolgulu çizgi indirme, ince çizgi yükleme. Eksik geçmiş sıfır çizgisiyle tamamlanır. */
@Composable
internal fun LiveChart(down: List<Float>, up: List<Float>, modifier: Modifier, floor: Float = 1024f) {
    val dc = MaterialTheme.colorScheme.primary
    val uc = MaterialTheme.colorScheme.tertiary
    Canvas(modifier) {
        fun full(v: List<Float>) = List((CHART_POINTS - v.size).coerceAtLeast(0)) { 0f } + v.toList().takeLast(CHART_POINTS)
        val d = full(down)
        val u = full(up)
        val peak = maxOf(d.max(), u.max(), floor)
        val pad = 2.dp.toPx()
        fun pts(v: List<Float>) = v.mapIndexed { i, x -> Offset(size.width * i / (CHART_POINTS - 1), size.height - pad - (x / peak) * (size.height - 2 * pad)) }
        fun line(p: List<Offset>) = Path().apply { p.forEachIndexed { i, o -> if (i == 0) moveTo(o.x, o.y) else lineTo(o.x, o.y) } }
        val p = pts(d)
        drawPath(
            line(p).apply { lineTo(size.width, size.height); lineTo(0f, size.height); close() },
            Brush.verticalGradient(listOf(dc.copy(alpha = 0.32f), Color.Transparent)),
        )
        val st = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(line(pts(u)), uc, style = st)
        drawPath(line(p), dc, style = st)
    }
}
