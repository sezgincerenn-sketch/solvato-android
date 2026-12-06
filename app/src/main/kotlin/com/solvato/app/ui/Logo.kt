// Solfado logosu (iOS UI/Logo.swift, web src/components/Logo.tsx): mor kare içinde piyano tuşları; üçüncüsü sarı ve
// üstünde anahtar deliği ("notaların şifresini çöz") + "Solf·ado" yazısı. Geometri aynı (1024 birimlik çizim).
// Ana sayfanın üst satırında ve açılış ekranında kullanılır.
package com.solvato.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.tracking
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.ThemeColor
import kotlin.math.round

@Composable
fun LogoMark(size: Double = 34.0, modifier: Modifier = Modifier) {
    val top = PaletteColor.violet600.color
    val bottom = PaletteColor.purple950.color
    val white = PaletteColor.white.color
    val amber = PaletteColor.amber400.color
    val ink = PaletteColor.violet950.color
    Canvas(modifier.size(size.dp).clearAndSetSemantics { }) {
        val s = this.size.width / 1024f
        scale(s, pivot = Offset.Zero) {
            drawRoundRect(Brush.linearGradient(listOf(top, bottom), Offset.Zero, Offset(1024f, 1024f)), Offset.Zero, Size(1024f, 1024f), CornerRadius(230f))
            // Dört piyano tuşu: üçüncüsü sarı (çalınan nota)
            for (i in 0 until 4) drawRoundRect(if (i == 2) amber else white, Offset(166f + i * 182f, 250f), Size(166f, 524f), CornerRadius(30f))
            for (x in listOf(296f, 478f, 660f)) drawRoundRect(ink, Offset(x, 250f), Size(92f, 300f), CornerRadius(22f))
            drawPath(keyhole, ink)
        }
    }
}

/** Sarı tuştaki anahtar deliği (1024 birimlik koordinatlarda; açılış animasyonu da kullanır) */
val keyhole: Path by lazy {
    Path().apply {
        addOval(androidx.compose.ui.geometry.Rect(613f - 32, 636f - 32, 613f + 32, 636f + 32))
        moveTo(595f, 652f)
        lineTo(631f, 652f)
        lineTo(644f, 716f)
        lineTo(582f, 716f)
        close()
    }
}

@Composable
fun Logo(size: Double = 34.0, modifier: Modifier = Modifier) {
    val fontSize = round(size * 0.82)
    Row(
        modifier.clearAndSetSemantics {
            contentDescription = "Solfado"
            heading()
        },
        horizontalArrangement = Arrangement.spacedBy(round(size * 0.3).dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LogoMark(size)
        // Logo çizimi: harf arası 1, ölçekten değil
        Row(horizontalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
                "Solf", Modifier.alignBy(FirstBaseline),
                style = AppText.uiFixed(fontSize, FontWeight.heavy).tracking(-0.02), color = ThemeColor.text.color,
                maxLines = 1, softWrap = false,
            )
            Text(
                "ado", Modifier.alignBy(FirstBaseline),
                style = AppText.uiFixed(fontSize, FontWeight.semibold).tracking(0.03), color = ThemeColor.violetText.color,
                maxLines = 1, softWrap = false,
            )
        }
    }
}
