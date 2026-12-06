// Akor motoru: akorları kök + türden üretir, doğru yazımla (Do# minör = Do# Mi Sol#), porte konumu ve piyano tuşlarıyla.
// Akor turu: 10 soru, üç tür (porteden tanı, tuşlardan bul, akoru bas). iOS karşılığı Logic/Chords.swift.
// Seviyeler: 1 Başlangıç doğal köklü majör/minör · 2 Orta ara seslerin majör/minörleri · 3 İleri 7'liler ·
// 4 Uzman dim, aug, m7♭5, dim7, sus2, sus4, 9'lu, 13'lü (yalnız Çalışma'da)
package com.solvato.core

import kotlin.math.min

data class ChordNote(
    /** 0…6 (Do…Si) */
    val letter: Int,
    /** −2…2 (♭♭ … ##) */
    val acc: Int,
    val octave: Int,
    /** Perde sınıfı 0…11 */
    val pc: Int,
) {
    /** Sol anahtarında porte konumu: Do4 = y 90, her harf adımı 5 birim yukarı (web staffY) */
    val staffY: Int get() = 90 - (octave * 7 + letter - 28) * 5
    /** "Do#", "Mi♭" */
    val name: String get() = Chords.trLetters[letter] + (Chords.accText[acc] ?: "")
}

data class Chord(
    /** "C#min" */
    val id: String,
    val level: Int,
    /** "C#" */
    val root: String,
    /** "min", "maj7", "7" … */
    val quality: String,
    /** "Do# minör" */
    val name: String,
    /** "C#m" */
    val symbol: String,
    /** "Do# minör (C#m)" */
    val label: String,
    val notes: List<ChordNote>,
    val noteNames: List<String>,
    val pcs: List<Int>,
    /** Kökten yarım ses uzaklıkları */
    val semis: List<Int>,
    val rootPc: Int,
    /** Piyano tuşları (oktavsız, siyahlar diyez adıyla) */
    val keys: List<String>,
    val formula: String,
)

enum class ChordQuestionType {
    /** Portede yazılı akoru tanı (AKOR TANIMA) */
    staff,
    /** Klavyede basılı akoru tanı (TUŞLARDAN BUL) */
    keys,
    /** Adı verilen akoru klavyede bas (AKORU BAS) */
    build;

    val rawValue: String get() = name
}

data class ChordQuestion(val chord: Chord, val type: ChordQuestionType, val options: List<Chord>)

object Chords {
    val levelLabels = mapOf(1 to "Başlangıç", 2 to "Orta", 3 to "İleri", 4 to "Uzman")
    internal val letters = listOf("C", "D", "E", "F", "G", "A", "B")
    internal val letterPc = listOf(0, 2, 4, 5, 7, 9, 11)
    internal val trLetters = listOf("Do", "Re", "Mi", "Fa", "Sol", "La", "Si")
    /** Piyano tuş adları (siyah tuşlar diyez adıyla) */
    val pcKey = listOf("Do", "Do#", "Re", "Re#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si")
    internal val accText = mapOf(-2 to "♭♭", -1 to "♭", 0 to "", 1 to "#", 2 to "##")

    internal data class Quality(val key: String, val tr: String, val sym: String, val semis: List<Int>, val steps: List<Int>, val formula: String)

    internal val qualities = listOf(
        Quality("maj", "majör", "", listOf(0, 4, 7), listOf(0, 2, 4), "Kök + büyük üçlü (4 yarım ses) + küçük üçlü (3 yarım ses)"),
        Quality("min", "minör", "m", listOf(0, 3, 7), listOf(0, 2, 4), "Kök + küçük üçlü (3 yarım ses) + büyük üçlü (4 yarım ses)"),
        Quality("maj7", "majör 7", "maj7", listOf(0, 4, 7, 11), listOf(0, 2, 4, 6), "Majör akor + büyük yedili (kökten 11 yarım ses)"),
        Quality("7", "dominant 7", "7", listOf(0, 4, 7, 10), listOf(0, 2, 4, 6), "Majör akor + küçük yedili (kökten 10 yarım ses)"),
        Quality("m7", "minör 7", "m7", listOf(0, 3, 7, 10), listOf(0, 2, 4, 6), "Minör akor + küçük yedili (kökten 10 yarım ses)"),
        Quality("dim", "eksik", "dim", listOf(0, 3, 6), listOf(0, 2, 4), "İki küçük üçlü üst üste (3 + 3 yarım ses)"),
        Quality("aug", "artık", "aug", listOf(0, 4, 8), listOf(0, 2, 4), "İki büyük üçlü üst üste (4 + 4 yarım ses)"),
        Quality("m7b5", "yarı eksik", "m7♭5", listOf(0, 3, 6, 10), listOf(0, 2, 4, 6), "Eksik akor + küçük yedili (kökten 10 yarım ses)"),
        Quality("dim7", "eksik 7", "dim7", listOf(0, 3, 6, 9), listOf(0, 2, 4, 6), "Dört küçük üçlü: her ses bir öncekinden 3 yarım ses yukarıda"),
        Quality("sus2", "sus2", "sus2", listOf(0, 2, 7), listOf(0, 1, 4), "Üçlü yerine ikili: kök + 2 yarım ses + 5 yarım ses"),
        Quality("sus4", "sus4", "sus4", listOf(0, 5, 7), listOf(0, 3, 4), "Üçlü yerine dörtlü: kök + 5 yarım ses + 2 yarım ses"),
        Quality("9", "9'lu", "9", listOf(0, 4, 7, 10, 14), listOf(0, 2, 4, 6, 8), "Dominant 7 + büyük dokuzlu (kökün bir oktav üstündeki ikili)"),
        Quality("13", "13'lü", "13", listOf(0, 4, 10, 21), listOf(0, 2, 6, 12), "Kök, üçlü, küçük yedili ve on üçlü (altılı); piyanoda genelde beşli ve dokuzlu atlanır"),
    )

    /** Akor türünün rengi (Çalışma › Akorlar); web QUALITY_COLOR */
    val qualityColor: Map<String, String> = mapOf(
        "maj" to "#8B5CF6", "min" to "#F87171", "maj7" to "#60A5FA", "7" to "#F59E0B", "m7" to "#34D399", "dim" to "#FB923C",
        "aug" to "#EC4899", "m7b5" to "#A78BFA", "dim7" to "#F97316", "sus2" to "#22D3EE", "sus4" to "#2DD4BF", "9" to "#FBBF24",
        "13" to "#C084FC",
    )

    internal fun spell(letterIdx: Int, acc: Int, q: Quality, octave: Int): List<ChordNote> {
        val rootPc = (letterPc[letterIdx] + acc + 12) % 12
        return q.semis.mapIndexed { i, semi ->
            val stepAbs = letterIdx + q.steps[i]
            val l = stepAbs % 7
            val targetAbs = letterPc[letterIdx] + acc + semi
            val natAbs = letterPc[l] + 12 * (stepAbs / 7)
            var a = targetAbs - natAbs
            while (a > 6) a -= 12
            while (a < -6) a += 12
            ChordNote(l, a, octave + stepAbs / 7, (rootPc + semi) % 12)
        }
    }

    internal fun make(root: String, qKey: String, level: Int): Chord {
        val q = qualities.first { it.key == qKey }
        val first = root.take(1)
        val letterIdx = letters.indexOf(first)
        val acc = if (root.contains("#")) 1 else if (root.contains("b")) -1 else 0
        // Porteye sığsın: yüksek köklerde bir oktav aşağıdan başla
        val octave = if (letterIdx >= 4 && q.semis.last() > 12) 3 else 4
        val notes = spell(letterIdx, acc, q, octave)
        val accMark = if (acc == 1) "#" else if (acc == -1) "♭" else ""
        val name = "${trLetters[letterIdx]}$accMark ${q.tr}"
        val symbol = first + accMark + q.sym
        val pcs = notes.map { it.pc }
        return Chord(
            id = root + qKey, level = level, root = root, quality = qKey, name = name, symbol = symbol,
            label = "$name ($symbol)", notes = notes, noteNames = notes.map { it.name }, pcs = pcs, semis = q.semis,
            rootPc = notes[0].pc, keys = pcs.distinct().map { pcKey[it] }, formula = q.formula,
        )
    }

    /** 94 akor, web ALL_CHORDS sırasıyla */
    val all: List<Chord> by lazy {
        val naturals = letters
        val groups: List<Triple<List<String>, String, Int>> = listOf(
            Triple(naturals, "maj", 1), Triple(naturals, "min", 1),
            Triple(listOf("Db", "Eb", "F#", "Ab", "Bb"), "maj", 2), Triple(listOf("C#", "Eb", "F#", "G#", "Bb"), "min", 2),
            Triple(listOf("C", "D", "E", "F", "G", "A", "Bb", "Eb"), "maj7", 3), Triple(listOf("C", "D", "E", "F", "G", "A", "B", "Bb"), "7", 3),
            Triple(listOf("C", "D", "E", "F", "G", "A", "B"), "m7", 3),
            Triple(listOf("C", "D", "E", "F#", "G", "A", "B"), "dim", 4), Triple(listOf("C", "D", "E", "F", "G", "A"), "aug", 4),
            Triple(listOf("C", "D", "E", "F#", "G", "A", "B"), "m7b5", 4), Triple(listOf("C", "D", "E", "G", "A", "B"), "dim7", 4),
            Triple(listOf("C", "D", "E", "F", "G", "A"), "sus2", 4), Triple(listOf("C", "D", "E", "F", "G", "A"), "sus4", 4),
            Triple(listOf("C", "D", "F", "G", "A"), "9", 4), Triple(listOf("C", "D", "F", "G"), "13", 4),
        )
        groups.flatMap { (roots, q, lv) -> roots.map { make(it, q, lv) } }
    }

    fun upTo(level: Int): List<Chord> = all.filter { it.level <= level }

    /** Aynı tuş kümesine sahip farklı adlı akorlar (C6 / Am7 gibi) birbirinin yanlış şıkkı olmaz */
    fun samePcs(a: Chord, b: Chord): Boolean = a.pcs.toSet() == b.pcs.toSet()

    // Klavye (Do3–Si4, iki oktav; kök 3. oktavda)
    internal const val keyboardLow = 48

    /** Klavyede yanacak tuşlar: "Do3", "Mi3", "Sol3" */
    fun litKeys(c: Chord): Set<String> = c.semis.map { semi ->
        val abs = keyboardLow + c.rootPc + semi
        "${pcKey[abs % 12]}${abs / 12 - 1}"
    }.toSet()

    /** Akor iki oktavlık klavyeye sığıyor mu (sığmazsa "Tuşlardan bul" yerine porte sorulur) */
    fun fitsKeyboard(c: Chord): Boolean = c.rootPc + c.semis.max() <= 23

    /** "Akoru bas" cevabı: seçilen tuş adları (oktavsız) akorun tuşlarıyla aynı küme mi */
    fun isCorrectBuild(selected: Set<String>, c: Chord): Boolean = selected.sorted() == c.keys.sorted()

    // Örnek diziler (Çalışma › Akorlar)
    internal val sharpSym = listOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")
    internal val flatSym = listOf("C", "D♭", "D", "E♭", "E", "F", "G♭", "G", "A♭", "A", "B♭", "B")

    internal fun symAt(c: Chord, semi: Int): String {
        val flat = c.root.contains("b") || c.root == "F" || (c.quality == "min" && c.root in listOf("D", "G", "C", "F"))
        return (if (flat) flatSym else sharpSym)[(c.rootPc + semi + 12) % 12]
    }

    fun progressions(c: Chord): List<String> {
        fun r(s: Int, suf: String = "") = symAt(c, s) + suf
        return when (c.quality) {
            "maj" -> listOf("${r(0)} – ${r(7)} – ${r(9, "m")} – ${r(5)}", "${r(0)} – ${r(5)} – ${r(7)} – ${r(0)}")
            "min" -> listOf("${r(0, "m")} – ${r(8)} – ${r(3)} – ${r(10)}", "${r(0, "m")} – ${r(5, "m")} – ${r(7)} – ${r(0, "m")}")
            "maj7" -> listOf("${r(0, "maj7")} – ${r(9, "m7")} – ${r(2, "m7")} – ${r(7, "7")}")
            "7" -> listOf("${r(0, "7")} → ${r(5)}  (dominant çözülür)", "${r(-5, "m7")} – ${r(0, "7")} – ${r(5, "maj7")}")
            "m7" -> listOf("${r(0, "m7")} – ${r(5, "7")} – ${r(10, "maj7")}  (ii–V–I)")
            "dim" -> listOf("${r(0, "dim")} → ${r(1)}  (yarım ses yukarı çözülür)")
            "m7b5" -> listOf("${r(0, "m7♭5")} – ${r(5, "7")} – ${r(10, "m")}  (minör ii–V–i)")
            "sus4" -> listOf("${r(0, "sus4")} → ${r(0)}  (dörtlü üçlüye iner)")
            "sus2" -> listOf("${r(0, "sus2")} → ${r(0)}")
            else -> emptyList()
        }
    }

    // Akor turu
    /** Yanlış şıklar: biri aynı kökün başka türü, diğerleri aynı türün başka kökleri */
    fun distractors(c: Chord, pool: List<Chord>, random: RandomSource): List<Chord> {
        val ok = { x: Chord -> x.id != c.id && !samePcs(x, c) }
        val sameRoot = shuffled(pool.filter { ok(it) && it.root == c.root }, random)
        val sameQual = shuffled(pool.filter { ok(it) && it.quality == c.quality }, random)
        val any = shuffled(pool.filter(ok), random)
        val picks = mutableListOf<Chord>()
        for (x in sameRoot.take(1) + sameQual + any) {
            if (picks.size >= 3) break
            if (picks.none { it.id == x.id || samePcs(it, x) }) picks.add(x)
        }
        return picks
    }

    /** 10 soru; seviye = soru seviyesi (en çok İleri). Yeni seviye ile önceki seviyeler yarı yarıya. */
    fun roundQuestions(level: Int, random: RandomSource = ::systemRandom): List<ChordQuestion> {
        val r = random
        val session = 10
        val pool = upTo(level)
        val current = shuffled(pool.filter { it.level == level }, r)
        val earlier = shuffled(pool.filter { it.level < level }, r)
        val nCur = if (earlier.isEmpty()) min(session, current.size) else min(5, current.size)
        var picked = current.take(nCur) + earlier.take(session - nCur)
        if (picked.size < session) picked = (picked + shuffled(pool, r)).take(session)
        val kinds = listOf(ChordQuestionType.staff, ChordQuestionType.keys, ChordQuestionType.build)
        val types = shuffled((0 until session).map { kinds[it % 3] }, r)
        val distractorPool = if (level == 1) upTo(1) else pool
        return shuffled(picked, r).mapIndexed { i, chord ->
            ChordQuestion(
                chord, if (types[i] == ChordQuestionType.keys && !fitsKeyboard(chord)) ChordQuestionType.staff else types[i],
                shuffled(listOf(chord) + distractors(chord, distractorPool, r), r),
            )
        }
    }
}
