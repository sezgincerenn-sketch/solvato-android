// Ana ekran widget'ı (docs/ozellikler/android.md A6; iOS widget.md, kilit-ekrani-widget.md): uygulamanın widget için
// yazdığı küçük özet ve "şu tarih ve saatte widget ne gösterir" hesabı. Özette yalnız sayılar var (hedef, seri, son seri
// günü, son 14 günün soru sayıları, ilk kullanım mı); isim, öğretmen kodu, cevap yok. iOS karşılığı WidgetSnapshot.swift.
package com.solvato.core

import kotlin.math.max
import kotlin.math.min

data class WidgetSnapshot(
    val goal: Int,
    val streak: Int,
    /** Seri sayılan son gün ("Wed Nov 18 2026", AppStats.lastPlayDate) */
    val lastPlayDate: String,
    /** Gün (YYYY-MM-DD) → çözülen soru, son 14 gün */
    val days: Map<String, Int>,
    /** Tanıtım bitti ve en az bir soru çözüldü */
    val started: Boolean,
) {
    val json: JSON
        get() {
            val d = OrderedMap<JSON>()
            for (k in days.keys.sorted()) d[k] = JSON.of(days.getValue(k))
            return JSON.Obj(
                OrderedMap(
                    listOf(
                        "goal" to JSON.of(goal), "streak" to JSON.of(streak), "lastPlayDate" to JSON.of(lastPlayDate),
                        "days" to JSON.Obj(d), "started" to JSON.of(started),
                    ),
                ),
            )
        }

    companion object {
        /** Paylaşılan kaydın adı (yeni anahtar, `solvato_` önekli) */
        const val storageKey = "solvato_widget_v1"
        /** Özete giren gün sayısı (hafta şeridi ve gece yarısından sonrası için yeter) */
        const val dayWindow = 14

        fun make(stats: AppStats, settings: Settings, now: Now): WidgetSnapshot {
            val clock = now.clock
            val today = clock.startOfDay(now.date)
            val d = mutableMapOf<String, Int>()
            for (i in 0 until dayWindow) {
                val key = clock.dayKey(clock.date(clock.year(today), clock.month(today), clock.day(today) - i))
                val q = stats.dailyQuestions[key]
                if (q != null && q > 0) d[key] = q
            }
            val answered = !stats.dailyQuestions.isEmpty || stats.totalSessions > 0
            return WidgetSnapshot(settings.dailyGoal, stats.streak, stats.lastPlayDate, d, settings.onboarded && answered)
        }

        fun from(json: JSON): WidgetSnapshot? {
            val goal = json["goal"]?.int ?: return null
            val streak = json["streak"]?.int ?: return null
            val d = mutableMapOf<String, Int>()
            json["days"]?.obj?.let { o -> for (k in o.keys) o[k]?.int?.let { d[k] = it } }
            return WidgetSnapshot(goal, streak, json["lastPlayDate"]?.string ?: "", d, json["started"]?.bool ?: false)
        }
    }
}

/** Widget'ın bir andaki içeriği */
class WidgetContent(s: WidgetSnapshot, now: Now) {
    sealed class Mode {
        /** Tanıtım bitmemiş ya da hiç soru çözülmemiş */
        data object FirstUse : Mode()
        data object Normal : Mode()
        /** Hedef tamam: halka yeşil */
        data object Done : Mode()
        /** 18:00'den sonra, seri ≥ 1, hedef tamam değil: alev turuncu */
        data object Evening : Mode()
        /** 22:00'den sonra aynı koşul: kırmızı */
        data class LastCall(val hoursLeft: Int) : Mode()
    }

    enum class Pose { idle, wave, cheer }

    enum class DayFill { full, half, empty }

    data class Day(
        /** Pt Sa Ça Pe Cu Ct Pz */
        val label: String,
        val fill: DayFill,
        val isToday: Boolean,
        val future: Boolean,
    )

    val mode: Mode
    val count: Int
    val goal: Int
    val streak: Int
    /** Halkanın doluluğu 0…1 */
    val progress: Double
    /** "12/20" */
    val ringText: String
    /** "soru" / "Hedef tamam" */
    val ringSub: String
    /** "5 gün" / "Seri yok" / "5 gün · Serin bugün bitmesin" / "Serini kaybedeceksin · 2 saat kaldı" / "İlk turunu çöz" */
    val streakLine: String
    val pose: Pose
    val week: List<Day>
    /** "3 gün çalıştın" */
    val weekText: String
    /** TalkBack */
    val accessibilityLabel: String

    /** Küçük widget: ortada "12", altında "/20" (iOS kilit ekranı yuvarlağı) */
    val lockCount: String
    val lockGoal: String
    /** Hedef tamam: yuvarlakta ✓, dikdörtgende yıldız */
    val lockDone: Boolean
    /** Dikdörtgenin ilk satırı: "5 gün" / "Seri yok" / ilk kullanımda "Solfado" */
    val rectTitle: String
    /** Dikdörtgenin son satırı */
    val rectDetail: String
    /** Tek satır */
    val inlineText: String

    init {
        val clock = now.clock
        val todayKey = now.todayKey
        goal = max(1, s.goal)
        count = s.days[todayKey] ?: 0
        val st = AppStats()
        st.streak = s.streak
        st.lastPlayDate = s.lastPlayDate
        streak = Progress.currentStreak(st, now)
        val hour = clock.hour(now.date)
        val done = count >= goal
        mode = when {
            !s.started -> Mode.FirstUse
            done -> Mode.Done
            streak >= 1 && hour >= 22 -> Mode.LastCall(24 - hour)
            streak >= 1 && hour >= 18 -> Mode.Evening
            else -> Mode.Normal
        }
        progress = min(1.0, count.toDouble() / goal)
        ringText = "$count/$goal"
        ringSub = if (done && s.started) "Hedef tamam" else "soru"
        val streakText = if (streak > 0) "$streak gün" else "Seri yok"
        val m = mode
        streakLine = when (m) {
            Mode.FirstUse -> "İlk turunu çöz"
            Mode.Evening -> "$streakText · Serin bugün bitmesin"
            is Mode.LastCall -> "Serini kaybedeceksin · " + hoursLeftText(m.hoursLeft)
            Mode.Normal, Mode.Done -> streakText
        }
        pose = when (m) {
            Mode.Done -> Pose.cheer
            Mode.FirstUse, Mode.Evening, is Mode.LastCall -> Pose.wave
            Mode.Normal -> Pose.idle
        }

        // Hafta şeridi: Pazartesi–Pazar (WeeklyReport ile aynı gün durumları)
        val r = clock.periodRange(Period.week, now = now.date)
        val dates = clock.eachDay(r.from, r.to)
        val g = goal
        week = dates.mapIndexed { i, d ->
            val key = clock.dayKey(d)
            val q = if (s.started) (s.days[key] ?: 0) else 0
            Day(
                weekLabels[i], if (q >= g) DayFill.full else if (q > 0) DayFill.half else DayFill.empty, key == todayKey,
                clock.isFuture(d, now.date),
            )
        }
        val active = week.count { it.fill != DayFill.empty }
        weekText = if (active > 0) "$active gün çalıştın" else "Henüz çalışmadın"

        var a = "Bugün $count/$goal soru."
        if (m == Mode.Done) a += " Hedef tamam."
        a += if (streak > 0) " Seri $streak gün." else " Seri yok."
        when (m) {
            Mode.FirstUse -> a = "Bugün 0/$goal soru. İlk turunu çöz."
            Mode.Evening -> a += " Serin bugün bitmesin."
            is Mode.LastCall -> a += " Serini kaybedeceksin, " + hoursLeftText(m.hoursLeft) + "."
            Mode.Normal, Mode.Done -> {}
        }
        accessibilityLabel = a

        lockCount = "$count"
        lockGoal = "/$goal"
        lockDone = m == Mode.Done
        rectTitle = if (m == Mode.FirstUse) "Solfado" else streakText
        when (m) {
            Mode.FirstUse -> {
                rectDetail = "İlk turunu çöz"; inlineText = "Solfado · İlk turunu çöz"
            }
            Mode.Done -> {
                rectDetail = "Hedef tamam"; inlineText = "$streakText · Hedef tamam"
            }
            Mode.Evening -> {
                rectDetail = "Serin bugün bitmesin"; inlineText = rectDetail
            }
            is Mode.LastCall -> {
                rectDetail = hoursLeftText(m.hoursLeft) + " · " + lockWarning; inlineText = rectDetail
            }
            Mode.Normal -> {
                rectDetail = "Bugün $count/$goal soru"; inlineText = "$streakText · $count/$goal"
            }
        }
    }

    /** Alev simgesi (dikdörtgen: ilk kullanım dışında; tek satır: seri varsa) */
    val rectShowsFlame: Boolean get() = mode != Mode.FirstUse
    val inlineShowsFlame: Boolean get() = mode != Mode.FirstUse && streak > 0
    /** Alev dolu (seri ≥ 1); uyarıda dolu ve kalın */
    val flameFilled: Boolean get() = streak > 0
    val flameBold: Boolean get() = mode == Mode.Evening || mode is Mode.LastCall
    /** Dikdörtgendeki hedef çubuğu (ilk kullanımda yok) */
    val rectShowsBar: Boolean get() = mode != Mode.FirstUse

    /** Hafta şeridinin TalkBack metni (orta boy) */
    val weekAccessibilityLabel: String
        get() = "Bu hafta " + (if (weekText == "Henüz çalışmadın") "henüz çalışmadın." else "$weekText.")

    private fun fields() = listOf(
        mode, count, goal, streak, progress, ringText, ringSub, streakLine, pose, week, weekText, accessibilityLabel, lockCount,
        lockGoal, lockDone, rectTitle, rectDetail, inlineText,
    )
    override fun equals(other: Any?) = other is WidgetContent && fields() == other.fields()
    override fun hashCode() = fields().hashCode()

    companion object {
        /** Widget'ın kimliği */
        const val kind = "solfado.today"
        const val title = "Solfado · Bugün"
        const val galleryText = "Günlük hedefin ve serin."
        const val weekTitle = "Bu hafta"
        internal val weekLabels = listOf("Pt", "Sa", "Ça", "Pe", "Cu", "Ct", "Pz")

        /** "2 saat kaldı" / "1 saatten az kaldı" */
        internal fun hoursLeftText(h: Int): String = if (h <= 1) "1 saatten az kaldı" else "$h saat kaldı"
        internal const val lockWarning = "Serin bitmesin"

        /** Widget'a dokununca açılan bağlantı: bugünün turu */
        const val tapURL = "solfado://today"

        /**
         * Widget'ın kendiliğinden yenilenmesi gereken anlar: sonraki 18:00, 22:00, 23:00 ve gece yarısı (ve ertesi günün
         * aynı saatleri), sıralı. Uygulama açılmasa da uyarılar ve yeni gün zamanında gelir.
         */
        fun refreshDates(after: Date, clock: DayClock): List<Date> {
            val start = clock.startOfDay(after)
            val y = clock.year(start)
            val mo = clock.month(start)
            val dd = clock.day(start)
            val out = mutableListOf<Date>()
            for (dayOffset in 0..1) {
                val day = clock.date(y, mo, dd + dayOffset)
                val next = clock.date(y, mo, dd + dayOffset + 1)
                val local = day.atZone(clock.timeZone).toLocalDate()
                val times = listOf(18, 22, 23).map { local.atTime(it, 0).atZone(clock.timeZone).toInstant() } + next
                for (t in times) if (t > after && t !in out) out += t
            }
            return out.sorted()
        }
    }
}

/**
 * Widget bağlantıları: `solfado://today` bugünün turunu başlatır; eski `solfado://home` Ana sayfayı açar (iOS'taki
 * eski widget'larla aynı adresler)
 */
enum class WidgetLink { today, home;
    companion object {
        fun from(url: String): WidgetLink? {
            val u = runCatching { java.net.URI(url) }.getOrNull() ?: return null
            if (u.scheme != "solfado") return null
            return when (u.host) {
                "today" -> today
                "home" -> home
                else -> null
            }
        }
    }
}
