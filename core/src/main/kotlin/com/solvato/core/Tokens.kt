// Tasarım sisteminin renk dışındaki değerleri: rol renkleri, konu renkleri, gradyan, köşe, boşluk, yazı, gölge, hareket.
// iOS karşılığı SolvatoCore/Tokens.swift; değerler birebir aynı (TokensTests doğrular). Ekranlar ham sayı değil bunları
// kullanır.
package com.solvato.core

/** Rol renkleri (web: brand) */
object Brand {
    val primary = PaletteColor.violet600
    val primaryHover = PaletteColor.violet700
    val accent = PaletteColor.violet500
    /** Logodaki sarı tuş */
    val highlight = PaletteColor.amber400
    val success = PaletteColor.green500
    val danger = PaletteColor.red500
    val warning = PaletteColor.amber500
    /** Mor düğme üstündeki yazı (iki temada aynı; web: colors.onPrimary) */
    val onPrimary = PaletteColor.violet100
}

/**
 * Her konunun tek rengi: ana sayfa kartı, soru etiketi ve ilerleme çubuğu aynı rengi kullanır.
 * base: dolgu/kenar/ikon · light: çubuk gradyanının açık ucu · text: yazı (temaya duyarlı)
 */
enum class CategoryColor(val base: PaletteColor, val light: PaletteColor, val text: ThemeColor) {
    treble(PaletteColor.blue500, PaletteColor.blue400, ThemeColor.blueText),
    bass(PaletteColor.indigo500, PaletteColor.indigo400, ThemeColor.indigoText),
    accidentals(PaletteColor.pink500, PaletteColor.pink400, ThemeColor.pinkText),
    rhythm(PaletteColor.cyan500, PaletteColor.cyan400, ThemeColor.cyanText),
    writing(PaletteColor.teal500, PaletteColor.teal400, ThemeColor.tealText),
    terms(PaletteColor.amber500, PaletteColor.amber300, ThemeColor.amberText),
    chords(PaletteColor.violet500, PaletteColor.violet400, ThemeColor.violetText),
    games(PaletteColor.green500, PaletteColor.green400, ThemeColor.greenText),
    ear(PaletteColor.lime500, PaletteColor.lime300, ThemeColor.limeText);

    val rawValue: String get() = name

    companion object {
        fun from(raw: String): CategoryColor? = entries.firstOrNull { it.name == raw }
    }
}

/** 135° doğrusal gradyanlar (web: gradient). Konu çubuğu ise 90°: CategoryColor.base → CategoryColor.light. */
enum class BrandGradient(val stops: Pair<PaletteColor, PaletteColor>) {
    primary(PaletteColor.violet600 to PaletteColor.violet800),
    primaryFlat(PaletteColor.violet600 to PaletteColor.violet700),
    success(PaletteColor.green600 to PaletteColor.green700),
    warning(PaletteColor.amber500 to PaletteColor.amber600),
    danger(PaletteColor.red500 to PaletteColor.red600);

    val rawValue: String get() = name
}

/** Köşe yuvarlaklığı: xs ince çubuklar, sm küçük öğe, md düğme/şık, mdPlus satır kartı, lg kart, xl büyük kart, pill hap. */
object Radius {
    const val xs: Double = 4.0
    const val sm: Double = 8.0
    const val md: Double = 12.0
    const val mdPlus: Double = 16.0
    const val lg: Double = 20.0
    const val xl: Double = 24.0
    const val pill: Double = 999.0
}

/** 4'ün katları (sN = N × 4), ara basamaklar s0_5 2, s1_5 6, s2_5 10, s3_5 14 ve s7, s9 (3 Aralık tasarım düzeni). */
object Space {
    const val s0: Double = 0.0
    const val s0_5: Double = 2.0
    const val s1: Double = 4.0
    const val s1_5: Double = 6.0
    const val s2: Double = 8.0
    const val s2_5: Double = 10.0
    const val s3: Double = 12.0
    const val s3_5: Double = 14.0
    const val s4: Double = 16.0
    const val s5: Double = 20.0
    const val s6: Double = 24.0
    const val s7: Double = 28.0
    const val s8: Double = 32.0
    const val s9: Double = 36.0
    const val s10: Double = 40.0
    const val s12: Double = 48.0
}

/** 12 etiket · 14 gövde/alt yazı · 16 ana metin · 20 alt başlık · 24 başlık · 32 büyük sayı */
object FontSize {
    const val xs: Double = 12.0
    const val sm: Double = 14.0
    const val md: Double = 16.0
    const val lg: Double = 20.0
    const val xl: Double = 24.0
    const val xxl: Double = 32.0
    /** Gezinme çubuğu ölçüleri (gezinme-cubugu.md): küçük başlık ve sekme ekranlarının büyük başlığı */
    const val barTitle: Double = 17.0
    const val largeTitle: Double = 34.0
}

/** Yazı kalınlığı (CSS sayısı). Uygulama katmanı her birini Outfit / JetBrains Mono dosyasına eşler. */
enum class FontWeight(val rawValue: Int) {
    regular(400), medium(500), semibold(600), bold(700), heavy(800)
}

/** Harf aralığı, yazı boyutunun katı olarak (CSS em): tight başlıklar, label büyük harf etiketler. */
object Tracking {
    const val tight: Double = -0.03
    const val label: Double = 0.08
}

/** Gölge: dikey kayma, bulanıklık (CSS blur yarıçapı) ve renk. */
data class BoxShadow(val y: Double, val blur: Double, val color: RGBA) {
    companion object {
        val none = BoxShadow(0.0, 0.0, RGBA(0u))
        val card = BoxShadow(4.0, 16.0, PaletteColor.black.rgba.opacity(0.18))
        val raised = BoxShadow(8.0, 28.0, PaletteColor.black.rgba.opacity(0.28))

        /** Renkli parıltı: öne çıkan düğme ve rozetler (web: shadow.glow(hex, strength)) */
        fun glow(color: PaletteColor, strength: Double = 0.38) = BoxShadow(8.0, 28.0, color.rgba.opacity(strength))
    }
}

/** Geçiş süreleri (saniye) ve eğrileri */
object Motion {
    const val fast: Double = 0.120
    const val base: Double = 0.220
    const val slow: Double = 0.380
    val ease = Curve(0.2, 0.8, 0.2, 1.0)
    val spring = Curve(0.34, 1.56, 0.64, 1.0)
}

/** Dokunma hedefi en az 44 (Apple HIG / WCAG 2.5.5); Android'de dp */
object Touch {
    const val min: Double = 44.0
}

/** Düzen ölçüleri */
object Metrics {
    /** Tablette okunur içerik genişliği (web: ui/TabletColumn varsayılanı) */
    const val tabletColumn: Double = 680.0
    /** Öğren ve ders ekranlarının tablet genişliği (iOS AppRoot TabletColumn 820) */
    const val studyColumn: Double = 820.0
    /** Pencere kartının en geniş hali (çıkış onayı; iOS UI/Shell ExitConfirm) */
    const val dialogWidth: Double = 320.0
    /** Tablette uygulamanın en geniş hali, içerik ortada (iOS AppRoot, G-03) */
    const val appMaxWidth: Double = 1100.0
}
