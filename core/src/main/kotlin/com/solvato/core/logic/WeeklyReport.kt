// Haftalık rapor (öğretmene/veliye WhatsApp ile gider) ve dönem doğruluğu. iOS karşılığı Logic/WeeklyReport.swift.
// Takvim haftası Pazartesi–Pazar; gelecek günler şeritte silik, metinde yok. Metin iOS'la karakter karakter aynı.
package com.solvato.core

/** Doğruluk: dönem yoksa tüm zamanlar; "week"/"month" takvim dönemi, offset 1 = önceki dönem */
fun Progress.accuracy(s: AppStats, period: Period? = null, offset: Int = 0, now: Now): Tally {
    if (period == null) {
        val ca = s.categoryAccuracy
        return listOf(ca.treble, ca.bass, ca.rhythm, ca.terms, ca.chords, ca.writing, ca.ear)
            .fold(Tally.zero) { a, b -> a.adding(b.correct, b.total) }
    }
    val r = now.clock.periodRange(period, offset, now.date)
    var t = Tally.zero
    for (day in now.clock.eachDay(r.from, r.to)) {
        s.dailyAccuracy?.get(now.clock.dayKey(day))?.let { d -> t = t.adding(d.correct, d.total) }
    }
    return t
}

class WeeklyReport(stats: AppStats, settings: Settings, now: Now) {
    data class Day(
        val key: String,
        /** "Pzt" */
        val label: String,
        val questions: Int,
        val goalMet: Boolean,
        val future: Boolean,
    )

    data class Topic(val key: String, val label: String, val correct: Int, val total: Int, val pct: Int)

    val name: String
    /** "16–22 Kasım", "30 Kasım – 6 Aralık" */
    val range: String
    val days: List<Day>
    val activeDays: Int
    val goalDays: Int
    val questions: Int
    /** Bu haftanın çalışma süresi (sn, `dailyStudy`'den; 0 ise metinde satır yok) */
    val studySeconds: Int
    val accuracy: Int?
    val prevAccuracy: Int?
    /** Çok çözülenden aza */
    val topics: List<Topic>
    val weak: List<WeakNote>
    val streak: Int
    val level: String
    val dailyGoal: Int
    val teacherCode: String

    init {
        val s = settings
        val clock = now.clock
        val (from, to) = clock.periodRange(Period.week, 0, now.date)
        val dates = clock.eachDay(from, to)
        days = dates.map { d ->
            val key = clock.dayKey(d)
            val q = stats.dailyQuestions[key] ?: 0
            Day(key, weekdays[clock.weekday(d) - 1], q, q >= s.dailyGoal, clock.isFuture(d, now.date))
        }
        val week = Progress.accuracy(stats, Period.week, now = now)
        val prev = Progress.accuracy(stats, Period.week, 1, now)

        val topicMap = OrderedMap<Tally>()
        for (d in days) {
            for ((k, v) in stats.dailyTopics?.get(d.key)?.entries ?: emptyList()) {
                topicMap[k] = (topicMap[k] ?: Tally.zero).adding(v.correct, v.total)
            }
        }
        topics = stableSorted(
            topicMap.entries.map { (k, v) -> Topic(k, topicLabels[k] ?: "", v.correct, v.total, pct(v.correct, v.total) ?: 0) },
        ) { a, b -> a.total > b.total }

        fun fmt(d: Date, withMonth: Boolean): String =
            if (withMonth) "${clock.day(d)} ${months[clock.month(d) - 1]}" else "${clock.day(d)}"
        val first = dates[0]
        val last = dates[6]
        range = if (clock.month(first) == clock.month(last)) "${fmt(first, false)}–${fmt(last, true)}"
        else "${fmt(first, true)} – ${fmt(last, true)}"

        name = s.name.trim()
        activeDays = days.count { it.questions > 0 }
        goalDays = days.count { it.goalMet }
        questions = days.sumOf { it.questions }
        studySeconds = days.sumOf { stats.dailyStudy?.get(it.key) ?: 0 }
        accuracy = pct(week.correct, week.total)
        prevAccuracy = pct(prev.correct, prev.total)
        weak = WeakNotes.list(stats, 4)
        streak = Progress.currentStreak(stats, now)
        level = QuestionLevel.label(s.level)
        dailyGoal = s.dailyGoal
        teacherCode = s.teacherCode
    }

    /** WhatsApp'a uygun düz metin */
    val text: String
        get() {
            val lines = mutableListOf("🎹 Solfado · Haftalık rapor", (if (name.isEmpty()) "" else "$name · ") + range, "")
            if (questions == 0) {
                lines.add("Bu hafta çalışma yapılmadı.")
            } else {
                val past = days.filter { !it.future }
                lines.add("Çalıştığı gün: $activeDays/${past.size} (hedef tutturulan: $goalDays)")
                lines.add(past.joinToString("  ") { "${it.label} ${if (it.goalMet) "✅" else if (it.questions > 0) "🟡" else "⬜"}" })
                lines.add("✅ hedef tamam · 🟡 çalıştı · ⬜ çalışmadı")
                var acc = "Çözülen soru: $questions"
                if (accuracy != null) {
                    acc += " · Doğruluk %$accuracy"
                    if (prevAccuracy != null) acc += " (geçen hafta %$prevAccuracy)"
                }
                lines.add(acc)
                // React'ta yok; Ceren'in isteği (3 Aralık). Bir dakikadan azsa yazılmaz.
                if (studySeconds >= 60) lines.add("Çalışma süresi: ${ProgressContent.studyTime(studySeconds)}")
                if (topics.isNotEmpty()) {
                    lines += listOf("", "Konular:")
                    lines += topics.map { "• ${it.label}: ${it.total} soru, %${it.pct}" }
                }
                if (weak.isNotEmpty()) {
                    lines += listOf(
                        "",
                        "Zorlandığı notalar: " + weak.joinToString(", ") { "${it.note} (${if (it.clef == Clef.treble) "sol" else "fa"})" },
                    )
                }
            }
            lines += listOf("", "Seviye: $level · Günlük hedef: $dailyGoal soru · Seri: $streak gün")
            if (teacherCode.isNotEmpty()) lines.add("Öğretmen kodu: $teacherCode")
            return lines.joinToString("\n")
        }

    companion object {
        val topicLabels: Map<String, String> = mapOf(
            "treble" to "Sol anahtarı notaları", "bass" to "Fa anahtarı notaları", "accidentals" to "Diyez ve bemol",
            "rhythm" to "Ritim", "terms" to "Müzik terimleri", "writing" to "Nota yazımı", "chords" to "Akorlar",
            "ear" to "Kulak (nota ve akor)",
        )
        internal val weekdays = listOf("Paz", "Pzt", "Sal", "Çar", "Per", "Cum", "Cmt")
        internal val months = listOf(
            "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran", "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık",
        )

        internal fun pct(c: Int, t: Int): Int? = if (t > 0) jsRound(c.toDouble() / t * 100) else null
    }
}
