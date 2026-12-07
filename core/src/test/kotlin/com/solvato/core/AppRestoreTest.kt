// Sistem kapattıktan sonra kaldığı yerden sürme (AppRestore, android.md "Uygulama kapatılıp açılınca"): soru turu aynı
// sorularla ve kalınan soruyla açılır; gezinme yığını, ders, oyun bilgisi korunur; tur sonucu yerine altındaki ekran;
// bozuk kayıt hiçbir şeyi değiştirmez; bankadaki ve üretilen her soru kayıttan aynen geri okunur.
package com.solvato.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppRestoreTest {
    private fun model(seed: UInt = 7u) = AppModel(Persistence(MemoryStore()), seededRandom(seed))

    @Test fun quizResumesAtSameQuestion() {
        val a = model()
        a.go(AppView.dashboard)
        a.startQuiz(FilterCategory.treble)
        val qs = a.sessionQuestions
        val done = qs.take(3).mapIndexed { i, q -> SessionResult(q, i != 1, 1500) }
        a.quizResume = QuizResume(a.quizToken, 3, done, 1)
        val saved = AppRestore.save(a)

        // Yeni süreç: boş model (başka tohum, başka sorular üretirdi)
        val b = model(99u)
        assertTrue(AppRestore.restore(b, saved))
        assertEquals(AppView.quiz, b.nav.current)
        assertEquals(listOf(AppView.dashboard), b.nav.stack)
        assertEquals(qs, b.sessionQuestions)
        assertEquals(FilterCategory.treble, b.currentCategory)
        val r = b.quizResume!!
        assertEquals(b.quizToken, r.token)
        assertEquals(3, r.index)
        assertEquals(done, r.results)
        assertEquals(1, r.correctStreak)
    }

    @Test fun roundContinuesFromResume() {
        val m = model()
        m.startQuiz(FilterCategory.treble)
        val a = QuizRound(m.sessionQuestions)
        a.answer(a.question.correctAnswer, 1200)
        assertEquals(null, a.advance())
        val point = a.resumePoint(m.quizToken)
        val b = QuizRound(m.sessionQuestions)
        b.resume(point)
        assertEquals(1, b.index)
        assertEquals(a.results, b.results)
        assertEquals(AnswerState.pending, b.answerState)
        // Tutarsız kayıt (cevap sayısı soru numarasıyla uyuşmuyor) yok sayılır
        val c = QuizRound(m.sessionQuestions)
        c.resume(point.copy(index = 5))
        assertEquals(0, c.index)
    }

    @Test fun otherRoundsResumeTokenIgnored() {
        val a = model()
        a.startQuiz(FilterCategory.bass)
        a.quizResume = QuizResume(a.quizToken - 1, 4, emptyList(), 0)
        val b = model()
        AppRestore.restore(b, AppRestore.save(a))
        // Önceki turdan kalan yer yazılmaz: yeni tur baştan
        assertNull(b.quizResume)
        // Tur dışında kalınan yer saklanmaz
        val c = model()
        c.openLesson("chords-build")
        c.quizResume = QuizResume(c.quizToken, 2, emptyList(), 0)
        val d = model()
        AppRestore.restore(d, AppRestore.save(c))
        assertEquals(AppView.lesson, d.nav.current)
        assertEquals("chords-build", d.lessonId)
        assertNull(d.quizResume)
    }

    @Test fun gameContextKept() {
        val a = model()
        val opp = Challenge(GameCategory.rhythm, 3, 1234, 7, 95)
        a.startGame(GameContext.ChallengeGame(GameCategory.rhythm, 3, 1234, opp))
        val b = model()
        AppRestore.restore(b, AppRestore.save(a))
        assertEquals(GameContext.ChallengeGame(GameCategory.rhythm, 3, 1234, opp), b.game)
        val c = model()
        c.startGame(GameContext.Daily("2026-12-07", GameCategory.terms, 55, 12))
        val d = model()
        AppRestore.restore(d, AppRestore.save(c))
        assertEquals(GameContext.Daily("2026-12-07", GameCategory.terms, 55, 12), d.game)
        assertEquals(c.sessionQuestions, d.sessionQuestions)
    }

    @Test fun resultFallsBackToScreenBelow() {
        val a = model()
        a.go(AppView.profile)
        a.go(AppView.settings)
        a.startQuiz(FilterCategory.all)
        a.completeQuiz(a.sessionQuestions.map { SessionResult(it, true, 1000) })
        a.celebrate = null
        assertEquals(AppView.result, a.nav.current)
        val b = model()
        assertTrue(AppRestore.restore(b, AppRestore.save(a)))
        assertEquals(AppView.settings, b.nav.current)
        assertEquals(listOf(AppView.profile), b.nav.stack)
    }

    @Test fun specialRoundsReopen() {
        for (v in listOf(AppView.chordquiz, AppView.rhythmtap, AppView.duel)) {
            val a = model()
            a.go(AppView.games)
            a.go(v)
            val b = model()
            AppRestore.restore(b, AppRestore.save(a))
            assertEquals(v, b.nav.current)
            assertEquals(listOf(AppView.home, AppView.games), b.nav.stack)
        }
    }

    @Test fun badRecordChangesNothing() {
        for (bad in listOf(null, "", "{", """{"v":2,"views":["quiz"]}""", """{"v":1,"views":["yok"]}""", """{"v":1,"views":[]}""")) {
            val m = model()
            assertFalse(AppRestore.restore(m, bad), bad.toString())
            assertEquals(AppView.home, m.nav.current)
        }
        // Soruları olmayan soru turu açılmaz; altındaki ekran
        val m = model()
        assertTrue(AppRestore.restore(m, """{"v":1,"views":["home","games","quiz"]}"""))
        assertEquals(AppView.games, m.nav.current)
    }

    @Test fun everyQuestionRoundTrips() {
        val generated = (1..40).flatMap { Session.questions(FilterCategory.entries[it % FilterCategory.entries.size], Settings(), seededRandom(it.toUInt())) }
        for (q in QuestionBank.all + generated) assertEquals(q, Question.from(AppRestore.question(q)), q.id.toString())
    }
}
