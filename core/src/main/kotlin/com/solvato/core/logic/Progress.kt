// Tur sonu kuralları: XP, seri, günlük hedef, kutlama, seviye atlama, konu kaydı, yıldız rekoru.
// iOS karşılığı Logic/Progress.swift (web src/state/stats.ts ve App.tsx `handleComplete` / `handleSpecialComplete`).
package com.solvato.core

/** Tur türleri (web FilterCategory) */
enum class FilterCategory {
    all, treble, bass, rhythm, terms, accidentals, writing, ear;

    val rawValue: String get() = name

    /** Kısa adlar (Son turlar listesi, kartlar); web ROUND_LABELS */
    val roundLabel: String
        get() = when (this) {
            all -> "Karışık"
            treble -> "Sol Anahtarı"
            bass -> "Fa Anahtarı"
            accidentals -> "Diyez & Bemol"
            rhythm -> "Ritim"
            writing -> "Nota Yazımı"
            terms -> "Müzik Terimleri"
            ear -> "Kulak"
        }

    companion object {
        fun from(raw: String?): FilterCategory? = entries.firstOrNull { it.name == raw }
    }
}

/** Soru bankası dışındaki turlar */
enum class SpecialRound {
    chords, rhythmtap;

    val rawValue: String get() = name
}

/** Bir sorunun sonucu (web SessionResult) */
data class SessionResult(
    val questionId: Int,
    val category: QuestionCategory,
    val clef: Clef? = null,
    val correct: Boolean,
    val timeMs: Int,
    val hasLedger: Boolean? = null,
    val noteY: Int? = null,
    val accidental: Accidental? = null,
) {
    /** Sorudan sonuç (QuizSession'daki gibi) */
    constructor(question: Question, correct: Boolean, timeMs: Int) : this(
        question.id, question.category, question.clef, correct, timeMs,
        (question.ledgerLines?.size ?: 0) > 0, question.noteY, question.accidental,
    )

    /** Haftalık rapordaki konu (web topicOf) */
    val topic: String
        get() = when (category) {
            QuestionCategory.noteIdentification ->
                if (accidental != null) "accidentals" else if (clef == Clef.bass) "bass" else "treble"
            QuestionCategory.musicalTerms -> "terms"
            else -> category.rawValue // rhythm | writing | ear
        }
}

data class Celebration(
    var rankUp: RankUp? = null,
    var goalDone: Boolean = false,
    var streak: Int? = null,
    /** Açılan seviyenin adı ("Orta") */
    var unlocked: String? = null,
) {
    data class RankUp(val rank: Int, val label: String, val nextLabel: String?)
}

/** Tarih ve saat dilimi: kuralların "bugün"ü. Uygulamada `Now()`, testlerde sabit. */
data class Now(val date: Date = Date.now(), val clock: DayClock = DayClock()) {
    val ms: Long get() = epochMs(date)
    val todayKey: String get() = clock.dayKey(date)
    val todayString: String get() = clock.dateString(date)
    /** Web: new Date(Date.now() - 86400000).toDateString() (yaz saatinde de 24 saat; bilerek korunuyor) */
    val yesterdayString: String get() = clock.dateString(date.minusSeconds(86400))
}

/** Tur kaydı: ad, doğru, toplam, süre (sn) */
data class RoundInput(val label: String, val correct: Int, val total: Int, val sec: Int?)

/** Konu sayısı: konu, doğru, toplam */
data class TopicItem(val topic: String, val correct: Int, val total: Int)

data class RoundOutcome(
    val stats: AppStats,
    val points: Int,
    val stars: Int,
    /** Konunun önceki en iyi yıldızı; oyun, hata tekrarı ve zayıf notalarda null (yazılmaz) */
    val previousBest: Int?,
    val celebration: Celebration?,
)

object Progress {
    const val levelNeed = 50
    const val levelAcc = 0.8

    /** Gösterilen seri: son seri günü bugün ya da dün değilse 0 */
    fun currentStreak(s: AppStats, now: Now): Int {
        if (s.lastPlayDate.isEmpty()) return 0
        return if (s.lastPlayDate == now.todayString || s.lastPlayDate == now.yesterdayString) s.streak else 0
    }

    /** Tur sonrası ortak güncelleme: XP, tur sayısı, günlük kayıt, son turlar, seri (yalnız hedef tamamlanınca) */
    fun apply(prev: AppStats, points: Int, questionCount: Int = 0, round: RoundInput?, dailyGoal: Int, now: Now): AppStats {
        val next = prev.copy()
        next.dailyAccuracy = prev.dailyAccuracy?.copy() ?: OrderedMap()
        val k = now.todayKey
        if (round != null) {
            val rec = RoundRecord(now.ms, round.label, round.correct, round.total, round.sec)
            next.history = (listOf(rec) + (prev.history ?: emptyList())).take(AppStats.historyMax)
            val d = next.dailyAccuracy!![k] ?: Tally.zero
            next.dailyAccuracy!![k] = d.adding(round.correct, round.total)
        }
        next.totalPoints += points
        next.totalSessions += 1
        next.dailyLog[k] = (next.dailyLog[k] ?: 0) + 1
        next.dailyQuestions[k] = (next.dailyQuestions[k] ?: 0) + questionCount
        val today = now.todayString
        if (next.dailyQuestions[k]!! >= dailyGoal && next.lastPlayDate != today) {
            next.streak = if (next.lastPlayDate == now.yesterdayString) next.streak + 1 else 1
            next.lastPlayDate = today
        }
        return next
    }

    /** Tur öncesi ve sonrası karşılaştırması: yeni ünvan, hedef tamamlandı, seri arttı */
    fun detectCelebration(prev: AppStats, next: AppStats, dailyGoal: Int, now: Now): Celebration? {
        val data = Celebration()
        val before = Ranks.from(prev.totalPoints)
        val after = Ranks.from(next.totalPoints)
        if (after.rank > before.rank) data.rankUp = Celebration.RankUp(after.rank, after.label, after.nextLabel)
        val k = now.todayKey
        if ((prev.dailyQuestions[k] ?: 0) < dailyGoal && (next.dailyQuestions[k] ?: 0) >= dailyGoal) data.goalDone = true
        if (next.lastPlayDate != prev.lastPlayDate) data.streak = next.streak
        return if (data.rankUp != null || data.goalDone || (data.streak ?: 0) != 0) data else null
    }

    /** Seviye atlama: bu seviyede ≥50 soru ve ≥%80 doğru → üst seviye. Açılan seviyenin adını döner. */
    fun recordLevelProgress(settings: Settings, count: Int, correct: Int): String? {
        if (settings.level >= 3 || count == 0) return null
        val n = settings.levelProgress.n + count
        val c = settings.levelProgress.c + correct
        if (n >= levelNeed && c.toDouble() / n >= levelAcc) {
            settings.level += 1
            settings.levelProgress = LevelProgress(0, 0)
            return QuestionLevel.label(settings.level)
        }
        // Eski denemeler sonsuza dek ağırlık taşımasın: son ~50 soruya bak
        val k = if (n > levelNeed) levelNeed.toDouble() / n else 1.0
        settings.levelProgress = LevelProgress(jsRound(n * k), jsRound(c * k))
        return null
    }

    /** Bugünün konu sayılarına ekler; 60 günden eski günleri siler */
    fun recordTopics(s: AppStats, items: List<TopicItem>, now: Now) {
        val k = now.todayKey
        val all = s.dailyTopics?.mapValues { it.copy() } ?: OrderedMap()
        val day = all[k]?.copy() ?: OrderedMap()
        for (it in items) day[it.topic] = (day[it.topic] ?: Tally.zero).adding(it.correct, it.total)
        all[k] = day
        val cutoff = now.clock.dayKey(now.date.minusSeconds(AppStats.topicDays.toLong() * 86400))
        for (d in all.keys) if (d < cutoff) all[d] = null
        s.dailyTopics = all
    }

    /** Konunun en iyi yıldızını günceller; önceki en iyiyi döner. İlk tur 0 yıldız olsa da kaydedilir. */
    fun recordStars(s: AppStats, key: String, stars: Int): Int {
        val had = s.bestStars?.get(key)
        if (had == null || stars > had) {
            val b = s.bestStars?.copy() ?: OrderedMap()
            b[key] = stars
            s.bestStars = b
        }
        return had ?: 0
    }

    /** Soru turu bitti (web handleComplete). `label`: "Zayıf notalar" / "Hataların tekrarı"; `game`: oyun turu. */
    fun completeQuiz(
        stats: AppStats, settings: Settings, results: List<SessionResult>, category: FilterCategory,
        label: String? = null, game: GameCategory? = null, now: Now,
    ): RoundOutcome {
        val correct = results.count { it.correct }
        val points = correct * 10
        val name = game?.let { "Oyun · ${it.label}" } ?: label ?: category.roundLabel
        val secMs = results.sumOf { it.timeMs }
        val next = apply(
            stats, points, results.size, RoundInput(name, correct, results.size, jsRound(secMs.toDouble() / 1000)),
            settings.dailyGoal, now,
        )
        for (r in results) {
            if (r.category != QuestionCategory.noteIdentification) continue
            val y = r.noteY ?: continue
            val key = NoteKey.make(r.clef?.rawValue ?: "undefined", y, r.accidental)
            next.noteStats[key] = (next.noteStats[key] ?: Tally.zero).adding(r.correct)
        }
        val acc = next.categoryAccuracy.copy()
        for (r in results) {
            when (r.category) {
                QuestionCategory.noteIdentification -> {
                    val ledger = r.hasLedger ?: false
                    if (r.clef == Clef.treble) {
                        acc.treble = acc.treble.adding(r.correct)
                        if (ledger) acc.trebleLedger = acc.trebleLedger.adding(r.correct)
                    } else if (r.clef == Clef.bass) {
                        acc.bass = acc.bass.adding(r.correct)
                        if (ledger) acc.bassLedger = acc.bassLedger.adding(r.correct)
                    }
                }
                QuestionCategory.ear -> acc.ear = acc.ear.adding(r.correct)
                QuestionCategory.writing -> acc.writing = acc.writing.adding(r.correct)
                QuestionCategory.rhythm -> acc.rhythm = acc.rhythm.adding(r.correct)
                QuestionCategory.musicalTerms -> acc.terms = acc.terms.adding(r.correct)
            }
        }
        next.categoryAccuracy = acc
        // Yıldız: yalnızca normal konu turlarında (oyun, hata tekrarı, zayıf notalar sayılmaz)
        val stars = Stars.forRound(correct, results.size)
        val best = if (game == null && label == null) recordStars(next, category.rawValue, stars) else null
        recordTopics(next, results.map { TopicItem(it.topic, if (it.correct) 1 else 0, 1) }, now)
        var cel = detectCelebration(stats, next, settings.dailyGoal, now)
        recordLevelProgress(settings, results.size, correct)?.let { unlocked ->
            cel = (cel ?: Celebration()).also { it.unlocked = unlocked }
        }
        return RoundOutcome(next, points, stars, best, cel)
    }

    /** Akor turu ya da Ritmi Tut bitti (web handleSpecialComplete). Akor doğruluğu "chords"a, Ritmi Tut "rhythm"a. */
    fun completeSpecial(stats: AppStats, settings: Settings, kind: SpecialRound, answers: List<Boolean>, now: Now): RoundOutcome {
        val correct = answers.count { it }
        val total = answers.size
        val points = correct * 10
        val topic = if (kind == SpecialRound.chords) "chords" else "rhythm"
        val next = apply(
            stats, points, total, RoundInput(if (kind == SpecialRound.chords) "Akorlar" else "Ritmi Tut", correct, total, null),
            settings.dailyGoal, now,
        )
        next.categoryAccuracy = next.categoryAccuracy.copy().also { it[topic] = it[topic].adding(correct, total) }
        recordTopics(next, listOf(TopicItem(topic, correct, total)), now)
        val stars = Stars.forRound(correct, total)
        val best = recordStars(next, kind.rawValue, stars)
        val cel = detectCelebration(stats, next, settings.dailyGoal, now)
        return RoundOutcome(next, points, stars, best, cel)
    }
}
