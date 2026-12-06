// Altın tablo yardımcıları: Fixtures/altin/*.json (iOS ile ortak, scripts/ortak-dosyalar.py eşitler) okunur, React'ın
// verdiği sonuçla Kotlin'in sonucu karşılaştırılır. Fark çıkarsa ilk farklı yolu söyler. iOS: Tests/Golden.swift.
package com.solvato.core

import java.time.ZoneId

object Golden {
    fun text(path: String): String =
        (Golden::class.java.getResourceAsStream("/Fixtures/$path") ?: error("$path yok")).use { String(it.readBytes(), Charsets.UTF_8) }

    fun load(name: String): JSON = JSON.parse(text("altin/$name.json"))
    fun fixture(name: String): JSON = JSON.parse(text("$name.json"))

    /** Yalnız native'de olan, React'ın yazmadığı üst düzey alanlar (toplam çalışma süresi) */
    private val nativeOnly = setOf("studySeconds")

    /** İki JSON arasındaki ilk fark (anahtar sırasına bakmaz); yoksa null */
    fun diff(a: JSON, b: JSON, path: String = "$"): String? {
        if (a is JSON.Obj && b is JSON.Obj) {
            for (k in (a.value.keys + b.value.keys).toSet().sortedWith(::compareStrings)) {
                if (path == "$" && k in nativeOnly && b.value[k] == null) continue
                val xv = a.value[k] ?: return "$path.$k: Kotlin'de yok"
                val yv = b.value[k] ?: return "$path.$k: React'ta yok"
                diff(xv, yv, "$path.$k")?.let { return it }
            }
            return null
        }
        if (a is JSON.Arr && b is JSON.Arr) {
            if (a.value.size != b.value.size) return "$path: uzunluk ${a.value.size} ≠ ${b.value.size}"
            for ((i, p) in a.value.zip(b.value).withIndex()) diff(p.first, p.second, "$path[$i]")?.let { return it }
            return null
        }
        return if (a.sameValue(b)) null else "$path: ${a.serialized} ≠ ${b.serialized}"
    }

    fun clock(tz: String) = DayClock(ZoneId.of(tz))
    fun now(ms: Long, tz: String) = Now(dateFromMs(ms), clock(tz))
}

val JSON.strings: List<String> get() = array?.mapNotNull { it.string } ?: emptyList()
val JSON.ints: List<Int> get() = array?.mapNotNull { it.int } ?: emptyList()
