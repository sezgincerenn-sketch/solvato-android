// Tur sonucu ve kutlama penceresinin içeriği. Web ResultScreen.tsx, profile/RankCard.tsx (kısa hali) ve
// Celebration.tsx; iOS App/ResultContent.swift. Compose ekranları bunu çizer.
package com.solvato.core

import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

/** Sayıyı Türkçe yazar (web toLocaleString("tr-TR")): 2,4 · 1.234,5 */
fun trNumber(x: Double, maxFraction: Int = 3): String {
    val neg = x < 0
    val scale = 10.0.pow(maxFraction)
    val v = swiftRound(abs(x) * scale) / scale
    val int = floor(v).toLong()
    var frac = String.format(Locale.ROOT, "%.${maxFraction}f", v - int).drop(2)
    frac = frac.trimEnd('0')
    var digits = int.toString()
    var grouped = ""
    while (digits.length > 3) {
        grouped = "." + digits.takeLast(3) + grouped
        digits = digits.dropLast(3)
    }
    grouped = digits + grouped
    return (if (neg) "-" else "") + grouped + (if (frac.isEmpty()) "" else ",$frac")
}

/**
 * Tur sonucunda tek seferlik hatırlatma teklifi (R8): hatırlatma kapalıyken seri ilk kez 1 olunca. "Hatırlat" bildirim
 * izni ister ve hatırlatmayı şimdiki saate kurar; izin verilmezse hatırlatma kapalı kalır. Bir kez gösterilir.
 */
object ReminderOffer {
    const val title = "Serini koru"
    const val text = "Yarın bu saatte hatırlatayım mı?"
    const val accept = "Hatırlat"
    const val decline = "Şimdi değil"

    fun shouldOffer(s: Settings, streak: Int): Boolean = !s.reminder && !s.reminderOffered && streak == 1
}

/**
 * Günlük hatırlatma bildirimi (iOS Reminder.swift; android.md "Bildirim izni"): her gün seçilen saatte yerel bildirim,
 * sunucu ve ağ yok. Android 13+'ta izin hatırlatıcı açılırken sorulur; verilmezse anahtar kapalı kalır ve
 * `permissionOff` notu görünür (dokununca uygulamanın sistem bildirim ayarı).
 */
object ReminderText {
    /** Bildirim kimliği (iOS'taki "1001") */
    const val id = 1001
    const val title = "Piyano zamanı 🎹"
    const val body = "Serini kaybetme: bugün 5 dakika nota çalış."
    const val permissionOff = "Bildirim izni kapalı. Ayarlar'dan açabilirsin."
    /** Sistem bildirim ayarlarında görünen kanal */
    const val channelId = "solvato_hatirlatma"
    const val channelName = "Günlük hatırlatma"
    const val channelDescription = "Her gün seçtiğin saatte pratik hatırlatması"

    /** Sonraki bildirim anı: bugün o saat henüz gelmediyse bugün, yoksa yarın (yaz saati geçişinde yerel saat korunur) */
    fun nextFire(after: java.time.ZonedDateTime, hour: Int, minute: Int): java.time.ZonedDateTime {
        val today = after.toLocalDate().atTime(hour, minute).atZone(after.zone)
        return if (today.isAfter(after)) today else after.toLocalDate().plusDays(1).atTime(hour, minute).atZone(after.zone)
    }
}

/** Sorunun konusu, ders önerisi için (kullanici-testi-revize-2.md §1) */
enum class LessonTopic {
    treble, bass, accidentals, rhythm, terms, writing, ear, chords;

    val rawValue: String get() = name

    /**
     * Konu → Öğren'deki ders: tek tablo. Nota yazımı → Nota değerleri; kulak → Majör ve minör nasıl kurulur; terimler →
     * ilk terim grubu (Dinamikler). null: dersi yok.
     */
    val lessonId: String?
        get() = when (this) {
            treble -> "notes-treble"
            bass -> "notes-bass"
            accidentals -> "accidentals"
            rhythm, writing -> "rhythm-values"
            terms -> Terms.groups.firstOrNull()?.let { "terms-${it.group}" }
            ear, chords -> "chords-build"
        }

    companion object {
        fun of(q: Question): LessonTopic = when (q.category) {
            QuestionCategory.noteIdentification -> if (q.accidental != null) accidentals else if (q.clef == Clef.bass) bass else treble
            QuestionCategory.rhythm -> rhythm
            QuestionCategory.musicalTerms -> terms
            QuestionCategory.writing -> writing
            QuestionCategory.ear -> ear
        }

        /** Turun anahtarından konu (karma turda null: yanlışlardan bulunur) */
        internal fun fromKey(key: String): LessonTopic? = entries.firstOrNull { it.name == key }
    }
}

/**
 * Tur sonucunda "Öğren'de çalış: <ders>" (kullanici-testi-revize-2.md §1): doğruluk %60'ın altındaysa. Konu turunda o
 * konunun dersi; karma turda en çok yanlış yapılan konunun dersi (eşitse turdaki ilk konu). Ritmi Tut'ta yok.
 */
object StudySuggestion {
    const val threshold = 60

    fun lesson(key: String, pct: Int, answers: List<RoundAnswer>, questions: List<Question>): Lesson? {
        if (pct >= threshold || key == "rhythmtap") return null
        val topic: LessonTopic? = LessonTopic.fromKey(key) ?: run {
            val byId = LinkedHashMap<Int, Question>()
            for (q in questions) if (q.id !in byId) byId[q.id] = q
            val counts = mutableMapOf<LessonTopic, Int>()
            val order = mutableListOf<LessonTopic>()
            for (a in answers) {
                val q = byId[a.questionId] ?: continue
                val t = LessonTopic.of(q)
                if (t !in order) order += t
                if (!a.correct) counts[t] = (counts[t] ?: 0) + 1
            }
            val most = counts.values.maxOrNull() ?: 0
            if (most > 0) order.firstOrNull { counts[it] == most } else null
        }
        return topic?.lessonId?.let { Lessons.byId(it) }
    }

    /** Düğmenin yazısı: "Öğren'de çalış: Fa anahtarı notaları" */
    fun title(l: Lesson): String = "Öğren'de çalış: ${l.title}"
}

/**
 * Tur sonucunda tek seferlik widget önerisi (widget.md "Widget önerisi"): öğrenci en az ikinci seri gününde günlük
 * hedefini tamamlamışsa (seri ≥ 2, bugünkü hedef tamam), widget ekli değilse ve aynı anda "Serini koru" teklifi yoksa.
 * Bir kez gösterilir.
 */
object WidgetOffer {
    const val title = "Serini ana ekranda gör"
    const val text = "Telefonunun ana ekranına Solfado'yu ekle; bugünkü hedefini ve serini uygulamayı açmadan görürsün."
    const val howTo = "Nasıl eklenir?"
    const val decline = "Şimdi değil"
    const val sheetTitle = "Ana ekrana widget ekle"
    /** Android adımları (android.md "Bilinçli farklar" › Widget önerisi) */
    val steps = listOf(
        "Ana ekranda boş bir yere basılı tut.",
        "Açılan menüden \"Widget'lar\"a dokun.",
        "Listeden \"Solfado\"yu bul; basılı tutup ana ekrana sürükle.",
    )
    const val done = "Tamam"

    fun shouldOffer(s: Settings, streak: Int, solvedToday: Int, widgetInstalled: Boolean, reminderOffer: Boolean): Boolean =
        !s.widgetOffered && !widgetInstalled && !reminderOffer && streak >= 2 && solvedToday >= s.dailyGoal
}

/** key: FilterCategory ya da "chords" / "rhythmtap" */
data class ResultContent(
    val stars: Int,
    val newBest: Boolean,
    /** "Tur bitti · Harika iş!" */
    val title: String,
    val categoryLabel: String,
    /** Solfie'nin balonu: rekor ya da sonraki yıldız ipucu */
    val solfieText: String,
    val correct: Int,
    val total: Int,
    val pct: Int,
    val points: Int,
    /** "2,4 sn" ya da Ritmi Tut'ta "38 ms" */
    val timeValue: String,
    val timeLabel: String,
    /** Hatalar varsa "Hatalarını tekrar et · 3 soru", yoksa "Yeni tur" */
    val primaryTitle: String,
    val hasWrong: Boolean,
    // Ünvan kartı
    val rank: RankInfo,
    val totalXp: Int,
    val rankNote: String,
    /** Zayıf turda önerilen ders (%60 altı); yoksa düğme görünmez */
    val studyLesson: Lesson?,
) {
    val studyTitle: String? get() = studyLesson?.let { StudySuggestion.title(it) }

    companion object {
        val categoryLabels = mapOf(
            "all" to "Karma Pratik", "treble" to "Sol Anahtarı Pratiği", "bass" to "Fa Anahtarı Pratiği", "rhythm" to "Ritim Pratiği",
            "terms" to "Müzik Terimleri Pratiği", "accidentals" to "Diyez & Bemol Pratiği", "writing" to "Nota Yazımı Pratiği",
            "ear" to "Kulak Pratiği", "chords" to "Akor Pratiği", "rhythmtap" to "Ritmi Tut",
        )

        fun make(
            answers: List<RoundAnswer>, key: String, points: Int, stars: Int, previousBest: Int?, totalXp: Int, questions: List<Question>,
        ): ResultContent {
            val newBest = previousBest?.let { stars > it } ?: false
            val correct = answers.count { it.correct }
            val total = answers.size
            val pct = if (total > 0) jsRound(correct.toDouble() / total * 100) else 0
            val headline = if (pct >= 90) "Harika iş!" else if (pct >= 70) "Çok iyi!" else if (pct >= 50) "Güzel gidiyorsun" else "Tekrarla, oturacak"
            val sum = answers.sumOf { it.timeMs }
            val timeValue: String
            val timeLabel: String
            if (key == "rhythmtap") {
                timeValue = "${if (answers.isEmpty()) 0 else jsRound(sum.toDouble() / answers.size)} ms"
                timeLabel = "Ort. Sapma"
            } else {
                val avg = if (answers.isEmpty()) 0.0 else jsRound(sum.toDouble() / answers.size / 100).toDouble() / 10
                timeValue = "${trNumber(avg)} sn"
                timeLabel = "Ort. Süre"
            }
            val ids = questions.map { it.id }.toSet()
            val wrong = answers.count { !it.correct && it.questionId in ids }
            val r = Ranks.from(totalXp)
            return ResultContent(
                stars = stars, newBest = newBest, title = "Tur bitti · $headline", categoryLabel = categoryLabels[key] ?: "",
                solfieText = if (newBest) "Bu konuda yeni rekor!" else (Stars.nextHint(stars) ?: "Tam puan: 3 yıldız"),
                correct = correct, total = total, pct = pct, points = points, timeValue = timeValue, timeLabel = timeLabel,
                primaryTitle = if (wrong > 0) "Hatalarını tekrar et · $wrong soru" else "Yeni tur", hasWrong = wrong > 0,
                rank = r, totalXp = totalXp,
                rankNote = (if (points > 0) "Bu turda +$points XP. " else "") +
                    (r.nextLabel?.let { "$it ünvanına ${r.toNext} XP kaldı." } ?: "En üst ünvandasın."),
                studyLesson = StudySuggestion.lesson(key, pct, answers, questions),
            )
        }
    }
}

/** Kutlama penceresinin satırları (web Celebration): sırayla ünvan, seviye, hedef, seri */
data class CelebrationRow(val icon: IconName, val title: String, val sub: String, val color: ThemeColor) {
    /** Dolu ikon (hedef ikonu hariç) */
    val filled: Boolean get() = icon != IconName.target
}

val Celebration.rows: List<CelebrationRow>
    get() {
        val out = mutableListOf<CelebrationRow>()
        rankUp?.let { r ->
            out += CelebrationRow(
                IconName.star, "Yeni ünvan: ${r.label}", r.nextLabel?.let { "${r.rank}. ünvan · sırada $it" } ?: "En üst ünvana ulaştın",
                ThemeColor.amberText,
            )
        }
        unlocked?.let { out += CelebrationRow(IconName.sparkles, "Yeni seviye: $it", "Turlarda artık yeni sorular da var", ThemeColor.violetText) }
        if (goalDone) out += CelebrationRow(IconName.target, "Günlük hedef tamam", "Bugünkü çalışmanı bitirdin", ThemeColor.greenText)
        val s = streak
        if (s != null && s != 0) {
            out += CelebrationRow(IconName.flame, "$s günlük seri", if (s == 1) "Yeni bir seri başladı" else "Devam, bozma!", ThemeColor.orangeText)
        }
        return out
    }

/** Kutlama penceresi kendiliğinden kapanır (sn) */
const val celebrationAutoClose = 6.5
