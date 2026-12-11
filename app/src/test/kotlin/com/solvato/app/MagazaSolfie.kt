// Çerçeveli mağaza görsellerindeki Solfie (scripts/magaza-cerceve.py, ilk kare): el sallayan poz. Robolectric şeffaf
// zemin vermediği için siyah ve beyaz zeminde iki kez çizilir; betik iki görüntünün farkından saydamlığı hesaplar
// (kenarlar yumuşak kalır). Yalnız -Pmagaza ile. Çıktı: build/outputs/roborazzi/solfie-siyah.png, solfie-beyaz.png
package com.solvato.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.dp
import com.github.takahirom.roborazzi.captureRoboImage
import com.solvato.app.ui.Solfie
import com.solvato.app.ui.SolfiePose
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w600dp-h600dp-xxhdpi")
class MagazaSolfie {
    @get:Rule val rule = createComposeRule()

    @Test fun solfie() {
        val bg = mutableStateOf(Color.Black)
        rule.setContent {
            // ölçekten değil: görsel üretimi; kenarda kol için pay
            Box(Modifier.background(bg.value).padding(40.dp)) { Solfie(size = 400.0, pose = SolfiePose.wave, animate = false) }
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/solfie-siyah.png")
        bg.value = Color.White
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/solfie-beyaz.png")
    }
}
