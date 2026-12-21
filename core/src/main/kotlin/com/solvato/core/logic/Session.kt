// Bir tur için soru seçimi (10 soru), kulak soruları ve zorlandığın notalar. iOS karşılığı Logic/Session.swift
// (web src/data/session.ts, ear.ts, src/state/weakNotes.ts). Aynı sayı dizisiyle React/iOS'la aynı soruları seçer.
package com.solvato.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

object Session {
    const val length = 10

    /** Turun soruları, şıkları karıştırılmış (web getQuestions) */
    fun questions(category: FilterCategory, settings: Settings, random: RandomSource = ::systemRandom): List<Question> {
        if (category == FilterCategory.ear) return Ear.questions(settings, random)
        return pick(category, settings, random).map { shuffleOptions(it, random) }
    }

    /** Nota sorularında şıklar nota sırasıyla durur; diğerlerinde karıştırılır (yazımda çizim, sıra sabit) */
    internal fun shuffleOptions(q: Question, r: RandomSource): Question {
        if (q.category == QuestionCategory.noteIdentification || q.optionScores != null) return q
        return q.copy(options = shuffled(q.options, r))
    }

    /** Orta/İleri'de soruların yarısı kendi seviyesinden */
    internal fun sampleWeighted(pool: List<Question>, n: Int, lv: Int, r: RandomSource): List<Question> {
        if (lv <= 1) return shuffled(pool, r).take(n)
        val cur = shuffled(pool.filter { QuestionBank.level(it) == lv }, r)
        val half = min(cur.size, (n + 1) / 2)
        val picked = cur.take(half)
        val ids = picked.map { it.id }.toSet()
        val rest = shuffled(pool.filter { it.id !in ids }, r).take(n - picked.size)
        return shuffled(picked + rest, r)
    }

    /** Web pickQuestions */
    fun pick(
        category: FilterCategory, settings: Settings, random: RandomSource = ::systemRandom,
        bank: List<Question> = QuestionBank.all,
    ): List<Question> {
        val r = random
        val lv = settings.level
        val clefOk = { q: Question ->
            category != FilterCategory.all || q.clef == null || settings.clef == ClefChoice.both ||
                q.clef.rawValue == settings.clef.rawValue
        }
        val levelOk = { q: Question -> QuestionBank.level(q) <= lv }
        val naturals = bank.filter { it.accidental == null && levelOk(it) && clefOk(it) }
        // Diyez & Bemol turunu kullanıcı kendisi seçtiyse seviyeden bağımsız
        val accidentals = bank.filter { it.accidental != null && clefOk(it) }

        // Çalışılacak notalar: nota sorularını süz, şıkları da bu notalardan kur. Sol anahtarı sorusu sol listesinden,
        // fa anahtarı sorusu fa listesinden (ogretmen-kodu-2.md); iki liste aynıysa eskisiyle aynı sonuç
        fun enabled(clef: Clef?): List<String> = settings.notes(clef).ifEmpty { allNotes }
        val treble = enabled(Clef.treble)
        val bass = enabled(Clef.bass)
        val trebleSet = treble.toSet()
        val bassSet = bass.toSet()
        fun noteSet(clef: Clef?): Set<String> = if (clef == Clef.bass) bassSet else trebleSet
        fun isLimited(clef: Clef?): Boolean = noteSet(clef).size < allNotes.size
        val limited = treble.size < allNotes.size || bass.size < allNotes.size
        fun limitNotes(qs: List<Question>): List<Question> {
            if (!limited) return qs
            return qs.filter {
                it.category != QuestionCategory.noteIdentification || (it.noteName ?: it.correctAnswer) in noteSet(it.clef)
            }
                .map { q ->
                    if (q.category != QuestionCategory.noteIdentification || !isLimited(q.clef)) return@map q
                    val others = shuffled(enabled(q.clef).filter { it != q.correctAnswer }, r).take(3)
                    q.copy(options = stableSorted(listOf(q.correctAnswer) + others) { a, b -> noteIndex(a) < noteIndex(b) })
                }
        }
        // Diyez/bemolde temel nota o anahtarın seçili notalarından biri (çok az kalırsa kısıtlama yok)
        fun limitAccidentals(qs: List<Question>): List<Question> {
            if (!limited) return qs
            val f = qs.filter { (it.noteName ?: "") in noteSet(it.clef) }
            return if (f.size >= 6) f else qs
        }

        if (category == FilterCategory.accidentals) return shuffled(limitAccidentals(accidentals), r).take(length)

        var pool = when (category) {
            FilterCategory.treble -> naturals.filter { it.category == QuestionCategory.noteIdentification && it.clef == Clef.treble }
            FilterCategory.bass -> naturals.filter { it.category == QuestionCategory.noteIdentification && it.clef == Clef.bass }
            FilterCategory.rhythm -> naturals.filter { it.category == QuestionCategory.rhythm }
            FilterCategory.terms -> naturals.filter { it.category == QuestionCategory.musicalTerms }
            FilterCategory.writing -> bank.filter { it.category == QuestionCategory.writing && levelOk(it) }
            else -> naturals
        }
        pool = limitNotes(pool)

        // Öğretmen konu seçtiyse karışık tur yalnızca o konulardan (en az 5 soru kalırsa)
        if (category == FilterCategory.all && !TeacherCode.allTopics(settings.topics)) {
            val topicOf = { q: Question ->
                if (q.category == QuestionCategory.noteIdentification) q.clef?.rawValue ?: ""
                else if (q.category == QuestionCategory.musicalTerms) "terms" else q.category.rawValue
            }
            val picked = pool.filter { topicOf(it) in settings.topics }
            if (picked.size >= 5) pool = picked
        }

        // Karışık turda Orta seviyeden itibaren 3 diyez/bemol sorusu
        if (category == FilterCategory.all && lv >= 2 && !limited) {
            val picked = shuffled(limitAccidentals(accidentals), r).take(3)
            val rest = sampleWeighted(pool, length - picked.size, lv, r)
            return shuffled(picked + rest, r)
        }
        return sampleWeighted(pool, length, lv, r)
    }

    /** Zayıf notalar turu: seçilen nota konumlarından en çok 10 soru */
    fun weakQuestions(keys: List<String>, random: RandomSource = ::systemRandom, bank: List<Question> = QuestionBank.all): List<Question> {
        val set = keys.toSet()
        val pool = bank.filter { q -> q.noteKey?.let { it in set } ?: false }
        return shuffled(pool, random).take(length)
    }

    internal fun noteIndex(n: String): Int = allNotes.indexOf(n)
}

// Kulak soruları
object Ear {
    internal const val round = 10
    internal const val idBase = 900_000
    internal val chromatic = listOf("Do", "Do#", "Re", "Re#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si")
    internal val chordTypes = listOf("Majör", "Minör", "Eksik", "Artık")
    internal val chordSteps: Map<String, Pair<Int, Int>> = mapOf("Majör" to (4 to 7), "Minör" to (3 to 7), "Eksik" to (3 to 6), "Artık" to (4 to 8))
    internal val chordFeel: Map<String, String> = mapOf(
        "Majör" to "Majör parlak ve neşeli duyulur.",
        "Minör" to "Minör daha hüzünlü, karanlık duyulur.",
        "Eksik" to "Eksik akor gergin duyulur, sanki bir yere çözülmek ister.",
        "Artık" to "Artık akor belirsiz, havada asılı gibi duyulur.",
    )
    /** Kök → [majör, minör, eksik, artık] doğru yazılışı (web'deki sırayla) */
    internal val roots = listOf("Do", "Re", "Mi", "Fa", "Sol", "La")
    internal val spelling: Map<String, List<String>> = mapOf(
        "Do" to listOf("Do–Mi–Sol", "Do–Mi♭–Sol", "Do–Mi♭–Sol♭", "Do–Mi–Sol♯"),
        "Re" to listOf("Re–Fa♯–La", "Re–Fa–La", "Re–Fa–La♭", "Re–Fa♯–La♯"),
        "Mi" to listOf("Mi–Sol♯–Si", "Mi–Sol–Si", "Mi–Sol–Si♭", "Mi–Sol♯–Si♯"),
        "Fa" to listOf("Fa–La–Do", "Fa–La♭–Do", "Fa–La♭–Do♭", "Fa–La–Do♯"),
        "Sol" to listOf("Sol–Si–Re", "Sol–Si♭–Re", "Sol–Si♭–Re♭", "Sol–Si–Re♯"),
        "La" to listOf("La–Do♯–Mi", "La–Do–Mi", "La–Do–Mi♭", "La–Do♯–Mi♯"),
    )

    internal fun pitch(s: Int) = Pitch(chromatic[s % 12], 4 + s / 12)

    internal fun noteQuestion(id: Int, target: String, pool: List<String>, level: Int, r: RandomSource): Question {
        val n = 4
        // Havuz 4'ten azsa eksik şıklar diğer notalardan tamamlanır
        var distractors = pool.filter { it != target }
        if (distractors.size < n - 1) {
            val extra = shuffled(allNotes.filter { it != target && it !in pool }, r)
            distractors = (distractors + extra).take(max(n - 1, distractors.size))
        }
        distractors = if (level >= 3) {
            // İleri: şıklar hedefin komşularından
            val i = Session.noteIndex(target)
            stableSorted(distractors) { a, b -> abs(Session.noteIndex(a) - i) < abs(Session.noteIndex(b) - i) }
        } else {
            shuffled(distractors, r)
        }
        val options = shuffled(listOf(target) + distractors.take(n - 1), r)
        val step = Session.noteIndex(target)
        return Question(
            id = id, category = QuestionCategory.ear, questionText = "Önce Do çalınıyor, sonra bir nota. İkinci nota hangisi?",
            options = options, correctAnswer = target,
            explanation = if (step == 0) "İki kez aynı nota çalındı: Do."
            else "İkinci nota $target idi: Do'dan $step basamak yukarıda (${allNotes.take(step + 1).joinToString("–")}).",
            ear = EarPrompt.Note(Pitch("Do", 4), Pitch(target, 4)),
        )
    }

    internal fun chordQuestion(id: Int, root: String, type: String): Question {
        val s = chromatic.indexOf(root)
        val (third, fifth) = chordSteps[type]!!
        return Question(
            id = id, category = QuestionCategory.ear, questionText = "Bu akorun türü ne?", options = chordTypes,
            correctAnswer = type,
            explanation = "$root ${type.lowercase(java.util.Locale.ROOT)} çalındı (${spelling[root]!![chordTypes.indexOf(type)]}). ${chordFeel[type]!!}",
            ear = EarPrompt.Chord(listOf(s, s + third, s + fifth).map { pitch(it) }),
        )
    }

    /** Tur: Başlangıç 6 nota + 4 akor, Orta/İleri 5 + 5 */
    fun questions(settings: Settings, random: RandomSource = ::systemRandom): List<Question> {
        val s = settings
        val r = random
        val level = s.level
        // Başlangıçta Do–Sol; öğretmenin seçtiği notalarla kesişir, en az 3 nota kalır
        val base = if (level <= 1) allNotes.take(5) else allNotes
        var pool = base.filter { it in s.notes }
        if (pool.size < 3) pool = if (s.notes.size >= 3) s.notes else base
        val noteCount = if (level <= 1) 6 else 5
        val qs = mutableListOf<Question>()
        var last = ""
        for (i in 0 until noteCount) {
            val choices = pool.filter { it != last }
            val t = choices[floor(r() * choices.size).toInt()]
            last = t
            qs.add(noteQuestion(idBase + i, t, pool, level, r))
        }
        for (i in noteCount until round) {
            // Başlangıç: yalnız majör/minör çalınır. Orta/İleri: dört tür, majör/minör biraz daha sık
            val types = if (level <= 1) listOf("Majör", "Minör") else listOf("Majör", "Majör", "Minör", "Minör", "Eksik", "Artık")
            val type = types[floor(r() * types.size).toInt()]
            val root = roots[floor(r() * roots.size).toInt()]
            qs.add(chordQuestion(idBase + i, root, type))
        }
        return shuffled(qs, r)
    }
}

// Zorlandığın notalar
data class WeakNote(
    val key: String,
    /** Oktavlı ad: "Fa4" */
    val note: String,
    val clef: Clef,
    val pct: Int,
    val total: Int,
    val noteY: Int,
    val ledgerLines: List<Int>,
    val accidental: Accidental?,
)

object WeakNotes {
    private val octave = Regex("""\(([A-G])[♯♭]?(\d)\)""")

    /** En az 3 kez sorulmuş, %70'in altında bilinen konumlar; en kötüden iyiye */
    fun list(stats: AppStats, limit: Int = 6, bank: List<Question> = QuestionBank.all): List<WeakNote> {
        val items = stats.noteStats.entries
            .filter { (_, v) -> v.total >= 3 && v.correct.toDouble() / v.total < 0.7 }
            .map { (key, v) ->
                val parts = key.split(":")
                val clef = parts[0]
                val y = if (parts.size > 1) parts[1] else ""
                val acc = if (parts.size > 2) parts[2] else ""
                val sample = bank.firstOrNull {
                    it.clef?.rawValue == clef && it.noteY?.toString() == y && (it.accidental?.rawValue ?: "") == acc
                }
                val name = sample?.correctAnswer ?: "?"
                var note = name
                if (sample != null) octave.find(sample.explanation)?.let { m -> note = name + m.groupValues[2] }
                WeakNote(
                    key, note, if (clef == "bass") Clef.bass else Clef.treble,
                    jsRound(v.correct.toDouble() / v.total * 100), v.total,
                    y.toIntOrNull() ?: 0, sample?.ledgerLines ?: emptyList(), sample?.accidental,
                )
            }
        return stableSorted(items) { a, b -> a.pct < b.pct }.take(limit)
    }
}
