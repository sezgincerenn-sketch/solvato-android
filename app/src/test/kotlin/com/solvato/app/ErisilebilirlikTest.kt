// Erişilebilirlik ve tablet testleri (iOS AccessibilityTests'in karşılığı; android.md "Kabul ölçütleri"):
// - Büyük yazı (telefon): Android yazı boyutu 1,35 (iOS xxxLarge, uygulamanın sınırı) ve 2,0 (Android'in en büyüğü; uygulama
//   1,35'te durur) iken ana ekranlar; uzun sayfaların altı da. Görüntü adları `buyuk-yazi-<ekran>[-alt]-<boyut>-dark`.
// - Tablet yönleri: dikey ve yatay tablette ana ekranlar; `yon-<ekran>-<yön>-dark`. Turlar döndürmede kapanmaz.
// - Erişilebilirlik denetimi: TalkBack adı, dokunma alanı ve tekrarlanan ad her ana ekranda, koyu ve açık (audit). Bulgular
//   test düşürmez; `denetim-<ekran>-<tema>.txt`'ye `DENETIM|ekran-tema|tür|açıklama|öğe` satırı olarak yazılır.
// Görüntüler app/build/outputs/roborazzi/<cihaz>/; CI ekranlar dalına koyar.
package com.solvato.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.Density
import com.github.takahirom.roborazzi.captureRoboImage
import com.solvato.app.design.AppTypeSize
import com.solvato.app.design.SolvatoTheme
import com.solvato.app.design.TypeSizeLimit
import com.solvato.core.FilterCategory
import com.solvato.core.ThemeMode
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
abstract class ErisilebilirlikTemeli {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    abstract val device: String
    /** Denetim dosyasının ek adı (tablette yön) */
    protected open val variant: String = ""

    @Before fun grantNotifications() {
        org.robolectric.Shadows.shadowOf(org.robolectric.RuntimeEnvironment.getApplication())
            .grantPermissions(android.Manifest.permission.POST_NOTIFICATIONS)
    }

    /** iOS goTo: ekran adı → senaryo ve oraya götüren dokunuşlar ("+0.5" bekle). "soru" turu doğrudan açar. */
    private val routes = mapOf(
        "pratik" to ("pratik" to emptyList()),
        "ilerleme" to ("ilerleme" to listOf("İlerleme")),
        "profil" to ("profil" to listOf("Profil")),
        "ayarlar" to ("ayarlar" to listOf("Profil", "Ayarlar")),
        "ogren" to ("calisma" to listOf("Öğren")),
        "ders" to ("ders-notes-treble" to listOf("Öğren", "Sol anahtarı notaları")),
        "oyunlar" to ("oyunlar" to listOf("Oyunlar")),
        "soru" to ("soru-nota" to emptyList()),
        "akor" to ("akor" to listOf("Akor", "+0.5")),
        "ritmi-tut" to ("ritmi-tut" to listOf("Ritmi Tut")),
    )
    protected val tours = setOf("soru", "akor", "ritmi-tut")

    protected fun frames(n: Int) = repeat(n) {
        rule.waitForIdle()
        rule.mainClock.advanceTimeByFrame()
    }

    /** Ekranı açar; `fontScale` verilirse telefonun yazı boyutu ayarı o değerdeymiş gibi çizilir */
    protected fun open(screen: String, mode: ThemeMode, fontScale: Float? = null) {
        AudioOutput.disabled = true
        val (scenarioName, taps) = routes.getValue(screen)
        val m = scenarioModel(scenarioName)
        if (screen == "soru") m.startQuiz(FilterCategory.treble)
        val state = ModelState(m)
        rule.mainClock.autoAdvance = false
        rule.setContent {
            val d = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(d.density, fontScale ?: d.fontScale)) {
                CompositionLocalProvider(LocalModelState provides state) {
                    SolvatoTheme(mode) { TypeSizeLimit(AppTypeSize.app) { AppRoot() } }
                }
            }
        }
        frames(30)
        for (t in taps) {
            if (t.startsWith("+")) frames((t.drop(1).toDouble() * 1000 / 16).toInt())
            else {
                rule.onAllNodes(labeled(t)).onFirst().performSemanticsAction(SemanticsActions.OnClick)
                frames(25)
            }
        }
        frames(30)
    }

    protected fun snap(name: String) = rule.onRoot().captureRoboImage("build/outputs/roborazzi/$device/$name.png")

    protected fun swipeUp() {
        rule.onRoot().performTouchInput { swipeUp(startY = height * 0.7f, endY = height * 0.2f) }
        frames(30)
    }

    /**
     * Erişilebilirlik denetimi (bir ekran, bir tema). Google'ın Accessibility Test Framework'ü Robolectric'te Compose
     * öğelerini görmüyor (bilerek bozulmuş düğmede de sessiz); aynı kurallar TalkBack'in okuduğu anlam ağacında denetlenir:
     * - Ad: basılabilir her öğenin TalkBack adı var (yazı, açıklama ya da içindeki yazılar).
     * - Dokunma alanı: en az 44 × 44 dp (iOS ölçüsü; uygulama iOS'la birebir). Piyano tuşu gibi istisnalar raporda.
     * - Tekrar: aynı ekranda aynı adla iki ayrı basılabilir öğe yok.
     * Bulgular test düşürmez; denetim-<ekran>-<tema>.txt'ye yazılır (iOS denetim-<cihaz>.txt biçimi).
     */
    protected fun audit(screen: String, mode: ThemeMode) {
        open(screen, mode)
        val tag = "$screen-${mode.rawValue}$variant"
        val density = rule.density.density
        val nodes = rule.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        val ownDescriptions = rule.onAllNodes(hasClickAction(), useUnmergedTree = true).fetchSemanticsNodes().associate { u ->
            u.id to u.config.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty().joinToString(" ")
        }
        val lines = mutableListOf<String>()
        val names = mutableMapOf<String, Int>()
        for (n in nodes) {
            val b = n.boundsInRoot
            if (b.width <= 0f || b.height <= 0f) continue
            val c = n.config
            // TalkBack: öğenin kendi açıklaması varsa yalnız onu okur; yoksa içindeki açıklama ve yazıların hepsini sırayla
            val own = ownDescriptions[n.id].orEmpty()
            val label = own.ifBlank {
                (c.getOrElseNullable(SemanticsProperties.ContentDescription) { null }.orEmpty() +
                    c.getOrElseNullable(SemanticsProperties.Text) { null }.orEmpty().map { it.text } +
                    listOfNotNull(c.getOrElseNullable(SemanticsProperties.EditableText) { null }?.text)).joinToString(" ")
            }.trim()
            // Kaydırmayla kesilen öğe tam boyuyla ölçülür
            val w = n.size.width / density
            val h = n.size.height / density
            val at = "${w.toInt()}×${h.toInt()} dp @ ${(b.left / density).toInt()},${(b.top / density).toInt()}"
            if (label.isEmpty()) lines += "DENETIM|$tag|AD|Basılabilir öğenin TalkBack adı yok|$at"
            if (w < 43.5f || h < 43.5f) lines += "DENETIM|$tag|ALAN|Dokunma alanı 44 dp'den küçük|$label ($at)"
            if (label.isNotEmpty()) names[label] = (names[label] ?: 0) + 1
        }
        for ((label, count) in names) if (count > 1) lines += "DENETIM|$tag|TEKRAR|Aynı adla $count basılabilir öğe|$label"
        val out = File("build/outputs/roborazzi/$device/denetim-$tag.txt").also { it.parentFile?.mkdirs() }
        out.writeText(lines.ifEmpty { listOf("DENETIM|$tag|TEMIZ") }.joinToString("") { "$it\n" })
    }

    @Test fun denetimPratik() = audit("pratik", ThemeMode.dark)
    @Test fun denetimPratikAcik() = audit("pratik", ThemeMode.light)
    @Test fun denetimIlerleme() = audit("ilerleme", ThemeMode.dark)
    @Test fun denetimIlerlemeAcik() = audit("ilerleme", ThemeMode.light)
    @Test fun denetimOgren() = audit("ogren", ThemeMode.dark)
    @Test fun denetimOgrenAcik() = audit("ogren", ThemeMode.light)
    @Test fun denetimDers() = audit("ders", ThemeMode.dark)
    @Test fun denetimDersAcik() = audit("ders", ThemeMode.light)
    @Test fun denetimProfil() = audit("profil", ThemeMode.dark)
    @Test fun denetimProfilAcik() = audit("profil", ThemeMode.light)
    @Test fun denetimAyarlar() = audit("ayarlar", ThemeMode.dark)
    @Test fun denetimAyarlarAcik() = audit("ayarlar", ThemeMode.light)
    @Test fun denetimOyunlar() = audit("oyunlar", ThemeMode.dark)
    @Test fun denetimOyunlarAcik() = audit("oyunlar", ThemeMode.light)
    @Test fun denetimSoru() = audit("soru", ThemeMode.dark)
    @Test fun denetimSoruAcik() = audit("soru", ThemeMode.light)
    @Test fun denetimAkor() = audit("akor", ThemeMode.dark)
    @Test fun denetimAkorAcik() = audit("akor", ThemeMode.light)
    @Test fun denetimRitmiTut() = audit("ritmi-tut", ThemeMode.dark)
    @Test fun denetimRitmiTutAcik() = audit("ritmi-tut", ThemeMode.light)
}

/** Telefonda büyük yazı (iOS testBuyukYazi, testBuyukYaziAlt, testBuyukYaziEnBuyuk) ve denetim */
@Config(qualifiers = "w393dp-h852dp-xxhdpi")
class TelefonErisilebilirlik : ErisilebilirlikTemeli() {
    override val device = "telefon"

    /** Uzun sayfaların altı da (kesik yazı en çok kartların altında çıkar) */
    private fun large(screen: String, scale: Float, tag: String, bottom: Boolean = false) {
        open(screen, ThemeMode.dark, fontScale = scale)
        if (bottom) repeat(3) { swipeUp() }
        snap("buyuk-yazi-$screen${if (bottom) "-alt" else ""}-$tag-dark")
    }

    private val xxxl = 1.35f
    private val max = 2.0f

    @Test fun buyukPratik() = large("pratik", xxxl, "xxxl")
    @Test fun buyukPratikAlt() = large("pratik", xxxl, "xxxl", bottom = true)
    @Test fun buyukIlerleme() = large("ilerleme", xxxl, "xxxl")
    @Test fun buyukIlerlemeAlt() = large("ilerleme", xxxl, "xxxl", bottom = true)
    @Test fun buyukProfil() = large("profil", xxxl, "xxxl")
    @Test fun buyukProfilAlt() = large("profil", xxxl, "xxxl", bottom = true)
    @Test fun buyukAyarlar() = large("ayarlar", xxxl, "xxxl")
    @Test fun buyukAyarlarAlt() = large("ayarlar", xxxl, "xxxl", bottom = true)
    @Test fun buyukOgren() = large("ogren", xxxl, "xxxl")
    @Test fun buyukOgrenAlt() = large("ogren", xxxl, "xxxl", bottom = true)
    @Test fun buyukDers() = large("ders", xxxl, "xxxl")
    @Test fun buyukOyunlar() = large("oyunlar", xxxl, "xxxl")
    @Test fun buyukSoru() = large("soru", xxxl, "xxxl")
    @Test fun buyukAkor() = large("akor", xxxl, "xxxl")
    @Test fun buyukRitmiTut() = large("ritmi-tut", xxxl, "xxxl")
    @Test fun enBuyukPratik() = large("pratik", max, "en-buyuk")
    @Test fun enBuyukAyarlar() = large("ayarlar", max, "en-buyuk")
    @Test fun enBuyukSoru() = large("soru", max, "en-buyuk")
}

/** Tablet yönleri (iOS testIpadYonler): dikey; yatay görüntüler ve denetim TabletYatay'da */
abstract class TabletYonleri : ErisilebilirlikTemeli() {
    abstract val orientation: String
    override val variant get() = "-$orientation"

    private fun turn(screen: String) {
        open(screen, ThemeMode.dark)
        snap("yon-$screen-$orientation-dark")
        if (screen in tours) {
            assertTrue("$screen: tur kapandı", rule.onAllNodes(hasContentDescription("Turdan çık") and hasClickAction()).fetchSemanticsNodes().isNotEmpty())
        }
    }

    @Test fun yonPratik() = turn("pratik")
    @Test fun yonIlerleme() = turn("ilerleme")
    @Test fun yonOgren() = turn("ogren")
    @Test fun yonProfil() = turn("profil")
    @Test fun yonAyarlar() = turn("ayarlar")
    @Test fun yonOyunlar() = turn("oyunlar")
    @Test fun yonSoru() = turn("soru")
    @Test fun yonAkor() = turn("akor")
    @Test fun yonRitmiTut() = turn("ritmi-tut")
}

@Config(qualifiers = "sw820dp-w820dp-h1180dp-port-xhdpi")
class TabletDikey : TabletYonleri() {
    override val device = "tablet"
    override val orientation = "dikey"
}

@Config(qualifiers = "sw820dp-w1180dp-h820dp-land-xhdpi")
class TabletYatay : TabletYonleri() {
    override val device = "tablet"
    override val orientation = "yatay"
}
