// Ekran görüntüleri (android.md "Ekran görüntüleri"): Robolectric + Roborazzi ile emülatörsüz, telefon ve tablet, koyu ve
// açık. Model bellekte (MemoryStore), tanıtım bitmiş. Görüntüler app/build/outputs/roborazzi/<cihaz>/<ad>.png; CI `ekranlar` dalına koyar.
// A2: sekmeler, alt ekran çubuğu. A3: ana sayfa ve ipuçları, soru turu, tur sonucu ve kutlama (senaryolar.json ile iOS'la aynı veri). Ekranlar yazıldıkça iOS senaryo adlarıyla buraya eklenir.
package com.solvato.app

import com.solvato.core.WhatsNew
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.SemanticsMatcher
import android.content.Context
import com.solvato.app.account.AccountService
import com.solvato.app.account.GoogleGate
import com.solvato.app.account.LocalAccount
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.github.takahirom.roborazzi.captureRoboImage
import com.solvato.app.design.AppTypeSize
import com.solvato.app.design.SolvatoTheme
import com.solvato.app.design.TypeSizeLimit
import com.solvato.core.AccountProvider
import com.solvato.core.AccountRecord
import com.solvato.core.CloudError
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class EkranTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    abstract val device: String

    /** Bildirim izni verilmiş sayılır: tanıtımdaki hatırlatma izin penceresinde beklemez */
    @org.junit.Before fun grantNotifications() {
        org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication())
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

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


    // MARK: Soru turu (iOS ScreenshotTests.quizSteps: aynı senaryo, aynı adımlar; ana sayfa yazılana dek tur doğrudan açılır)

    private fun scenario(name: String, splash: Boolean = false): AppModel = scenarioModel(name, splash)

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
     * Tur sonucu ve kutlama (iOS resultShots): karma tur, her soruda "Do" (yoksa son şık) seçilerek sonuna kadar oynanır;
     * `correct` ise her soru doğru cevaplanır (mağaza görseli, iOS testMagaza 3).
     * Tur çekirdekte oynatılır (ana sayfa A3-4'te), sonuç ekranı ve kutlama çizilir.
     */
    private fun resultShot(
        name: String, mode: ThemeMode, scenarioName: String = name, taps: List<String> = emptyList(), correct: Boolean = false,
    ) {
        AudioOutput.disabled = true
        val m = scenario(scenarioName)
        m.startQuiz(FilterCategory.all)
        val r = QuizRound(m.sessionQuestions, prefersPiano = m.settings.inputMode == InputMode.piano)
        var results: List<SessionResult>? = null
        while (results == null) {
            val q = r.question
            val a = if (correct) q.correctAnswer else if (r.usesPiano) "Do" else q.options.firstOrNull { it.startsWith("Do") } ?: q.options.last()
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
        // Sonra (iOS widget-onerisi): kutlama açıksa "Devam", ardından verilen düğmeler
        for (t in taps) {
            val n = rule.onAllNodes(labeled(t))
            if (n.fetchSemanticsNodes().isNotEmpty()) n.onFirst().performSemanticsAction(SemanticsActions.OnClick)
            repeat(45) {
                rule.waitForIdle()
                rule.mainClock.advanceTimeByFrame()
            }
        }
        captureAll("build/outputs/roborazzi/$device/$name-${mode.rawValue}.png")
    }

    /** Ekranın tamamı: açık pencere (alt sayfa) varsa onunla birlikte */
    @OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
    private fun captureAll(path: String) {
        val roots = rule.onAllNodes(androidx.compose.ui.test.isRoot()).fetchSemanticsNodes().size
        if (roots > 1) com.github.takahirom.roborazzi.captureScreenRoboImage(path) else rule.onRoot().captureRoboImage(path)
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

    // MARK: Yenilikler (yenilikler.md; iOS testYenilikler)
    /** Alttan açılan sayfa; `page` kadar "Sıradaki", sonra görüntü ya da `tap` */
    private fun whatsNew(page: Int, mode: ThemeMode, name: String? = null, fontScale: Float = 1f, tap: String? = null): AppModel {
        AudioOutput.disabled = true
        RuntimeEnvironment.setFontScale(fontScale)
        val m = scenario("pratik")
        m.whatsNewPending = true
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
        frames(60)
        repeat(page) {
            rule.onNode(hasText("Sıradaki") and hasClickAction()).performClick()
            frames(45)
        }
        rule.onNode(hasContentDescription(WhatsNew.tryLabel(WhatsNew.items[page]))).assertIsDisplayed()
        if (name != null) captureAll("build/outputs/roborazzi/$device/$name-${mode.rawValue}.png")
        if (tap != null) {
            rule.onNode((hasText(tap) or hasContentDescription(tap)) and hasClickAction()).performClick()
            frames(60)
        }
        return m
    }
    @Test fun yenilikler1() { whatsNew(0, ThemeMode.dark, "yenilikler-1") }
    @Test fun yenilikler2() { whatsNew(1, ThemeMode.light, "yenilikler-2") }
    @Test fun yenilikler3() { whatsNew(2, ThemeMode.dark, "yenilikler-3") }
    @Test fun yeniliklerBuyukYazi() { whatsNew(0, ThemeMode.light, "yenilikler-buyuk-yazi", fontScale = 2f) }
    @Test fun yeniliklerDene() {
        val m = whatsNew(1, ThemeMode.dark, tap = "Dene: Beşliler çemberi")
        assertEquals(AppView.lesson to "chords-fifths", m.nav.current to m.lessonId)
    }
    @Test fun yeniliklerDeneMeydan() {
        val m = whatsNew(2, ThemeMode.dark, tap = "Dene: Bağlantıyla meydan oku")
        assertEquals(AppView.gameChallenge, m.nav.current)
    }
    @Test fun yeniliklerKapat() {
        val m = whatsNew(2, ThemeMode.dark, tap = "Kapat")
        assertEquals(AppView.home to false, m.nav.current to m.whatsNewPending)
    }

    // MARK: Açılış ve tanıtım (iOS testAcilis, testTanitim, testTanitimDevam)

    /**
     * Tanıtım: boş kayıt, tanıtım açık ("tanitim-1-merhaba"). Adımlar: "+1.4" bekle (deneme kendiliğinden geçer), "^"
     * yukarı kaydır, "Do tuşu" klavyede o tuş, gerisi etiketi o sözle başlayan öğeye dokunuş.
     */
    private fun tourShot(name: String, mode: ThemeMode, taps: List<String>, settle: Int = 20) =
        stepsShot(name, "tanitim-1-merhaba", mode, taps, settle)

    /**
     * Senaryoyu açar, adımları yapar, görüntüyü kaydeder. Adımlar: "+1.4" bekle, "^" yukarı kaydır, "=Ad" tam bu adlı öğe,
     * "⌨metin" odaktaki kutuya yaz, "Do tuşu" klavyede o tuş, gerisi etiketi o sözle başlayan basılabilir öğe.
     */
    private fun stepsShot(
        name: String, scenarioName: String, mode: ThemeMode, taps: List<String>, settle: Int = 20, account: Boolean = false,
        record: AccountRecord? = null,
    ) {
        AudioOutput.disabled = true
        // Testte e-posta uygulaması yok: "Bize yaz" adresin yazdığı ekranı açar
        shadowOf(RuntimeEnvironment.getApplication()).checkActivities(true)
        val m = scenario(scenarioName)
        val state = ModelState(m)
        // Hesap açık (karşılama, Ayarlar › Hesap): oturumsuz servis, ağa hiç gitmez
        val acc = if (account) AccountService(null, if (record?.cloud == false) noDrive else null, enabled = true) else null
        // Hesaplı görünüm: kayıt telefonda, eşitleme yok
        if (record != null) {
            m.persistence.save(record)
            acc?.attach(m)
        }
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalModelState provides state, LocalAccount provides acc) {
                SolvatoTheme(mode) { TypeSizeLimit(AppTypeSize.app) { AppRoot() } }
            }
        }
        fun frames(n: Int) = repeat(n) {
            rule.waitForIdle()
            rule.mainClock.advanceTimeByFrame()
        }
        frames(20)
        for (t in taps) {
            when {
                t.startsWith("+") -> frames((t.drop(1).toDouble() * 1000 / 16).toInt())
                t == "^" -> {
                    rule.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.2f) }
                    frames(30)
                }
                t.startsWith("⌨") -> {
                    rule.onNode(androidx.compose.ui.test.isFocused()).performTextInput(t.drop(1))
                    frames(10)
                }
                t.startsWith("=") -> {
                    rule.onNode(hasContentDescription(t.drop(1)) and hasClickAction()).performClick()
                    frames(22)
                }
                t == "⟵" -> {
                    // Sistem geri tuşu
                    rule.runOnIdle { (rule.activity as androidx.activity.ComponentActivity).onBackPressedDispatcher.onBackPressed() }
                    frames(22)
                }
                t == "✗" -> {
                    // Akor turu: yanlış tuş ya da şık, varsa Kontrol Et
                    rule.onAllNodes(answer(false)).onFirst().performClick()
                    frames(4)
                    val check = rule.onAllNodes(labeled("Kontrol Et"))
                    if (check.fetchSemanticsNodes().isNotEmpty()) check.onFirst().performSemanticsAction(SemanticsActions.OnClick)
                    frames(22)
                }
                t == "▶" -> {
                    // Turu sonuna kadar oyna (iOS gameShots): Kapat çıkana dek Sıradaki / Turu bitir ya da doğru cevap
                    for (i in 0 until 60) {
                        if (rule.onAllNodes(labeled("Kapat")).fetchSemanticsNodes().isNotEmpty()) break
                        val next = rule.onAllNodes(labeled("Sıradaki") or labeled("Turu bitir"))
                        if (next.fetchSemanticsNodes().isNotEmpty()) {
                            next.onFirst().performSemanticsAction(SemanticsActions.OnClick)
                        } else {
                            val ok = rule.onAllNodes(answer(true))
                            if (ok.fetchSemanticsNodes().isNotEmpty()) ok.onFirst().performClick()
                            else rule.onAllNodes(answer(false)).onFirst().performClick()
                            val check = rule.onAllNodes(labeled("Kontrol Et"))
                            if (check.fetchSemanticsNodes().isNotEmpty()) {
                                frames(2)
                                check.onFirst().performSemanticsAction(SemanticsActions.OnClick)
                            }
                        }
                        frames(30)
                    }
                }
                t.endsWith(" tuşu") -> {
                    rule.onAllNodes(hasContentDescription(t) and hasClickAction()).onFirst().performClick()
                    frames(22)
                }
                else -> {
                    // Tıklama eylemi doğrudan: kaydırılan listede aşağıda kalan satır da açılır
                    rule.onAllNodes(labeled(t)).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                    frames(22)
                }
            }
        }
        frames(settle)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device/$name-${mode.rawValue}.png")
    }

    private val tries = listOf("Gizlilik politikasını okudum", "Başla", "Do tuşu", "+1.4", "Sol tuşu", "+1.4")
    private val setup = tries + "Devam"

    @Test fun tanitimGiris() = tourShot("tanitim-0-giris", ThemeMode.dark, emptyList())
    @Test fun tanitimGirisAcik() = tourShot("tanitim-0-giris", ThemeMode.light, emptyList())
    @Test fun tanitimOnay() = tourShot("tanitim-0-onay", ThemeMode.dark, listOf("Gizlilik politikasını okudum"))
    @Test fun tanitimGizlilik() = tourShot("tanitim-0-gizlilik", ThemeMode.dark, listOf("=Gizlilik politikasını oku"))
    @Test fun tanitimDeneme() = tourShot("tanitim-1-deneme", ThemeMode.dark, tries.take(2))
    @Test fun tanitimYanlis() = tourShot("tanitim-1-yanlis", ThemeMode.dark, tries.take(2) + "Mi tuşu")
    @Test fun tanitimDogru() = tourShot("tanitim-1-dogru", ThemeMode.dark, tries.take(3))
    @Test fun tanitimDogruAcik() = tourShot("tanitim-1-dogru", ThemeMode.light, tries.take(3))
    @Test fun tanitimSol() = tourShot("tanitim-2-sol", ThemeMode.dark, tries.take(4))
    @Test fun tanitimOgretmen() = tourShot("tanitim-3-ogretmen", ThemeMode.dark, tries)
    @Test fun tanitimAyarlar() = tourShot("tanitim-4-ayarlar", ThemeMode.dark, setup)
    @Test fun tanitimAyarlarAcik() = tourShot("tanitim-4-ayarlar", ThemeMode.light, setup)
    @Test fun tanitimAyarlarAlt() = tourShot("tanitim-4-ayarlar-alt", ThemeMode.dark, setup + "^")
    @Test fun tanitimSaat() = tourShot("tanitim-4-saat", ThemeMode.dark, setup + listOf("^", "Hatırlatma saati"), settle = 40)
    @Test fun tanitimGeri() = tourShot("tanitim-4-geri", ThemeMode.dark, setup + "Geri")
    @Test fun tanitimHazir() = tourShot("tanitim-5-hazir", ThemeMode.dark, setup + listOf("^", "Günlük hatırlatma", "Devam"))
    @Test fun tanitimHazirAcik() = tourShot("tanitim-5-hazir", ThemeMode.light, setup + listOf("^", "Günlük hatırlatma", "Devam"))

    /** Açılış animasyonu: ortada (tuşlar, 0,9 sn) ve sonda (1,7 sn) */
    private fun splashShot(mode: ThemeMode) {
        AudioOutput.disabled = true
        val m = scenario("acilis", splash = true)
        val state = ModelState(m)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            CompositionLocalProvider(LocalModelState provides state) {
                SolvatoTheme(mode) { TypeSizeLimit(AppTypeSize.app) { AppRoot() } }
            }
        }
        fun until(ms: Long) {
            while (rule.mainClock.currentTime < ms) {
                rule.waitForIdle()
                rule.mainClock.advanceTimeByFrame()
            }
        }
        val start = rule.mainClock.currentTime
        until(start + 900)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device/acilis-orta-${mode.rawValue}.png")
        until(start + 1700)
        rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device/acilis-${mode.rawValue}.png")
    }

    @Test fun acilis() = splashShot(ThemeMode.dark)
    @Test fun acilisAcik() = splashShot(ThemeMode.light)

    // MARK: Profil, Ayarlar, öğretmen kodu, Yardım, Gizlilik (iOS profileShots, teacherLegalShots)

    private fun both(name: String, scenarioName: String, taps: List<String>, settle: Int = 20) {
        stepsShot(name, scenarioName, ThemeMode.dark, taps, settle)
    }

    private val six = List(6) { "^" }
    private val toSettings = listOf("Profil", "Ayarlar")

    @Test fun profilEkrani() = both("profil", "profil", listOf("Profil"))
    @Test fun profilAcik() = stepsShot("profil", "profil", ThemeMode.light, listOf("Profil"))
    @Test fun profilAlt() = both("profil-alt", "profil-alt", listOf("Profil") + six)
    @Test fun ayarlarEkrani() = both("ayarlar", "ayarlar", toSettings)
    @Test fun ayarlarEkraniAcik() = stepsShot("ayarlar", "ayarlar", ThemeMode.light, toSettings)
    @Test fun ayarlarAlt() = both("ayarlar-alt", "ayarlar", toSettings + six)
    @Test fun ayarlarPencere() = both("ayarlar-pencere", "ayarlar", toSettings + "Günlük hedef", settle = 40)
    @Test fun ayarlarNotalar() = both("ayarlar-notalar", "ayarlar", toSettings + "Çalışılacak notalar")
    @Test fun ayarlarSifirla() = both("ayarlar-sifirla", "ayarlar", toSettings + six + "İlerlemeyi sıfırla")
    @Test fun seviyeKarti() = both("seviye-karti", "ayarlar", listOf("Seviye:"), settle = 60)
    @Test fun ogretmenKodu() = both("ogretmen-kodu", "ogretmen-kodu", listOf("Profil", "Öğretmen kodu"))
    @Test fun ogretmenKoduAcik() = stepsShot("ogretmen-kodu", "ogretmen-kodu", ThemeMode.light, listOf("Profil", "Öğretmen kodu"))
    @Test fun ogretmenKoduAlt() = both("ogretmen-kodu-alt", "ogretmen-kodu-alt", listOf("Profil", "Öğretmen kodu") + six)
    @Test fun ogretmenKoduHata() =
        both("ogretmen-kodu-hata", "ogretmen-kodu-hata", listOf("Profil", "Öğretmen kodu", "=Öğretmen kodu", "⌨ABCDEF", "Uygula"))
    @Test fun ogretmenKoduUygulandi() {
        val code = com.solvato.core.TeacherCode.encode(com.solvato.core.TeacherFlow.initialSetup(scenario("ogretmen-kodu-uygulandi").settings))
        both(
            "ogretmen-kodu-uygulandi", "ogretmen-kodu-uygulandi",
            listOf("Profil", "Öğretmen kodu", "=Öğretmen kodu", "⌨" + code.replace("-", ""), "Uygula"),
        )
    }
    @Test fun ogretmenKoduHazirla() = tourShot("ogretmen-kodu-hazirla", ThemeMode.dark, tries + listOf("Ben öğretmenim", "Devam"))
    @Test fun ogretmenKoduGir() = tourShot("ogretmen-kodu-gir", ThemeMode.dark, tries + listOf("Ben öğretmenim", "Devam", "Öğrenci misin?"))
    @Test fun gizlilik() = both("gizlilik", "gizlilik", toSettings + six + "Gizlilik")
    @Test fun lisanslar() = both("lisanslar", "lisanslar", toSettings + six + "Lisanslar")
    @Test fun yardim() = both("yardim", "gizlilik", toSettings + six + "Yardım ve destek")
    private val toContact = toSettings + six + listOf("Yardım ve destek", "Bize yaz")
    @Test fun bizeYaz() = both("bize-yaz", "gizlilik", toContact)
    @Test fun bizeYazAcik() = stepsShot("bize-yaz", "gizlilik", ThemeMode.light, toContact)
    @Test fun yardimAcik() = both("yardim-acik", "gizlilik", toSettings + six + listOf("Yardım ve destek", "Seviyem nasıl yükselir?"))

    // MARK: İlerleme (iOS testIlerleme)
    @Test fun ilerlemeBos() = both("ilerleme-bos", "ilerleme-bos", listOf("İlerleme"))
    @Test fun ilerleme() = both("ilerleme", "ilerleme", listOf("İlerleme"))
    @Test fun ilerlemeAcik() = stepsShot("ilerleme", "ilerleme", ThemeMode.light, listOf("İlerleme"))
    @Test fun ilerlemeAlt() = both("ilerleme-alt", "ilerleme-alt", listOf("İlerleme") + List(5) { "^" })
    @Test fun ilerlemeAy() = both("ilerleme-ay", "ilerleme", listOf("İlerleme", "Bu ay"))

    // MARK: Öğren ve dersler (iOS testCalisma, lessonShots)
    @Test fun calisma() = both("calisma", "calisma", listOf("Öğren"))
    @Test fun calismaAcik() = stepsShot("calisma", "calisma", ThemeMode.light, listOf("Öğren"))
    @Test fun calismaArama() = both("calisma-arama", "calisma-arama", listOf("Öğren", "Konu ara", "⌨legato"))
    @Test fun calismaBos() = both("calisma-arama-bos", "calisma", listOf("Öğren", "Konu ara", "⌨xyz"))
    @Test fun calismaKaldiginYer() = both("calisma-kaldigin-yer", "calisma-kaldigin-yer", listOf("Öğren"))
    @Test fun calismaAlt() = both("calisma-alt", "calisma", listOf("Öğren") + six)

    private val lessons = listOf(
        "notes-treble" to "Sol anahtarı notaları", "notes-bass" to "Fa anahtarı notaları",
        "mnemonic-treble" to "Kolay hatırla: Sol anahtarı", "mnemonic-bass" to "Kolay hatırla: Fa anahtarı",
        "accidentals" to "Diyez ve bemol",
        "chords-build" to "Majör ve minör nasıl kurulur", "chords-1" to "Akor kartları: Başlangıç",
        "chords-2" to "Akor kartları: Orta", "chords-3" to "Akor kartları: İleri", "chords-4" to "Akor kartları: Uzman",
        "rhythm-values" to "Nota değerleri", "rhythm-rests" to "Sus işaretleri", "rhythm-dotted" to "Noktalı notalar",
        "rhythm-cities" to "Kelimelerle ritim", "chords-fifths" to "Beşliler çemberi",
        "terms-Dinamikler" to "Dinamikler", "terms-Tempo" to "Tempo", "terms-Değişim işaretleri" to "Değişim işaretleri",
        "terms-Artikülasyon" to "Artikülasyon", "terms-İfade" to "İfade", "terms-Yapısal İşaretler" to "Yapısal İşaretler",
    ).toMap()

    /** Ders: Öğren'den başlığa dokunarak açılır (iOS lessonShots) */
    private fun lessonShot(id: String, mode: ThemeMode = ThemeMode.dark, extra: List<String> = emptyList(), suffix: String = "") =
        stepsShot("ders-$id$suffix", "ders-$id", mode, listOf("Öğren", lessons.getValue(id)) + extra)

    @Test fun dersSol() = lessonShot("notes-treble")
    @Test fun dersSolAcik() = lessonShot("notes-treble", ThemeMode.light)
    @Test fun dersSolIleri() = lessonShot("notes-treble", extra = listOf("Sonraki nota", "Sonraki nota"), suffix = "-ileri")
    @Test fun dersFa() = lessonShot("notes-bass")
    @Test fun dersEzberSol() = lessonShot("mnemonic-treble")
    @Test fun dersEzberSolAcik() = lessonShot("mnemonic-treble", ThemeMode.light)
    @Test fun dersEzberFa() = lessonShot("mnemonic-bass")
    @Test fun dersDiyez() = lessonShot("accidentals")
    @Test fun dersDiyezBemol() = lessonShot("accidentals", extra = listOf("♭ Bemol"), suffix = "-bemol")
    @Test fun dersDiyezAlt() = lessonShot("accidentals", extra = six, suffix = "-alt")
    @Test fun dersAkorKur() = lessonShot("chords-build")
    @Test fun dersAkorKurAlt() = lessonShot("chords-build", extra = six, suffix = "-alt")
    @Test fun dersAkor1() = lessonShot("chords-1")
    @Test fun dersAkor1Acik() = lessonShot("chords-1", ThemeMode.light)
    @Test fun dersAkor1Arka() = lessonShot("chords-1", extra = listOf("Örnek diziler için çevir", "+0.8"), suffix = "-arka")
    @Test fun dersAkor2() = lessonShot("chords-2")
    @Test fun dersAkor3() = lessonShot("chords-3")
    @Test fun dersAkor4() = lessonShot("chords-4")
    @Test fun dersRitim() = lessonShot("rhythm-values")
    @Test fun dersRitimAcik() = lessonShot("rhythm-values", ThemeMode.light)
    @Test fun dersRitimAlt() = lessonShot("rhythm-values", extra = six, suffix = "-alt")
    @Test fun dersSus() = lessonShot("rhythm-rests")
    @Test fun dersNoktali() = lessonShot("rhythm-dotted")
    // Kelimelerle ritim ve Beşliler çemberi (ogren-ritim-besliler.md; iOS testDerslerOcak)
    @Test fun dersSehirler() = lessonShot("rhythm-cities")
    @Test fun dersSehirlerAcik() = lessonShot("rhythm-cities", ThemeMode.light)
    @Test fun dersSehirlerAlt() = lessonShot("rhythm-cities", extra = six, suffix = "-alt")
    @Test fun dersBesliler() = lessonShot("chords-fifths")
    @Test fun dersBeslilerAcik() = lessonShot("chords-fifths", ThemeMode.light)
    @Test fun dersBeslilerMib() = lessonShot("chords-fifths", extra = listOf("=Mi bemol majör, Do minör, 3 bemol"), suffix = "-mib")
    @Test fun dersDinamik() = lessonShot("terms-Dinamikler")
    @Test fun dersDinamikAcik() = lessonShot("terms-Dinamikler", ThemeMode.light)
    @Test fun dersTempo() = lessonShot("terms-Tempo")
    @Test fun dersDegisim() = lessonShot("terms-Değişim işaretleri")
    @Test fun dersArtikulasyon() = lessonShot("terms-Artikülasyon")
    @Test fun dersIfade() = lessonShot("terms-İfade")
    @Test fun dersYapisal() = lessonShot("terms-Yapısal İşaretler")

    // MARK: Karşılama ve hesap (iOS testKarsilama; Ayarlar › Hesap)

    private fun welcome(name: String, mode: ThemeMode, taps: List<String> = emptyList()) =
        stepsShot(name, "karsilama", mode, taps, account = true)

    @Test fun karsilama() = welcome("karsilama", ThemeMode.dark)
    @Test fun karsilamaAcik() = welcome("karsilama", ThemeMode.light)
    /** Google'ın sayfasından önceki açıklama penceresi (veri-kullanici-hesabinda.md) */
    @Test fun karsilamaGoogle() = welcome("karsilama-google", ThemeMode.light, listOf("Google ile devam et"))
    @Test fun karsilamaGizlilik() = welcome("karsilama-gizlilik", ThemeMode.dark, listOf("Gizlilik Politikası"))
    @Test fun karsilamaMisafir() = welcome("karsilama-misafir", ThemeMode.dark, listOf("Misafir olarak devam et"))
    @Test fun karsilamaMisafirGeri() = welcome("karsilama-misafir-geri", ThemeMode.dark, listOf("Misafir olarak devam et", "⟵"))
    @Test fun ayarlarHesap() = stepsShot("ayarlar-hesap", "profil", ThemeMode.dark, toSettings, account = true)
    @Test fun ayarlarHesapli() =
        stepsShot("ayarlar-hesapli", "profil", ThemeMode.dark, toSettings, account = true, record = AccountRecord(AccountProvider.google))
    @Test fun hesapSil() = stepsShot(
        "hesap-sil", "profil", ThemeMode.light, toSettings + "Hesabı sil", account = true, record = AccountRecord(AccountProvider.google),
    )
    /** Eski sürümün hesabı: ilerlemenin Drive'a taşınması için izin sorusu */
    @Test fun hesapTasima() = stepsShot(
        "hesap-tasima", "profil", ThemeMode.dark, emptyList(), account = true, record = AccountRecord(AccountProvider.google, cloud = false),
    )
    /** "Şimdi değil" denmiş: Ayarlar › Hesap'ta not ve "Google izni ver" */
    @Test fun hesapIzinBekliyor() = stepsShot(
        "hesap-izin-bekliyor", "profil", ThemeMode.light, toSettings, account = true,
        record = AccountRecord(AccountProvider.google, cloud = false, moveAskedAt = System.currentTimeMillis()),
    )
    private val noDrive = object : GoogleGate {
        override suspend fun signIn(activity: Context): String? = null
        override suspend fun accessToken(fresh: Boolean): String = throw CloudError.Denied()
        override suspend fun forget() = Unit
    }
    @Test fun hesapAc() = stepsShot("hesap-ac", "profil", ThemeMode.dark, toSettings + "Hesap aç", account = true)
    @Test fun hesapAcAcik() = stepsShot("hesap-ac", "profil", ThemeMode.light, toSettings + "Hesap aç", account = true)

    // MARK: Oyunlar, akor turu, düello, Ritmi Tut (iOS testOyunlar, testOyunSonuclari, testAkor, testRitmiTut)

    private val toGames = listOf("Oyunlar")
    private val daily = toGames + "Günün meydan okuması"
    private val challenge = toGames + "Arkadaşına meydan oku"
    private val duel = toGames + "Akor düellosu"

    @Test fun oyunlar() = both("oyunlar", "oyunlar", toGames)
    @Test fun oyunlarAcik() = stepsShot("oyunlar", "oyunlar", ThemeMode.light, toGames)
    @Test fun oyunlarOynandi() = both("oyunlar-oynandi", "oyunlar-oynandi", toGames)
    @Test fun gununOyunu() = both("gunun-oyunu", "gunun-oyunu", daily)
    @Test fun gununOyunuAcik() = stepsShot("gunun-oyunu", "gunun-oyunu", ThemeMode.light, daily)
    @Test fun gununOyunuOynandi() = both("gunun-oyunu-oynandi", "gunun-oyunu-oynandi", daily)
    @Test fun meydanOku() = both("meydan-oku", "meydan-oku", challenge)
    @Test fun meydanOkuAcik() = stepsShot("meydan-oku", "meydan-oku", ThemeMode.light, challenge)
    @Test fun meydanOkuHata() = both("meydan-oku-hata", "meydan-oku-hata", challenge + listOf("=Meydan okuma kodu", "⌨ABCDEFGH", "Kabul et"))
    @Test fun oyunSonucuGunluk() = both("oyun-sonucu-gunluk", "oyun-sonucu-gunluk", daily + listOf("Oyna", "▶"), settle = 60)
    @Test fun oyunSonucuGunlukAcik() =
        stepsShot("oyun-sonucu-gunluk", "oyun-sonucu-gunluk", ThemeMode.light, daily + listOf("Oyna", "▶"), settle = 60)
    @Test fun oyunSonucuKod() = both("oyun-sonucu-kod", "oyun-sonucu-kod", challenge + listOf("Başla", "▶"), settle = 60)
    @Test fun duelloKurulum() = both("duello-kurulum", "duello-kurulum", duel)
    @Test fun duelloKurulumAcik() = stepsShot("duello-kurulum", "duello-kurulum", ThemeMode.light, duel)
    @Test fun duelloOyun() = both("duello-oyun", "duello-oyun", duel + "Başlayalım")
    @Test fun duelloOyunAcik() = stepsShot("duello-oyun", "duello-oyun", ThemeMode.light, duel + "Başlayalım")
    @Test fun akor() = both("akor", "akor", listOf("Akor", "+0.5"))
    @Test fun akorAcik() = stepsShot("akor", "akor", ThemeMode.light, listOf("Akor", "+0.5"))
    @Test fun akorIpucu() = both("akor-ipucu", "akor", listOf("Akor", "+0.5", "=İpucu"))
    // iOS akor-cevap: ilk soru tuşlu; bir tuş seçilip Kontrol Et (yanlış cevap ve doğrusu)
    @Test fun akorCevap() = both("akor-cevap", "akor", listOf("Akor", "+0.5", "✗"))
    @Test fun akorCevapAcik() = stepsShot("akor-cevap", "akor", ThemeMode.light, listOf("Akor", "+0.5", "✗"))
    @Test fun ritmiTut() = both("ritmi-tut", "ritmi-tut", listOf("Ritmi Tut"))
    @Test fun ritmiTutAcik() = stepsShot("ritmi-tut", "ritmi-tut", ThemeMode.light, listOf("Ritmi Tut"))
    @Test fun ritmiTutSesKapali() = both("ritmi-tut-ses-kapali", "ritmi-tut-ses-kapali", listOf("Ritmi Tut"))

    @Test fun sonuc() = resultShot("sonuc", ThemeMode.dark)
    @Test fun sonucAcik() = resultShot("sonuc", ThemeMode.light)
    @Test fun sonucTam() = resultShot("sonuc-tam", ThemeMode.dark, scenarioName = "sonuc", taps = listOf("Devam"), correct = true)
    @Test fun kutlama() = resultShot("kutlama", ThemeMode.dark)
    @Test fun kutlamaAcik() = resultShot("kutlama", ThemeMode.light)
    // Widget önerisi (iOS testWidgetOnerisi): hedefe 5 soru kalmış, seri sürüyor; kutlama kapanınca öneri kartı ve
    // "Nasıl eklenir?" penceresi (Android adımları)
    @Test fun widgetOnerisi() = resultShot("widget-onerisi", ThemeMode.dark, taps = listOf("Devam"))
    @Test fun widgetOnerisiAcik() = resultShot("widget-onerisi", ThemeMode.light, taps = listOf("Devam"))
    @Test fun widgetNasil() = resultShot("widget-nasil", ThemeMode.dark, "widget-onerisi", listOf("Devam", "Nasıl eklenir?"))
    @Test fun widgetNasilAcik() = resultShot("widget-nasil", ThemeMode.light, "widget-onerisi", listOf("Devam", "Nasıl eklenir?"))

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

/**
 * Çerçeveli mağaza görsellerinin tableti (scripts/magaza-cerceve.py): iOS'un iPad kareleri gibi dikey, 820×1180 dp,
 * 1640×2360 piksel. Yalnız -Pmagaza ile.
 */
@Config(qualifiers = "sw820dp-w820dp-h1180dp-port-xhdpi")
class MagazaTablet : EkranTest() {
    override val device = "magaza-tablet"
}
