// "Solfado'da yenilikler" penceresi (yenilikler.md): güncellemeden sonra Ana sayfanın ortasında bir kez. Kullanan: AppRoot.
// Metinler core WhatsNew; çerçeve ve düğmeler ConfirmDialog'un. Sistem geri tuşu "Kapat" gibi. iOS: UI/WhatsNewDialog.swift.
package com.solvato.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.WhatsNew

@Composable
fun WhatsNewDialog(onClose: () -> Unit, onTry: () -> Unit) = ConfirmDialog(
    WhatsNew.title, text = "", pane = WhatsNew.title,
    primary = WhatsNew.tryIt, onPrimary = onTry, secondary = WhatsNew.close, onSecondary = onClose, onBack = onClose,
    primaryLast = true,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        for (item in WhatsNew.items) {
            Row(
                Modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
            ) {
                Text(item.emoji, Modifier.alignByBaseline().clearAndSetSemantics { }, style = AppText.ui(FontSize.md))
                Column(Modifier.weight(1f).alignByBaseline(), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
                    Text(item.title, style = AppText.ui(FontSize.sm, FontWeight.bold), color = ThemeColor.text.color)
                    Text(item.text, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
                }
            }
        }
    }
}
