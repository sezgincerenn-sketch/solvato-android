// Dolgulu ve ince çerçeveli kutu (iOS: .background(RoundedRectangle.fill) + .overlay(strokeBorder 1)). Dersler, kartlar ve
// iç kutular kullanır. Aynı dosyada etiketli düz düğme (labeledClick) ve üst çubuğun gizlenmesi (NavBarState).
package com.solvato.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import com.solvato.app.design.color
import com.solvato.core.Radius
import com.solvato.core.ThemeColor

/** Dolgu + çerçeve; içerik köşeden taşmasın diye kırpılır. Varsayılan: yüzey rengi, ince kenar, orta köşe. */
@Composable
fun Modifier.panel(
    fill: Color = ThemeColor.surface.color,
    border: Color? = ThemeColor.border.color,
    radius: Double = Radius.md,
    borderWidth: Dp = Hairline,
): Modifier {
    val shape = rounded(radius)
    val m = clip(shape).background(fill, shape)
    return if (border == null) m else m.border(borderWidth, border, shape)
}

/** Etiketli düz düğme: ekran okuyucu yalnız `label`ı okur (içindeki simge ya da kısa yazı yerine; iOS accessibilityLabel) */
fun Modifier.labeledClick(label: String, onClick: () -> Unit): Modifier =
    plainClick(onClick = onClick).clearAndSetSemantics {
        contentDescription = label
        role = Role.Button
        onClick { onClick(); true }
    }

/** Üst çubuğun gizlenmesi (iOS .toolbar(.hidden)): akor düellosunda oyun ve sonuç ekranı çubuksuz */
object NavBarState {
    var hidden by mutableStateOf(false)
}
