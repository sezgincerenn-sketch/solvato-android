// Üst çubuk (iOS gezinme çubuğu, gezinme-cubugu.md): sekme köklerinde (İlerleme, Öğren, Profil) büyük başlık (Outfit
// ExtraBold 34, sayfayla kayar), alt ekranlarda küçük ortalı başlık (Bold 17) ve solda "‹ Profil" biçiminde geri düğmesi
// (bir önceki ekranın adı, mor). Zemin sayfanın zemini. Ana sayfanın çubuğu yok (kendi üst satırı var).
package com.solvato.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.tracking
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Touch
import com.solvato.core.Tracking

/** Sekme kökünün büyük başlığı: sayfanın en üstünde; `action` sağda (Profil'de Ayarlar dişlisi) */
@Composable
fun LargeTitle(title: String, action: (@Composable () -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().padding(start = Space.s4.dp, end = Space.s2.dp, top = Space.s1.dp, bottom = Space.s2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = AppText.ui(FontSize.largeTitle, FontWeight.heavy).tracking(Tracking.tight),
            color = ThemeColor.text.color,
        )
        action?.invoke()
    }
}

/** Ayarlar dişlisi (iOS çubuk düğmesi "gearshape"): mor, 44'lük dokunma alanı */
@Composable
fun SettingsGear(onClick: () -> Unit) {
    val label = com.solvato.core.AccessibilityText.openSettings
    Box(
        Modifier.size(Touch.min.dp).plainClick(label = label, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(com.solvato.core.IconName.settings, ThemeColor.violetText.color, size = 24.0) }
}

/** Alt ekran çubuğu: geri düğmesi ("‹ önceki ekran") ve ortada başlık */
@Composable
fun NavBar(title: String, backLabel: String?, onBack: (() -> Unit)?) {
    Box(
        Modifier.fillMaxWidth().background(ThemeColor.bg.color).statusBarsPadding().height(Touch.min.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            title,
            Modifier.widthIn(max = BarMetrics.titleMax.dp).semantics { heading() },
            style = AppText.ui(FontSize.barTitle, FontWeight.bold),
            color = ThemeColor.text.color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        if (onBack != null) {
            val tint = ThemeColor.violetText.color
            val label = backLabel ?: "Geri"
            Row(
                Modifier.align(Alignment.CenterStart).height(Touch.min.dp)
                    .plainClick(label = label, onClick = onBack)
                    .semantics { contentDescription = label }
                    .padding(start = Space.s2.dp, end = Space.s2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // ölçekten değil: iOS geri oku 12 × 21
                Canvas(Modifier.size(width = 12.dp, height = 21.dp)) {
                    val p = Path().apply {
                        moveTo(size.width * 0.85f, size.height * 0.08f)
                        lineTo(size.width * 0.15f, size.height * 0.5f)
                        lineTo(size.width * 0.85f, size.height * 0.92f)
                    }
                    drawPath(p, tint, style = Stroke(size.width * 0.22f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                if (backLabel != null) {
                    Text(
                        backLabel,
                        Modifier.padding(start = Space.s1_5.dp).widthIn(max = BarMetrics.backMax.dp),
                        style = AppText.ui(FontSize.barTitle, FontWeight.medium),
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

object BarMetrics {
    /** Ortadaki başlığın en geniş hali (iki yanda geri düğmesine yer kalsın) */
    const val titleMax = 220.0
    const val backMax = 110.0
}

/** Paylaş simgesi (iOS çubuk düğmesi "square.and.arrow.up"): İlerleme'de haftalık rapor */
@Composable
fun ShareBarButton(label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(Touch.min.dp).plainClick(label = label, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { Icon(com.solvato.core.IconName.share, ThemeColor.violetText.color, size = 22.0) }
}
