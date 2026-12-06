// Oyunlar: günün meydan okuması ve kodla arkadaşa meydan okuma. iOS karşılığı Logic/Games.swift (web src/utils/games.ts).
// Aynı tohum (seed) React'ta, iOS'ta ve burada aynı soruları aynı sırayla, aynı şıklarla üretir.
package com.solvato.core

enum class GameCategory {
    all, treble, bass, rhythm, terms, writing;

    val rawValue: String get() = name

    val label: String
        get() = when (this) {
            all -> "Karışık"
            treble -> "Sol anahtarı"
            bass -> "Fa anahtarı"
            rhythm -> "Ritim"
            terms -> "Terimler"
            writing -> "Nota yazımı"
        }

    companion object {
        fun from(raw: String?): GameCategory? = entries.firstOrNull { it.name == raw }
    }
}

data class DailyInfo(
    val date: String,
    val category: GameCategory,
    val seed: Int,
    /** "Günün meydan okuması #N" */
    val number: Int,
)

/** Günün meydan okuması kaydı (`notalik-daily`: tarih → kayıt) */
data class DailyRecord(
    val date: String,
    val correct: Int,
    val sec: Int,
    /** "🟩🟥…" */
    val marks: String,
) {
    companion object
}

/** Oyun özeti: doğru, süre (sn), işaretler */
data class GameSummary(val correct: Int, val sec: Int, val marks: String)

object Games {
    const val length = 10
    const val dailyStorageKey = "notalik-daily"
    internal val dailyOrder = listOf(
        GameCategory.all, GameCategory.treble, GameCategory.bass, GameCategory.rhythm, GameCategory.all,
        GameCategory.terms, GameCategory.writing,
    )

    /** Oyun soruları: kategori + seviye + tohum (ipucu ve süre yok) */
    fun questions(cat: GameCategory, level: Int, seed: Int, bank: List<Question> = QuestionBank.all): List<Question> {
        val r = seededRandom(seed.toUInt())
        var pool = bank.filter { QuestionBank.level(it) <= level }
        pool = when (cat) {
            GameCategory.treble, GameCategory.bass ->
                pool.filter { it.category == QuestionCategory.noteIdentification && it.clef?.rawValue == cat.rawValue }
            GameCategory.rhythm -> pool.filter { it.category == QuestionCategory.rhythm }
            GameCategory.terms -> pool.filter { it.category == QuestionCategory.musicalTerms }
            GameCategory.writing -> pool.filter { it.category == QuestionCategory.writing }
            GameCategory.all -> {
                // Karışık: yarısı nota, yarısı diğer konular
                val notes = shuffled(pool.filter { it.category == QuestionCategory.noteIdentification }, r).take(5)
                val other = shuffled(pool.filter { it.category != QuestionCategory.noteIdentification }, r).take(length - notes.size)
                notes + other
            }
        }
        // Sıralama her iki telefonda aynı olsun diye önce kimliğe göre diz
        pool = stableSorted(pool) { a, b -> a.id < b.id }
        return shuffled(pool, r).take(length).map { q ->
            if (q.category == QuestionCategory.noteIdentification || q.optionScores != null) q
            else q.copy(options = shuffled(q.options, r))
        }
    }

    /** Tarih ("2026-11-18") → kategori (7 günlük döngü), tohum (FNV-1a), numara */
    fun dailyInfo(date: String): DailyInfo {
        val p = date.split("-").mapNotNull { it.toIntOrNull() }
        val dayNo = daysFromCivil(p[0], p[1], p[2])
        var h: UInt = 2_166_136_261u
        for (u in date) h = (h xor u.code.toUInt()) * 16_777_619u // UTF-16 birimleri
        return DailyInfo(date, dailyOrder[((dayNo % 7) + 7) % 7], (h and 0xFFFFu).toInt(), dayNo - 20774)
    }

    /** 1970-01-01'den bu yana gün (Date.UTC / 86400000) */
    internal fun daysFromCivil(y0: Int, m: Int, d: Int): Int {
        val y = if (m <= 2) y0 - 1 else y0
        val era = (if (y >= 0) y else y - 399) / 400
        val yoe = y - era * 400
        val doy = (153 * (m + (if (m > 2) -3 else 9)) + 2) / 5 + d - 1
        val doe = yoe * 365 + yoe / 4 - yoe / 100 + doy
        return era * 146_097 + doe - 719_468
    }

    /** Oyun serisi: bugünden (oynanmadıysa dünden) geriye ardışık oynanan gün */
    fun dailyStreak(played: Set<String>, now: Now): Int {
        val clock = now.clock
        var d = clock.startOfDay(now.date)
        fun back(x: Date): Date = clock.date(clock.year(x), clock.month(x), clock.day(x) - 1)
        if (clock.dayKey(d) !in played) d = back(d)
        var n = 0
        while (clock.dayKey(d) in played) {
            n += 1
            d = back(d)
        }
        return n
    }

    fun summarize(results: List<Pair<Boolean, Int>>): GameSummary = GameSummary(
        results.count { it.first },
        jsRound(results.sumOf { it.second }.toDouble() / 1000),
        results.joinToString("") { if (it.first) "🟩" else "🟥" },
    )

    /** "42 sn", "1 dk 5 sn" */
    fun formatSeconds(sec: Int): String = if (sec >= 60) "${sec / 60} dk ${sec % 60} sn" else "$sec sn"

    fun newSeed(): Int = kotlin.random.Random.nextInt(0, 65536)
}
