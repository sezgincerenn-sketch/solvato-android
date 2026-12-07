// Ayarlar'ın satır parçaları (iOS UI/SettingsRows.swift, UI/TimeField.swift; ayarlar.md): satır çizgisi, saat satırı
// (dokununca alt sayfada saat seçici), anahtarlı satır. Tanıtımın Ayarların adımında ve Ayarlar ekranında kullanılır.
// Saat seçici: iOS'ta sistemin saat çarkı, Android'de sistemin saat seçicisi (Material, her zaman 24 saat).
package com.solvato.app.ui

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.semantics.selected
import com.solvato.app.design.tracking
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.SettingsText
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor

/** Kart içindeki satırları ayıran ince çizgi */
@Composable
fun SettingsDivider() {
    Box(Modifier.fillMaxWidth().padding(start = Space.s3_5.dp).height(Hairline).background(ThemeColor.border.color))
}

/** Satırın sol tarafı: başlık ve isteğe bağlı alt yazı */
@Composable
private fun RowTitle(title: String, sub: String?, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
        Text(title, style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color)
        if (sub != null) Text(sub, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
    }
}

/** Satır yüksekliği en az 50 (iOS) */
private object RowMetrics {
    const val minHeight = 50.0
}

/** Başlık + sağda değer ve "›"; değer en çok satırın yarısı, uzunsa sondan kısalır */
@Composable
private fun ValueRowLabel(title: String, sub: String?, value: String?, modifier: Modifier) {
    androidx.compose.foundation.layout.BoxWithConstraints(modifier.fillMaxWidth()) {
        val half = maxWidth / 2
        Row(
            Modifier.fillMaxWidth().heightIn(min = RowMetrics.minHeight.dp).padding(vertical = Space.s3.dp, horizontal = Space.s3_5.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RowTitle(title, sub, Modifier.weight(1f))
            if (value != null) {
                Text(
                    value, Modifier.widthIn(max = half), style = AppText.ui(FontSize.md).copy(fontFeatureSettings = "tnum"),
                    color = ThemeColor.textMuted.color, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                )
            }
            Text("›", style = AppText.ui(FontSize.lg), color = ThemeColor.textSubtle.color)
        }
    }
}

/** "Hatırlatma saati  19:00 ›": dokununca alt sayfada saat seçici; "Tamam"da seçilen saat bildirilir */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeRow(title: String, hour: Int, minute: Int, onChange: (hour: Int, minute: Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val text = SettingsText.clock(hour, minute)
    ValueRowLabel(
        title, null, text,
        Modifier.plainClick { open = true }.clearAndSetSemantics {
            contentDescription = title
            stateDescription = text
            role = Role.Button
            onClick { open = true; true }
        },
    )
    if (open) {
        val state = rememberTimePickerState(hour, minute, is24Hour = true)
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        fun close() {
            open = false
            if (state.hour != hour || state.minute != minute) onChange(state.hour, state.minute)
        }
        ModalBottomSheet(onDismissRequest = { close() }, sheetState = sheet, containerColor = ThemeColor.bg.color) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = Space.s4.dp).padding(bottom = Space.s4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
            ) {
                Text(title, Modifier.semantics { heading() }, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
                TimePicker(
                    state,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = ThemeColor.fillStrong.color,
                        selectorColor = PaletteColor.violet500.color,
                        containerColor = ThemeColor.bg.color,
                        clockDialSelectedContentColor = PaletteColor.white.color,
                        clockDialUnselectedContentColor = ThemeColor.text.color,
                        timeSelectorSelectedContainerColor = PaletteColor.violet600.color,
                        timeSelectorUnselectedContainerColor = ThemeColor.fillStrong.color,
                        timeSelectorSelectedContentColor = PaletteColor.white.color,
                        timeSelectorUnselectedContentColor = ThemeColor.text.color,
                    ),
                )
                AppButton("Tamam", block = true) { close() }
            }
        }
    }
}

/** Açma/kapama anahtarlı satır */
@Composable
fun ToggleRow(title: String, sub: String? = null, on: Boolean, onClick: () -> Unit) {
    val spec = tween<androidx.compose.ui.unit.Dp>(180, easing = EaseOut)
    // ölçekten değil: anahtar çizimi 52×32 kapsül, 26'lık düğme, 3 pay (iOS)
    val knob by animateDpAsState(if (on) (52 - 26 - 3).dp else 3.dp, spec, label = "anahtar")
    val track by animateColorAsState(
        if (on) PaletteColor.violet600.color else ThemeColor.fillStronger.color, tween(180, easing = EaseOut), label = "anahtar",
    )
    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = RowMetrics.minHeight.dp)
            .plainClick(role = Role.Switch, onClick = onClick)
            .semantics(mergeDescendants = true) {
                toggleableState = ToggleableState(on)
                stateDescription = if (on) "Açık" else "Kapalı"
            }
            .padding(vertical = Space.s2.dp, horizontal = Space.s3_5.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowTitle(title, sub, Modifier.weight(1f))
        // ölçekten değil: anahtar 52×32 (iOS)
        Box(Modifier.size(width = 52.dp, height = 32.dp).background(track, CircleShape)) {
            // ölçekten değil: düğme 26, pay 3 (iOS)
            Box(Modifier.offset(x = knob, y = 3.dp).size(26.dp).background(PaletteColor.white.color, CircleShape))
        }
    }
}

/** Mor, büyük harfli grup adı ve altında kart; satırlar arasına `SettingsDivider` konur */
@Composable
fun SettingsGroup(title: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(top = Space.s5.dp), verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
        SectionLabel(title)
        AppCard(padding = 0.0) { Column { content() } }
    }
}

/** Grup adı: mor, büyük harf, harf aralıklı ("SIK SORULANLAR") */
@Composable
fun SectionLabel(title: String, modifier: Modifier = Modifier) {
    Text(
        title.uppercase(java.util.Locale.forLanguageTag("tr")),
        modifier.padding(horizontal = Space.s1.dp).semantics { heading() },
        style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(0.08),
        color = ThemeColor.violetText.color,
    )
}

/** Başka ekran açan satır ("Gizlilik ›") */
@Composable
fun LinkRow(title: String, sub: String? = null, value: String? = null, onClick: () -> Unit) {
    ValueRowLabel(
        title, sub, value,
        Modifier.plainClick(onClick = onClick).clearAndSetSemantics {
            contentDescription = title
            if (value != null) stateDescription = value
            role = Role.Button
            onClick { onClick(); true }
        },
    )
}

/**
 * Seçim penceresi açan satır ("Günlük hedef  10 soru ›"): alt sayfada seçenek kartları; seçilince ayar hemen değişir ve
 * pencere kapanır. `autoOpen` true ise ekran açılınca pencere kendiliğinden açılır ve `onAutoOpened` çağrılır (Ana
 * sayfadaki seviye kartı; kullanici-testi-revize-2.md §3).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T> ChoiceRow(
    title: String,
    value: T,
    options: List<Triple<T, String, String?>>,
    sub: String? = null,
    autoOpen: Boolean = false,
    onAutoOpened: () -> Unit = {},
    onChange: (T) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val current = options.firstOrNull { it.first == value }?.second ?: ""
    androidx.compose.runtime.LaunchedEffect(autoOpen) {
        if (!autoOpen) return@LaunchedEffect
        // Gezinme geçişi bitince açılır; istek her durumda tüketilir
        kotlinx.coroutines.delay(450)
        open = true
        onAutoOpened()
    }
    ValueRowLabel(
        title, sub, current,
        Modifier.plainClick { open = true }.clearAndSetSemantics {
            contentDescription = title
            stateDescription = current
            role = Role.Button
            onClick { open = true; true }
        },
    )
    if (open) {
        val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { open = false }, sheetState = sheet, containerColor = ThemeColor.bg.color) {
            Column(
                Modifier.fillMaxWidth().padding(start = Space.s4.dp, end = Space.s4.dp, bottom = Space.s4.dp),
                verticalArrangement = Arrangement.spacedBy(Space.s2.dp),
            ) {
                Text(
                    title, Modifier.padding(bottom = Space.s1.dp).semantics { heading() },
                    style = AppText.ui(FontSize.lg, FontWeight.bold), color = ThemeColor.text.color,
                )
                for ((v, label, s) in options) {
                    val on = v == value
                    val shape = rounded(Radius.md)
                    Row(
                        Modifier.fillMaxWidth()
                            .plainClick {
                                open = false
                                if (v != value) onChange(v)
                            }
                            .semantics(mergeDescendants = true) { selected = on }
                            .background(ThemeColor.fill.color, shape)
                            .border(if (on) Hairline * 2 else Hairline, if (on) PaletteColor.violet600.color else ThemeColor.border.color, shape)
                            .padding(vertical = Space.s3.dp, horizontal = Space.s3_5.dp),
                        horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color)
                        if (s != null) Text(s, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
                        Spacer(Modifier.weight(1f))
                        if (on) Text("✓", style = AppText.ui(FontSize.md, FontWeight.heavy), color = ThemeColor.violetText.color)
                    }
                }
            }
        }
    }
}
