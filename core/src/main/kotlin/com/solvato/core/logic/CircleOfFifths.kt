// Öğren › Akorlar › "Beşliler çemberi" dersinin verisi: 12 dilim (majör ve eş minör), donanımlar ve diziler
// (solvato-ios docs/ozellikler/ogren-ritim-besliler.md). Diziler harf sırasıyla ve yarım ses kalıbıyla hesaplanır
// (Fa♯ majörde Mi♯, Sol♭ majörde Do♭). iOS karşılığı Logic/CircleOfFifths.swift; porte Staves.keyScale.
package com.solvato.core

import kotlin.math.abs

/** Harfi ve işaretiyle yazılmış nota: harf 0 = Do … 6 = Si; alter −1 bemol, +1 diyez */
data class SpelledNote(val letter: Int, val alter: Int, val octave: Int) {
    /** "Fa♯", "Si♭", "Do" */
    val name: String get() = letters[letter] + (if (alter > 0) "♯" else if (alter < 0) "♭" else "")
    /** Ekran okuyucu: "Fa diyez", "Si bemol" */
    val spoken: String get() = letters[letter] + (if (alter > 0) " diyez" else if (alter < 0) " bemol" else "")
    /** MIDI numarası (Do4 = 60) */
    val midi: Int get() = 12 * (octave + 1) + naturalSemis[letter] + alter
    /** Sentezleyicinin çaldığı ses (eş sesli diyez adıyla: Si♭ → La#) */
    val pitch: Pitch get() = Pitch(synthNames[midi % 12], midi / 12 - 1)
    /** Sol anahtarı portesindeki y (Do4 = 90, her basamak 5) */
    val trebleY: Double get() = 90.0 - 5 * (letter + 7 * (octave - 4))

    companion object {
        internal val letters = listOf("Do", "Re", "Mi", "Fa", "Sol", "La", "Si")
        internal val naturalSemis = listOf(0, 2, 4, 5, 7, 9, 11)
        internal val synthNames = listOf("Do", "Do#", "Re", "Re#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si")
    }
}

/** Bir tonun yazımı: majör ve eş minör, donanım, diziler */
data class KeySpelling(
    val major: SpelledNote,
    /** + diyez sayısı, − bemol sayısı */
    val signature: Int,
) {
    /** Eş minör: majörün altıncı basamağı, aynı oktavda (La m, Mi m…) */
    val minor: SpelledNote
        get() {
            val six = scale(major, majorSteps)[5]
            return SpelledNote(six.letter, six.alter, 4)
        }

    /** Majör dizi, 8 nota yukarı (tonik 4. oktavda) */
    val majorScale: List<SpelledNote> get() = scale(major, majorSteps)
    /** Doğal minör dizi, 8 nota yukarı */
    val minorScale: List<SpelledNote> get() = scale(minor, minorSteps)

    /** Donanımdaki işaretler sırasıyla (harf) */
    val accidentalLetters: List<Int> get() = if (signature >= 0) sharpOrder.take(signature) else flatOrder.take(-signature)

    /** Donanımdaki işaretlerin adları: ["Si♭", "Mi♭", "La♭"] */
    val accidentalNames: List<String> get() = accidentalLetters.map { SpelledNote(it, if (signature > 0) 1 else -1, 4).name }

    /** "Sol majör" */
    val majorName: String get() = "${major.name} majör"
    /** "Mi minör" */
    val minorName: String get() = "${minor.name} minör"
    /** Kart başlığı: "Sol majör · Mi minör" */
    val title: String get() = "$majorName · $minorName"

    /** "1 diyez: Fa♯", "3 bemol: Si♭ Mi♭ La♭", "Diyez ya da bemol yok" */
    val signatureText: String
        get() = if (signature == 0) "Diyez ya da bemol yok"
        else "${abs(signature)} ${if (signature > 0) "diyez" else "bemol"}: " + accidentalNames.joinToString(" ")

    /** Ekran okuyucu: "Sol majör, Mi minör, 1 diyez" */
    val spoken: String
        get() {
            val sig = if (signature == 0) "diyez ya da bemol yok" else "${abs(signature)} ${if (signature > 0) "diyez" else "bemol"}"
            return "${major.spoken} majör, ${minor.spoken} minör, $sig"
        }

    companion object {
        internal val majorSteps = listOf(0, 2, 4, 5, 7, 9, 11, 12)
        internal val minorSteps = listOf(0, 2, 3, 5, 7, 8, 10, 12)
        /** Diyezlerin ve bemollerin sırası (harf) */
        internal val sharpOrder = listOf(3, 0, 4, 1, 5, 2, 6)
        internal val flatOrder = listOf(6, 2, 5, 1, 4, 0, 3)

        internal fun scale(tonic: SpelledNote, steps: List<Int>): List<SpelledNote> = steps.mapIndexed { k, semis ->
            val raw = tonic.letter + k
            val letter = raw % 7
            val octave = tonic.octave + raw / 7
            val natural = SpelledNote(letter, 0, octave).midi
            SpelledNote(letter, tonic.midi + semis - natural, octave)
        }
    }
}

/** Çemberdeki bir dilim; Fa♯/Sol♭ diliminde iki yazım */
data class FifthsSlot(val index: Int, val keys: List<KeySpelling>) {
    /** Dış halka: "Sol", "Fa♯/Sol♭" */
    val outer: String get() = keys.joinToString("/") { it.major.name }
    /** İç halka: "Mi m", "Re♯/Mi♭ m" */
    val inner: String get() = keys.joinToString("/") { it.minor.name } + " m"
    /** Dilimin ortasının açısı (derece, saat 12'den saat yönünde) */
    val angle: Double get() = index * 30.0

    /** Diyezli taraf mavi, bemollü taraf pembe, Do/La m nötr, Fa♯/Sol♭ ikisinin arası (mor) */
    val color: PaletteColor
        get() = when (index) {
            0 -> PaletteColor.slate400
            in 1..5 -> PaletteColor.blue500
            6 -> PaletteColor.violet500
            else -> PaletteColor.pink500
        }

    /** Dilimin dolgu saydamlığı: işaret sayısıyla koyulaşır */
    val fillOpacity: Double get() = 0.10 + 0.03 * (keys.maxOfOrNull { abs(it.signature) } ?: 0)

    /** Ekran okuyucu: "Sol majör, Mi minör, 1 diyez" (iki yazımda "; " ile) */
    val spoken: String get() = keys.joinToString("; ") { it.spoken }
}

object CircleOfFifths {
    const val intro = "Saat yönünde her adım bir beşli yukarı; her adımda bir diyez eklenir. Ters yönde bir bemol."
    const val listenMajor = "Dinle"
    const val listenMinor = "Minörü dinle"
    /** Dizideki iki nota arası (sn) */
    const val noteGap = 0.45

    private fun key(letter: Int, alter: Int, sig: Int) = KeySpelling(SpelledNote(letter, alter, 4), sig)

    /** Saat 12'deki Do'dan saat yönünde: Do Sol Re La Mi Si Fa♯/Sol♭ Re♭ La♭ Mi♭ Si♭ Fa */
    val slots: List<FifthsSlot> = listOf(
        listOf(key(0, 0, 0)), listOf(key(4, 0, 1)), listOf(key(1, 0, 2)), listOf(key(5, 0, 3)), listOf(key(2, 0, 4)),
        listOf(key(6, 0, 5)), listOf(key(3, 1, 6), key(4, -1, -6)),
        listOf(key(1, -1, -5)), listOf(key(5, -1, -4)), listOf(key(2, -1, -3)), listOf(key(6, -1, -2)), listOf(key(3, 0, -1)),
    ).mapIndexed { i, k -> FifthsSlot(i, k) }

    /** Ders Do majör seçili açılır */
    const val initialSlot = 0
}
