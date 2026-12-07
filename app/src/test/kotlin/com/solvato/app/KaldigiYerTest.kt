// Sistem uygulamayı kapatıp açınca soru turunun kalınan sorudan sürdüğünü uygulama içinde dener (AppRestore,
// android.md "Uygulama kapatılıp açılınca"): ilk modelde 3 soru cevaplanır, kayıt yeni modele okunur, ekran 4. soruda, 3 doğruyla açılır.
package com.solvato.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import com.solvato.app.design.SolvatoTheme
import com.solvato.core.AppRestore
import com.solvato.core.FilterCategory
import com.solvato.core.QuizRound
import com.solvato.core.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w393dp-h852dp-xxhdpi")
class KaldigiYerTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun quizContinuesAfterProcessDeath() {
        AudioOutput.disabled = true
        val a = scenarioModel("soru-nota")
        a.startQuiz(FilterCategory.treble)
        val r = QuizRound(a.sessionQuestions)
        repeat(3) { r.answer(r.question.correctAnswer, 1000); r.advance() }
        a.quizResume = r.resumePoint(a.quizToken)
        val saved = AppRestore.save(a)

        val b = scenarioModel("soru-nota")
        assertTrue(AppRestore.restore(b, saved))
        val state = ModelState(b)
        rule.setContent {
            CompositionLocalProvider(LocalModelState provides state) { SolvatoTheme(ThemeMode.dark) { AppRoot() } }
        }
        rule.waitForIdle()
        rule.onNodeWithContentDescription("4. soru, ${a.sessionQuestions.size} sorudan").assertExists()
        rule.onNodeWithContentDescription("3 doğru").assertExists()
        assertEquals(a.sessionQuestions, b.sessionQuestions)
    }
}
