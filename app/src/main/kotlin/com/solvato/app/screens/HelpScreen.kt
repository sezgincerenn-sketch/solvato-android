// Ayarlar › Yardım ve destek (iOS Screens/HelpScreen.swift; kullanici-testi-revize.md madde 10): kısa sık sorulan sorular,
// açılır-kapanır satırlar. En altta "Bize yaz" (MailOpener), altında adres ve "Kopyala". Metinler core HelpContent'te.
package com.solvato.app.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.solvato.app.MailOpener
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.observedModel
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.AppCard
import com.solvato.app.ui.ButtonVariant
import com.solvato.app.ui.EaseOut
import com.solvato.app.ui.SectionLabel
import com.solvato.app.ui.SettingsDivider
import com.solvato.app.ui.SupportAddress
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.reduceMotion
import com.solvato.app.ui.rememberMemoryScroll
import com.solvato.core.AccessibilityText
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.HelpContent
import com.solvato.core.HelpItem
import com.solvato.core.Space
import com.solvato.core.ThemeColor

@Composable
fun HelpScreen(model: AppModel) {
    observedModel()
    val context = LocalContext.current
    val open = remember { mutableStateListOf<Int>() }
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberMemoryScroll(model, AppView.help))
            .padding(start = Space.s5.dp, end = Space.s5.dp, top = Space.s2.dp, bottom = Space.s8.dp),
    ) {
        SectionLabel("Sık sorulanlar", Modifier.padding(bottom = Space.s1_5.dp))
        AppCard(padding = 0.0) {
            Column {
                HelpContent.items.forEachIndexed { i, item ->
                    if (i > 0) SettingsDivider()
                    HelpRow(item, i in open) { if (i in open) open.remove(i) else open.add(i) }
                }
            }
        }
        // Bize yaz: kısa not ve e-posta uygulamasını açan düğme (yoksa adres ekranı); altında adres ve "Kopyala"
        Column(
            Modifier.padding(top = Space.s6.dp, start = Space.s1.dp, end = Space.s1.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
        ) {
            Text(HelpContent.contactNote, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
            AppButton(HelpContent.contactTitle, block = true) {
                if (!MailOpener.open(context)) model.go(AppView.contact)
            }
            SupportAddress(Modifier.padding(top = Space.s1.dp), ButtonVariant.secondary)
        }
    }
}

@Composable
private fun HelpRow(item: HelpItem, expanded: Boolean, onToggle: () -> Unit) {
    val d = if (reduceMotion()) 0 else 180
    val turn by animateFloatAsState(if (expanded) 90f else 0f, tween(d, easing = EaseOut), label = "ok")
    Column {
        Row(
            Modifier.fillMaxWidth()
                // ölçekten değil: satır en az 50 (iOS)
                .heightIn(min = 50.dp)
                .plainClick(onClick = onToggle)
                .clearAndSetSemantics {
                    contentDescription = item.question
                    stateDescription = AccessibilityText.disclosure(expanded)
                    role = Role.Button
                    onClick { onToggle(); true }
                }
                .padding(vertical = Space.s3.dp, horizontal = Space.s3_5.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(item.question, Modifier.weight(1f), style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color)
            Text("›", Modifier.rotate(turn), style = AppText.ui(FontSize.lg), color = ThemeColor.textSubtle.color)
        }
        AnimatedVisibility(expanded, enter = fadeIn(tween(d)) + expandVertically(tween(d)), exit = fadeOut(tween(d)) + shrinkVertically(tween(d))) {
            Text(
                item.answer,
                Modifier.fillMaxWidth().padding(start = Space.s3_5.dp, end = Space.s3_5.dp, bottom = Space.s3_5.dp),
                style = AppText.ui(FontSize.sm).lineHeight(1.55), color = ThemeColor.textSecondary.color,
            )
        }
    }
}
