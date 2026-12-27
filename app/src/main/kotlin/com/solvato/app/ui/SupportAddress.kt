// Destek adresi ve "Kopyala" (iOS UI/SupportAddress.swift): Yardım ve destek'te "Bize yaz"ın altında her zaman (e-posta
// uygulaması çalışmıyorsa da ulaşılsın), e-posta uygulaması yokken açılan ContactScreen'de. Metinler core SupportContent'te.
package com.solvato.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Space
import com.solvato.core.SupportContent
import com.solvato.core.ThemeColor

@Composable
fun SupportAddress(modifier: Modifier = Modifier, variant: ButtonVariant = ButtonVariant.primary) {
    val clipboard = LocalClipboardManager.current
    val announcer = rememberAnnouncer()
    var copied by remember { mutableStateOf(false) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        SelectionContainer {
            Text(SupportContent.address, style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color)
        }
        AppButton(if (copied) SupportContent.copied else SupportContent.copy, variant = variant, block = true) {
            clipboard.setText(AnnotatedString(SupportContent.address))
            copied = true
            announcer.post(SupportContent.copied)
        }
    }
}
