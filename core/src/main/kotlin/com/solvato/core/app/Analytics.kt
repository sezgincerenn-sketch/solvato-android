// Anonim kullanım analitiği (analitik.md): gönderilen olayların listesi ve alanları (tek yer), telefondaki sıra
// (`solvato_analytics_v1`: anahtar, rastgele cihaz kimliği, bekleyen olaylar), toplu gönderim kuralları ve metinler.
// iOS karşılığı App/Analytics.swift; Android'de platform `android`, `open` olayındaki işletim sistemi sürümü Android
// sürümüdür (sunucu alanı `ios` adını taşır). Ad, hesap kimliği, e-posta, öğretmen kodu, IP, konum, cihaz adı ya da
// modeli hiçbir olaya girmez; reklam kimliği kullanılmaz.
package com.solvato.core

import java.util.UUID

object AnalyticsConfig {
    /** Kendi sunucumuz (hesapla aynı Worker, solvato-admin). null yapılırsa hiçbir şey gönderilmez. */
    val serverBase: String? = "https://solvato.solfado.workers.dev"
    const val path = "/v1/events"
    /** Bir istekte en çok olay */
    const val batchLimit = 200
    /** Telefonda bekleyen en çok olay (dolarsa en eskiler atılır) */
    const val queueLimit = 1000
    /** Yanlış nota konumları: turda en çok */
    const val wrongNotesLimit = 10
    /** Olaylardaki platform adı */
    const val platform = "android"
}

/** Cihaz türü */
enum class DeviceForm { phone, tablet;
    val rawValue: String get() = name
}

/** Olaylara eklenen sabit bilgiler: uygulama sürümü ve cihaz türü */
data class AnalyticsContext(val version: String, val form: DeviceForm)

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
    /**
     * `os`: Android sürümü ("14"); `screenReader`: TalkBack açık; `xp`: telefondaki toplam XP, ünvan (1–15) bundan Ranks
     * ile hesaplanır (docs/ozellikler/panel-unvan.md)
     */
    data class Open(
        val os: String, val theme: ThemeMode, val largeText: Boolean, val screenReader: Boolean, val turkish: Boolean, val xp: Int,
    ) : AnalyticsEvent()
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
            is Open -> "open"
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
                is Open -> {
                    val x = maxOf(0, xp)
                    OrderedMap(
                        listOf(
                            "ios" to s(os), "theme" to s(theme.rawValue), "largeText" to JSON.of(largeText),
                            "voiceOver" to JSON.of(screenReader), "lang" to s(if (turkish) "tr" else "other"),
                            "rank" to n(Ranks.from(x).rank), "xp" to n(x),
                        ),
                    )
                }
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
                AnalyticsOff -> OrderedMap()
            }
        }

    companion object {
        /** Olay adı → izin verilen alanlar (sunucu da yalnız bunları kabul eder: solvato-admin worker/src/analytics.ts) */
        val schema: Map<String, List<String>> = mapOf(
            "open" to listOf("ios", "theme", "largeText", "voiceOver", "lang", "rank", "xp"),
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
 * Telefondaki analitik kaydı: anahtar, cihaz kimliği, sıra numarası, bekleyen olaylar, bugünkü çalışma süresi. Ayarlar'da
 * değil ayrı kayıtta: hesapla eşitlenmez ve çıkışta silinmez.
 */
class AnalyticsState {
    /** "Kullanım verisi paylaş" */
    var enabled = true
    /** Rastgele cihaz kimliği; ilk olayda oluşur, kapatınca silinir */
    var device: String? = null
    /** Son verilen sıra numarası (sunucu aynı olayı iki kez saymaz: cihaz + numara) */
    var seq = 0
    /** Gönderilmeyi bekleyen olaylar (en eski önde) */
    var queue: MutableList<JSON> = mutableListOf()
    /** Kullanıcı anahtarı gördü (tanıtım ya da Ana sayfa bildirimi): ancak bundan sonra gönderilir */
    var noticed = false
    /** Güncellemeyle gelen kullanıcı: Ana sayfada bir kez bildirim gösterilecek */
    var needsNotice = false
    /** Çalışma süresi: gün, o günün toplamı (sn), son sayıldığı an (sn) */
    var studyDay = ""
    var studySeconds = 0
    var studyAt = 0L

    fun copy(): AnalyticsState = from(json)

    override fun equals(other: Any?) = other is AnalyticsState && json == other.json
    override fun hashCode() = json.hashCode()

    /**
     * Olay sıraya girer (kapalıysa hiçbir şey olmaz). Çalışma süresi gün gün toplanır; gün değişince önceki günün toplamı
     * tek `study_time` olayı olur. Kimlik yoksa `newId` ile oluşur.
     */
    fun record(e: AnalyticsEvent, at: Date, day: String, context: AnalyticsContext, newId: () -> String = { UUID.randomUUID().toString().uppercase() }) {
        if (!enabled) return
        if (device == null) device = newId()
        rollStudy(day, context)
        if (e is AnalyticsEvent.StudyTime) {
            if (e.seconds <= 0) return
            studyDay = day
            studySeconds += e.seconds
            studyAt = minute(at)
            return
        }
        append(e, minute(at), context)
    }

    /** Gün değiştiyse önceki günün çalışma süresi sıraya girer (zamanı o gün son sayılan an) */
    fun rollStudy(day: String, context: AnalyticsContext) {
        if (!enabled || studyDay.isEmpty() || studyDay == day) return
        if (studySeconds > 0) append(AnalyticsEvent.StudyTime(studySeconds), studyAt, context)
        studyDay = ""
        studySeconds = 0
        studyAt = 0
    }

    private fun append(e: AnalyticsEvent, time: Long, context: AnalyticsContext) {
        val d = device ?: return
        seq += 1
        queue.add(eventJSON(e, d, seq, time, context))
        if (queue.size > AnalyticsConfig.queueLimit) repeat(queue.size - AnalyticsConfig.queueLimit) { queue.removeAt(0) }
    }

    /** Gönderilecek parti (en çok 200 olay); kapalıyken, kullanıcı henüz görmeden ya da sıra boşken null */
    val batch: List<JSON>?
        get() = if (!enabled || !noticed || queue.isEmpty()) null else queue.take(AnalyticsConfig.batchLimit)

    /** Sunucu aldı: bu numaraya kadar olanlar sıradan çıkar (gönderilirken yeni gelenler kalır) */
    fun acknowledge(through: Int, device: String) {
        if (device != this.device) return
        queue.removeAll { (it["seq"]?.int ?: 0) <= through }
    }

    /** Kullanıcı gördü (tanıtım bitti ya da Ana sayfa bildirimi gösterildi) */
    fun onboardingFinished(end: OnboardingEnd) {
        if (needsNotice && end != OnboardingEnd.done) return
        noticed = true
        needsNotice = false
    }

    fun noticeShown() {
        noticed = true
        needsNotice = false
    }

    /**
     * Anahtar açıldı ya da kapandı. Kapanınca bekleyen olaylar, kimlik ve süre silinir; kullanıcı daha önce gönderime izin
     * vermişse son olay (`analytics_off`) döner, yalnız o gönderilir. Açılınca yeni kimlik ilk olayda oluşur.
     */
    fun setEnabled(on: Boolean, at: Date, context: AnalyticsContext): List<JSON>? {
        if (on == enabled) return null
        if (on) {
            enabled = true
            device = null
            return null
        }
        var last: List<JSON>? = null
        val d = device
        if (noticed && d != null) last = listOf(eventJSON(AnalyticsEvent.AnalyticsOff, d, seq + 1, minute(at), context))
        enabled = false
        device = null
        queue = mutableListOf()
        studyDay = ""
        studySeconds = 0
        studyAt = 0
        return last
    }

    // Kayıt
    val json: JSON
        get() {
            val o = OrderedMap<JSON>()
            o["enabled"] = JSON.of(enabled)
            device?.let { o["device"] = JSON.of(it) }
            o["seq"] = JSON.of(seq)
            o["queue"] = JSON.Arr(queue.toList())
            o["noticed"] = JSON.of(noticed)
            o["needsNotice"] = JSON.of(needsNotice)
            o["studyDay"] = JSON.of(studyDay)
            o["studySeconds"] = JSON.of(studySeconds)
            o["studyAt"] = JSON.of(studyAt)
            return JSON.Obj(o)
        }

    companion object {
        const val storageKey = "solvato_analytics_v1"

        /** İlk kez açılış (kayıt yok): tanıtımı daha önce bitirmiş kullanıcı güncellemeyle geldi, bildirim görecek */
        fun initial(onboarded: Boolean): AnalyticsState = AnalyticsState().also { it.needsNotice = onboarded }

        /** Dakikaya yuvarlanmış zaman (sn) */
        fun minute(d: Date): Long = Math.floorDiv(d.epochSecond, 60L) * 60

        /** Bir olayın gönderilen hâli: kimlik, numara, ad, zaman, sürüm, platform, cihaz türü, alanlar */
        fun eventJSON(e: AnalyticsEvent, device: String, seq: Int, time: Long, context: AnalyticsContext): JSON = JSON.Obj(
            OrderedMap(
                listOf(
                    "device" to JSON.of(device), "seq" to JSON.of(seq), "name" to JSON.of(e.name), "time" to JSON.of(time),
                    "version" to JSON.of(context.version), "platform" to JSON.of(AnalyticsConfig.platform),
                    "form" to JSON.of(context.form.rawValue), "props" to JSON.Obj(e.props),
                ),
            ),
        )

        /** İstek gövdesi */
        fun body(events: List<JSON>): JSON = JSON.obj("events" to JSON.Arr(events))

        fun from(j: JSON): AnalyticsState = AnalyticsState().also { s ->
            s.enabled = j["enabled"]?.bool ?: true
            s.device = j["device"]?.string
            s.seq = j["seq"]?.int ?: 0
            s.queue = (j["queue"]?.array ?: emptyList()).toMutableList()
            s.noticed = j["noticed"]?.bool ?: false
            s.needsNotice = j["needsNotice"]?.bool ?: false
            s.studyDay = j["studyDay"]?.string ?: ""
            s.studySeconds = j["studySeconds"]?.int ?: 0
            s.studyAt = j["studyAt"]?.long ?: 0
        }
    }
}

/** Analitik metinleri (tanıtım kartı, Ayarlar satırı, Ana sayfa bildirimi) */
object AnalyticsText {
    const val cardTitle = "Gizlilik"
    const val toggle = "Uygulamayı geliştirmemize yardım et"
    const val toggleSub = "Hangi ekranların kullanıldığını adsız olarak paylaşır. Adın ve ilerlemen kimseyle eşleştirilmez."
    const val settingsRow = "Kullanım verisi paylaş"
    const val settingsSub = "Adsız; ayrıntı Gizlilik'te"
    const val notice = "Yeni: adsız kullanım verisi. Ayarlar'dan kapatabilirsin."
}
