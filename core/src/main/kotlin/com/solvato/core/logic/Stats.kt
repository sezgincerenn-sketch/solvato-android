// İstatistikler (XP, seri, günlük hedef, doğruluk, son turlar). iOS karşılığı Logic/Stats.swift (web src/types.ts
// `AppStats`, src/state/stats.ts). Depolama anahtarı ve JSON biçimi aynı (`notausta_stats_v1`); sözlükler ekleme
// sırasını korur. Swift'te değer tipi olduğundan Kotlin'de `copy()` derin kopya verir.
package com.solvato.core

data class Tally(val correct: Int = 0, val total: Int = 0) {
    internal fun adding(ok: Boolean) = Tally(correct + (if (ok) 1 else 0), total + 1)
    internal fun adding(correct: Int, total: Int) = Tally(this.correct + correct, this.total + total)
    /** Doğruluk yüzdesi `round(doğru / toplam × 100)`; hiç çözülmediyse null (Ana sayfa yüzde halkası) */
    val percent: Int? get() = if (total > 0) jsRound(correct.toDouble() / total * 100) else null

    companion object {
        val zero = Tally()
    }
}

data class CategoryAccuracy(
    var treble: Tally = Tally.zero,
    var bass: Tally = Tally.zero,
    var trebleLedger: Tally = Tally.zero,
    var bassLedger: Tally = Tally.zero,
    var rhythm: Tally = Tally.zero,
    var terms: Tally = Tally.zero,
    var chords: Tally = Tally.zero,
    var writing: Tally = Tally.zero,
    var ear: Tally = Tally.zero,
) {
    operator fun get(key: String): Tally = when (key) {
        "treble" -> treble
        "bass" -> bass
        "trebleLedger" -> trebleLedger
        "bassLedger" -> bassLedger
        "rhythm" -> rhythm
        "terms" -> terms
        "chords" -> chords
        "writing" -> writing
        else -> ear
    }

    operator fun set(key: String, v: Tally) {
        when (key) {
            "treble" -> treble = v
            "bass" -> bass = v
            "trebleLedger" -> trebleLedger = v
            "bassLedger" -> bassLedger = v
            "rhythm" -> rhythm = v
            "terms" -> terms = v
            "chords" -> chords = v
            "writing" -> writing = v
            else -> ear = v
        }
    }

    companion object {
        val keys = listOf("treble", "bass", "trebleLedger", "bassLedger", "rhythm", "terms", "chords", "writing", "ear")
    }
}

/** Tamamlanan bir tur (İlerleme › Son turlar) */
data class RoundRecord(
    /** Bitiş zamanı (ms) */
    val at: Long,
    /** Ekranda görünen ad: "Sol Anahtarı", "Akorlar", "Oyun · Ritim" */
    val label: String,
    val correct: Int,
    val total: Int,
    /** Toplam cevap süresi (sn); akor turunda yok */
    val sec: Int? = null,
)

class AppStats {
    var streak = 0
    var totalPoints = 0
    var totalSessions = 0
    /** Seri sayılan son gün, JS toDateString biçiminde ("Wed Nov 18 2026") */
    var lastPlayDate = ""
    /** Gün (YYYY-MM-DD) → tamamlanan tur */
    var dailyLog = OrderedMap<Int>()
    /** Gün → çözülen soru (günlük hedef) */
    var dailyQuestions = OrderedMap<Int>()
    /** Nota konumu ('treble:70') → doğruluk */
    var noteStats = OrderedMap<Tally>()
    var categoryAccuracy = CategoryAccuracy()
    /** Son turlar, en yenisi başta (en çok 100) */
    var history: List<RoundRecord>? = null
    /** Gün → doğruluk */
    var dailyAccuracy: OrderedMap<Tally>? = null
    /** Konu → en iyi tur yıldızı (0–3) */
    var bestStars: OrderedMap<Int>? = null
    /** Gün → konu → doğruluk (son 60 gün) */
    var dailyTopics: OrderedMap<OrderedMap<Tally>>? = null
    /** Toplam çalışma süresi (sn); eski kayıtta yoksa son turların süreleriyle başlar */
    var studySeconds = 0
    /** Gün → çalışma süresi (sn); İlerleme'de Bu hafta / Bu ay süresi */
    var dailyStudy: OrderedMap<Int>? = null

    /** Derin kopya (Swift struct ataması gibi) */
    fun copy(): AppStats = AppStats().also { c ->
        c.streak = streak
        c.totalPoints = totalPoints
        c.totalSessions = totalSessions
        c.lastPlayDate = lastPlayDate
        c.dailyLog = dailyLog.copy()
        c.dailyQuestions = dailyQuestions.copy()
        c.noteStats = noteStats.copy()
        c.categoryAccuracy = categoryAccuracy.copy()
        c.history = history?.toList()
        c.dailyAccuracy = dailyAccuracy?.copy()
        c.bestStars = bestStars?.copy()
        c.dailyTopics = dailyTopics?.mapValues { it.copy() }
        c.studySeconds = studySeconds
        c.dailyStudy = dailyStudy?.copy()
    }

    private fun fields(): List<Any?> = listOf(
        streak, totalPoints, totalSessions, lastPlayDate, dailyLog, dailyQuestions, noteStats, categoryAccuracy, history,
        dailyAccuracy, bestStars, dailyTopics, studySeconds, dailyStudy,
    )
    override fun equals(other: Any?) = other is AppStats && fields() == other.fields()
    override fun hashCode() = fields().hashCode()
    override fun toString() = json.serialized

    val json: JSON
        get() {
            fun tally(t: Tally): JSON = JSON.obj("correct" to JSON.of(t.correct), "total" to JSON.of(t.total))
            fun ints(m: OrderedMap<Int>): JSON = JSON.Obj(m.mapValues { JSON.of(it) })
            fun tallies(m: OrderedMap<Tally>): JSON = JSON.Obj(m.mapValues { tally(it) })
            val o = OrderedMap<JSON>()
            o["streak"] = JSON.of(streak)
            o["totalPoints"] = JSON.of(totalPoints)
            o["totalSessions"] = JSON.of(totalSessions)
            o["lastPlayDate"] = JSON.of(lastPlayDate)
            o["dailyLog"] = ints(dailyLog)
            o["dailyQuestions"] = ints(dailyQuestions)
            o["noteStats"] = tallies(noteStats)
            o["categoryAccuracy"] = JSON.Obj(OrderedMap(CategoryAccuracy.keys.map { it to tally(categoryAccuracy[it]) }))
            dailyAccuracy?.let { o["dailyAccuracy"] = tallies(it) }
            history?.let { h ->
                o["history"] = JSON.Arr(
                    h.map { r ->
                        val x = OrderedMap<JSON>()
                        x["label"] = JSON.of(r.label)
                        x["correct"] = JSON.of(r.correct)
                        x["total"] = JSON.of(r.total)
                        r.sec?.let { x["sec"] = JSON.of(it) }
                        x["at"] = JSON.of(r.at)
                        JSON.Obj(x)
                    },
                )
            }
            bestStars?.let { o["bestStars"] = ints(it) }
            dailyTopics?.let { o["dailyTopics"] = JSON.Obj(it.mapValues { t -> tallies(t) }) }
            o["studySeconds"] = JSON.of(studySeconds)
            dailyStudy?.let { o["dailyStudy"] = ints(it) }
            return JSON.Obj(o)
        }

    companion object {
        const val storageKey = "notausta_stats_v1"
        internal const val historyMax = 100
        internal const val topicDays = 60

        /** Eski kayıt için başlangıç: son turların kayıtlı süreleri toplamı */
        internal fun seedStudySeconds(history: List<RoundRecord>?): Int = (history ?: emptyList()).sumOf { it.sec ?: 0 }

        /** Bozuk ya da eksik kayıt varsayılanlarla tamamlanır (web loadStats) */
        fun from(json: JSON): AppStats {
            val s = AppStats()
            if (json !is JSON.Obj) return s
            fun tally(j: JSON?): Tally? {
                val c = j?.get("correct")?.int ?: return null
                val t = j["total"]?.int ?: return null
                return Tally(c, t)
            }
            fun ints(j: JSON?): OrderedMap<Int>? =
                j?.obj?.let { o -> OrderedMap(o.entries.mapNotNull { (k, v) -> v.int?.let { k to it } }) }
            fun tallies(j: JSON?): OrderedMap<Tally>? =
                j?.obj?.let { o -> OrderedMap(o.entries.mapNotNull { (k, v) -> tally(v)?.let { k to it } }) }
            s.streak = json["streak"]?.int ?: 0
            s.totalPoints = json["totalPoints"]?.int ?: 0
            s.totalSessions = json["totalSessions"]?.int ?: 0
            s.lastPlayDate = json["lastPlayDate"]?.string ?: ""
            s.dailyLog = ints(json["dailyLog"]) ?: OrderedMap()
            s.dailyQuestions = ints(json["dailyQuestions"]) ?: OrderedMap()
            s.noteStats = tallies(json["noteStats"]) ?: OrderedMap()
            json["categoryAccuracy"]?.let { ca ->
                for (k in CategoryAccuracy.keys) tally(ca[k])?.let { s.categoryAccuracy[k] = it }
            }
            s.history = json["history"]?.array?.mapNotNull { r ->
                val at = r["at"]?.long ?: return@mapNotNull null
                val label = r["label"]?.string ?: return@mapNotNull null
                val c = r["correct"]?.int ?: return@mapNotNull null
                val t = r["total"]?.int ?: return@mapNotNull null
                RoundRecord(at, label, c, t, r["sec"]?.int)
            }
            s.dailyAccuracy = tallies(json["dailyAccuracy"])
            s.bestStars = ints(json["bestStars"])
            s.dailyTopics = json["dailyTopics"]?.obj?.let { o ->
                OrderedMap(o.entries.map { (k, v) -> k to (tallies(v) ?: OrderedMap()) })
            }
            s.studySeconds = json["studySeconds"]?.int ?: seedStudySeconds(s.history)
            s.dailyStudy = ints(json["dailyStudy"])
            return s
        }
    }
}
