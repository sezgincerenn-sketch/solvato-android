// İlerleme sekmesi içeriği (web ProgressScreen.tsx, progress/WeeklyReportCard.tsx, profile/RoundHistory.tsx): başlık,
// dönem kartı (bu hafta / bu ay / tümü), bu hafta şeridi, konular ("Çalış ▶"), zorlandığın notalar, son turlar.
// iOS karşılığı App/ProgressContent.swift; `texts(period)` web'deki sırayla yazılar.
package com.solvato.core

import java.util.Locale
import kotlin.math.max

enum class AccuracyPeriod {
    week, month, all;

    val rawValue: String get() = name
    val label: String
        get() = when (this) {
            week -> "Bu hafta"
            month -> "Bu ay"
            all -> "Tümü"
        }
    internal val prev: String
        get() = when (this) {
            week -> "geçen haftaya"
            month -> "geçen aya"
            all -> ""
        }
}

class ProgressContent(internal val stats: AppStats, settings: Settings, internal val now: Now) {
    // Doğruluk kartı
    data class Accuracy(
        val correct: Int,
        val total: Int,
        val pct: Int?,
        /** "10 sorudan 3 doğru" */
        val summary: String,
        /** "Geçen haftaya göre +7 puan" (yalnız artış) */
        val delta: String?,
        /** %60 altı: "Başta düşük olması normal…" */
        val lowNote: String?,
        /** Hiç tur yoksa */
        val empty: String,
    )

    fun accuracy(period: AccuracyPeriod): Accuracy {
        val per = if (period == AccuracyPeriod.week) Period.week else Period.month
        val cur = if (period == AccuracyPeriod.all) Progress.accuracy(stats, now = now) else Progress.accuracy(stats, per, now = now)
        val prev: Tally? = if (period == AccuracyPeriod.all) null else Progress.accuracy(stats, per, 1, now)
        val pct = if (cur.total > 0) jsRound(cur.correct.toDouble() / cur.total * 100) else null
        val prevPct = prev?.let { if (it.total >= 10) jsRound(it.correct.toDouble() / it.total * 100) else null }
        val d = if (pct != null && prevPct != null) pct - prevPct else null
        val prevText = period.prev
        return Accuracy(
            cur.correct, cur.total, pct, "${cur.total} sorudan ${cur.correct} doğru",
            d?.let { if (it > 0) prevText.take(1).uppercase(Locale.ROOT) + prevText.drop(1) + " göre +$it puan" else null },
            pct?.let { if (it < 60) "Başta düşük olması normal; tekrar ettikçe yükselir." else null },
            "${period.label} henüz tur yok. Bir tur çöz, doğruluğun burada görünsün.",
        )
    }

    /** Varsayılan dönem: bu hafta tur varsa "Bu hafta", yoksa "Tümü" */
    val defaultPeriod: AccuracyPeriod
        get() = if (Progress.accuracy(stats, Period.week, now = now).total > 0) AccuracyPeriod.week else AccuracyPeriod.all

    // Bu hafta kartı
    data class WeekDay(val label: String, val goalMet: Boolean, val worked: Boolean, val isToday: Boolean, val future: Boolean)

    val report: WeeklyReport
    val streakTitle: String
    val streakNudge: String
    val weekDays: List<WeekDay>
    val weekSummary: String
    val weekLabel: String

    // Konular
    data class Topic(val key: String, val label: String, val pct: Int?, val note: String?, val color: CategoryColor, val accessibility: String)

    val topics: List<Topic>
    val hasAnswers: Boolean

    // Zorlandığın notalar, son turlar
    val weak: List<WeakNote>

    data class Round(
        val stars: Int,
        val label: String,
        val `when`: String,
        val score: String,
        val time: String?,
        /** Satıra dokununca başlayan tur (R17) */
        val replay: RoundReplay,
    )

    val rounds: List<Round>

    /** Son turlar satırına dokununca (R17, Ceren 26 Kasım): aynı konudan yeni tur */
    sealed class RoundReplay {
        data class Quiz(val category: FilterCategory) : RoundReplay()
        data object Chords : RoundReplay()
        data object RhythmTap : RoundReplay()
        /** "Zayıf notalar": şimdiki zorlanılan notalar (yoksa karma tur) */
        data object Weak : RoundReplay()
        /** "Oyun · …": Oyunlar listesi */
        data object Games : RoundReplay()
    }

    data class Texts(val texts: List<String>, val labels: List<String>)
    data class Total(val value: String, val label: String)

    init {
        val ca = stats.categoryAccuracy
        hasAnswers = ca.treble.total + ca.bass.total + ca.rhythm.total + ca.terms.total + ca.chords.total + ca.writing.total + ca.ear.total > 0

        // Bu hafta
        val r = WeeklyReport(stats, settings, now)
        report = r
        val todayKey = now.todayKey
        val todayQ = r.days.firstOrNull { it.key == todayKey }?.questions ?: 0
        val left = max(0, r.dailyGoal - todayQ)
        streakTitle = if (r.streak > 0) "${r.streak} günlük seri" else "Seri yok"
        streakNudge = if (left == 0) "Bugünün serisi tamam"
        else if (r.streak > 0) "Bugün $left soru daha, seri ${r.streak + 1} olsun" else "Bugün $left soru çöz, serin başlasın"
        weekDays = r.days.map { d ->
            WeekDay(if (d.key == todayKey) "Bugün" else d.label, d.goalMet, d.questions > 0, d.key == todayKey, d.future)
        }
        weekSummary = if (r.questions == 0) "Bu hafta henüz çalışmadın."
        else "Bu hafta ${r.activeDays} gün çalıştın, ${r.questions} soru çözdün. Hedefi ${r.goalDays} gün tutturdun."
        weekLabel = "Son 7 günde ${r.activeDays} gün çalışıldı, ${r.goalDays} gün hedef tamamlandı"

        // Konular
        fun ledger(v: Tally): String? = if (v.total >= 5) "Ek çizgiler %${jsRound(v.correct.toDouble() / v.total * 100)}" else null
        data class T(val k: String, val label: String, val v: Tally, val note: String?, val color: CategoryColor)
        topics = listOf(
            T("treble", "Sol anahtarı", ca.treble, ledger(ca.trebleLedger), CategoryColor.treble),
            T("bass", "Fa anahtarı", ca.bass, ledger(ca.bassLedger), CategoryColor.bass),
            T("rhythm", "Ritim", ca.rhythm, null, CategoryColor.rhythm),
            T("chords", "Akorlar", ca.chords, null, CategoryColor.chords),
            T("ear", "Kulak", ca.ear, null, CategoryColor.ear),
            T("writing", "Nota yazımı", ca.writing, null, CategoryColor.writing),
            T("terms", "Müzik terimleri", ca.terms, null, CategoryColor.terms),
        ).map { (k, label, v, note, color) ->
            val pct = if (v.total > 0) jsRound(v.correct.toDouble() / v.total * 100) else null
            Topic(k, label, pct, note, color, "$label: ${pct?.let { "yüzde $it" } ?: "henüz çözülmedi"}. Bu konuda tur başlat")
        }

        weak = WeakNotes.list(stats)
        rounds = (stats.history ?: emptyList()).map { h ->
            Round(
                Stars.forRound(h.correct, h.total), h.label, `when`(h.at, now), "${h.correct}/${h.total}", h.sec?.let { Games.formatSeconds(it) },
                replay(h.label),
            )
        }
    }

    /** Ekrandaki yazılar ve erişilebilirlik adları web'deki sırayla (telefon düzeni, son turlar kapalı) */
    fun texts(period: AccuracyPeriod? = null): Texts {
        val t = mutableListOf("İlerleme")
        val l = mutableListOf<String>()
        if (!hasAnswers) {
            t += listOf("İstatistiklerin burada görünecek", "İlk turunu çöz; doğruluğun, serin ve zorlandığın notalar burada görünsün.", "İlk tura başla")
            return Texts(t, l)
        }
        val p = period ?: defaultPeriod
        val a = accuracy(p)
        t += listOf("Doğruluk") + AccuracyPeriod.entries.map { it.label }
        if (a.pct == null) {
            t += a.empty
        } else {
            t += a.summary
            a.delta?.let { t += it }
            a.lowNote?.let { t += it }
        }
        t += listOf("Bu hafta", report.range, streakTitle, streakNudge) + weekDays.map { it.label } + listOf(weekSummary, "Öğretmenine haftalık rapor gönder")
        l += weekLabel
        t += "Konular"
        for (x in topics) {
            t += x.label
            x.note?.let { t += it }
            t += listOf(x.pct?.let { "%$it" } ?: "—", "Çalış")
            l += x.accessibility
        }
        if (weak.isNotEmpty()) {
            t += "Zorlandığın notalar"
            for (w in weak) {
                t += listOf(w.note, "%${w.pct}")
                l += "${if (w.clef == Clef.treble) "Sol" else "Fa"} anahtarında ${w.note}, yüzde ${w.pct}"
            }
            t += "Bu notaları çalış"
        }
        if (rounds.isNotEmpty()) {
            t += "Son turlar"
            if (rounds.size > 3) t += "Tümünü göster"
            for (r in rounds.take(3)) {
                t += listOf(r.label, r.`when`, r.score)
                r.time?.let { t += it }
                l += "3 yıldızdan ${r.stars}"
            }
        }
        return Texts(t, l)
    }

    /**
     * Dönem kartındaki üç kutu: Süre · Tur · Soru, seçilen döneme göre (Ceren 3 Aralık). Tümü: toplam süre, tamamlanan tur,
     * çözülen soru; Bu hafta / Bu ay: o takvim dönemindeki günlerin toplamı.
     */
    fun totals(period: AccuracyPeriod): List<Total> {
        val seconds: Int
        val rounds: Int
        val questions: Int
        if (period == AccuracyPeriod.all) {
            seconds = stats.studySeconds
            rounds = stats.totalSessions
            questions = ProfileText.solved(stats)
        } else {
            val keys = dayKeys(period)
            fun sum(m: OrderedMap<Int>?): Int = keys.sumOf { m?.get(it) ?: 0 }
            seconds = sum(stats.dailyStudy)
            rounds = sum(stats.dailyLog)
            questions = sum(stats.dailyQuestions)
        }
        return listOf(Total(studyTime(seconds), "Süre"), Total("$rounds", "Tur"), Total("$questions", "Soru"))
    }

    /** Bu hafta / Bu ay takvim döneminin günleri (YYYY-MM-DD) */
    internal fun dayKeys(period: AccuracyPeriod): List<String> {
        val r = now.clock.periodRange(if (period == AccuracyPeriod.week) Period.week else Period.month, 0, now.date)
        return now.clock.eachDay(r.from, r.to).map { now.clock.dayKey(it) }
    }

    companion object {
        /** Kayıttaki addan tur: konu adı o konu; "Hataların tekrarı" ve tanınmayan ad karma tur */
        fun replay(label: String): RoundReplay {
            if (label.startsWith("Oyun · ")) return RoundReplay.Games
            return when (label) {
                "Akorlar" -> RoundReplay.Chords
                "Ritmi Tut" -> RoundReplay.RhythmTap
                "Zayıf notalar" -> RoundReplay.Weak
                else -> RoundReplay.Quiz(FilterCategory.entries.firstOrNull { it.roundLabel == label } ?: FilterCategory.all)
            }
        }

        internal val shortMonths = listOf("Oca", "Şub", "Mar", "Nis", "May", "Haz", "Tem", "Ağu", "Eyl", "Eki", "Kas", "Ara")

        /** "Bugün 09:15", "Dün 18:40", "17 Kas 03:24" (web RoundHistory when) */
        fun `when`(at: Long, now: Now): String {
            val d = dateFromMs(at)
            val c = now.clock
            val hm = String.format(Locale.ROOT, "%02d:%02d", c.hour(d), c.minute(d))
            val ds = c.dateString(d)
            if (ds == now.todayString) return "Bugün $hm"
            if (ds == now.yesterdayString) return "Dün $hm"
            return "${c.day(d)} ${shortMonths[c.month(d) - 1]} $hm"
        }

        /** Çalışma süresi: 1 saatin altında "35 dk", üstünde "2 sa 15 dk" (tam saatte "2 sa"); 1 dakikanın altında "0 dk" */
        fun studyTime(seconds: Int): String {
            val m = max(0, seconds) / 60
            if (m < 60) return "$m dk"
            return if (m % 60 == 0) "${m / 60} sa" else "${m / 60} sa ${m % 60} dk"
        }
    }
}
