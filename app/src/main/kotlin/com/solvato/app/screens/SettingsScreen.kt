// Ayarlar (iOS Screens/SettingsScreen.swift; ayarlar.md): Çalışma (hedef, seviye, anahtar, çalışılacak notalar), Sorular
// (cevap yöntemi, tuş isimleri, zaman yarışı), Ses ve bildirim (ses, titreşim, hatırlatma ve saati), Diğer (tema, kullanım
// verisi, tanıtım, yardım, gizlilik, lisanslar); en altta İlerlemeyi sıfırla ve sürüm. Değerli satıra dokununca alt
// sayfada seçim. Yazılar core SettingsText'te. Hesap grubu en üstte (hesap kapalıyken yok; "Hesap aç" tam ekran açılır).
// Hatırlatma açılırken Android 13+'ta bildirim izni sorulur; verilmezse anahtar kapalı kalır ve altında not (dokununca
// sistem bildirim ayarı).
// Aynı dosyada: Ayarlar › Çalışılacak notalar ekranı ve nota seçici (NotesPicker, öğretmen kodu ekranı da kullanır).
package com.solvato.app.screens

import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.solvato.app.account.AccountPage
import com.solvato.app.account.LocalAccount
import com.solvato.app.account.SettingsAccountGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.solvato.app.LocalAnalytics
import com.solvato.app.Reminder
import com.solvato.app.rememberReminderEnabler
import com.solvato.app.isEnabled
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.observedModel
import com.solvato.app.ui.Chip
import com.solvato.app.ui.ChoiceRow
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.LinkRow
import com.solvato.app.ui.Segmented
import com.solvato.app.ui.SegmentedSize
import com.solvato.app.ui.SettingsDivider
import com.solvato.app.ui.SettingsGroup
import com.solvato.app.ui.TimeRow
import com.solvato.app.ui.ToggleRow
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rememberMemoryScroll
import com.solvato.app.ui.rounded
import com.solvato.core.AccountText
import com.solvato.core.AnalyticsText
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.Clef
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.HelpContent
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.ReminderText
import com.solvato.core.SettingsText
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.allNotes

@Composable
fun SettingsScreen(model: AppModel) {
    observedModel()
    val s = model.settings
    val analytics = LocalAnalytics.current
    var share by remember { mutableStateOf(analytics.isEnabled(model)) }
    var confirmReset by remember { mutableStateOf(false) }
    val account = LocalAccount.current?.takeIf { it.enabled }
    var openAccount by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val reminders = rememberReminderEnabler()
    var reminderDenied by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberMemoryScroll(model, AppView.settings))
            .padding(start = Space.s5.dp, end = Space.s5.dp, top = Space.s2.dp, bottom = Space.s8.dp),
    ) {
        // Hesap (hesap.md §6): en üstte; hesap kapalıyken yok
        if (account != null) SettingsAccountGroup(account) { openAccount = true }
        SettingsGroup("Çalışma") {
            ChoiceRow(
                "Günlük hedef", s.dailyGoal,
                SettingsText.goalOptions.map { Triple(it.value, SettingsText.goalValue(it.value), it.label) },
            ) { v -> model.editSettings { it.dailyGoal = v } }
            SettingsDivider()
            ChoiceRow(
                "Seviye", s.level, SettingsText.levelOptions.map { Triple(it.value, it.label, null) },
                sub = SettingsText.levelSub(s),
                // Ana sayfadaki seviye kartından gelindiyse pencere açık gelir (kullanici-testi-revize-2.md §3)
                autoOpen = model.levelPickerRequested,
                onAutoOpened = { model.levelPickerRequested = false },
            ) { l -> model.editSettings { SettingsText.setLevel(l, it) } }
            SettingsDivider()
            ChoiceRow("Anahtar", s.clef, SettingsText.clefOptions.map { Triple(it.value, it.label, null) }) { c ->
                model.editSettings { it.clef = c }
            }
            SettingsDivider()
            LinkRow("Çalışılacak notalar", value = SettingsText.notesValue(s)) { model.go(AppView.notes) }
        }
        SettingsGroup("Sorular") {
            ChoiceRow("Cevap yöntemi", s.inputMode, SettingsText.inputOptions.map { Triple(it.value, it.label, null) }) { m ->
                model.editSettings { it.inputMode = m }
            }
            SettingsDivider()
            ToggleRow("Tuş isimlerini göster", on = s.keyLabels) { model.editSettings { it.keyLabels = !it.keyLabels } }
            SettingsDivider()
            ToggleRow("Zaman yarışı", on = s.timer) { model.editSettings { it.timer = !it.timer } }
        }
        SettingsGroup("Ses ve bildirim") {
            ToggleRow("Ses", on = s.soundKeys) { model.editSettings { it.soundKeys = !it.soundKeys } }
            SettingsDivider()
            ToggleRow("Titreşim", on = s.haptics) { model.editSettings { it.haptics = !it.haptics } }
            SettingsDivider()
            ToggleRow("Günlük hatırlatma", on = s.reminder) {
                if (s.reminder) {
                    Reminder.cancel(context)
                    model.editSettings { it.reminder = false }
                    reminderDenied = false
                } else {
                    // Android 13+'ta izin burada sorulur; verilmezse anahtar kapalı kalır, altında not
                    reminders.enable(s.reminderHour, s.reminderMinute) { ok ->
                        if (ok) model.editSettings { it.reminder = true }
                        reminderDenied = !ok
                    }
                }
            }
            if (s.reminder) {
                SettingsDivider()
                // Saat değişince bildirim yeni saate taşınır
                TimeRow("Hatırlatma saati", s.reminderHour, s.reminderMinute) { h, m ->
                    model.editSettings {
                        it.reminderHour = h
                        it.reminderMinute = m
                    }
                    Reminder.schedule(context, h, m)
                }
            }
        }
        if (reminderDenied) {
            // Dokununca uygulamanın sistem bildirim ayarı açılır
            Text(
                ReminderText.permissionOff,
                Modifier.fillMaxWidth().plainClick { Reminder.openSystemSettings(context) }
                    .padding(start = Space.s1.dp, end = Space.s1.dp, top = Space.s2.dp),
                style = AppText.ui(FontSize.sm), color = ThemeColor.redText.color,
            )
        }
        SettingsGroup("Diğer") {
            ChoiceRow("Tema", model.themeMode, SettingsText.themeOptions.map { Triple(it.value, it.label, null) }) { model.themeMode = it }
            SettingsDivider()
            // Kapatınca bekleyen olaylar ve cihaz kimliği silinir; açınca yeni kimlik (analitik.md)
            ToggleRow(AnalyticsText.settingsRow, AnalyticsText.settingsSub, share) {
                share = !share
                analytics?.setSharing(share)
            }
            SettingsDivider()
            LinkRow("Tanıtımı tekrar göster") { model.showTutorial() }
            SettingsDivider()
            LinkRow(HelpContent.title) { model.go(AppView.help) }
            SettingsDivider()
            LinkRow("Gizlilik") { model.go(AppView.privacy) }
            SettingsDivider()
            LinkRow("Lisanslar") { model.go(AppView.licenses) }
        }
        Box(Modifier.padding(top = Space.s4.dp)) {
            ResetArea(confirmReset, account?.isSignedIn == true, { confirmReset = it }) { model.resetProgress() }
        }
        Text(
            "Sürüm 1.0", Modifier.fillMaxWidth().padding(top = Space.s2_5.dp),
            style = AppText.ui(FontSize.sm), color = ThemeColor.textSubtle.color, textAlign = TextAlign.Center,
        )
    }
    if (account != null && openAccount) {
        Dialog({ openAccount = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            AccountPage(model, account) { openAccount = false }
        }
    }
}

/** "İlerlemeyi sıfırla" ve onayı (Vazgeç / Sıfırla) */
@Composable
private fun ResetArea(confirm: Boolean, signedIn: Boolean, onConfirm: (Boolean) -> Unit, onReset: () -> Unit) {
    if (!confirm) {
        Text(
            "İlerlemeyi sıfırla",
            Modifier.fillMaxWidth().plainClick { onConfirm(true) }.padding(Space.s3_5.dp),
            style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.redText.color, textAlign = TextAlign.Center,
        )
        return
    }
    val shape = rounded(Radius.md)
    Column(
        Modifier.fillMaxWidth()
            .background(PaletteColor.red500.opacity(0.08), shape)
            .border(Hairline, PaletteColor.red500.opacity(0.25), shape)
            .padding(Space.s3_5.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
    ) {
        Text(AccountText.resetWarning(signedIn), style = AppText.ui(FontSize.md), color = ThemeColor.redText.color)
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
            Text(
                "Vazgeç",
                Modifier.weight(1f).plainClick { onConfirm(false) }
                    .background(ThemeColor.fillStrong.color, shape).border(Hairline, ThemeColor.border.color, shape)
                    .padding(Space.s3.dp),
                style = AppText.ui(FontSize.sm, FontWeight.bold), color = ThemeColor.textSecondary.color, textAlign = TextAlign.Center,
            )
            Text(
                "Sıfırla",
                Modifier.weight(1f).plainClick {
                    onConfirm(false)
                    onReset()
                }.background(PaletteColor.red600.color, shape).padding(Space.s3.dp),
                style = AppText.ui(FontSize.sm, FontWeight.bold), color = PaletteColor.white.color, textAlign = TextAlign.Center,
            )
        }
    }
}

/** Çalışılacak notalar: 7 nota düğmesi (en az 3 seçili) ve hazır seçimler (web NotesPicker) */
@Composable
fun NotesPicker(value: List<String>, onChange: (List<String>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
        Segmented(allNotes.map { it to it }, { it in value }, columns = 7, size = SegmentedSize.sm) {
            onChange(SettingsText.toggleNote(it, value))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            for ((label, notes) in SettingsText.notePresets) Chip(label, selected = value == notes) { onChange(notes) }
        }
    }
}

/**
 * Ayarlar › Çalışılacak notalar (ogretmen-kodu-2.md): sol ve fa anahtarı için ayrı listeler; anahtar seçimine göre
 * bölüm görünür. Seçim ayarlara hemen yazılır; altında açıklama.
 */
@Composable
fun NotesSettingsScreen(model: AppModel) {
    observedModel()
    val s = model.settings
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = Space.s5.dp, end = Space.s5.dp, top = Space.s2.dp, bottom = Space.s8.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s6.dp),
    ) {
        for (section in SettingsText.notesSections(s.clef)) {
            val notes = s.notes(section.clef)
            Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
                Text(
                    section.title, Modifier.semantics { heading() },
                    style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.textSecondary.color,
                )
                NotesPicker(notes) { n ->
                    model.editSettings { if (section.clef == Clef.bass) it.notesBass = n else it.notes = n }
                }
                Text(SettingsText.notesSummary(notes), style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color)
            }
        }
    }
}
