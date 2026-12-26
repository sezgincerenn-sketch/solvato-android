// Kimliksiz kullanım sayımları (analitik.md): olayların alanları listedekilerden ibaret (cihaz numarası, saat, ad, öğretmen
// kodu hiçbir olayda yok), günde bir / haftada bir / bir kez kuralları, güncellemeyle gelen kurulumlar, sıra ve parti
// sınırları, kapatınca silinme, kullanıcı görmeden gönderilmemesi, AppModel'in tetiklediği olaylar. iOS: AnalyticsTests.
// Android farkı: platform "android".
package com.solvato.core

import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class AnalyticsTest {
    private val clock = DayClock(ZoneId.of("Europe/Istanbul"))
    private val profile = AnalyticsProfile(1200, "1.1", "android-15", ThemeMode.dark, largeText = true, voiceOver = false, turkish = true)
    private val d0 = "2026-11-18"

    private fun names(s: AnalyticsState) = s.queue.mapNotNull { it["name"]?.string }
    private fun firsts(s: AnalyticsState) = s.queue.filter { it["name"]?.string == "first" }.mapNotNull { it["props"]?.get("what")?.string }
    /** 18 Kasım 2026 Çarşamba + `d` gün */
    private fun at(d: Int, hour: Long = 10) = Now(clock.date(2026, 11, 18 + d).plusSeconds(hour * 3600), clock)
    private fun fresh() = AnalyticsState.start(null, false, emptySet())

    // Alanlar
    @Test fun everyEventHasOnlyListedFields() {
        val all: List<AnalyticsEvent> = listOf(
            AnalyticsEvent.ActiveDay, AnalyticsEvent.ActiveWeek, AnalyticsEvent.Install, AnalyticsEvent.Returned(7, "2026-11-16"),
            AnalyticsEvent.First(FirstTime.account), AnalyticsEvent.WeekProfile("rank", "5"),
            AnalyticsEvent.OnboardingStepEvent(OnboardingStep.setup),
            AnalyticsEvent.OnboardingEndEvent(OnboardingEnd.skipped, 2, ClefChoice.bass, 20),
            AnalyticsEvent.RoundEnd(RoundKind.topic, "treble", 1, 10, 7, 31, listOf("treble:70")),
            AnalyticsEvent.RoundExit(RoundKind.chord, "chords", 3), AnalyticsEvent.LessonOpen("notes-treble"), AnalyticsEvent.StudyTime(60),
            AnalyticsEvent.TeacherCodeEvent(true), AnalyticsEvent.Reminder(false), AnalyticsEvent.Account(AccountAction.signin),
            AnalyticsEvent.AnalyticsOff,
        )
        assertEquals(AnalyticsEvent.schema.keys, all.map { it.name }.toSet(), "her olayın şeması var")
        for (e in all) {
            assertEquals(AnalyticsEvent.schema[e.name], e.props.keys, e.name)
            assertEquals(listOf("name", "day", "props"), AnalyticsState.eventJSON(e, d0).obj?.keys, "kimlik, numara, saat yok")
        }
        assertEquals("""{"platform":"android","form":"tablet","counts":[]}""", AnalyticsState.body(emptyList(), DeviceForm.tablet).serialized)
        assertEquals("/v1/counts", AnalyticsConfig.path)
    }

    @Test fun profileCarriesRankNotXP() {
        fun f(xp: Int) = profile.copy(xp = xp).fields.toMap()
        assertEquals(
            mapOf(
                "rank" to "5", "nearLast" to "false", "app" to "1.1", "os" to "android-15", "theme" to "dark", "largeText" to "true",
                "voiceOver" to "false", "lang" to "tr",
            ),
            f(1200),
        )
        assertEquals("1", f(-5)["rank"])
        assertEquals("false", f(19_999)["nearLast"])
        assertEquals("true", f(20_000)["nearLast"])
        assertEquals("false", f(22_000)["nearLast"], "son ünvanda")
        assertEquals("15", f(22_000)["rank"])
        assertEquals(15, Ranks.all.size, "panel listesi (solvato-admin stats.ts RANKS) de 15")
    }

    @Test fun noPersonalDataInEvents() {
        val (m, events) = model()
        m.editSettings {
            it.name = "Zeynep Öztürk"
            it.teacherCode = "AB12-CD34"
        }
        m.finishOnboarding(OnboardingEnd.done)
        m.startQuiz(FilterCategory.treble)
        m.completeQuiz(m.sessionQuestions.map { SessionResult(it, false, 1500) })
        m.openLesson("notes-treble")
        m.editSettings { it.removeTeacherCode() }
        m.track(AnalyticsEvent.Account(AccountAction.created))
        val s = fresh()
        for (e in events) s.record(e, d0)
        val text = AnalyticsState.body(s.queue, DeviceForm.phone).serialized
        for (secret in listOf("Zeynep", "Öztürk", "AB12", "CD34", "apple", "google", "device", "seq", "time\"")) {
            assertFalse(text.contains(secret), secret)
        }
        assertEquals(listOf("teacher_code", "onboarding_end", "round_end", "lesson_open", "teacher_code", "account"), events.map { it.name })
    }

    // Bir kez, günde bir, haftada bir
    @Test fun openedCounts() {
        var s = fresh()
        s.opened(at(0), profile)
        assertEquals(listOf("install", "active_day", "active_week") + List(8) { "week_profile" }, names(s))
        val first = s.queue.size
        s.opened(at(0, 22), profile)
        assertEquals(first, s.queue.size, "aynı gün ikinci açılış sayılmaz")

        // Kaydedilip okununca da bir kez
        s = AnalyticsState.from(JSON.parse(s.json.serialized))
        val after = mutableMapOf<Int, List<String>>()
        for (d in 1..40) {
            val n = s.queue.size
            s.opened(at(d), profile)
            after[d] = names(s).drop(n).filter { it != "week_profile" }
        }
        assertEquals(listOf("active_day", "return"), after[1])
        assertEquals(listOf("active_day"), after[2])
        assertEquals(listOf("active_day", "active_week"), after[5], "pazartesi")
        assertEquals(listOf("active_day", "return"), after[7])
        assertEquals(listOf("active_day", "return"), after[30])
        fun count(n: String) = names(s).count { it == n }
        assertEquals(3, count("return"))
        assertEquals(1, count("install"))
        assertEquals(41, count("active_day"))
        assertEquals(7, count("active_week"), "7 pazartesi haftası")
        assertEquals(56, count("week_profile"))
        val r = s.queue.filter { it["name"]?.string == "return" }
        assertEquals(listOf(1, 7, 30), r.map { it["props"]?.get("day")?.int })
        assertTrue(r.all { it["props"]?.get("cohortWeek")?.string == "2026-11-16" })
        assertEquals("2026-12-18", r.last()["day"]?.string)
    }

    @Test fun returnOnlyOnExactDay() {
        val s = fresh()
        for (d in listOf(0, 3, 8)) s.opened(at(d), profile)
        assertFalse("return" in names(s))
    }

    @Test fun firstsOncePerKind() {
        val s = fresh()
        val round = AnalyticsEvent.RoundEnd(RoundKind.topic, "treble", 1, 10, 7, 31, emptyList())
        for (e in listOf(
            AnalyticsEvent.RoundExit(RoundKind.topic, "bass", 2), round, round, AnalyticsEvent.Account(AccountAction.signout),
            AnalyticsEvent.Account(AccountAction.signin), AnalyticsEvent.Account(AccountAction.created), AnalyticsEvent.TeacherCodeEvent(false),
            AnalyticsEvent.TeacherCodeEvent(true), AnalyticsEvent.TeacherCodeEvent(true), AnalyticsEvent.Reminder(false), AnalyticsEvent.Reminder(true),
        )) s.record(e, d0)
        assertEquals(listOf("round_started", "round_finished", "account", "teacher_code", "reminder"), firsts(s))
    }

    /**
     * Eski sürümden güncellenen kurulum: cihaz numarası ve bekleyen eski olaylar atılır; kurulum, geri gelme ve daha önce
     * yapılmış ilkler sayılmaz
     */
    @Test fun upgrade() {
        val store = MemoryStore()
        val p = Persistence(store)
        store.write(
            AnalyticsState.storageKey,
            """{"enabled":true,"device":"cihaz-1","seq":9,"queue":[{"device":"cihaz-1","seq":9,"name":"open"}],"noticed":true,"needsNotice":false}""",
        )
        val now = at(0)
        val m = AppModel(p, seededRandom(3u)) { now }
        m.stats = m.stats.copy().also { it.totalSessions = 4 }
        m.editSettings { it.reminder = true }
        val s = m.startAnalytics()
        assertTrue(s.noticed)
        assertTrue(s.queue.isEmpty())
        assertFalse(s.json.serialized.contains("cihaz-1"), "numara silinir")
        for (d in listOf(0, 1, 7, 30)) s.opened(at(d), profile)
        s.record(AnalyticsEvent.RoundExit(RoundKind.topic, "bass", 2), "2026-12-18")
        s.record(AnalyticsEvent.Reminder(true), "2026-12-18")
        s.record(AnalyticsEvent.TeacherCodeEvent(true), "2026-12-18")
        assertFalse("install" in names(s))
        assertFalse("return" in names(s))
        assertEquals(listOf("teacher_code"), firsts(s))
        p.save(s)
        assertEquals(s, m.startAnalytics())
    }

    @Test fun disabledKeepsRemembering() {
        // Kapalıyken ilk kez yapılan şey, açıldıktan sonra "ilk" sayılmaz
        val s = fresh()
        s.setEnabled(false, d0)
        s.record(AnalyticsEvent.Reminder(true), d0)
        assertTrue(s.queue.isEmpty())
        s.setEnabled(true, d0)
        s.record(AnalyticsEvent.Reminder(true), d0)
        assertEquals(listOf("reminder"), names(s))
    }

    // Sıra
    @Test fun queueLimitsAndBatches() {
        val s = AnalyticsState()
        s.noticed = true
        fun lesson() = s.queue[0]["props"]?.get("lesson")?.string
        for (i in 1..1005) s.record(AnalyticsEvent.LessonOpen("l$i"), d0)
        assertEquals(AnalyticsConfig.queueLimit, s.queue.size, "dolunca en eskiler atılır")
        assertEquals("l6", lesson())
        val b = s.batch!!
        assertEquals(200, b.events.size)
        // Gönderilirken yeni olay geldi (dolu sıradan bir eski düştü): yalnız gönderilenler çıkar
        s.record(AnalyticsEvent.LessonOpen("yeni"), d0)
        s.acknowledge(b)
        assertEquals(801, s.queue.size)
        assertEquals("l206", lesson())
        s.acknowledge(b)
        assertEquals(801, s.queue.size)
        // Gönderilirken kapatılıp açıldı: eski yanıt yeni sırayı silmez
        val old = s.batch!!
        s.setEnabled(false, d0)
        s.setEnabled(true, d0)
        s.record(AnalyticsEvent.LessonOpen("x"), d0)
        s.acknowledge(old)
        assertEquals(1, s.queue.size)
    }

    @Test fun nothingSentBeforeUserSawToggle() {
        val s = fresh()
        assertFalse(s.needsNotice)
        s.record(AnalyticsEvent.OnboardingStepEvent(OnboardingStep.intro), d0)
        assertNull(s.batch)
        s.onboardingFinished(OnboardingEnd.skipped)
        assertNotNull(s.batch)
        val u = AnalyticsState.start(null, true, emptySet())
        assertTrue(u.needsNotice)
        u.record(AnalyticsEvent.LessonOpen("x"), d0)
        u.onboardingFinished(OnboardingEnd.skipped)
        assertNull(u.batch)
        u.noticeShown()
        assertFalse(u.needsNotice)
        assertNotNull(u.batch)
    }

    @Test fun turnOffDeletesQueue() {
        val s = AnalyticsState()
        s.noticed = true
        s.record(AnalyticsEvent.LessonOpen("x"), d0)
        s.record(AnalyticsEvent.StudyTime(30), d0)
        val last = s.setEnabled(false, d0)
        assertEquals(listOf("""{"name":"analytics_off","day":"2026-11-18","props":{}}"""), last?.map { it.serialized }, "yalnız son olay")
        assertTrue(s.queue.isEmpty())
        assertEquals(0, s.studySeconds)
        s.record(AnalyticsEvent.LessonOpen("y"), d0)
        s.opened(at(0), profile)
        assertTrue(s.queue.isEmpty())
        assertNull(s.batch)
        assertNull(s.setEnabled(true, d0))
        s.record(AnalyticsEvent.LessonOpen("z"), d0)
        assertEquals(1, s.queue.size)
    }

    @Test fun turnOffInOnboardingSendsNothing() {
        val s = fresh()
        s.record(AnalyticsEvent.OnboardingStepEvent(OnboardingStep.intro), d0)
        assertNull(s.setEnabled(false, d0), "kullanıcı henüz izin vermedi: kapatma olayı da gitmez")
        s.onboardingFinished(OnboardingEnd.done)
        assertNull(s.batch)
    }

    @Test fun studyTimeOncePerDay() {
        val s = AnalyticsState()
        s.record(AnalyticsEvent.StudyTime(100), d0)
        s.record(AnalyticsEvent.StudyTime(50), d0)
        assertTrue(s.queue.isEmpty(), "gün bitmeden gönderilmez")
        s.opened(at(1), profile)
        assertEquals(listOf("study_time", "active_day"), names(s).take(2))
        assertEquals(150, s.queue[0]["props"]?.get("seconds")?.int)
        assertEquals(d0, s.queue[0]["day"]?.string, "o günün tarihiyle")
        val n = s.queue.size
        s.rollStudy("2026-11-20")
        assertEquals(n, s.queue.size, "çalışılmayan gün için olay yok")
    }

    @Test fun stateRoundTrip() {
        val s = fresh()
        s.opened(at(0), profile)
        s.record(AnalyticsEvent.Reminder(true), d0)
        s.record(AnalyticsEvent.StudyTime(9), d0)
        assertEquals(s, AnalyticsState.from(JSON.parse(s.json.serialized)))
        // Kayıt çıkışta silinmez
        val p = Persistence(MemoryStore())
        p.save(s)
        p.wipeAll()
        assertEquals(s.json, p.loadAnalytics())
    }

    private fun model(): Pair<AppModel, MutableList<AnalyticsEvent>> {
        val wed = clock.date(2026, 11, 18).plusSeconds(10 * 3600)
        val c = clock
        val m = AppModel(Persistence(MemoryStore()), seededRandom(7u)) { Now(wed, c) }
        val out = mutableListOf<AnalyticsEvent>()
        m.onTrack = { out += it }
        return m to out
    }

    @Test fun roundEndFields() {
        val (m, events) = model()
        m.finishOnboarding()
        m.startQuiz(FilterCategory.treble)
        val qs = m.sessionQuestions
        m.completeQuiz(qs.withIndex().map { SessionResult(it.value, it.index >= 3, 2000) })
        val e = events.last() as? AnalyticsEvent.RoundEnd ?: fail("tur sonu yok")
        assertEquals(RoundKind.topic, e.kind)
        assertEquals("treble", e.topic)
        assertEquals(1, e.level)
        assertEquals(10, e.questions)
        assertEquals(7, e.correct)
        assertEquals(20, e.seconds)
        val expected = mutableListOf<String>()
        for (q in qs.take(3).filter { it.category == QuestionCategory.noteIdentification }) {
            val k = "treble:${q.noteY!!}"
            if (k !in expected) expected += k
        }
        assertFalse(expected.isEmpty())
        assertEquals(expected, e.wrongNotes)
        m.go(AppView.chordquiz)
        m.completeSpecial(SpecialRound.chords, (0 until 10).map { RoundAnswer(it, it < 9, 1000) })
        assertEquals(AnalyticsEvent.RoundEnd(RoundKind.chord, "chords", 1, 10, 9, 10, emptyList()), events.last())
    }

    @Test fun dailyGameRoundEnd() {
        val (m, events) = model()
        val d = m.todayGame
        m.startGame(GameContext.Daily(m.now.todayKey, d.category, d.seed, d.number))
        m.completeQuiz(m.sessionQuestions.map { SessionResult(it, true, 1000) })
        val e = events.last() as? AnalyticsEvent.RoundEnd ?: fail("tur sonu yok")
        assertEquals(RoundKind.daily, e.kind)
        assertEquals(d.category.rawValue, e.topic)
        assertEquals(2, e.level)
    }

    @Test fun roundExit() {
        val (m, events) = model()
        m.startQuiz(FilterCategory.bass)
        m.roundHasAnswers = true
        m.roundAnswered = 4
        m.back()
        assertEquals(AnalyticsEvent.RoundExit(RoundKind.topic, "bass", 4), events.last())
        m.startQuiz(FilterCategory.bass)
        m.completeQuiz(emptyList())
        val n = events.size
        m.back()
        assertEquals(n, events.size)
        m.go(AppView.duel)
        m.back()
        assertEquals(n, events.size)
    }

    @Test fun onboardingEndAndSettings() {
        val (m, events) = model()
        m.editSettings { it.level = 3 }
        m.finishOnboarding(OnboardingEnd.teacher)
        assertEquals(AnalyticsEvent.OnboardingEndEvent(OnboardingEnd.teacher, 3, ClefChoice.both, 10), events.last())
        assertEquals(AppView.teacher, m.nav.current)
        m.editSettings { it.reminder = true }
        assertEquals(AnalyticsEvent.Reminder(true), events.last())
        val n = events.size
        m.editSettings { it.dailyGoal = 30 }
        assertEquals(n, events.size, "başka ayar olay değil")
        m.wipeForSignOut()
        assertEquals(n, events.size)
    }

    @Test fun studyTimeEvent() {
        val (m, events) = model()
        m.startQuiz(FilterCategory.all)
        m.updateStudyClock(true, 1000.0)
        m.updateStudyClock(false, 1090.0)
        assertEquals(AnalyticsEvent.StudyTime(90), events.last())
    }
}
