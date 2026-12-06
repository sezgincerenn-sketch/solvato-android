// Çizim parçalarının görüntüsü (iOS tasarım sistemi önizlemesi gibi): tek nota portesi (doğru/yanlış), akor portesi,
// nota yazısı, soru klavyesi ve akor klavyesi; koyu ve açık. Görüntüler app/build/outputs/roborazzi/cizim/.
package com.solvato.app

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.solvato.app.design.SolvatoTheme
import com.solvato.app.design.color
import com.solvato.app.notation.ChordStaffView
import com.solvato.app.notation.MultiPianoView
import com.solvato.app.notation.MusicalStaffView
import com.solvato.app.notation.NotationView
import com.solvato.app.notation.QuizPianoView
import com.solvato.core.Chords
import com.solvato.core.Clef
import com.solvato.core.Piano
import com.solvato.core.Staves
import com.solvato.core.ThemeColor
import com.solvato.core.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi")
class CizimTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun shot(mode: ThemeMode) {
        AudioOutput.disabled = true
        rule.setContent {
            SolvatoTheme(mode) {
                Column(
                    Modifier.fillMaxSize().background(ThemeColor.bg.color).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    MusicalStaffView(Clef.treble, 70, ledgerLines = emptyList(), maxHeight = 130.0)
                    MusicalStaffView(Clef.bass, 40, feedback = Staves.Feedback.wrong, maxHeight = 130.0)
                    ChordStaffView(Chords.all.first())
                    NotationView("q qr ee q", maxW = 360.0)
                    QuizPianoView(
                        Piano.quizKeys(answerState = "correct", selectedNote = "Mi", correctAnswer = "Mi", showLabels = true),
                        height = 150.0,
                    ) {}
                    MultiPianoView(Piano.multiKeys(setOf("Do4", "Mi4", "Sol4"), emptyList(), false)) {}
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/cizim/cizim-${mode.rawValue}.png")
    }

    @Test fun koyu() = shot(ThemeMode.dark)
    @Test fun acik() = shot(ThemeMode.light)
}
