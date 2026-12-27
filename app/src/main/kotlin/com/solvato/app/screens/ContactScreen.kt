// Yardım ve destek › Bize yaz, telefonda e-posta uygulaması yoksa (iOS Screens/ContactScreen.swift; solvato-ios
// docs/ozellikler/veri-kullanici-hesabinda.md): adres ve "Kopyala". Uygulama varsa bu ekran açılmaz (MailOpener).
// Metinler core SupportContent'te.
package com.solvato.app.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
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
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.rememberAnnouncer
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Space
import com.solvato.core.SupportContent
import com.solvato.core.ThemeColor

@Composable
fun ContactScreen() {
    val clipboard = LocalClipboardManager.current
    val announcer = rememberAnnouncer()
    var copied by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = Space.s5.dp, end = Space.s5.dp, top = Space.s2.dp, bottom = Space.s8.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s4.dp),
    ) {
        Text(SupportContent.noMail, style = AppText.ui(FontSize.md), color = ThemeColor.textSecondary.color)
        SelectionContainer {
            Text(SupportContent.address, style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color)
        }
        AppButton(if (copied) SupportContent.copied else SupportContent.copy, block = true) {
            clipboard.setText(AnnotatedString(SupportContent.address))
            copied = true
            announcer.post(SupportContent.copied)
        }
    }
}
