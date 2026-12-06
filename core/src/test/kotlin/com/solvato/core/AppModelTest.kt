// Uygulama akışı (web App.tsx): tur başlat → bitir → sonuç → geri; hataların tekrarı; oyun turu ve günün meydan okuması
// kaydı; ayarların ve istatistiklerin kaydedilmesi; sıfırlama; widget'tan açılış; sekmeler; turdan çıkış; test senaryosu.
// iOS: AppModelTests, TestScenarioTests, RoundExitTests.
package com.solvato.core

import java.io.File
import java.nio.file.Files
import java.time.ZoneId
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

class AppModelTest {
    private lateinit var dir: File
    private lateinit var p: Persistence
    private val clock = DayClock(ZoneId.of("Europe/Istanbul"))

    @BeforeTest fun setUp() {
        dir = Files.createTempDirectory("solvato-app-").toFile()
        p = Persistence(FileStore(dir))
    }

    @AfterTest fun tearDown() {
        dir.deleteRecursively()
    }

    private fun model(): AppModel {
        val wed = clock.date(2026, 11, 18).plusSeconds(10 * 3600)
        val c = clock
        return AppModel(p, seededRandom(7u)) { Now(wed, c) }
    }

    private fun answer(qs: List<Question>, correct: (Int) -> Boolean) = qs.withIndex().map { SessionResult(it.value, correct(it.index), 2000) }

    @Test fun openLessonRemembersLast() {
        val m = model()
        assertNull(m.lastLesson)
        m.go(AppView.study)
        m.openLesson("mnemonic-treble")
        assertEquals(AppView.lesson, m.nav.current)
        assertEquals("mnemonic-treble", m.lessonId)
        assertEquals("Kolay hatırla: Sol anahtarı", model().lastLesson?.title)
        p.setLastLesson("silinmis-ders")
        assertNull(model().lastLesson)
    }

    @Test fun studyFromResult() {
        val m = model()
        m.startQuiz(FilterCategory.bass)
        m.completeQuiz(answer(m.sessionQuestions) { it < 3 })
        assertEquals(AppView.result, m.nav.current)
        m.studyFromResult("notes-bass")
        assertEquals(AppView.lesson, m.nav.current)
        assertEquals("notes-bass", m.lessonId)
        assertEquals(AppView.study, m.nav.rootTab)
        m.back()
        assertEquals(AppView.study, m.nav.current)
    }

    @Test fun openLevelSettings() {
        val m = model()
        assertFalse(m.levelPickerRequested)
        m.openLevelSettings()
        assertEquals(AppView.settings, m.nav.current)
        assertTrue(m.levelPickerRequested)
        m.back()
        assertEquals(AppView.home, m.nav.current)
    }

    @Test fun openFromWidget() {
        val m = model()
        m.finishOnboarding()
        m.go(AppView.profile)
        m.go(AppView.settings)
        assertEquals(AppModel.WidgetOpen.startedRound, m.openFromWidget())
        assertEquals(AppView.quiz, m.nav.current)
        assertEquals(listOf(AppView.home), m.nav.stack)
        assertEquals(FilterCategory.all, m.currentCategory, "Bugün kartının turu: Karma")
        assertEquals(10, m.sessionQuestions.size)
        val qs = m.sessionQuestions
        assertEquals(AppModel.WidgetOpen.stayedInRound, m.openFromWidget(), "yarım tur kaybolmaz")
        assertEquals(AppView.quiz, m.nav.current)
        assertEquals(qs, m.sessionQuestions, "sorular değişmez")
        m.back()
        assertEquals(AppView.home, m.nav.current, "turdan çıkınca Ana sayfa")
        m.openFromWidget()
        m.completeQuiz(answer(m.sessionQuestions) { true })
        assertEquals(AppView.result, m.nav.current)
        m.back()
        assertEquals(AppView.home, m.nav.current)
        m.openFromWidget()
        m.completeQuiz(answer(m.sessionQuestions) { true })
        assertEquals(AppModel.WidgetOpen.startedRound, m.openFromWidget())
        assertEquals(AppView.quiz, m.nav.current)
        for (v in listOf(AppView.chordquiz, AppView.rhythmtap, AppView.duel)) {
            m.go(AppView.home)
            m.go(v)
            assertEquals(AppModel.WidgetOpen.stayedInRound, m.openFromWidget())
            assertEquals(v, m.nav.current)
        }
        m.go(AppView.study)
        assertEquals(AppModel.WidgetOpen.home, m.openFromWidget(WidgetLink.home))
        assertEquals(AppView.home, m.nav.current)
        assertEquals(emptyList(), m.nav.stack)
    }

    @Test fun openFromWidgetDuringOnboarding() {
        val m = model()
        assertTrue(m.showOnboarding)
        assertEquals(AppModel.WidgetOpen.onboarding, m.openFromWidget())
        assertTrue(m.showOnboarding)
        assertEquals(AppView.home, m.nav.current)
    }

    @Test fun openFromWidgetSameAsTodayCard() {
        val a = model()
        a.finishOnboarding()
        a.openFromWidget()
        val b = model()
        b.startQuiz(FilterCategory.all)
        assertEquals(b.sessionQuestions.size, a.sessionQuestions.size)
        assertEquals(b.currentCategory, a.currentCategory)
        assertNull(a.sessionLabel)
        assertNull(a.game)
    }

    @Test fun widgetLink() {
        assertEquals(WidgetLink.today, WidgetLink.from(WidgetContent.tapURL))
        assertEquals(WidgetLink.home, WidgetLink.from("solfado://home"))
        assertNull(WidgetLink.from("solfado://x"))
        assertNull(WidgetLink.from("https://today"))
    }

    @Test fun firstLaunch() {
        val m = model()
        assertTrue(m.showOnboarding)
        assertEquals("2026-11-18", m.settings.joinedAt)
        assertEquals("2026-11-18", p.loadSettings().joinedAt, "kaydedildi")
        m.finishOnboarding()
        assertFalse(model().showOnboarding)
    }

    @Test fun quizRoundFlow() {
        val m = model()
        m.go(AppView.dashboard)
        m.startQuiz(FilterCategory.treble)
        assertEquals(AppView.quiz, m.nav.current)
        assertEquals(10, m.sessionQuestions.size)
        assertTrue(m.sessionQuestions.all { it.clef == Clef.treble })
        m.completeQuiz(answer(m.sessionQuestions) { it < 7 })
        assertEquals(AppView.result, m.nav.current)
        assertEquals(70, m.lastPoints)
        assertEquals(2, m.lastStars.stars)
        assertEquals(0, m.lastStars.best)
        assertEquals(70, m.stats.totalPoints)
        assertEquals(70, p.loadStats().totalPoints, "kaydedildi")
        assertEquals("Sol Anahtarı", m.stats.history?.first()?.label)
        assertNotNull(m.celebrate, "günlük hedef 10 tamam")
        assertEquals(1, m.streak)
        m.retryWrong()
        assertEquals(3, m.sessionQuestions.size)
        m.completeQuiz(answer(m.sessionQuestions) { true })
        assertEquals("Hataların tekrarı", m.stats.history?.first()?.label)
        assertNull(m.lastStars.best, "hata tekrarında yıldız rekoru yazılmaz")
        m.back()
        assertEquals(AppView.dashboard, m.nav.current, "Bitir turun başladığı ekrana")
    }

    @Test fun dailyGameSavesFirstAttempt() {
        val m = model()
        val info = Games.dailyInfo("2026-11-18")
        m.go(AppView.games)
        m.go(AppView.gameDaily)
        m.startGame(GameContext.Daily(info.date, info.category, info.seed, info.number))
        assertEquals(Games.questions(info.category, 2, info.seed).map { it.id }, m.sessionQuestions.map { it.id })
        m.completeQuiz(answer(m.sessionQuestions) { it % 2 == 0 })
        assertEquals(AppView.gameresult, m.nav.current)
        assertEquals(5, p.loadDaily()["2026-11-18"]?.correct)
        assertEquals("Oyun · ${info.category.label}", m.stats.history?.first()?.label)
        assertEquals(info, m.todayGame)
        assertEquals(5, m.todayDaily?.correct)
        assertEquals("Günün meydan okuması #${info.number}", m.gameResult?.title)
        assertEquals(1, m.gameResult?.dailyStreak)
        m.back()
        assertEquals(AppView.gameDaily, m.nav.current)
    }

    @Test fun newChallengeUsesSettingsLevelAndSeededRandom() {
        val m = model()
        m.editSettings { it.level = 3 }
        m.startNewChallenge(GameCategory.rhythm)
        val g = m.game as? GameContext.ChallengeGame ?: fail("meydan okuma yok")
        assertEquals(GameCategory.rhythm, g.category)
        assertEquals(3, g.level)
        assertNull(g.opponent)
        assertEquals(Games.questions(GameCategory.rhythm, 3, g.seed).map { it.id }, m.sessionQuestions.map { it.id })
        m.completeQuiz(answer(m.sessionQuestions) { true })
        assertEquals("Meydan okuman hazır", m.gameResult?.title)
    }

    @Test fun specialRoundAndRetry() {
        val m = model()
        m.go(AppView.chordquiz)
        m.completeSpecial(SpecialRound.chords, (0 until 10).map { RoundAnswer(it, it < 9, 0) })
        assertEquals(AppView.result, m.nav.current)
        assertEquals(Tally(9, 10), m.stats.categoryAccuracy.chords)
        assertEquals(3, m.lastStars.stars)
        m.retry()
        assertEquals(AppView.chordquiz, m.nav.current)
    }

    @Test fun resetAndTutorial() {
        val m = model()
        m.editSettings { it.level = 2 }
        m.startQuiz(FilterCategory.all)
        m.completeQuiz(answer(m.sessionQuestions) { true })
        m.go(AppView.settings)
        m.resetProgress()
        assertEquals(0, m.stats.totalPoints)
        assertEquals(2, m.settings.level, "seviye kalır")
        assertEquals(AppView.home, m.nav.current)
        m.showTutorial()
        assertTrue(m.showOnboarding)
        assertFalse(p.loadSettings().coachDone)
    }

    @Test fun selectTab() {
        val m = model()
        m.go(AppView.games)
        m.selectTab(AppView.profile)
        assertEquals(AppView.profile, m.nav.current)
        assertEquals(emptyList(), m.nav.stack)
        assertEquals(0, m.scrollTopRequest)
        m.selectTab(AppView.profile)
        assertEquals(AppView.profile, m.nav.current)
        assertEquals(1, m.scrollTopRequest)
        m.go(AppView.settings)
        m.selectTab(AppView.study)
        assertEquals(AppView.study, m.nav.current)
        assertEquals(emptyList(), m.nav.stack)
        assertEquals(1, m.scrollTopRequest)
    }

    /** "Pratik" senaryosu (UI testleri ve mağaza görselleri): Orta seviye, Deniz, 1.270 XP, 4 günlük seri, bugün 8 soru */
    @Test fun pratikScenario() {
        val all = JSON.parse(File("../app/src/test/resources/senaryolar.json").readText())
        val sc = all["senaryolar"]!!["pratik"]!!["store"]!!
        val env = mapOf(TestScenario.storeKey to sc.serialized, TestScenario.nowKey to all["simdi"]!!.string!!)
        val m = TestScenario.from(env)!!.makeModel()
        assertFalse(m.showOnboarding)
        assertFalse(m.showSplash)
        assertEquals("Deniz", m.settings.name)
        assertEquals(1270, m.stats.totalPoints)
        assertEquals(4, m.streak)
        assertEquals(8, m.dailySolved)
        assertNull(TestScenario.from(emptyMap()))
    }

    /** Turdan çıkış (tur-ekranlari.md): cevap yoksa sormadan geri, varsa ekranın onayı istenir */
    @Test fun exitRound() {
        val m = AppModel(Persistence(MemoryStore()), seededRandom(7u))
        m.startQuiz(FilterCategory.all)
        assertFalse(m.exitRound(), "cevap yok")
        assertEquals(AppView.home, m.nav.current)
        m.startQuiz(FilterCategory.all)
        m.roundHasAnswers = true
        val req = m.exitRequest
        assertTrue(m.exitRound())
        assertEquals(req + 1, m.exitRequest, "ekran onay açar")
        assertEquals(AppView.quiz, m.nav.current)
        m.back()
        assertFalse(m.roundHasAnswers, "ekrandan çıkınca sıfırlanır")
    }

    @Test fun hasAnswers() {
        val r = QuizRound(listOf(QuestionBank.byId[1]!!, QuestionBank.byId[2]!!))
        assertFalse(r.hasAnswers)
        r.answer("yanlış", 300)
        assertTrue(r.hasAnswers)
        val c = ChordRound(1, seededRandom(9u))
        assertFalse(c.hasAnswers)
        c.timeout(15000)
        assertTrue(c.hasAnswers, "süresi dolan da sayılır")
        assertFalse(RhythmTapRound(1, seededRandom(2u)).hasAnswers)
        val g = DuelGame(DuelGame.build(1, seededRandom(4u)))
        assertFalse(g.hasAnswers)
        g.pick(0, "yanlış")
        assertTrue(g.hasAnswers)
    }

    /** Android sistem geri tuşu (android.md "Geri tuşu") */
    @Test fun systemBack() {
        val m = model()
        m.showSplash = false
        assertFalse(m.systemBack(), "Ana sayfada uygulama kapanır")

        m.go(AppView.profile)
        m.go(AppView.settings)
        assertTrue(m.systemBack())
        assertEquals(AppView.profile, m.nav.current, "alt ekran → bir önceki ekran")
        assertTrue(m.systemBack())
        assertEquals(AppView.home, m.nav.current, "sekme kökü → Ana sayfa")

        m.startQuiz(FilterCategory.all)
        assertTrue(m.systemBack())
        assertEquals(AppView.home, m.nav.current, "cevapsız tur → sormadan geri")

        m.startQuiz(FilterCategory.all)
        m.roundHasAnswers = true
        val before = m.exitRequest
        assertTrue(m.systemBack())
        assertEquals(AppView.quiz, m.nav.current, "cevaplı tur → yerinde, onay istenir")
        assertEquals(before + 1, m.exitRequest)

        m.celebrate = Celebration(goalDone = true)
        assertTrue(m.systemBack())
        assertNull(m.celebrate, "kutlama kapanır")

        m.showSplash = true
        assertFalse(m.systemBack(), "açılışta uygulama kapanır")
    }
}
