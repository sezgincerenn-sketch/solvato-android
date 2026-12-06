// Ekran görüntüleri (android.md "Ekran görüntüleri"): Robolectric + Roborazzi ile emülatörsüz, telefon ve tablet, koyu ve
// açık. Model bellekte (MemoryStore), tanıtım bitmiş. Görüntüler app/build/outputs/roborazzi/<cihaz>/<ad>.png; CI `ekranlar` dalına koyar.
// A2: sekmeler, alt ekran çubuğu. A3: ana sayfa ve ipuçları, soru turu, tur sonucu ve kutlama (senaryolar.json ile iOS'la aynı veri). Ekranlar yazıldıkça iOS senaryo adlarıyla buraya eklenir.
package com.solvato.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.captureRoboImage
import com.solvato.app.design.AppTypeSize
import com.solvato.app.design.SolvatoTheme
import com.solvato.app.design.TypeSizeLimit
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.FilterCategory
import com.solvato.core.InputMode
import com.solvato.core.JSON
import com.solvato.core.QuizRound
import com.solvato.core.SessionResult
import com.solvato.core.TestScenario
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

    @Test fun profil() = shot("profil", ThemeMode.dark) { go(AppView.profile) }
    /** Gezinme çizimden sonra: ekran modelin değişikliğini izliyor mu */
    @Test fun ayarlar() = shot("ayarlar", ThemeMode.dark, after = { go(AppView.profile); go(AppView.settings) })
    @Test fun ayarlarAcik() = shot("ayarlar", ThemeMode.light) { go(AppView.profile); go(AppView.settings) }

    // MARK: Soru turu (iOS ScreenshotTests.quizSteps: aynı senaryo, aynı adımlar; ana sayfa yazılana dek tur doğrudan açılır)

    /** senaryolar.json'daki kayıtlar, an ve tohumla model; doğru tuş/şık test etiketi alır */
    private fun scenario(name: String): AppModel {
        val all = JSON.parse(javaClass.classLoader!!.getResource("senaryolar.json")!!.readText())
        val sc = all["senaryolar"]!![name]!!
        val env = mapOf(
            TestScenario.storeKey to sc["store"]!!.serialized,
            TestScenario.nowKey to all["simdi"]!!.string!!,
            TestScenario.answersKey to "1",
        ) + (all["tohum"]?.int?.let { mapOf(TestScenario.seedKey to it.toString()) } ?: emptyMap())
        return TestScenario.from(env)!!.makeModel().also { it.showSplash = false }
    }

    /** Cevap verilebilen tuş ya da şık: doğru olan "dogru-cevap" etiketli */
    private fun answer(correct: Boolean): SemanticsMatcher {
        val tag = hasTestTag("dogru-cevap")
        val other = !hasContentDescription("Turdan çık") and !hasContentDescription("İpucu") and !hasContentDescription("Dinle")
        return hasClickAction() and other and (if (correct) tag else !tag)
    }

    /** Turu açar, adımı yapar (ipucu / yanlis / dogru / cikis), 0,5 sn sonra görüntüyü kaydeder */
    private fun quizShot(name: String, topic: FilterCategory, action: String, mode: ThemeMode) {
        AudioOutput.disabled = true
        val m = scenario(name)
        m.startQuiz(topic)
        val state = ModelState(m)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalModelState provides state) {
                SolvatoTheme(mode) { TypeSizeLimit(AppTypeSize.app) { AppRoot() } }
            }
        }
        rule.mainClock.advanceTimeBy(1200)
        when (action) {
            "ipucu" -> rule.onNode(hasContentDescription("İpucu")).performClick()
            "yanlis" -> rule.onAllNodes(answer(false)).onFirst().performClick()
            "dogru" -> rule.onNode(answer(true)).performClick()
            "cikis" -> {
                rule.onAllNodes(answer(false)).onFirst().performClick()
                repeat(8) { rule.mainClock.advanceTimeByFrame() }
                rule.onNode(hasContentDescription("Turdan çık") and hasClickAction()).performClick()
            }
        }
        // Dokunuş bir sonraki karede işlenir; 0,5 sn kare kare ilerlenir (iOS: 0,5 sn bekleme)
        repeat(32) {
            rule.waitForIdle() // durum değişikliği (Snapshot) bildirilsin; saat elle ilerliyor
            rule.mainClock.advanceTimeByFrame()
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device/$name-${mode.rawValue}.png")
    }

    /**
     * Tur sonucu ve kutlama (iOS resultShots): karma tur, her soruda "Do" (yoksa son şık) seçilerek sonuna kadar oynanır.
     * Tur çekirdekte oynatılır (ana sayfa A3-4'te), sonuç ekranı ve kutlama çizilir.
     */
    private fun resultShot(name: String, mode: ThemeMode) {
        AudioOutput.disabled = true
        val m = scenario(name)
        m.startQuiz(FilterCategory.all)
        val r = QuizRound(m.sessionQuestions, prefersPiano = m.settings.inputMode == InputMode.piano)
        var results: List<SessionResult>? = null
        while (results == null) {
            val q = r.question
            val a = if (r.usesPiano) "Do" else q.options.firstOrNull { it.startsWith("Do") } ?: q.options.last()
            r.answer(a, 2400)
            results = r.advance()
        }
        m.completeQuiz(results)
        val state = ModelState(m)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalModelState provides state) {
                SolvatoTheme(mode) { TypeSizeLimit(AppTypeSize.app) { AppRoot() } }
            }
        }
        repeat(75) {
            rule.waitForIdle()
            rule.mainClock.advanceTimeByFrame()
        }
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device/$name-${mode.rawValue}.png")
    }

    /** Senaryoyla açılır, çizilir; `swipes` kez yukarı kaydırılır, `nexts` kez "Sıradaki"ye basılır (iOS testPratik, testIpucu) */
    private fun scenarioShot(name: String, mode: ThemeMode, swipes: Int = 0, nexts: Int = 0) {
        AudioOutput.disabled = true
        val m = scenario(name)
        val state = ModelState(m)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalModelState provides state) {
                SolvatoTheme(mode) { TypeSizeLimit(AppTypeSize.app) { AppRoot() } }
            }
        }
        fun frames(n: Int) = repeat(n) {
            rule.waitForIdle()
            rule.mainClock.advanceTimeByFrame()
        }
        frames(40)
        repeat(swipes) {
            rule.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.2f) }
            frames(40)
        }
        repeat(nexts) {
            rule.onNode(hasText("Sıradaki") and hasClickAction()).performClick()
            frames(30)
        }
        frames(20)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device/$name-${mode.rawValue}.png")
    }

    @Test fun pratik() = scenarioShot("pratik", ThemeMode.dark)
    @Test fun pratikAcik() = scenarioShot("pratik", ThemeMode.light)
    @Test fun pratikYeni() = scenarioShot("pratik-yeni", ThemeMode.dark)
    @Test fun pratikOgretmen() = scenarioShot("pratik-ogretmen", ThemeMode.dark)
    @Test fun pratikHedefTamam() = scenarioShot("pratik-hedef-tamam", ThemeMode.dark)
    @Test fun pratikAlt() = scenarioShot("pratik-alt", ThemeMode.dark, swipes = 4)
    @Test fun pratikIpucu1() = scenarioShot("pratik-ipucu-1", ThemeMode.dark)
    @Test fun pratikIpucu1Acik() = scenarioShot("pratik-ipucu-1", ThemeMode.light)
    @Test fun pratikIpucu5() = scenarioShot("pratik-ipucu-5", ThemeMode.dark, nexts = 4)

    @Test fun sonuc() = resultShot("sonuc", ThemeMode.dark)
    @Test fun sonucAcik() = resultShot("sonuc", ThemeMode.light)
    @Test fun kutlama() = resultShot("kutlama", ThemeMode.dark)
    @Test fun kutlamaAcik() = resultShot("kutlama", ThemeMode.light)

    @Test fun soruNota() = quizShot("soru-nota", FilterCategory.treble, "", ThemeMode.dark)
    @Test fun soruNotaAcik() = quizShot("soru-nota", FilterCategory.treble, "", ThemeMode.light)
    @Test fun soruNotaIpucu() = quizShot("soru-nota-ipucu", FilterCategory.treble, "ipucu", ThemeMode.dark)
    @Test fun soruNotaYanlis() = quizShot("soru-nota-yanlis", FilterCategory.treble, "yanlis", ThemeMode.dark)
    @Test fun soruNotaYanlisAcik() = quizShot("soru-nota-yanlis", FilterCategory.treble, "yanlis", ThemeMode.light)
    @Test fun soruNotaDogru() = quizShot("soru-nota-dogru", FilterCategory.treble, "dogru", ThemeMode.dark)
    @Test fun soruNotaSiklar() = quizShot("soru-nota-siklar", FilterCategory.bass, "", ThemeMode.dark)
    @Test fun soruDiyez() = quizShot("soru-diyez", FilterCategory.accidentals, "", ThemeMode.dark)
    @Test fun soruRitim() = quizShot("soru-ritim", FilterCategory.rhythm, "", ThemeMode.dark)
    @Test fun soruTerim() = quizShot("soru-terim", FilterCategory.terms, "", ThemeMode.dark)
    @Test fun soruYazim() = quizShot("soru-yazim", FilterCategory.writing, "", ThemeMode.dark)
    @Test fun soruKulak() = quizShot("soru-kulak", FilterCategory.ear, "", ThemeMode.dark)
    @Test fun soruSure() = quizShot("soru-sure", FilterCategory.treble, "", ThemeMode.dark)
    @Test fun soruCikis() = quizShot("soru-cikis", FilterCategory.treble, "cikis", ThemeMode.dark)
}

@Config(qualifiers = "w393dp-h852dp-xxhdpi")
class TelefonEkranlari : EkranTest() {
    override val device = "telefon"
}

@Config(qualifiers = "sw820dp-w1180dp-h820dp-land-xhdpi")
class TabletEkranlari : EkranTest() {
    override val device = "tablet"
}
