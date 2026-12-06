// Çekirdekteki renk değerlerini Compose renklerine çevirir (iOS Design/Theme.swift). Temaya duyarlı renkler (ThemeColor)
// açık temanın seçili olup olmadığına göre değişir; kökteki SolvatoTheme hangi temanın seçildiğini belirler (Sistem /
// Koyu / Açık). Gölge ve CSS açılı gradyan da burada.
package com.solvato.app.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.unit.dp
import com.solvato.core.Appearance
import com.solvato.core.BoxShadow
import com.solvato.core.BrandGradient
import com.solvato.core.CategoryColor
import com.solvato.core.PaletteColor
import com.solvato.core.RGBA
import com.solvato.core.ThemeColor
import com.solvato.core.ThemeMode
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

val RGBA.color: Color get() = Color(argb)

val PaletteColor.color: Color get() = rgba.color

/** Saydam versiyon (web: alpha(palette.x, a)) */
fun PaletteColor.opacity(a: Double): Color = rgba.opacity(a).color

/** Açık tema mı koyu tema mı (SolvatoTheme verir) */
val LocalAppearance = staticCompositionLocalOf { Appearance.dark }

/** Seçili temadaki değer */
val ThemeColor.color: Color
    @Composable @ReadOnlyComposable get() = rgba(LocalAppearance.current).color

fun ThemeMode.appearance(systemDark: Boolean): Appearance =
    resolve(if (systemDark) Appearance.dark else Appearance.light)

/** Kök: tema tercihi (Sistem → telefonun ayarı) */
@Composable
fun SolvatoTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val appearance = mode.appearance(isSystemInDarkTheme())
    CompositionLocalProvider(LocalAppearance provides appearance, content = content)
}

/**
 * CSS `linear-gradient(<açı>deg, a, b)` ile aynı çizim: gradyan çizgisi kutunun boyuna göre hesaplanır, köşeler tam %0
 * ve %100'e denk gelir.
 */
fun cssLinearGradient(size: Size, colors: List<Color>, angle: Double = 135.0): Brush {
    val w = max(size.width.toDouble(), 1.0)
    val h = max(size.height.toDouble(), 1.0)
    val rad = Math.toRadians(angle)
    val dx = sin(rad)
    val dy = -cos(rad)
    val half = (abs(w * dx) + abs(h * dy)) / 2
    return Brush.linearGradient(
        colors,
        start = Offset((w / 2 - dx * half).toFloat(), (h / 2 - dy * half).toFloat()),
        end = Offset((w / 2 + dx * half).toFloat(), (h / 2 + dy * half).toFloat()),
    )
}

val BrandGradient.colors: List<Color> get() = listOf(stops.first.color, stops.second.color)

/** Kutuyu CSS gradyanıyla boyar (şekle kırpılmış) */
fun Modifier.cssGradient(colors: List<Color>, shape: Shape, angle: Double = 135.0): Modifier = drawBehind {
    val outline = shape.createOutline(size, layoutDirection, this)
    drawOutline(outline, cssLinearGradient(size, colors, angle))
}

fun Modifier.cssGradient(g: BrandGradient, shape: Shape): Modifier = cssGradient(g.colors, shape)

/** Konu ilerleme çubuğu dolgusu (web: categoryBar, 90°) */
val CategoryColor.barColors: List<Color> get() = listOf(base.color, light.color)

/**
 * Tasarım sistemi gölgesi (web: shadow.card / raised / glow). CSS bulanıklığı Android gölge yüksekliğine yaklaşık
 * çevrilir; renk gölgenin rengi (API 28+; eskilerde sistem gölgesi).
 */
fun Modifier.boxShadow(style: BoxShadow, shape: Shape): Modifier =
    if (style.blur <= 0.0) this
    else shadow(
        elevation = (style.blur / 2).dp,
        shape = shape,
        clip = false,
        ambientColor = style.color.color,
        spotColor = style.color.color,
    )
