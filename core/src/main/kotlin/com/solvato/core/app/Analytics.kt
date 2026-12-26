// Kimliksiz kullanım sayımları (solvato-ios docs/ozellikler/analitik.md, veri-kullanici-hesabinda.md): gönderilen olayların
// listesi ve alanları (tek yer), telefondaki sıra (`solvato_analytics_v1`), bir kez / günde bir / haftada bir kuralları,
// toplu gönderim ve metinler. Olaylarda cihazı ya da kişiyi ayırt eden hiçbir alan yok (numara, sıra, saat yok; zaman
// yalnız gün). iOS karşılığı App/Analytics.swift; Android'de platform `android`. Reklam kimliği kullanılmaz.
package com.solvato.core

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

object AnalyticsConfig {
    /** Kendi sunucumuz (Cloudflare Worker, solvato-admin). null yapılırsa hiçbir şey gönderilmez. */
    val serverBase: String? = "https://solvato.solfado.workers.dev"
    const val path = "/v1/counts"
    /** Bir istekte en çok olay */
    const val batchLimit = 200
    /** Telefonda bekleyen en çok olay (dolarsa en eskiler atılır) */
    const val queueLimit = 1000
    /** Yanlış nota konumları: turda en çok */
    const val wrongNotesLimit = 10
    /** Son ünvana bu kadar XP kalınca "yaklaştı" sayılır (panelin eşiği) */
    const val nearXP = 2000
    /** Kurulumdan kaç gün sonraki açılış sayılır */
    val returnDays = listOf(1, 7, 30)
    /** İstekteki platform adı */
    const val platform = "android"
}

/** Cihaz türü */
enum class DeviceForm { phone, tablet;
    val rawValue: String get() = name
}

/** Haftalık dağılım sayımları için telefonun o anki durumu. Her alan ayrı bir sayım olarak gider, birlikte görünmez. */
data class AnalyticsProfile(
    val xp: Int,
    /** Uygulama sürümü ("1.1") ve işletim sistemi ("android-15") */
    val app: String, val os: String,
    val theme: ThemeMode, val largeText: Boolean,
    /** TalkBack açık (sunucudaki alan adı iOS'la ortak: voiceOver) */
    val voiceOver: Boolean,
    val turkish: Boolean,
) {
    /** XP gönderilmez: yalnız ünvanın sırası (1–15) ve son ünvana yaklaşıp yaklaşmadığı */
    val fields: List<Pair<String, String>>
        get() {
            val x = maxOf(0, xp)
            val last = Ranks.all.last().first
            return listOf(
                "rank" to "${Ranks.from(x).rank}", "nearLast" to "${x < last && x >= last - AnalyticsConfig.nearXP}", "app" to app, "os" to os,
                "theme" to theme.rawValue, "largeText" to "$largeText", "voiceOver" to "$voiceOver", "lang" to if (turkish) "tr" else "other",
            )
        }
}

/** Cihazda ilk kez olunca bir kez sayılanlar (`first`) */
enum class FirstTime(val rawValue: String) {
    roundStarted("round_started"), roundFinished("round_finished"), account("account"), teacherCode("teacher_code"), reminder("reminder");

    companion object {
        fun from(raw: String?): FirstTime? = entries.firstOrNull { it.rawValue == raw }
    }
}

/** Turun türü (round_end, round_exit) */
enum class RoundKind {
    /** Konu turu (Karışık, Sol Anahtarı… ya da zayıf notalar / hataların tekrarı) */
    topic,
    /** Akor turu */
    chord,
    /** Ritmi Tut */
    rhythm,
    /** Günün meydan okuması */
    daily,
    /** Kodla meydan okuma */
    challenge,
    /** Akor düellosu (oyun) */
    duel;

    val rawValue: String get() = name
}

/** Tanıtım nasıl bitti */
enum class OnboardingEnd {
    /** "Başlayalım" (ya da tanıtımda var olan hesaba girildi) */
    done,
    /** "Atla" */
    skipped,
    /** "Ben öğretmenim" */
    teacher;

    val rawValue: String get() = name
}

/** Hesap olayı (sağlayıcı ve hesap kimliği gönderilmez) */
enum class AccountAction { created, signin, signout, deleted;
    val rawValue: String get() = name
}

/** Gönderilen olaylar. Alanlar `props`'ta; başka hiçbir şey eklenmez. */
sealed class AnalyticsEvent {
    /** O gün / o takvim haftası ilk açılış */
    data object ActiveDay : AnalyticsEvent()
    data object ActiveWeek : AnalyticsEvent()
    /** İlk kurulum (bir kez) */
    data object Install : AnalyticsEvent()
    /** Kurulumdan tam 1, 7 ya da 30 gün sonra açıldı; `cohortWeek`: kurulum haftasının pazartesisi */
    data class Returned(val day: Int, val cohortWeek: String) : AnalyticsEvent()
    data class First(val what: FirstTime) : AnalyticsEvent()
    /** Haftalık dağılımın tek alanı */
    data class WeekProfile(val field: String, val value: String) : AnalyticsEvent()
    data class OnboardingStepEvent(val step: OnboardingStep) : AnalyticsEvent()
    data class OnboardingEndEvent(val end: OnboardingEnd, val level: Int, val clef: ClefChoice, val goal: Int) : AnalyticsEvent()
    data class RoundEnd(
        val kind: RoundKind, val topic: String, val level: Int, val questions: Int, val correct: Int, val seconds: Int,
        val wrongNotes: List<String>,
    ) : AnalyticsEvent()
    data class RoundExit(val kind: RoundKind, val topic: String, val answered: Int) : AnalyticsEvent()
    data class LessonOpen(val id: String) : AnalyticsEvent()
    /** Çalışma süresi. Telefonda gün gün toplanır, gün bitince bir kez gönderilir (sıraya doğrudan girmez). */
    data class StudyTime(val seconds: Int) : AnalyticsEvent()
    data class TeacherCodeEvent(val applied: Boolean) : AnalyticsEvent()
    data class Reminder(val on: Boolean) : AnalyticsEvent()
    data class Account(val action: AccountAction) : AnalyticsEvent()
    /** Kullanım verisi kapatıldı (son olay) */
    data object AnalyticsOff : AnalyticsEvent()

    val name: String
        get() = when (this) {
            ActiveDay -> "active_day"
            ActiveWeek -> "active_week"
            Install -> "install"
            is Returned -> "return"
            is First -> "first"
            is WeekProfile -> "week_profile"
            is OnboardingStepEvent -> "onboarding_step"
            is OnboardingEndEvent -> "onboarding_end"
            is RoundEnd -> "round_end"
            is RoundExit -> "round_exit"
            is LessonOpen -> "lesson_open"
            is StudyTime -> "study_time"
            is TeacherCodeEvent -> "teacher_code"
            is Reminder -> "reminder"
            is Account -> "account"
            AnalyticsOff -> "analytics_off"
        }

    val props: OrderedMap<JSON>
        get() {
            fun n(i: Int) = JSON.of(i)
            fun s(x: String) = JSON.of(x)
            return when (this) {
                ActiveDay, ActiveWeek, Install, AnalyticsOff -> OrderedMap()
                is Returned -> OrderedMap(listOf("day" to n(day), "cohortWeek" to s(cohortWeek)))
                is First -> OrderedMap(listOf("what" to s(what.rawValue)))
                is WeekProfile -> OrderedMap(listOf("field" to s(this.field), "value" to s(this.value)))
                is OnboardingStepEvent -> OrderedMap(listOf("step" to s(step.analyticsName)))
                is OnboardingEndEvent -> OrderedMap(listOf("result" to s(end.rawValue), "level" to n(level), "clef" to s(clef.rawValue), "goal" to n(goal)))
                is RoundEnd -> OrderedMap(
                    listOf(
                        "kind" to s(kind.rawValue), "topic" to s(topic), "level" to n(level), "questions" to n(questions),
                        "correct" to n(correct), "seconds" to n(seconds),
                        "wrong" to JSON.Arr(wrongNotes.take(AnalyticsConfig.wrongNotesLimit).map { s(it) }),
                    ),
                )
                is RoundExit -> OrderedMap(listOf("kind" to s(kind.rawValue), "topic" to s(topic), "answered" to n(answered)))
                is LessonOpen -> OrderedMap(listOf("lesson" to s(id)))
                is StudyTime -> OrderedMap(listOf("seconds" to n(seconds)))
                is TeacherCodeEvent -> OrderedMap(listOf("action" to s(if (applied) "applied" else "removed")))
                is Reminder -> OrderedMap(listOf("action" to s(if (on) "on" else "off")))
                is Account -> OrderedMap(listOf("action" to s(action.rawValue)))
            }
        }

    /** Bu olay hangi "ilk kez" sayımlarını getirir */
    internal val firsts: List<FirstTime>
        get() = when (this) {
            is RoundEnd -> listOf(FirstTime.roundStarted, FirstTime.roundFinished)
            is RoundExit -> listOf(FirstTime.roundStarted)
            is Account -> if (action == AccountAction.created || action == AccountAction.signin) listOf(FirstTime.account) else emptyList()
            is TeacherCodeEvent -> if (applied) listOf(FirstTime.teacherCode) else emptyList()
            is Reminder -> if (on) listOf(FirstTime.reminder) else emptyList()
            else -> emptyList()
        }

    companion object {
        /** Olay adı → izin verilen alanlar (sunucu da yalnız bunları kabul eder: solvato-admin worker/src/analytics.ts) */
        val schema: Map<String, List<String>> = mapOf(
            "active_day" to emptyList(),
            "active_week" to emptyList(),
            "install" to emptyList(),
            "return" to listOf("day", "cohortWeek"),
            "first" to listOf("what"),
            "week_profile" to listOf("field", "value"),
            "onboarding_step" to listOf("step"),
            "onboarding_end" to listOf("result", "level", "clef", "goal"),
            "round_end" to listOf("kind", "topic", "level", "questions", "correct", "seconds", "wrong"),
            "round_exit" to listOf("kind", "topic", "answered"),
            "lesson_open" to listOf("lesson"),
            "study_time" to listOf("seconds"),
            "teacher_code" to listOf("action"),
            "reminder" to listOf("action"),
            "account" to listOf("action"),
            "analytics_off" to emptyList(),
        )
    }
}

/** Huni adımının adı (panelde sırasıyla) */
val OnboardingStep.analyticsName: String
    get() = when (this) {
        OnboardingStep.intro -> "intro"
        OnboardingStep.try1 -> "do"
        OnboardingStep.try2 -> "sol"
        OnboardingStep.teacher -> "teacher"
        OnboardingStep.setup -> "setup"
        OnboardingStep.done -> "done"
    }

/** Tur olaylarının yardımcıları */
object RoundAnalytics {
    /** Yanlış cevaplanan nota sorularının porte konumları ("treble:70"), sırasıyla, tekrarsız, en çok 10 */
    fun wrongNotes(results: List<SessionResult>): List<String> {
        val out = mutableListOf<String>()
        for (r in results) {
            if (r.correct || r.category != QuestionCategory.noteIdentification) continue
            val c = r.clef ?: continue
            val y = r.noteY ?: continue
            val k = "${c.rawValue}:$y"
            if (k !in out) out.add(k)
            if (out.size == AnalyticsConfig.wrongNotesLimit) break
        }
        return out
    }

    /** Konu turunun adı: konu (`treble`…), zayıf notalar `weak`, hataların tekrarı `retry` */
    fun topic(cat: FilterCategory, label: String?): String = when (label) {
        "Zayıf notalar" -> "weak"
        "Hataların tekrarı" -> "retry"
        else -> cat.rawValue
    }

    /** Cevapların toplam süresi (sn) */
    fun seconds(ms: List<Int>): Int = swiftRoundInt(ms.sum().toDouble() / 1000)
}

/**
 * Telefondaki kayıt: anahtar, bekleyen olaylar, bugünkü çalışma süresi ve "bir kez" sayımlarının işaretleri. İşaretler ve
 * kurulum günü yalnız telefonda durur. Ayarlar'da değil ayrı kayıtta: eşitlenmez ve çıkışta silinmez.
 */
class AnalyticsState {
    /** "Kullanım verisi paylaş" */
    var enabled = true
        private set
    /** Gönderilmeyi bekleyen olaylar (en eski önde) */
    var queue: List<JSON> = emptyList()
        private set
    /** Şimdiye kadar sıradan çıkan olay sayısı (yalnız bellekte; gönderilirken sıra değişirse yanlış olay silinmesin) */
    private var removed = 0
    /** Kullanıcı anahtarı gördü (tanıtım ya da Ana sayfa bildirimi): ancak bundan sonra gönderilir */
    var noticed = false
    /** Güncellemeyle gelen kullanıcı: Ana sayfada bir kez bildirim gösterilecek */
    var needsNotice = false
    /** Çalışma süresi: gün ve o günün toplamı (sn) */
    var studyDay = ""
        private set
    var studySeconds = 0
        private set
    /** Kurulum günü; güncellemeyle gelen kurulumda boş (kurulum ve geri gelme sayılmaz) */
    private var installDay = ""
    /** Kurulum henüz sayılmadı (yalnız yeni kurulumda true başlar) */
    private var isNew = false
    /** En son sayılan gün ve hafta (pazartesi) */
    private var activeDay = ""
    private var activeWeek = ""
    /** Daha önce olmuş "ilk"ler */
    private var done: Set<FirstTime> = emptySet()

    override fun equals(other: Any?) = other is AnalyticsState && json == other.json
    override fun hashCode() = json.hashCode()

    /** Uygulama açıldı ya da öne geldi: gün, hafta, kurulum, geri gelme ve haftalık dağılım gerekiyorsa bir kez sayılır */
    fun opened(now: Now, profile: AnalyticsProfile) {
        val day = now.clock.dayKey(now.date)
        rollStudy(day)
        if (!enabled) return
        if (isNew) {
            isNew = false
            installDay = day
            append(AnalyticsEvent.Install, day)
        }
        if (day == activeDay) return
        activeDay = day
        append(AnalyticsEvent.ActiveDay, day)
        val install = runCatching { LocalDate.parse(installDay) }.getOrNull()
        if (install != null) {
            val passed = ChronoUnit.DAYS.between(install, LocalDate.parse(day)).toInt()
            if (passed in AnalyticsConfig.returnDays) {
                append(AnalyticsEvent.Returned(passed, monday(install)), day)
            }
        }
        val week = monday(LocalDate.parse(day))
        if (week == activeWeek) return
        activeWeek = week
        append(AnalyticsEvent.ActiveWeek, day)
        for ((f, v) in profile.fields) append(AnalyticsEvent.WeekProfile(f, v), day)
    }

    /**
     * Olay sıraya girer (kapalıysa yalnız "ilk kez" işaretlenir). Çalışma süresi gün gün toplanır; gün değişince önceki
     * günün toplamı tek `study_time` olayı olur.
     */
    fun record(e: AnalyticsEvent, day: String) {
        val new = e.firsts.filter { it !in done }
        done = done + new
        if (!enabled) return
        rollStudy(day)
        if (e is AnalyticsEvent.StudyTime) {
            if (e.seconds <= 0) return
            studyDay = day
            studySeconds += e.seconds
            return
        }
        append(e, day)
        for (f in new) append(AnalyticsEvent.First(f), day)
    }

    /** Gün değiştiyse önceki günün çalışma süresi o günün tarihiyle sıraya girer */
    fun rollStudy(day: String) {
        if (!enabled || studyDay.isEmpty() || studyDay == day) return
        if (studySeconds > 0) append(AnalyticsEvent.StudyTime(studySeconds), studyDay)
        studyDay = ""
        studySeconds = 0
    }

    private fun append(e: AnalyticsEvent, day: String) {
        queue = queue + eventJSON(e, day)
        drop(queue.size - AnalyticsConfig.queueLimit)
    }

    private fun drop(n: Int) {
        if (n <= 0) return
        queue = queue.drop(n)
        removed += n
    }

    private fun monday(d: LocalDate): String = d.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()

    /** Gönderilecek parti: olaylar ve gönderilince sıradan nereye kadar çıkılacağı */
    class Batch internal constructor(val events: List<JSON>, internal val end: Int)

    /** En çok 200 olay; kapalıyken, kullanıcı henüz görmeden ya da sıra boşken null */
    val batch: Batch?
        get() {
            if (!enabled || !noticed || queue.isEmpty()) return null
            val e = queue.take(AnalyticsConfig.batchLimit)
            return Batch(e, removed + e.size)
        }

    /** Sunucu aldı: partidekiler sıradan çıkar (gönderilirken yeni gelenler kalır) */
    fun acknowledge(b: Batch) = drop(minOf(b.end - removed, queue.size))

    /** Kullanıcı gördü (tanıtım bitti ya da Ana sayfa bildirimi gösterildi) */
    fun onboardingFinished(end: OnboardingEnd) {
        if (needsNotice && end != OnboardingEnd.done) return
        noticeShown()
    }

    fun noticeShown() {
        noticed = true
        needsNotice = false
    }

    /**
     * Anahtar açıldı ya da kapandı. Kapanınca bekleyen olaylar ve süre silinir; kullanıcı daha önce gönderime izin
     * vermişse son olay (`analytics_off`) döner, yalnız o gönderilir.
     */
    fun setEnabled(on: Boolean, day: String): List<JSON>? {
        if (on == enabled) return null
        enabled = on
        if (on) return null
        drop(queue.size)
        studyDay = ""
        studySeconds = 0
        return if (noticed) listOf(eventJSON(AnalyticsEvent.AnalyticsOff, day)) else null
    }

    // Kayıt
    val json: JSON
        get() = JSON.obj(
            "format" to JSON.of(format),
            "enabled" to JSON.of(enabled),
            "queue" to JSON.Arr(queue),
            "noticed" to JSON.of(noticed),
            "needsNotice" to JSON.of(needsNotice),
            "studyDay" to JSON.of(studyDay),
            "studySeconds" to JSON.of(studySeconds),
            "installDay" to JSON.of(installDay),
            "isNew" to JSON.of(isNew),
            "activeDay" to JSON.of(activeDay),
            "activeWeek" to JSON.of(activeWeek),
            "done" to JSON.Arr(FirstTime.entries.filter { it in done }.map { JSON.of(it.rawValue) }),
        )

    companion object {
        const val storageKey = "solvato_analytics_v1"
        /** Kaydın biçimi: 2 = kimliksiz. Daha eskisi cihaz numarası taşırdı; okunurken numara ve bekleyenler atılır. */
        const val format = 2

        /**
         * Uygulama açılırken kayıt. `saved` yoksa yeni kurulum ya da analitik öncesi sürümden güncelleme (tanıtım bitmiş);
         * eski biçimdeyse güncelleme. Güncellemede kurulum, geri gelme ve daha önce yapılmış ilkler (`done`) sayılmaz.
         */
        fun start(saved: JSON?, onboarded: Boolean, done: Set<FirstTime>): AnalyticsState {
            if (saved != null && (saved["format"]?.int ?: 0) >= format) return from(saved)
            return AnalyticsState().also { s ->
                if (saved != null) {
                    s.enabled = saved["enabled"]?.bool ?: true
                    s.noticed = saved["noticed"]?.bool ?: false
                    s.needsNotice = saved["needsNotice"]?.bool ?: false
                    s.done = done
                } else if (onboarded) {
                    s.needsNotice = true
                    s.done = done
                } else {
                    s.isNew = true
                }
            }
        }

        /** Bir olayın gönderilen hâli: ad, gün, alanlar. Başka hiçbir şey yok. */
        fun eventJSON(e: AnalyticsEvent, day: String): JSON =
            JSON.obj("name" to JSON.of(e.name), "day" to JSON.of(day), "props" to JSON.Obj(e.props))

        /** İstek gövdesi: platform, cihaz türü (telefon / tablet) ve sayımlar */
        fun body(events: List<JSON>, form: DeviceForm): JSON = JSON.obj(
            "platform" to JSON.of(AnalyticsConfig.platform), "form" to JSON.of(form.rawValue), "counts" to JSON.Arr(events),
        )

        internal fun from(j: JSON): AnalyticsState = AnalyticsState().also { s ->
            s.enabled = j["enabled"]?.bool ?: true
            s.queue = j["queue"]?.array ?: emptyList()
            s.noticed = j["noticed"]?.bool ?: false
            s.needsNotice = j["needsNotice"]?.bool ?: false
            s.studyDay = j["studyDay"]?.string ?: ""
            s.studySeconds = j["studySeconds"]?.int ?: 0
            s.installDay = j["installDay"]?.string ?: ""
            s.isNew = j["isNew"]?.bool ?: false
            s.activeDay = j["activeDay"]?.string ?: ""
            s.activeWeek = j["activeWeek"]?.string ?: ""
            s.done = (j["done"]?.array ?: emptyList()).mapNotNull { FirstTime.from(it.string) }.toSet()
        }
    }
}

/** Kullanım sayımlarının kaydı (uygulama açılırken bir kez) */
fun AppModel.startAnalytics(): AnalyticsState {
    val done = mutableSetOf<FirstTime>()
    if (stats.totalSessions > 0) done += listOf(FirstTime.roundStarted, FirstTime.roundFinished)
    if (persistence.loadAccount() != null || persistence.loadSyncState() != null) done += FirstTime.account
    if (settings.teacherCode.isNotEmpty()) done += FirstTime.teacherCode
    if (settings.reminder) done += FirstTime.reminder
    return AnalyticsState.start(persistence.loadAnalytics(), settings.onboarded, done)
}

/** Analitik metinleri (tanıtım kartı, Ayarlar satırı, Ana sayfa bildirimi) */
object AnalyticsText {
    const val cardTitle = "Gizlilik"
    const val toggle = "Uygulamayı geliştirmemize yardım et"
    const val toggleSub = "Solfado'yu geliştirebilmemiz için hangi ekranların ne kadar kullanıldığını kimliksiz sayılar olarak gönderir. Seni ya da cihazını tanıtan hiçbir şey gitmez."
    const val settingsRow = "Kullanım verisi paylaş"
    const val settingsSub = "Kimliksiz sayılar; ayrıntı Gizlilik'te"
    const val notice = "Yeni: adsız kullanım verisi. Ayarlar'dan kapatabilirsin."
}
