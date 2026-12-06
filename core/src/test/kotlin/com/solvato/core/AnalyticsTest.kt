// Anonim kullanım analitiği (analitik.md): olayların alanları listedekilerden ibaret (ad, hesap kimliği, öğretmen kodu
// hiçbir olayda yok), sıra ve parti sınırları, kapatınca silinme ve yeni kimlik, kullanıcı görmeden gönderilmemesi, çalışma
// süresinin günde bir kez gönderilmesi, AppModel'in tetiklediği olaylar. iOS: AnalyticsTests. Android farkı: platform
// "android"; "ios" alanı (sunucu şeması) Android sürümünü taşır.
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
    private val ctx = AnalyticsContext("1.1", DeviceForm.phone)
    private val t0 = dateFromMs(1_795_000_000_000)
    private val clock = DayClock(ZoneId.of("Europe/Istanbul"))

    private fun ids(): () -> String {
        var n = 0
        return { n += 1; "cihaz-$n" }
    }

    private fun names(s: AnalyticsState) = s.queue.mapNotNull { it["name"]?.string }

    /** Açılışta ünvan (1–15, Ranks ile) ve toplam XP gider (panel-unvan.md) */
    @Test fun openCarriesRankAndXP() {
        fun props(xp: Int) = AnalyticsState.eventJSON(AnalyticsEvent.Open("15", ThemeMode.dark, false, false, true, xp), "d", 1, 60, ctx)["props"]
        assertEquals(1, props(0)?.get("rank")?.int)
        assertEquals(0, props(0)?.get("xp")?.int)
        assertEquals(5, props(1200)?.get("rank")?.int)
        assertEquals(1200, props(1200)?.get("xp")?.int)
        assertEquals(14, props(21_990)?.get("rank")?.int)
        assertEquals(15, props(22_000)?.get("rank")?.int)
        assertEquals(15, props(250_000)?.get("rank")?.int)
        assertEquals(0, props(-5)?.get("xp")?.int, "eksi XP gönderilmez")
        assertEquals(15, Ranks.all.size, "panel listesi (solvato-admin stats.ts RANKS) de 15")
    }

    @Test fun everyEventHasOnlyListedFields() {
        val all: List<AnalyticsEvent> = listOf(
            AnalyticsEvent.Open("15", ThemeMode.dark, true, false, true, 1200),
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
            val j = AnalyticsState.eventJSON(e, "d", 1, 60, ctx)
            assertEquals(listOf("device", "seq", "name", "time", "version", "platform", "form", "props"), j.obj?.keys)
            assertEquals("android", j["platform"]?.string)
        }
    }

    @Test fun noPersonalDataInEvents() {
        val wed = clock.date(2026, 11, 18).plusSeconds(10 * 3600)
        val c = clock
        val m = AppModel(Persistence(MemoryStore()), seededRandom(3u)) { Now(wed, c) }
        val events = mutableListOf<AnalyticsEvent>()
        m.onTrack = { events += it }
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
        val s = AnalyticsState()
        for (e in events) s.record(e, t0, "2026-11-18", ctx)
        val text = AnalyticsState.body(s.queue).serialized
        for (secret in listOf("Zeynep", "Öztürk", "AB12", "CD34", "apple", "google")) assertFalse(text.contains(secret), secret)
        assertEquals(listOf("teacher_code", "onboarding_end", "round_end", "lesson_open", "teacher_code", "account"), events.map { it.name })
    }

    @Test fun queueLimitsAndBatches() {
        val s = AnalyticsState()
        s.noticed = true
        val newId = ids()
        for (i in 0 until 1005) s.record(AnalyticsEvent.LessonOpen("l$i"), t0, "2026-11-18", ctx, newId)
        assertEquals(AnalyticsConfig.queueLimit, s.queue.size, "dolunca en eskiler atılır")
        assertEquals(6, s.queue.first()["seq"]?.int)
        assertEquals("cihaz-1", s.device, "kimlik bir kez oluşur")
        val b = s.batch!!
        assertEquals(200, b.size)
        s.record(AnalyticsEvent.LessonOpen("yeni"), t0, "2026-11-18", ctx)
        s.acknowledge(b.last()["seq"]!!.int!!, "cihaz-1")
        assertEquals(801, s.queue.size)
        assertEquals(206, s.queue.first()["seq"]?.int)
        s.acknowledge(10_000, "eski")
        assertEquals(801, s.queue.size)
    }

    @Test fun timeRoundedToMinute() {
        val s = AnalyticsState()
        s.record(AnalyticsEvent.LessonOpen("x"), dateFromMs(125_000), "d", ctx)
        assertEquals(120, s.queue[0]["time"]?.int)
    }

    @Test fun nothingSentBeforeUserSawToggle() {
        val s = AnalyticsState.initial(false)
        assertFalse(s.needsNotice)
        s.record(AnalyticsEvent.OnboardingStepEvent(OnboardingStep.intro), t0, "d", ctx)
        assertNull(s.batch)
        s.onboardingFinished(OnboardingEnd.skipped)
        assertNotNull(s.batch)
        val u = AnalyticsState.initial(true)
        assertTrue(u.needsNotice)
        u.record(AnalyticsEvent.LessonOpen("x"), t0, "d", ctx)
        u.onboardingFinished(OnboardingEnd.skipped)
        assertNull(u.batch)
        u.noticeShown()
        assertFalse(u.needsNotice)
        assertNotNull(u.batch)
    }

    @Test fun turnOffDeletesQueueAndIdentity() {
        val s = AnalyticsState()
        s.noticed = true
        s.record(AnalyticsEvent.LessonOpen("x"), t0, "d", ctx) { "eski" }
        s.record(AnalyticsEvent.StudyTime(30), t0, "d", ctx)
        val last = s.setEnabled(false, t0, ctx)
        assertEquals(1, last?.size, "yalnız son olay")
        assertEquals("analytics_off", last?.get(0)?.get("name")?.string)
        assertEquals("eski", last?.get(0)?.get("device")?.string)
        assertNull(s.device)
        assertTrue(s.queue.isEmpty())
        assertEquals(0, s.studySeconds)
        s.record(AnalyticsEvent.LessonOpen("y"), t0, "d", ctx)
        assertTrue(s.queue.isEmpty())
        assertNull(s.batch)
        assertNull(s.setEnabled(true, t0, ctx))
        s.record(AnalyticsEvent.LessonOpen("z"), t0, "d", ctx) { "yeni" }
        assertEquals("yeni", s.queue.first()["device"]?.string)
    }

    @Test fun turnOffInOnboardingSendsNothing() {
        val s = AnalyticsState.initial(false)
        s.record(AnalyticsEvent.OnboardingStepEvent(OnboardingStep.intro), t0, "d", ctx)
        assertNull(s.setEnabled(false, t0, ctx), "kullanıcı henüz izin vermedi: kapatma olayı da gitmez")
        s.onboardingFinished(OnboardingEnd.done)
        assertNull(s.batch)
    }

    @Test fun studyTimeOncePerDay() {
        val s = AnalyticsState()
        s.record(AnalyticsEvent.StudyTime(100), t0, "2026-11-18", ctx)
        s.record(AnalyticsEvent.StudyTime(50), t0.plusSeconds(3600), "2026-11-18", ctx)
        assertTrue(s.queue.isEmpty(), "gün bitmeden gönderilmez")
        s.record(AnalyticsEvent.Open("15", ThemeMode.system, false, false, true, 0), t0.plusSeconds(86400), "2026-11-19", ctx)
        assertEquals(listOf("study_time", "open"), names(s))
        assertEquals(150, s.queue[0]["props"]?.get("seconds")?.int)
        assertEquals(AnalyticsState.minute(t0.plusSeconds(3600)), s.queue[0]["time"]?.double?.toLong(), "o günün zamanıyla")
        s.rollStudy("2026-11-20", ctx)
        assertEquals(2, s.queue.size, "çalışılmayan gün için olay yok")
    }

    @Test fun stateRoundTrip() {
        val s = AnalyticsState.initial(true)
        s.record(AnalyticsEvent.LessonOpen("x"), t0, "d", ctx)
        s.record(AnalyticsEvent.StudyTime(9), t0, "d", ctx)
        assertEquals(s, AnalyticsState.from(JSON.parse(s.json.serialized)))
        val p = Persistence(MemoryStore())
        p.save(s)
        p.wipeAll()
        assertEquals(s, p.loadAnalytics())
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
