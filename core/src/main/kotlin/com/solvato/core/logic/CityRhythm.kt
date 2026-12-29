// Öğren › Ritim › "Kelimelerle ritim" dersinin verisi: yedi şehir ve Terazi (Ceren, 27 Aralık), heceleri ve tek vuruşluk ritim kalıpları
// (solvato-ios docs/ozellikler/ogren-ritim-besliler.md). iOS karşılığı Logic/CityRhythm.swift.
package com.solvato.core

data class CityPattern(
    val city: String,
    /** Hecelere ayrılmış ad; vuruşa düşen (ilk) hece kalın yazılır */
    val syllables: List<String>,
    /** Tek vuruşluk ritim (Notation dili): q, ee, ess, sse, ssss, e.s, se., ses */
    val beat: String,
    /** Ritmin okunuşu (TalkBack): "sekizlik ve iki onaltılık" */
    val reading: String,
) {
    /** Vurgulu hece: vuruşun başına düşen hece */
    val stressed: Int get() = 0
    /** Notaların süreleri (vuruş): her hece bir nota */
    val durations: List<Double> get() = RhythmTap.parse(beat).map { it.dur }
    /** Notaların vuruş içindeki başlangıçları (0–1) */
    val starts: List<Double> get() = RhythmTap.parse(beat).map { it.at }
    /** "Tat·van" */
    val hyphenated: String get() = syllables.joinToString("·")
}

object CityRhythm {
    /** Ders tempo (dörtlük / dakika) ve kalıbın kaç kez çalındığı */
    const val bpm = 60
    const val repeats = 4

    const val intro = "Her kelime bir vuruşa sığar. Heceleri söyleyerek çal."

    val patterns: List<CityPattern> = listOf(
        CityPattern("Van", listOf("Van"), "q", "dörtlük"),
        CityPattern("Tatvan", listOf("Tat", "van"), "ee", "iki sekizlik"),
        CityPattern("Ankara", listOf("An", "ka", "ra"), "ess", "sekizlik ve iki onaltılık"),
        CityPattern("Karaman", listOf("Ka", "ra", "man"), "sse", "iki onaltılık ve sekizlik"),
        CityPattern("Gelibolu", listOf("Ge", "li", "bo", "lu"), "ssss", "dört onaltılık"),
        CityPattern("Bursa", listOf("Bur", "sa"), "e.s", "noktalı sekizlik ve onaltılık"),
        CityPattern("Sinop", listOf("Si", "nop"), "se.", "onaltılık ve noktalı sekizlik"),
        // Şehir değil; öğretmenlerin bilinen dizisi (Ankara, Karaman, Gelibolu, Terazi). Senkop: ortadaki hece uzun
        CityPattern("Terazi", listOf("Te", "ra", "zi"), "ses", "onaltılık, sekizlik ve onaltılık"),
    )

    /** Kalıbın dört kez arka arkaya yazımı (bir ölçü): "ess ess ess ess" */
    fun score(p: CityPattern): String = List(repeats) { p.beat }.joinToString(" ")
}
