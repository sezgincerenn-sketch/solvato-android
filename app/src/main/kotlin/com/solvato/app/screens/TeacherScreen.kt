// Öğretmen kodu (iOS Screens/TeacherScreen.swift; Profil › öğretmen kodu kartı): 1) öğrenci öğretmeninin gönderdiği kodu
// girer, ayarlar kurulur; 2) öğretmen öğrencisi için seçim yapar, kodu paylaşım penceresiyle gönderir. Tanıtımdaki seçime
// göre yalnız biri ya da ikisi görünür; alttaki bağlantı diğer bölüme geçer ve seçimi kalıcı değiştirir (tanitim.md R35).
// Kurallar core TeacherSection / TeacherFlow / TeacherCode'da.
package com.solvato.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.observedModel
import com.solvato.app.ui.AppCard
import com.solvato.app.ui.AppShareButton
import com.solvato.app.ui.Chip
import com.solvato.app.ui.CodeField
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Segmented
import com.solvato.app.ui.SegmentedSize
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rememberMemoryScroll
import com.solvato.app.ui.rounded
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.ClefChoice
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.QuestionLevel
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.TeacherCode
import com.solvato.core.TeacherFlow
import com.solvato.core.TeacherSection
import com.solvato.core.TeacherSetup
import com.solvato.core.ThemeColor
import kotlinx.coroutines.launch

@Composable
fun TeacherScreen(model: AppModel) {
    observedModel()
    val section = TeacherSection.of(model.settings.teacherRole)
    val scroll = rememberMemoryScroll(model, AppView.teacher)
    val scope = rememberCoroutineScope()
    var setup by remember { mutableStateOf(TeacherFlow.initialSetup(model.settings)) }
    Column(
        Modifier.fillMaxSize().verticalScroll(scroll)
            .padding(start = Space.s4.dp, end = Space.s4.dp, top = Space.s2.dp, bottom = Space.s6.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
    ) {
        Muted(section.intro)
        if (section.showsEnter) AppCard { StudentPart(model) }
        if (section.showsPrepare) AppCard { TeacherPart(setup) { setup = it } }
        section.switchLink?.let { link ->
            Text(
                link.text,
                Modifier.fillMaxWidth()
                    .plainClick {
                        // Seçim kalıcı değişir: Profil kartının başlığı ve ekranın sonraki açılışı da yeni rolde
                        model.editSettings { it.teacherRole = link.role }
                        scope.launch { scroll.animateScrollTo(0) }
                    }
                    .padding(vertical = Space.s2.dp),
                style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.violetText.color, textAlign = TextAlign.Center,
            )
        }
    }
}

/** 1) Öğrenci: kodu gir, uygula */
@Composable
private fun StudentPart(model: AppModel) {
    var code by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    var applied by remember { mutableStateOf<TeacherFlow.Applied?>(null) }
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        Title("Öğretmeninden kod mu geldi?")
        val a = applied
        if (a != null) {
            Muted("Ayarların güncellendi (${a.code})", color = ThemeColor.greenText, weight = FontWeight.semibold)
            // Web <ul>: madde işareti yok, soldan 18 boşluk
            Column(Modifier.padding(start = Space.s4.dp)) {
                for (line in TeacherCode.describe(a.setup)) {
                    Text(line, style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color)
                }
            }
            Muted("İstediğin zaman Ayarlar'dan değiştirebilirsin.")
        } else {
            CodeField(
                code, { code = it }, err, { err = it }, "ABC-DEFG", "Öğretmen kodu", "Uygula",
                TeacherFlow::sanitize, TeacherFlow::pasted,
            ) {
                val s = model.settings.copy()
                val r = TeacherFlow.apply(code, s)
                if (r == null) {
                    err = TeacherFlow.invalidMessage
                } else {
                    model.settings = s
                    applied = r
                    code = ""
                }
            }
            if (model.settings.teacherCode.isNotEmpty()) Muted("Son uygulanan kod: ${model.settings.teacherCode}", size = FontSize.xs)
        }
    }
}

/** 2) Öğretmen: seçimler ve kod */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeacherPart(setup: TeacherSetup, onChange: (TeacherSetup) -> Unit) {
    val teacherCode = TeacherCode.encode(setup)
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        Title("Öğretmensen: öğrencine kod hazırla")
        Muted("Seçimlerini yap, kodu öğrencine gönder. Her öğrenciye ya da her döneme ayrı kod verebilirsin.")
        Label("Konular")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            Chip("Hepsi", selected = TeacherCode.allTopics(setup.topics)) { onChange(setup.copy(topics = emptyList())) }
            for ((key, label) in TeacherCode.topics) {
                Chip(label, selected = TeacherFlow.topicSelected(key, setup.topics)) {
                    onChange(setup.copy(topics = TeacherFlow.toggleTopic(key, setup.topics)))
                }
            }
        }
        Muted(
            "Seçilen konular öğrencinin ana sayfasında en üstte çıkar, günlük karışık tur da bunlardan gelir.", size = FontSize.xs,
        )
        Label("Anahtar")
        Segmented(setup.clef, listOf(ClefChoice.treble to "Sol", ClefChoice.bass to "Fa", ClefChoice.both to "İkisi de"), SegmentedSize.sm) {
            onChange(setup.copy(clef = it))
        }
        Label("Seviye")
        Segmented(setup.level, listOf(1, 2, 3).map { it to (QuestionLevel.labels[it] ?: "") }, SegmentedSize.sm) { onChange(setup.copy(level = it)) }
        // Anahtara göre sol ve fa listesi ayrı (ogretmen-kodu-2.md)
        if (setup.showsTrebleNotes) {
            Label("Sol anahtarı notaları")
            NotesPicker(setup.notes) { onChange(setup.copy(notes = it)) }
        }
        if (setup.showsBassNotes) {
            Label("Fa anahtarı notaları")
            NotesPicker(setup.notesBass) { onChange(setup.copy(notesBass = it)) }
        }
        Label("Günlük hedef")
        Segmented(setup.dailyGoal, TeacherCode.goals.map { it to "$it soru" }, SegmentedSize.sm) { onChange(setup.copy(dailyGoal = it)) }
        Label("Tuşlarda nota adları")
        Segmented(setup.keyLabels, listOf(false to "Gizli", true to "Görünür"), SegmentedSize.sm) { onChange(setup.copy(keyLabels = it)) }

        val fill = ThemeColor.fillStrong.color
        val border = ThemeColor.borderStrong.color
        Column(
            Modifier.padding(top = Space.s2.dp).fillMaxWidth()
                .drawBehind { dashedBox(fill, border) }
                .padding(Space.s4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.s1.dp),
        ) {
            Muted("Öğrencinin gireceği kod", size = FontSize.xs)
            Text(
                teacherCode,
                Modifier.clearAndSetSemantics { contentDescription = "Öğrencinin gireceği kod $teacherCode" },
                // iOS: harf aralığı 4 pt
                style = AppText.mono(FontSize.xxl, FontWeight.heavy).lineHeight(1.5).copy(letterSpacing = 4.sp),
                color = ThemeColor.text.color,
            )
        }
        AppShareButton("Kodu gönder", TeacherCode.shareText(teacherCode, setup), block = true)
    }
}

/** Dolgu ve kesik çizgili çerçeve (3/3) */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.dashedBox(fill: Color, border: Color) {
    val r = CornerRadius(Radius.lg.dp.toPx())
    drawRoundRect(fill, cornerRadius = r)
    val w = Hairline.toPx()
    // ölçekten değil: kesik çizgi 3/3 (iOS)
    val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
    drawRoundRect(border, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), r, Stroke(w, pathEffect = dash))
}

@Composable
private fun Title(t: String) = Text(t, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)

@Composable
private fun Label(t: String) = Text(t, style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.textSecondary.color)

@Composable
private fun Muted(
    t: String,
    size: Double = FontSize.sm,
    color: ThemeColor = ThemeColor.textMuted,
    weight: FontWeight = FontWeight.regular,
    modifier: Modifier = Modifier,
) = Text(t, modifier, style = AppText.ui(size, weight).lineHeight(1.5), color = color.color)
