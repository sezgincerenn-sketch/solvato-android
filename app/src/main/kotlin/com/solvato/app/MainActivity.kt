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
        val state = (application as SolvatoApplication).state
        Haptics.attach(this)
        setContent {
            CompositionLocalProvider(LocalModelState provides state) {
                val model = observedModel()
                SolvatoTheme(model.themeMode) {
                    TypeSizeLimit(AppTypeSize.app) { AppRoot() }
                }
            }
        }
    }

    /** Arka planda ses çıkışı durur (pil); bir sonraki seste yeniden başlar */
    override fun onStop() {
        super.onStop()
        AudioOutput.pause()
    }
}
