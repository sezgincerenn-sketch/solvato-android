// Ana sayfa içeriği: hangi kart görünür, hangi yazı yazar. Web HomeScreen.tsx ve profile/LevelCard.tsx; gezinme
// revizesi (docs/ozellikler/gezinme.md). iOS karşılığı App/HomeContent.swift. Compose ekranı yalnızca bunu çizer.
// `texts` ekranda görünen yazıları ve erişilebilirlik adlarını web'deki sırayla verir; altın tabloyla karşılaştırılır.
package com.solvato.core

import kotlin.math.max
import kotlin.math.min

class HomeContent(stats: AppStats, s: Settings, daily: DailyRecord?, now: Now) {
    data class Category(
        val key: FilterCategory,
        val label: String,
        val sub: String,
        val color: CategoryColor,
        val icon: IconKind,
        /** Bu konudaki doğruluk (yüzde halkası) */
        val acc: Tally,
    ) {
        sealed class IconKind {
            data class ClefIcon(val clef: Clef) : IconKind()
            data object Speaker : IconKind()
            data class Symbol(val text: String) : IconKind()
        }
    }

    data class Link(
        val round: SpecialRound,
        val color: CategoryColor,
        val icon: IconName,
        val title: String,
        val sub: String,
        /** Yüzde halkası: akor doğruluğu; Ritmi Tut hiç oynanmadıysa boş, oynandıysa Ritim doğruluğu */
        val acc: Tally,
    )

    sealed class Row {
        data class CategoryRow(val category: Category) : Row()
        data class LinkRow(val link: Link) : Row()
    }

    data class Group(
        /** "Diğer konular (4)" başlığı; ana grupta null */
        val restTitle: String?,
        val rows: List<Row>,
    )

    data class Texts(val texts: List<String>, val labels: List<String>)

    // Üst çubuk
    val streak: Int
    val streakLabel: String
    /** Seri hapına dokununca açılan balonun metni */
    val streakTip: String
    val rank: RankInfo
    val xpValue: String
    val xpLabel: String
    val greeting: String?
    // Seviye kartı
    val level: Int
    val levelLabel: String
    /** 0–100; en üst seviyede null (çubuk yok) */
    val levelPct: Double?
    val levelNote: String
    // Bugün
    val dailyText: String
    val goalDone: Boolean
    /** Hedefe kalan yazısı; hedef tamamsa "Bugünün serisi tamam" (önünde alev) */
    val goalFooter: String
    val dailySolved: Int
    val dailyGoal: Int
    /** Hedef çubuğunun dolu bölmesi (0…hedef) */
    val goalSegments: Int
    /** Hedef çubuğunun erişilebilirlik adı: "20 soruluk hedefin 12 sorusu çözüldü" */
    val goalLabel: String
    val todayTitle: String
    val todaySub: String
    // Oyunlar kartı
    val gamesBadge: String
    val gamesDone: Boolean
    // Konular
    val sectionTitle: String
    val groups: List<Group>

    /** Hedef çubuğundaki bölme sayısı: hedefin kendisi, her bölme bir soru */
    val goalBoxes: Int get() = goalBoxes(dailyGoal)

    init {
        val lv = s.level
        val rank = Ranks.from(stats.totalPoints)
        val streak = Progress.currentStreak(stats, now)
        this.streak = streak
        streakLabel = if (streak > 0) "$streak gün seri" else "Seri yok. Bugün bir tur çözünce başlar"
        streakTip = streakTip(streak)
        this.rank = rank
        xpValue = "${stats.totalPoints} XP"
        xpLabel = "${stats.totalPoints} XP, ${rank.rank}. ünvan: ${rank.label}. Profili aç"
        val trimmed = s.name.trim()
        greeting = if (trimmed.isEmpty()) null else "${greeting(now.clock.hour(now.date))}, $trimmed"

        // Seviye kartı (LevelCard)
        level = lv
        levelLabel = QuestionLevel.label(lv)
        val n = s.levelProgress.n
        val c = s.levelProgress.c
        val acc = if (n > 0) jsRound(c.toDouble() / n * 100) else null
        val need = Progress.levelNeed
        val accNeed = jsRound(Progress.levelAcc * 100)
        if (lv >= 3) {
            levelPct = null
            levelNote = "En üst seviyedesin. Ek çizgili zor notalar açık."
        } else {
            levelPct = min(100.0, n.toDouble() / need * 100)
            val next = QuestionLevel.label(lv + 1)
            levelNote = if (n == 0) "$next için bu seviyede $need soru çöz, %$accNeed doğru yap."
            else "$next seviyesine: ${min(n, need)}/$need soru · %$acc doğru" + (if (acc!! >= accNeed) "" else " (en az %$accNeed)")
        }

        // Bugün
        val solved = stats.dailyQuestions[now.todayKey] ?: 0
        dailySolved = solved
        dailyGoal = s.dailyGoal
        goalDone = solved >= s.dailyGoal
        goalSegments = goalSegments(solved, s.dailyGoal)
        goalLabel = "${s.dailyGoal} soruluk hedefin ${min(solved, s.dailyGoal)} sorusu çözüldü"
        dailyText = (if (goalDone) "Hedef tamam · " else "") + "${min(solved, 9999)}/${s.dailyGoal} soru"
        goalFooter = if (goalDone) "Bugünün serisi tamam" else "Hedefi tamamlayınca serin +1 olur · ${max(0, s.dailyGoal - solved)} soru kaldı"
        todayTitle = if (goalDone) "Bir tur daha" else if (solved > 0) "Devam et" else "Bugünün çalışması"
        val teacherPick = !TeacherCode.allTopics(s.topics)
        todaySub = if (teacherPick) "Karma · 10 soru · ~3 dk · öğretmeninin konuları" else "Karma · 10 soru · ~3 dk"
        gamesDone = daily != null
        gamesBadge = daily?.let { "Bugün ${it.correct}/10" } ?: "Günün oyunu"
        sectionTitle = if (teacherPick) "Öğretmeninin seçtiği konular" else "Pratik Kategorileri"

        // Konular: öğretmen konu seçtiyse seçilenler üstte, diğerleri "Diğer konular" altında
        // Sol ve fa anahtarı kartında o anahtarın nota listesi daraltıldıysa "Sadece Do Re Mi"
        fun limitedSub(key: FilterCategory): String? {
            if (key != FilterCategory.treble && key != FilterCategory.bass) return null
            val n = s.notes(if (key == FilterCategory.bass) Clef.bass else Clef.treble)
            return if (n.size < allNotes.size) "Sadece ${n.joinToString(" ")}" else null
        }
        fun assigned(k: String): Boolean =
            !teacherPick || k in s.topics || (k == "accidentals" && ("treble" in s.topics || "bass" in s.topics))
        val ca = stats.categoryAccuracy
        var accNotes = Tally.zero
        for ((k, v) in stats.noteStats.entries) {
            if (k.endsWith(":sharp") || k.endsWith(":flat")) accNotes = accNotes.adding(v.correct, v.total)
        }
        val accs = mapOf(
            FilterCategory.treble to ca.treble, FilterCategory.bass to ca.bass, FilterCategory.accidentals to accNotes,
            FilterCategory.rhythm to ca.rhythm, FilterCategory.ear to ca.ear, FilterCategory.writing to ca.writing, FilterCategory.terms to ca.terms,
        )
        val cats = baseCategories.map { (key, label, sub, color, icon) ->
            Category(
                key, label,
                limitedSub(key) ?: sub,
                color, icon, accs[key] ?: Tally.zero,
            )
        }
        val rhythmTapAcc = if (stats.bestStars?.get("rhythmtap") == null) Tally.zero else ca.rhythm
        val allKeys = cats.map { it.key.rawValue } + "chords"
        fun rows(has: (String) -> Boolean): List<Row> {
            val out = mutableListOf<Row>()
            for (cat in cats) {
                if (has(cat.key.rawValue) && !(cat.key == FilterCategory.accidentals && lv < 2)) out += Row.CategoryRow(cat)
                if (cat.key == FilterCategory.accidentals && has("chords")) {
                    out += Row.LinkRow(Link(SpecialRound.chords, CategoryColor.chords, IconName.piano, "Akor", "Tanı, tuşlara bas", ca.chords))
                }
                // Web'de olduğu gibi Ritmi Tut her grupta ritmin ardından (konu seçiminden bağımsız)
                if (cat.key == FilterCategory.rhythm) {
                    out += Row.LinkRow(Link(SpecialRound.rhythmtap, CategoryColor.rhythm, IconName.note, "Ritmi Tut", "Metronomla dokunarak çal", rhythmTapAcc))
                }
            }
            return out
        }
        val gs = mutableListOf(Group(null, rows(::assigned)))
        if (teacherPick) {
            val count = allKeys.count { !assigned(it) && !(it == "accidentals" && lv < 2) }
            gs += Group("Diğer konular ($count)", rows { !assigned(it) })
        }
        groups = gs
    }

    /** Ekranda görünen yazılar ve erişilebilirlik adları, web'deki sırayla (diğer konular kapalıyken) */
    val texts: Texts
        get() {
            val t = mutableListOf("Solf", "ado", streak.toString(), rank.rank.toString(), xpValue)
            val l = listOf("Solfado", streakLabel, xpLabel, "Seviye: $levelLabel. Ayarları aç", "3 seviyeden $level.", goalLabel)
            greeting?.let { t += it }
            t += listOf("Seviye", levelLabel) + listOf(1, 2, 3).map { QuestionLevel.label(it) } + levelNote
            t += listOf("Bugün", dailyText, goalFooter, todayTitle, todaySub, "Oyunlar", "Meydan okuma ve düello", gamesBadge, sectionTitle)
            for (g in groups) {
                if (g.restTitle != null) {
                    t += listOf(g.restTitle, "▾")
                    continue
                }
                for (row in g.rows) {
                    when (row) {
                        is Row.CategoryRow -> {
                            val c = row.category
                            (c.icon as? Category.IconKind.Symbol)?.let { t += it.text }
                            t += listOf(c.label, c.sub)
                        }
                        is Row.LinkRow -> t += listOf(row.link.title, row.link.sub)
                    }
                }
            }
            return Texts(t, l)
        }

    private fun fields() = listOf(
        streak, streakLabel, streakTip, rank, xpValue, xpLabel, greeting, level, levelLabel, levelPct, levelNote, dailyText, goalDone,
        goalFooter, dailySolved, dailyGoal, goalSegments, goalLabel, todayTitle, todaySub, gamesBadge, gamesDone, sectionTitle, groups,
    )
    override fun equals(other: Any?) = other is HomeContent && fields() == other.fields()
    override fun hashCode() = fields().hashCode()

    private data class Base(val key: FilterCategory, val label: String, val sub: String, val color: CategoryColor, val icon: Category.IconKind)

    companion object {
        private val baseCategories = listOf(
            Base(FilterCategory.treble, "Sol Anahtarı", "Sağ el notaları", CategoryColor.treble, Category.IconKind.ClefIcon(Clef.treble)),
            Base(FilterCategory.bass, "Fa Anahtarı", "Sol el notaları", CategoryColor.bass, Category.IconKind.ClefIcon(Clef.bass)),
            Base(FilterCategory.accidentals, "Diyez & Bemol", "Siyah tuşlar: ♯ yukarı, ♭ aşağı", CategoryColor.accidentals, Category.IconKind.Symbol("♯")),
            Base(FilterCategory.rhythm, "Ritim & Ölçü", "Nota değerleri, ölçüler", CategoryColor.rhythm, Category.IconKind.Symbol("♩")),
            Base(FilterCategory.ear, "Kulak", "Dinle, notayı ve akoru bul", CategoryColor.ear, Category.IconKind.Speaker),
            Base(FilterCategory.writing, "Nota Yazımı", "Hangisi doğru yazılmış?", CategoryColor.writing, Category.IconKind.Symbol("✎")),
            Base(FilterCategory.terms, "Müzik Terimleri", "Dinamik, tempo, artikülasyon", CategoryColor.terms, Category.IconKind.Symbol("𝄆")),
        )

        /** "Günaydın" … saat yerel */
        fun greeting(hour: Int): String = if (hour < 6) "İyi geceler" else if (hour < 12) "Günaydın" else if (hour < 18) "Merhaba" else "İyi akşamlar"

        /** Bugün çubuğu: bölme sayısı hedef kadar (10, 20, 30, 50), her bölme bir soru; dolu bölme `min(çözülen, hedef)` */
        fun goalSegments(done: Int, goal: Int): Int = if (goal > 0) max(0, min(done, goal)) else 0

        /** Bölme sayısı (en az 1) */
        fun goalBoxes(goal: Int): Int = max(1, goal)

        /** Seri balonu (kullanici-testi-revize.md madde 3): seri varsa nasıl arttığı, yoksa nasıl başladığı */
        fun streakTip(streak: Int): String =
            if (streak > 0) "$streak günlük seri. Her gün günlük hedefini tamamlayınca 1 artar." else "Bugün hedefini tamamlayınca serin başlar."

        /** Balon kaç saniye açık kalır */
        const val streakTipSeconds = 3.0
    }
}
