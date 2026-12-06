// Çalışma › Akor kartları dersi: kart içerikleri (ad, formül, parmak numaraları, akor yapısı, örnek diziler) ve kök
// filtresi. Web study/ChordsStudy.tsx (`toDef`, `ChordsStudy`); iOS App/ChordStudyContent.swift.
package com.solvato.core

import java.util.Locale
import kotlin.math.min

class ChordCardInfo(val chord: Chord) {
    /** Türkçe kök adı (Do, Re♭…) */
    val rootTR: String = chord.name.split(" ", limit = 2)[0]
    /** Türün adı, ilk harfi büyük (Majör, Minör 7…) */
    val nameTR: String
    /** Kök sembolü (C, D♭…): kök filtresi */
    val root: String = suffix.replace(chord.symbol, "")
    val fingering: String = listOf("1 – 3 – 5", "1 – 2 – 3 – 5", "1 – 2 – 3 – 4 – 5")[min(chord.notes.size - 3, 2)]
    /** "4 + 3 yarım ses" */
    val interval: String = chord.semis.drop(1).zip(chord.semis).joinToString(" + ") { (a, b) -> "${a - b}" } + " yarım ses"
    val progressions: List<String> = Chords.progressions(chord)
    val color: RGBA = Chords.qualityColor[chord.quality]?.drop(1)?.toUIntOrNull(16)?.let { RGBA((it shl 8) or 0xFFu) }
        ?: PaletteColor.violet500.rgba
    /** Çalma için tuş adları (Re♭ → Do#) */
    val playKeys: List<String> = chord.notes.map { Chords.pcKey[it.pc] }

    init {
        val quality = if (chord.name.length > rootTR.length) chord.name.substring(rootTR.length + 1) else ""
        nameTR = quality.take(1).uppercase(Locale.forLanguageTag("tr")) + quality.drop(1)
    }

    /** Parmak numaraları (kutucuklar) */
    val fingers: List<String> get() = fingering.split("–").map { it.trim() }

    /** Tuş adı → akordaki yazımı (Re# → Mi♭) */
    val keyLabels: Map<String, String>
        get() = LinkedHashMap<String, String>().also { m -> for ((k, v) in playKeys.zip(chord.noteNames)) if (k !in m) m[k] = v }

    val intervalNames: List<String> get() = chord.semis.map { intervalName(it, chord.quality) }

    /** Şerit klavyede yanan tuşların yazıları, ekrandaki sırayla (önce beyazlar, sonra siyahlar) */
    val stripLabels: List<String>
        get() {
            val whites = listOf("Do", "Re", "Mi", "Fa", "Sol", "La", "Si").filter { it in chord.keys }
            val blacks = listOf("Do#", "Re#", "Fa#", "Sol#", "La#").filter { it in chord.keys }
            val l = keyLabels
            return (whites + blacks).map { l[it] ?: it }
        }

    companion object {
        private val suffix = Regex("(maj7|m7♭5|dim7|dim|aug|sus2|sus4|m7|m|7|9|13)$")

        /** Kökten yarım ses uzaklığına göre aralığın adı */
        fun intervalName(semi: Int, quality: String): String {
            if (semi == 9 && quality == "dim7") return "eksik 7'li"
            val names = mapOf(
                0 to "Kök", 2 to "2'li", 3 to "küçük 3'lü", 4 to "büyük 3'lü", 5 to "4'lü", 6 to "eksik 5'li", 7 to "5'li",
                8 to "artık 5'li", 9 to "6'lı", 10 to "küçük 7'li", 11 to "büyük 7'li", 14 to "9'lu", 21 to "13'lü",
            )
            return names[semi] ?: ""
        }
    }
}

object ChordStudy {
    val cards: List<ChordCardInfo> by lazy { Chords.all.map { ChordCardInfo(it) } }

    fun roots(level: Int): List<String> {
        val seen = mutableListOf<String>()
        for (c in cards) if (c.chord.level == level && c.root !in seen) seen += c.root
        return seen
    }

    /** rootFilter: null = açılış (ilk kök), "*" = Tümü */
    fun activeRoot(level: Int, rootFilter: String?): String? =
        if (rootFilter == "*") null else (rootFilter ?: roots(level).firstOrNull())

    fun filtered(level: Int, rootFilter: String?): List<ChordCardInfo> {
        val active = activeRoot(level, rootFilter)
        return cards.filter { it.chord.level == level && (active == null || it.root == active) }
    }

    /** Ekrandaki yazılar sırasıyla (altın tablo karşılaştırması için; web ChordsStudy, ders içinde seviye sabit) */
    fun texts(level: Int, rootFilter: String?): List<String> {
        val t = mutableListOf("Tümü")
        t += roots(level)
        for (c in filtered(level, rootFilter)) {
            t += listOf("${c.rootTR} ${c.nameTR}", "(${c.chord.symbol})", "Piyano Tuşları") + c.stripLabels
            t += listOf("Formül", c.interval, "Parmak") + c.fingers + "Örnek diziler için çevir →"
            t += listOf("Akor yapısı ve örnek diziler", "← geri", "Akor Yapısı")
            for ((n, iv) in c.chord.noteNames.zip(c.intervalNames)) {
                t += n
                if (iv.isNotEmpty()) t += iv
            }
            t += listOf("${c.chord.formula} · ${c.interval}", "Sık kullanılan diziler")
            for ((i, p) in c.progressions.withIndex()) t += listOf("${i + 1}", p)
            t += "Arpej Dinle"
        }
        return t
    }
}
