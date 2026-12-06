// Ekran görüntüleri (android.md "Ekran görüntüleri"): Robolectric + Roborazzi ile emülatörsüz, telefon ve tablet, koyu ve
// açık. Model bellekte (MemoryStore), tanıtım bitmiş. Görüntüler app/build/outputs/roborazzi/<cihaz>/<ad>.png; CI `ekranlar` dalına koyar.
// A2: sekmeler, alt ekran çubuğu, tur çıkış onayı. Ekranlar yazıldıkça iOS senaryo adlarıyla buraya eklenir.
package com.solvato.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import com.github.takahirom.roborazzi.captureRoboImage
import com.solvato.app.design.AppTypeSize
import com.solvato.app.design.SolvatoTheme
import com.solvato.app.design.TypeSizeLimit
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.FilterCategory
import com.solvato.core.MemoryStore
import com.solvato.core.Persistence
import com.solvato.core.ThemeMode
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class EkranTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    abstract val device: String

    private fun model(): AppModel {
        val store = MemoryStore(mapOf("pianote_settings_v1" to """{"onboarded":true,"name":"Ceren","coachDone":true}"""))
        return AppModel(Persistence(store)).also { it.showSplash = false }
    }

    /** Modeli hazırla, temayla çiz, görüntüyü kaydet */
    protected fun shot(name: String, mode: ThemeMode, after: AppModel.() -> Unit = {}, setup: AppModel.() -> Unit = {}) {
        AudioOutput.disabled = true
        val m = model()
        m.setup()
        val state = ModelState(m)
        rule.setContent {
            CompositionLocalProvider(LocalModelState provides state) {
                SolvatoTheme(mode) { TypeSizeLimit(AppTypeSize.app) { AppRoot() } }
            }
        }
        rule.waitForIdle()
        rule.runOnIdle { m.after() }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device/$name-${mode.rawValue}.png")
    }

    @Test fun anaSayfa() = shot("ana-sayfa", ThemeMode.dark)
    @Test fun anaSayfaAcik() = shot("ana-sayfa", ThemeMode.light)
    @Test fun profil() = shot("profil", ThemeMode.dark) { go(AppView.profile) }
    /** Gezinme çizimden sonra: ekran modelin değişikliğini izliyor mu */
    @Test fun ayarlar() = shot("ayarlar", ThemeMode.dark, after = { go(AppView.profile); go(AppView.settings) })
    @Test fun ayarlarAcik() = shot("ayarlar", ThemeMode.light) { go(AppView.profile); go(AppView.settings) }
    @Test fun turCikis() = shot("tur-cikis", ThemeMode.dark, after = { exitRound() }) {
        startQuiz(FilterCategory.all)
        roundHasAnswers = true
    }
}

@Config(qualifiers = "w393dp-h852dp-xxhdpi")
class TelefonEkranlari : EkranTest() {
    override val device = "telefon"
}

@Config(qualifiers = "sw820dp-w1180dp-h820dp-land-xhdpi")
class TabletEkranlari : EkranTest() {
    override val device = "tablet"
}
