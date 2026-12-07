// Profil sekmesi (iOS Screens/ProfileScreen.swift; gezinme.md R5, R14, R20): ad ve profil resmi (hep mor, baş harf),
// ünvan ve "…'den beri", öğretmen kodu kartı, ünvan kartı (liste), haftalık raporu gönderme düğmesi. Ayarlar yalnız
// büyük başlığın sağındaki dişliden (AppRoot). Yazılar core ProfileText'te.
package com.solvato.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.opacity
import com.solvato.app.observedModel
import com.solvato.app.ui.AppShareButton
import com.solvato.app.ui.Avatar
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Icon
import com.solvato.app.ui.ToastModel
import com.solvato.app.ui.ToastView
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rememberMemoryScroll
import com.solvato.app.ui.rounded
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.PaletteColor
import com.solvato.core.ProfileText
import com.solvato.core.Radius
import com.solvato.core.Ranks
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Touch
import com.solvato.core.WeeklyReport

@Composable
fun ProfileScreen(model: AppModel) {
    observedModel()
    val stats = model.stats
    val s = model.settings
    val rank = Ranks.from(stats.totalPoints)
    val toast = remember { ToastModel() }
    var name by remember { mutableStateOf(s.name) }
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberMemoryScroll(model, AppView.profile))
                .padding(start = Space.s4.dp, end = Space.s4.dp, top = Space.s2.dp, bottom = Space.s8.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
        ) {
            val shape = rounded(Radius.lg)
            Column(
                Modifier.fillMaxWidth()
                    .background(ThemeColor.fill.color, shape)
                    .border(Hairline, ThemeColor.border.color, shape)
                    .padding(Space.s5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
            ) {
                // ölçekten değil: profil resmi 80 (web)
                Avatar(name, 80.0)
                NameField(name) { v ->
                    name = v.take(24)
                    model.editSettings { it.name = name.trim() }
                }
                Text(
                    ProfileText.subtitle(rank.label, s.joinedAt, model.now.clock),
                    style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
                )
            }
            TeacherCodeCard(model) { toast.show("Öğretmen kodu kaldırıldı") }
            RankCardView(stats.totalPoints, detailed = true)
            AppShareButton(
                "Haftalık raporu öğretmenine gönder", WeeklyReport(stats, s, model.now).text, block = true,
                icon = { Icon(IconName.share, com.solvato.core.Brand.onPrimary.color, size = 18.0) },
            )
        }
        ToastView(toast)
    }
}

/** Ad kutusu: ortalı, kesik çizgili çerçeve (web) */
@Composable
private fun NameField(name: String, onChange: (String) -> Unit) {
    val border = ThemeColor.borderStrong.color
    val style = AppText.ui(FontSize.lg, FontWeight.heavy).copy(color = ThemeColor.text.color, textAlign = TextAlign.Center)
    BasicTextField(
        name, onChange,
        Modifier
            // ölçekten değil: kutu en çok 260 (web)
            .widthIn(max = 260.dp)
            .fillMaxWidth()
            .semantics { contentDescription = "İsim" }
            .drawBehind {
                val r = Radius.md.dp.toPx()
                // ölçekten değil: kesik çizgi 4/3 (web)
                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                val w = Hairline.toPx()
                drawRoundRect(
                    border, topLeft = androidx.compose.ui.geometry.Offset(w / 2, w / 2),
                    size = androidx.compose.ui.geometry.Size(size.width - w, size.height - w),
                    cornerRadius = CornerRadius(r), style = Stroke(w, pathEffect = dash),
                )
            },
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(PaletteColor.violet500.color),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        decorationBox = { inner ->
            Box(Modifier.padding(vertical = Space.s2.dp, horizontal = Space.s3.dp), contentAlignment = Alignment.Center) {
                if (name.isEmpty()) Text("İsmin", style = style.copy(color = ThemeColor.textFaint.color))
                inner()
            }
        },
    )
}

/**
 * Öğretmen kodu kartı: dokununca öğretmen kodu ekranı. Kod uygulanmışsa kod, açıklama ve iki düğme ("Diğer konuları da
 * göster", "Kodu kaldır"); değilse başlık tanıtımdaki seçime göre, gerekirse mor çerçeveyle öne çıkar.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeacherCodeCard(model: AppModel, onRemoved: () -> Unit) {
    val s = model.settings
    val card = ProfileText.teacherCard(s)
    val shape = rounded(Radius.lg)
    Column(
        Modifier.fillMaxWidth()
            .background(if (card.highlight) PaletteColor.violet500.opacity(0.08) else ThemeColor.fill.color, shape)
            .border(Hairline, if (card.highlight) PaletteColor.violet500.color else ThemeColor.border.color, shape)
            .padding(Space.s4.dp),
    ) {
        Row(
            Modifier.fillMaxWidth()
                .plainClick { model.go(AppView.teacher) }
                .clearAndSetSemantics {
                    contentDescription = "${card.title}, ${card.sub}"
                    role = Role.Button
                    onClick { model.go(AppView.teacher); true }
                },
            horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                // ölçekten değil: ikon kutusu 36 (web)
                Modifier.size(36.dp).background(ThemeColor.fillStrong.color, rounded(Radius.md)),
                contentAlignment = Alignment.Center,
            ) { Icon(IconName.users, ThemeColor.violetText.color, size = 18.0) }
            Column(Modifier.weight(1f)) {
                Text(card.title, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
                Text(card.sub, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
            }
            Text("›", style = AppText.ui(FontSize.md), color = ThemeColor.textMuted.color)
        }
        if (card.applied) {
            Column(Modifier.padding(top = Space.s3.dp), verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                Text(ProfileText.teacherNote, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                    RowButton(
                        ProfileText.showRestLabel(s.showRestTopics), ThemeColor.text,
                        if (s.showRestTopics) ThemeColor.fillStronger else ThemeColor.fillStrong, selected = s.showRestTopics,
                    ) { model.editSettings { it.showRestTopics = !it.showRestTopics } }
                    RowButton("Kodu kaldır", ThemeColor.redText, ThemeColor.fillStrong) {
                        model.editSettings { it.removeTeacherCode() }
                        onRemoved()
                    }
                }
            }
        }
    }
}

@Composable
private fun RowButton(title: String, color: ThemeColor, fill: ThemeColor, selected: Boolean = false, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = Touch.min.dp)
            .plainClick(onClick = onClick)
            .then(if (selected) Modifier.semantics { this.selected = true } else Modifier)
            .background(fill.color, rounded(Radius.md))
            .padding(vertical = Space.s2.dp, horizontal = Space.s3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = AppText.ui(FontSize.sm, FontWeight.semibold), color = color.color)
    }
}
