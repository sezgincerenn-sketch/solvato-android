// Swift'in standart kitaplığındaki birkaç davranışın Kotlin karşılığı; taşınan kodun iOS'la aynı sonucu vermesi için.
// (Swift `rounded()` sıfırdan uzağa yuvarlar, Kotlin `round` çifte; Swift Double yazımı Kotlin `toString`'den farklı.)
package com.solvato.core

import java.math.BigDecimal
import kotlin.math.abs
import kotlin.math.floor

/** Swift `x.rounded()`: yarımlar sıfırdan uzağa (2.5 → 3, -2.5 → -3) */
fun swiftRound(x: Double): Double {
    if (x.isNaN() || x.isInfinite() || abs(x) >= 4503599627370496.0) return x
    val r = Math.round(abs(x)).toDouble() // Java: pozitif sayıda yarım yukarı = sıfırdan uzağa
    return if (x < 0) -r else r
}

/** Swift `Int(x.rounded())` */
fun swiftRoundInt(x: Double): Int = swiftRound(x).toInt()

/** Swift'in Double yazımı (`"\(x)"`, `String(x)`): en kısa basamaklar; 1e16 ve üstü ile 1e-4 altı üstel ("1e-05") */
fun swiftDouble(x: Double): String {
    if (x.isNaN()) return "nan"
    if (x.isInfinite()) return if (x > 0) "inf" else "-inf"
    if (x == 0.0) return if (1.0 / x < 0) "-0.0" else "0.0"
    val bd = BigDecimal(x.toString()).stripTrailingZeros()
    val a = abs(x)
    if (a >= 1e16 || a < 1e-4) {
        val digits = bd.unscaledValue().abs().toString()
        val exp = digits.length - 1 - bd.scale()
        val mant = if (digits.length == 1) digits else digits[0] + "." + digits.substring(1)
        val sign = if (x < 0) "-" else ""
        val e = if (exp < 0) "-" + (-exp).toString().padStart(2, '0') else "+" + exp.toString().padStart(2, '0')
        return "$sign${mant}e$e"
    }
    val plain = bd.toPlainString()
    return if (plain.contains('.')) plain else "$plain.0"
}

/** Swift `String.count`: kullanıcının gördüğü karakter (grafem kümesi) sayısı; "👍🏽" tek karakter */
fun graphemeCount(s: String): Int {
    val it = java.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT)
    it.setText(s)
    var n = 0
    while (it.next() != java.text.BreakIterator.DONE) n += 1
    return n
}

/** Swift `String(s.prefix(n))`: ilk n grafem kümesi */
fun graphemePrefix(s: String, n: Int): String {
    val bi = java.text.BreakIterator.getCharacterInstance(java.util.Locale.ROOT)
    bi.setText(s)
    var end = 0
    repeat(n) {
        val e = bi.next()
        if (e == java.text.BreakIterator.DONE) return s
        end = e
    }
    return s.substring(0, end)
}
