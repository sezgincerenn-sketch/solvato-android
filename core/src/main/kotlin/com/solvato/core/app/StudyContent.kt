// Çalışma sekmesinin ders listesi, arama kuralı ve terim tablosu. Web study/lessons.tsx, StudyScreen.tsx,
// TermsStudy.tsx (TERMS_REF); iOS App/StudyContent.swift.
package com.solvato.core

import java.text.Normalizer
import java.util.Locale

data class Term(val symbol: String, val name: String, val meaning: String)

data class TermGroup(val group: String, val color: PaletteColor, val items: List<Term>) {
    /** Ders listesindeki alt yazı: ilk üç terimin adı, küçük harfle (web `toLowerCase`) */
    val sample: String get() = items.take(3).joinToString(", ") { it.name.lowercase(Locale.ROOT) } + "…"
}

object Terms {
    private fun t(s: String, n: String, m: String) = Term(s, n, m)

    val groups: List<TermGroup> = listOf(
        TermGroup(
            "Dinamikler", PaletteColor.red500,
            listOf(
                t("ppp", "pianississimo", "Neredeyse duyulmaz"),
                t("pp", "pianissimo", "Çok hafif"),
                t("p", "piano", "Hafif"),
                t("mp", "mezzo piano", "Orta hafif"),
                t("mf", "mezzo forte", "Orta güçlü"),
                t("f", "forte", "Güçlü"),
                t("ff", "fortissimo", "Çok güçlü"),
                t("fff", "forte fortissimo", "En güçlü"),
                t("sfz", "sforzando", "Ani kuvvetli vurgu"),
            ),
        ),
        TermGroup(
            "Tempo", PaletteColor.blue500,
            listOf(
                t("Largo", "largo", "Çok yavaş ve geniş (♩≈50)"),
                t("Lento", "lento", "Yavaş (♩≈55)"),
                t("Adagio", "adagio", "Yavaş ve ifadeli (♩≈70)"),
                t("Andante", "andante", "Yürüyüş hızında (♩≈90)"),
                t("Moderato", "moderato", "Orta hızda (♩≈115)"),
                t("Allegretto", "allegretto", "Biraz hızlı (♩≈115)"),
                t("Allegro", "allegro", "Hızlı ve canlı (♩≈140)"),
                t("Vivace", "vivace", "Canlı ve hareketli (♩≈165)"),
                t("Presto", "presto", "Çok hızlı (♩≈185)"),
            ),
        ),
        TermGroup(
            "Değişim işaretleri", PaletteColor.cyan500,
            listOf(
                t("cresc.", "crescendo", "Giderek kuvvetlen"),
                t("dim.", "diminuendo", "Giderek hafifle"),
                t("rit.", "ritardando", "Giderek yavaşla"),
                t("accel.", "accelerando", "Giderek hızlan"),
                t("a tempo", "a tempo", "Önceki tempoya dön"),
            ),
        ),
        TermGroup(
            "Artikülasyon", PaletteColor.green500,
            listOf(
                t("legato", "legato", "Düzgün ve bağlı"),
                t("staccato", "staccato", "Kısa ve kesik"),
                t("tenuto", "tenuto", "Tam değerinde tut"),
                t("marcato", "marcato", "Belirgin ve vurgulu"),
            ),
        ),
        TermGroup(
            "İfade", PaletteColor.amber500,
            listOf(
                t("cantabile", "cantabile", "Şarkı söyler gibi"),
                t("dolce", "dolce", "Tatlı ve nazik"),
                t("espressivo", "espressivo", "İfadeli"),
            ),
        ),
        TermGroup(
            "Yapısal İşaretler", PaletteColor.violet400,
            listOf(
                t("D.C.", "Da Capo", "Başa dön"),
                t("Fine", "Fine", "Son/bitiş"),
                t("Coda", "Coda", "Bitiş bölümü"),
                t("Fermata", "Fermata", "İstediğin kadar uzat"),
                t(":‖", "Tekrar İşareti", "Belirtilen bölümü tekrarla"),
            ),
        ),
    )
}

/** Çalışma kartlarında nota adlarının renkleri (web study/shared.tsx NOTE_COLORS) */
object NoteColors {
    val byName = mapOf(
        "Do" to PaletteColor.red400, "Re" to PaletteColor.orange400, "Mi" to PaletteColor.amber400, "Fa" to PaletteColor.lime400,
        "Sol" to PaletteColor.green400, "La" to PaletteColor.blue400, "Si" to PaletteColor.violet400,
    )
}

enum class LessonSection(val rawValue: String) {
    notes("Notalar"), rhythm("Ritim"), chords("Akorlar"), terms("Terimler"),
}

data class Lesson(
    val id: String,
    val section: LessonSection,
    val title: String,
    val sub: String,
    val icon: IconName,
    val color: PaletteColor,
)

data class LessonGroup(val section: LessonSection, val items: List<Lesson>)

object Lessons {
    /** Akor kartları seviyelerinin açıklaması (web ChordsStudy LEVEL_HELP) */
    val levelHelp = mapOf(
        1 to "Doğal notaların majör ve minör akorları.",
        2 to "Ara seslerin (diyez/bemol) majör ve minörleri.",
        3 to "7'li akorlar: majör 7, dominant 7, minör 7.",
        4 to "dim, aug, m7♭5, dim7, sus2, sus4, 9'lu, 13'lü. İleri armoni ve caz için.",
    )

    val all: List<Lesson> by lazy {
        val l = mutableListOf(
            Lesson("notes-treble", LessonSection.notes, "Sol anahtarı notaları", "Portedeki yeri, piyanodaki tuşu", IconName.note, CategoryColor.treble.base),
            Lesson("notes-bass", LessonSection.notes, "Fa anahtarı notaları", "Sol el notaları, portede ve piyanoda", IconName.note, CategoryColor.bass.base),
            Lesson("mnemonic-treble", LessonSection.notes, "Kolay hatırla: Sol anahtarı", "Misafir Sola Silgiyi Reçele Fırlattı", IconName.bookmark, CategoryColor.treble.base),
            Lesson("mnemonic-bass", LessonSection.notes, "Kolay hatırla: Fa anahtarı", "Solucan Simit, Reçel, Fasulye, Lahana yedi", IconName.bookmark, CategoryColor.bass.base),
            Lesson("accidentals", LessonSection.notes, "Diyez ve bemol", "Siyah tuşlar, ♯ ve ♭ sırası", IconName.piano, CategoryColor.accidentals.base),
            Lesson("rhythm-values", LessonSection.rhythm, "Nota değerleri", "Birlik, ikilik, dörtlük… kaç vuruş?", IconName.waves, CategoryColor.rhythm.base),
            Lesson("rhythm-rests", LessonSection.rhythm, "Sus işaretleri", "Her notanın aynı süren bir susu var", IconName.waves, CategoryColor.rhythm.base),
            Lesson("rhythm-dotted", LessonSection.rhythm, "Noktalı notalar", "Nokta, notaya yarısı kadar süre ekler", IconName.waves, CategoryColor.rhythm.base),
            Lesson("rhythm-cities", LessonSection.rhythm, "Kelimelerle ritim", "Van, Tatvan, Ankara… heceyle ritim", IconName.waves, CategoryColor.rhythm.base),
            Lesson("chords-build", LessonSection.chords, "Majör ve minör nasıl kurulur", "Yarım ses sayarak akor formülleri", IconName.piano, CategoryColor.chords.base),
        )
        for (lv in 1..4) {
            l += Lesson(
                "chords-$lv", LessonSection.chords, "Akor kartları: ${Chords.levelLabels.getValue(lv)}", levelHelp.getValue(lv), IconName.piano,
                CategoryColor.chords.base,
            )
        }
        l += Lesson("chords-fifths", LessonSection.chords, "Beşliler çemberi", "Tonların sırası, diyez ve bemolleri", IconName.target, CategoryColor.chords.base)
        for (g in Terms.groups) {
            l += Lesson("terms-${g.group}", LessonSection.terms, g.group, g.sample, IconName.type, CategoryColor.terms.base)
        }
        l
    }

    fun byId(id: String): Lesson? = all.firstOrNull { it.id == id }

    /** Türkçe büyük/küçük harf ve aksan farkı aramayı bozmasın: "fa anahtari" → "Fa anahtarı" (web `norm`) */
    fun norm(s: String): String {
        val lower = Normalizer.normalize(s.lowercase(Locale.forLanguageTag("tr")), Normalizer.Form.NFD)
        val sb = StringBuilder()
        lower.codePoints().forEach { if (it !in 0x300..0x36F) sb.appendCodePoint(it) }
        return sb.toString().replace("ı", "i")
    }

    /** Aramaya uyan dersler, bölüm sırasıyla; boş bölümler çıkar */
    fun groups(query: String): List<LessonGroup> {
        val q = norm(query.trim())
        return LessonSection.entries.mapNotNull { sec ->
            val items = all.filter { it.section == sec && (q.isEmpty() || norm("${it.title} ${it.sub} ${it.section.rawValue}").contains(q)) }
            if (items.isEmpty()) null else LessonGroup(sec, items)
        }
    }

    fun emptyText(query: String): String = "“${query.trim()}” için konu bulunamadı. Başka bir kelime dene."
}
