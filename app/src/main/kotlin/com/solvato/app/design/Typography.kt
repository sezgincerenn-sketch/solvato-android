// Yazı tipleri (iOS Design/Typography.swift): arayüz Outfit, sayılar ve kodlar JetBrains Mono, müzik terimleri
// Liberation Serif italik. Boyutlar web'deki px ile aynı (Compose'da sp). `ui` / `mono` / `term` telefonun yazı boyutu
// ayarıyla büyür ya da küçülür; sınır `AppTypeSize` (uygulama en çok 1,35×, tur ekranları 1,235×; iOS xxxLarge / xxLarge).
// Klavye, halka, rozet, porte gibi büyümemesi gereken yerler `…Fixed` kullanır.
package com.solvato.app.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight as ComposeWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.solvato.app.R
import com.solvato.core.FontWeight

object Fonts {
    val outfit = FontFamily(
        Font(R.font.outfit_400regular, ComposeWeight.W400),
        Font(R.font.outfit_500medium, ComposeWeight.W500),
        Font(R.font.outfit_600semibold, ComposeWeight.W600),
        Font(R.font.outfit_700bold, ComposeWeight.W700),
        Font(R.font.outfit_800extrabold, ComposeWeight.W800),
    )
    val mono = FontFamily(
        Font(R.font.jetbrainsmono_400regular, ComposeWeight.W400),
        Font(R.font.jetbrainsmono_500medium, ComposeWeight.W500),
        Font(R.font.jetbrainsmono_600semibold, ComposeWeight.W600),
        Font(R.font.jetbrainsmono_700bold, ComposeWeight.W700),
        Font(R.font.jetbrainsmono_800extrabold, ComposeWeight.W800),
    )
    /**
     * Müzik terimi: Liberation Serif italik. iOS'taki Times New Roman Android'de yok; Liberation Serif onun açık
     * lisanslı, aynı ölçülü karşılığı (lisansı hukuk-android.json). Porte çizimindeki dik tempo yazısı için dik
     * kesimler de var.
     */
    val serif = FontFamily(
        Font(R.font.liberationserif_regular, ComposeWeight.W400, FontStyle.Normal),
        Font(R.font.liberationserif_bold, ComposeWeight.W700, FontStyle.Normal),
        Font(R.font.liberationserif_italic, ComposeWeight.W400, FontStyle.Italic),
        Font(R.font.liberationserif_bolditalic, ComposeWeight.W700, FontStyle.Italic),
    )
}

val FontWeight.compose: ComposeWeight get() = ComposeWeight(rawValue)

/** Yazı boyutu sınırları: iOS Dinamik Yazı'nın xSmall…xxxLarge (uygulama) ve …xxLarge (tur ekranları) oranları */
object AppTypeSize {
    const val min = 0.82f
    const val app = 1.35f
    const val round = 1.235f
}

/** İçerideki yazı boyutu ölçeğini sınırlar (kökte `app`, tur ekranlarında `round`) */
@Composable
fun TypeSizeLimit(max: Float, content: @Composable () -> Unit) {
    val d = LocalDensity.current
    val scale = d.fontScale.coerceIn(AppTypeSize.min, max)
    CompositionLocalProvider(LocalDensity provides Density(d.density, scale), content = content)
}

private fun style(family: FontFamily, size: TextUnit, weight: FontWeight, italic: Boolean = false) = TextStyle(
    fontFamily = family,
    fontSize = size,
    fontWeight = weight.compose,
    fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None),
)

/** Arayüz yazısı (Outfit), yazı boyutu ayarıyla ölçeklenir. Örnek: AppText.ui(FontSize.md, FontWeight.bold) */
object AppText {
    fun ui(size: Double, weight: FontWeight = FontWeight.regular) = style(Fonts.outfit, size.sp, weight)
    fun mono(size: Double, weight: FontWeight = FontWeight.regular) = style(Fonts.mono, size.sp, weight)
    fun term(size: Double, weight: FontWeight = FontWeight.regular) = style(Fonts.serif, size.sp, weight, italic = true)

    /** Büyümeyen arayüz yazısı: klavye tuş adları, halka içindeki sayılar, açılış, logo, çizim içindeki yazılar */
    @Composable @ReadOnlyComposable
    fun uiFixed(size: Double, weight: FontWeight = FontWeight.regular) = style(Fonts.outfit, fixed(size), weight)

    @Composable @ReadOnlyComposable
    fun monoFixed(size: Double, weight: FontWeight = FontWeight.regular) = style(Fonts.mono, fixed(size), weight)

    @Composable @ReadOnlyComposable
    fun termFixed(size: Double, weight: FontWeight = FontWeight.regular) = style(Fonts.serif, fixed(size), weight, italic = true)

    /** dp ile aynı boy: yazı ölçeği bölünür */
    @Composable @ReadOnlyComposable
    private fun fixed(size: Double): TextUnit = (size / LocalDensity.current.fontScale).sp
}

/** Harf aralığı, yazı boyutunun katı (web: letter-spacing em) */
fun TextStyle.tracking(em: Double): TextStyle = copy(letterSpacing = em.em)

/** CSS line-height: satır kutusu `multiple × boyut` */
fun TextStyle.lineHeight(multiple: Double): TextStyle = copy(lineHeight = multiple.em)
