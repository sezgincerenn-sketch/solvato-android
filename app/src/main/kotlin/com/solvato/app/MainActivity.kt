// Uygulamanın tek etkinliği: kenardan kenara (durum ve gezinme çubuğu arkasına) çizer, tema tercihini (Sistem / Koyu /
// Açık, `pianote_theme_v1`) ve yazı boyutu sınırını (AppTypeSize.app) uygular, kök görünümü (AppRoot) açar.
package com.solvato.app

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
        setContent {
            CompositionLocalProvider(LocalModelState provides state, LocalAccount provides account, LocalAnalytics provides analytics) {
                val model = observedModel()
                SolvatoTheme(model.themeMode) {
                    TypeSizeLimit(AppTypeSize.app) { AppRoot() }
                }
            }
        }
    }

    /** Öne gelince hesap eşitlenir ve `open` olayı gider (ilk açılışta servisler kurulurken) */
    private var stopped = false

    override fun onStart() {
        super.onStart()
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
        AudioOutput.pause()
        (application as SolvatoApplication).account.flush()
        (application as SolvatoApplication).analytics.flush()
    }
}
