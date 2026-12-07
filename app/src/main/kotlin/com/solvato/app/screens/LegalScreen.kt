// Ayarlar › Gizlilik ve Ayarlar › Lisanslar: düz metin sayfaları, internet gerektirmez (iOS Screens/LegalScreen.swift).
// Metinler core Legal'da (hukuk.json). Tanıtımın gizlilik onayındaki "Gizlilik politikasını oku" da bu sayfayı açar.
package com.solvato.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.solvato.core.AccountText
import com.solvato.core.Touch
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.observedModel
import com.solvato.app.ui.AppCard
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rememberMemoryScroll
import com.solvato.app.ui.rounded
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Legal
import com.solvato.core.License
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor

enum class LegalPage { privacy, licenses }

@Composable
fun LegalScreen(model: AppModel, page: LegalPage) {
    observedModel()
    val scroll = rememberMemoryScroll(model, if (page == LegalPage.privacy) AppView.privacy else AppView.licenses)
    Column(
        Modifier.fillMaxSize()
            .background(ThemeColor.bg.color)
            .verticalScroll(scroll)
            .padding(start = Space.s5.dp, end = Space.s5.dp, top = Space.s2.dp, bottom = (Space.s6 * 2).dp),
        verticalArrangement = Arrangement.spacedBy(Space.s4.dp),
    ) {
        if (page == LegalPage.privacy) {
            for (s in Legal.privacy) {
                Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                    LegalHeading(s.title, Modifier.semantics { heading() })
                    for (b in s.body) LegalBody(b)
                }
            }
        } else {
            LegalBody(Legal.licensesIntro)
            for (l in Legal.licenses) LicenseCard(l)
        }
    }
}

@Composable
private fun LegalHeading(t: String, modifier: Modifier = Modifier) {
    Text(t, modifier, style = AppText.ui(FontSize.md, FontWeight.bold).lineHeight(1.5), color = ThemeColor.text.color)
}

@Composable
private fun LegalBody(t: String, color: Color = ThemeColor.textSecondary.color) {
    Text(t, style = AppText.ui(FontSize.sm).lineHeight(1.55), color = color)
}

@Composable
private fun LicenseCard(license: License) {
    var open by remember { mutableStateOf(false) }
    AppCard {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            LegalHeading(license.name)
            LegalBody(license.use, ThemeColor.textMuted.color)
            LegalBody(license.notice)
            val text = license.text
            if (text != null) {
                Text(
                    if (open) "Lisans metnini gizle" else "Lisans metnini göster",
                    Modifier.plainClick { open = !open }
                        .semantics { stateDescription = if (open) "Açık" else "Kapalı" }
                        .padding(vertical = Space.s2.dp),
                    style = AppText.ui(FontSize.sm, FontWeight.semibold),
                    color = ThemeColor.violetText.color,
                )
                if (open) {
                    Text(
                        text,
                        Modifier.fillMaxWidth().background(ThemeColor.fill.color, rounded(Radius.sm)).padding(Space.s3.dp),
                        style = AppText.mono(FontSize.xs).lineHeight(1.5),
                        color = ThemeColor.textMuted.color,
                    )
                }
            }
        }
    }
}

/** Gizlilik metni: tam ekran pencere, üstte "Kapat"; sistem geri de kapatır (tanıtım, karşılama, Hesap aç) */
@Composable
fun PrivacySheet(model: AppModel, onClose: () -> Unit) {
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.fillMaxSize().background(ThemeColor.bg.color).safeDrawingPadding()) {
            Box(Modifier.fillMaxWidth().heightIn(min = Touch.min.dp).padding(horizontal = Space.s4.dp)) {
                Text(
                    "Gizlilik", Modifier.align(Alignment.Center).semantics { heading() },
                    style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color,
                )
                Text(
                    AccountText.close,
                    Modifier.align(Alignment.CenterEnd).plainClick(onClick = onClose).padding(vertical = Space.s2_5.dp),
                    style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.violetText.color,
                )
            }
            Box(Modifier.weight(1f)) { LegalScreen(model, LegalPage.privacy) }
        }
    }
}
