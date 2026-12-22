package com.saban.aw1kpanel.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.lerp
import com.saban.aw1kpanel.data.ThemeDef
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance

private val LightColors = lightColorScheme(
    primary = Color(0xFF6D28D9),
    onPrimary = Color.White,
    tertiary = Color(0xFFBE185D),
    outlineVariant = Color(0xFFE3DAF7),
    primaryContainer = Color(0xFFE9DDFF),
    onPrimaryContainer = Color(0xFF2E1065),
    secondaryContainer = Color(0xFFE9DDFF),
    onSecondaryContainer = Color(0xFF2E1065),
    background = Color(0xFFF6F3FF),
    surface = Color.White,
    surfaceVariant = Color(0xFFEDE7FB),
    onSurfaceVariant = Color(0xFF6B6485),
    outline = Color(0xFFB9AEDB),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB9A5FC),
    onPrimary = Color(0xFF1E0B4B),
    tertiary = Color(0xFFF0ABCF),
    onBackground = Color(0xFFF5F2FF),
    onSurface = Color(0xFFF5F2FF),
    outlineVariant = Color(0xFF2D2549),
    primaryContainer = Color(0xFF4C1D95),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondaryContainer = Color(0xFF3B2A66),
    onSecondaryContainer = Color(0xFFEDE9FE),
    background = Color(0xFF0C0916),
    surface = Color(0xFF171128),
    surfaceVariant = Color(0xFF2A2146),
    onSurfaceVariant = Color(0xFFB0A8CF),
    surfaceContainerLowest = Color(0xFF0C0916),
    surfaceContainerLow = Color(0xFF171128),
    surfaceContainer = Color(0xFF1B1530),
    surfaceContainerHigh = Color(0xFF1D1534),
    surfaceContainerHighest = Color(0xFF2A2146),
    outline = Color(0xFF5B4B8A),
)

/** Şu an etkin renk takımı. Durum olarak okunduğu için tema değişince ekran kendiliğinden yenilenir. */
private object ThemeState {
    var good by mutableStateOf(Color(0xFF22A04B))
    var bad by mutableStateOf(Color(0xFFD94341))
    var warn by mutableStateOf(Color(0xFFE0A100))
    var panel by mutableStateOf(Color(0xFF7C3AED))
    var panelEnd by mutableStateOf(Color(0xFF7C3AED))
    var action by mutableStateOf(Color(0xFF7C3AED))
}

val Good: Color get() = ThemeState.good
val Bad: Color get() = ThemeState.bad
val Warn: Color get() = ThemeState.warn

/** Ana düğme, açık anahtar ve seçili öğe dolgusu. */
internal val ActionColor: Color get() = ThemeState.action
internal val OnAction: Color get() = readableOn(ThemeState.action)

/** Öne çıkan kartların zemini: kart rengine temanın panel renginden hafif bir ton katılır. */
internal val HeaderBrush: Brush
    @Composable get() {
        val s = MaterialTheme.colorScheme.surface
        val k = if (s.luminance() < 0.5f) 0.26f else 0.14f
        return Brush.linearGradient(0.35f to s, 0.75f to lerp(s, ThemeState.panel, k * 0.5f), 1f to lerp(s, ThemeState.panelEnd, k))
    }

private fun readableOn(c: Color): Color = if (c.luminance() > 0.5f) Color(0xFF10151C) else Color.White

/** Yedi renkten tam bir Material renk şeması türetir; yazılar zeminde okunabilir kalır. */
private fun schemeFor(t: ThemeDef): ColorScheme {
    val bg = Color(t.bg)
    val accent = Color(t.accent)
    val dark = t.dark
    val ink = if (dark) lerp(Color.White, bg, 0.08f) else lerp(Color.Black, bg, 0.10f)
    val surface = lerp(bg, ink, if (dark) 0.06f else 0.035f)
    val variant = lerp(bg, ink, if (dark) 0.12f else 0.08f)
    val container = lerp(bg, accent, if (dark) 0.22f else 0.18f)
    val soft = lerp(ink, bg, 0.35f)
    val outline = lerp(bg, ink, if (dark) 0.28f else 0.25f)
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = accent,
        onPrimary = readableOn(accent),
        primaryContainer = container,
        onPrimaryContainer = ink,
        secondary = accent,
        onSecondary = readableOn(accent),
        secondaryContainer = container,
        onSecondaryContainer = ink,
        tertiary = lerp(accent, ink, 0.55f),
        background = bg,
        onBackground = ink,
        surface = surface,
        onSurface = ink,
        surfaceVariant = variant,
        onSurfaceVariant = soft,
        surfaceTint = Color.Transparent,
        outline = outline,
        outlineVariant = lerp(bg, ink, 0.16f),
        surfaceContainerLowest = bg,
        surfaceContainerLow = lerp(bg, ink, 0.04f),
        surfaceContainer = surface,
        surfaceContainerHigh = lerp(bg, ink, if (dark) 0.09f else 0.06f),
        surfaceContainerHighest = variant,
        error = Color(t.bad),
        onError = readableOn(Color(t.bad)),
    )
}

/**
 * [theme] null ise klasik mor tema ([darkTheme] açık/koyu seçer), değilse seçilen tema uygulanır.
 */
@Composable
fun AW1KTheme(darkTheme: Boolean, theme: ThemeDef? = null, content: @Composable () -> Unit) {
    // Yalnızca tema değişince yazılır (kompozisyon sırasında gereksiz durum yazımı olmasın).
    remember(theme, darkTheme) {
        if (theme == null) {
            ThemeState.good = if (darkTheme) Color(0xFF4ADE80) else Color(0xFF15803D)
            ThemeState.bad = if (darkTheme) Color(0xFFF98B8B) else Color(0xFFC62828)
            ThemeState.warn = if (darkTheme) Color(0xFFFBBF24) else Color(0xFFA15C07)
            ThemeState.panel = Color(0xFF7C3AED)
            ThemeState.panelEnd = Color(0xFF7C3AED)
            ThemeState.action = Color(0xFF7C3AED)
        } else {
            ThemeState.good = Color(theme.good)
            ThemeState.bad = Color(theme.bad)
            ThemeState.warn = Color(theme.warn)
            ThemeState.panel = Color(theme.panel)
            ThemeState.panelEnd = theme.panelEnd?.let { Color(it) } ?: Color(theme.panel)
            ThemeState.action = Color(theme.accent)
        }
        theme
    }
    MaterialTheme(
        colorScheme = if (theme != null) schemeFor(theme) else if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
