// Uygulamanın tek etkinliği: kenardan kenara (durum ve gezinme çubuğu arkasına) çizer, tema tercihini (Sistem / Koyu /
// Açık, `pianote_theme_v1`) ve yazı boyutu sınırını (AppTypeSize.app) uygular, kök görünümü (AppRoot) açar. Widget'a
// dokununca gelen `solfado://today` bağlantısıyla bugünün turunu başlatır (tek örnek: açıksa aynı ekrana gelir);
// paylaşılan meydan okuma bağlantısı (`https://solvato.solfado.workers.dev/m/KOD`, `/g`) o meydan okumayı açar.
// Sistem uygulamayı arka planda kapatırsa açık ekran ve soru turu kaydedilir, yeniden açılınca aynı yerden sürer
// (AppRestore; döndürmede model zaten bellekte kalır).
package com.solvato.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import com.solvato.app.account.LocalAccount
import com.solvato.app.design.AppTypeSize
import com.solvato.app.design.SolvatoTheme
import com.solvato.app.design.TypeSizeLimit
import com.solvato.app.widget.WidgetBridge
import com.solvato.core.AppRestore
import com.solvato.core.ChallengeLink
import com.solvato.core.WidgetLink

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Çubuklar saydam; simgelerin açık/koyu hali temaya göre AppRoot'ta
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val app = application as SolvatoApplication
        val state = app.state
        val account = app.account
        val analytics = app.analytics
        Haptics.attach(this)
        // Hatırlatma alarmı ayarlarla eşit kalsın (izin sonradan kapatıldıysa da zararsız)
        Reminder.restore(this)
        // Widget'a ya da meydan okuma bağlantısına dokunularak açıldıysa (döndürmede yeniden değil)
        if (savedInstanceState == null) openLink(intent)
        // Süreç kapatılıp yeniden kurulduysa kalınan ekran (açılış animasyonu tekrar gösterilmez)
        if (savedInstanceState != null && app.freshProcess && AppRestore.restore(state.model, savedInstanceState.getString(SCREEN_KEY))) {
            state.model.showSplash = false
        }
        app.freshProcess = false
        setContent {
            CompositionLocalProvider(LocalModelState provides state, LocalAccount provides account, LocalAnalytics provides analytics) {
                val model = observedModel()
                SolvatoTheme(model.themeMode) {
                    TypeSizeLimit(AppTypeSize.app) { AppRoot() }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(SCREEN_KEY, AppRestore.save((application as SolvatoApplication).state.model))
    }

    /** Uygulama açıkken widget'a ya da meydan okuma bağlantısına dokunuldu */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openLink(intent)
    }

    private fun openLink(intent: Intent?) {
        val url = intent?.data?.toString() ?: return
        val model = (application as SolvatoApplication).state.model
        val widget = WidgetLink.from(url)
        val challenge = ChallengeLink.from(url)
        when {
            widget != null -> model.openFromWidget(widget)
            challenge != null -> model.openChallengeLink(challenge)
            else -> return
        }
        // Aynı bağlantı tekrar işlenmesin
        intent.data = null
    }

    /** Öne gelince hesap eşitlenir ve `open` olayı gider (ilk açılışta servisler kurulurken) */
    private var stopped = false

    override fun onStart() {
        super.onStart()
        (application as SolvatoApplication).state.model.updateStudyClock(true, System.currentTimeMillis() / 1000.0)
        if (stopped) {
            val app = application as SolvatoApplication
            app.account.resume()
            app.analytics.opened()
        }
        stopped = false
    }

    /** Arka planda ses çıkışı durur (pil); bekleyen hesap değişikliği ve kullanım verisi hemen gönderilir */
    override fun onStop() {
        super.onStop()
        stopped = true
        // Çalışma süresi: o ana kadarki süre eklenir, saat durur (öne gelince onStart'ta yeniden başlar)
        (application as SolvatoApplication).state.model.updateStudyClock(false, System.currentTimeMillis() / 1000.0)
        AudioOutput.pause()
        (application as SolvatoApplication).account.flush()
        (application as SolvatoApplication).analytics.flush()
        // Widget son hâli göstersin
        WidgetBridge.update(this, (application as SolvatoApplication).state.model, force = true)
    }

    private companion object {
        const val SCREEN_KEY = "solvato_ekran"
    }
}
