// Öğren sekmesi (iOS Screens/StudyScreen.swift; eski adı Çalışma): konu arama, "Kaldığın yer" kartı ve bölüm bölüm ders
// listesi; bir derse dokununca LessonScreen açılır. Aynı dosyada tek ders ekranı (alt yazı ve dersin içeriği). Ders listesi
// ve arama kuralı core Lessons'ta; derslerin kendisi screens/lessons/ altında.
package com.solvato.app.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.observedModel
import com.solvato.app.screens.lessons.AccidentalMemoView
import com.solvato.app.screens.lessons.ChordBuildLesson
import com.solvato.app.screens.lessons.ChordCardsLesson
import com.solvato.app.screens.lessons.CircleOfFifthsLesson
import com.solvato.app.screens.lessons.CityRhythmLesson
import com.solvato.app.screens.lessons.DottedCard
import com.solvato.app.screens.lessons.MnemonicsLesson
import com.solvato.app.screens.lessons.RestsCard
import com.solvato.app.screens.lessons.RhythmValuesLesson
import com.solvato.app.screens.lessons.StaffStudyLesson
import com.solvato.app.screens.lessons.TermsLesson
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Icon
import com.solvato.app.ui.labeledClick
import com.solvato.app.ui.panel
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rememberMemoryScroll
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.Clef
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.Lesson
import com.solvato.core.Lessons
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.Terms
import com.solvato.core.ThemeColor
import com.solvato.core.Tracking
import java.util.Locale

@Composable
fun StudyScreen(model: AppModel) {
    observedModel()
    var query by remember { mutableStateOf("") }
    // Ekran açıldığındaki son ders (web useState(readLast))
    var last by remember { mutableStateOf(model.lastLesson) }
    // Sekmeye her gelişte web'deki gibi baştan: arama boş, "Kaldığın yer" son açılan ders
    LaunchedEffect(model.nav.rootTab) {
        if (model.nav.rootTab == AppView.study) {
            query = ""
            last = model.lastLesson
        }
    }
    val groups = Lessons.groups(query)
    val searching = Lessons.norm(query.trim()).isNotEmpty()
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberMemoryScroll(model, AppView.study))
            .padding(start = Space.s4.dp, end = Space.s4.dp, top = Space.s2.dp, bottom = Space.s8.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s5.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
            Text(
                "Bir konu seç; notaları, ritmi ve akorları adım adım öğren.",
                style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color,
            )
            SearchField(query) { query = it }
        }
        val l = last
        if (l != null && !searching) LastCard(l) { model.openLesson(l.id) }
        for (g in groups) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                Text(
                    g.section.rawValue.uppercase(Locale.forLanguageTag("tr")),
                    Modifier.padding(horizontal = Space.s0_5.dp),
                    style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(Tracking.label), color = ThemeColor.textSubtle.color,
                )
                Column(Modifier.fillMaxWidth().panel(ThemeColor.fill.color, radius = Radius.lg)) {
                    g.items.forEachIndexed { i, lesson -> LessonRow(lesson, first = i == 0) { model.openLesson(lesson.id) } }
                }
            }
        }
        if (groups.isEmpty()) {
            Text(
                Lessons.emptyText(query), Modifier.fillMaxWidth().padding(Space.s6.dp),
                style = AppText.ui(FontSize.md), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    Row(
        Modifier.fillMaxWidth()
            // ölçekten değil: arama kutusu 46 (iOS)
            .height(46.dp)
            .panel(ThemeColor.fill.color)
            .padding(start = Space.s3.dp, end = Space.s2.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(IconName.search, ThemeColor.textMuted.color, size = 18.0)
        val style = AppText.ui(FontSize.md).copy(color = ThemeColor.text.color)
        BasicTextField(
            query, onChange,
            Modifier.weight(1f).semantics { contentDescription = "Konu ara" },
            textStyle = style,
            singleLine = true,
            cursorBrush = SolidColor(PaletteColor.violet500.color),
            keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (query.isEmpty()) Text("Konu ara: legato, Fa anahtarı…", style = style.copy(color = ThemeColor.textFaint.color), maxLines = 1)
                    inner()
                }
            },
        )
        if (query.isNotEmpty()) {
            Box(
                // ölçekten değil: temizle düğmesi 36 (iOS)
                Modifier.size(36.dp).labeledClick("Aramayı temizle") { onChange("") },
                contentAlignment = Alignment.Center,
            ) { Icon(IconName.x, ThemeColor.textMuted.color, size = 16.0) }
        }
    }
}

@Composable
private fun LastCard(l: Lesson, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .panel(PaletteColor.violet500.opacity(0.12), PaletteColor.violet500.opacity(0.3), Radius.lg)
            .plainClick(onClick = onClick)
            .padding(vertical = Space.s3.dp, horizontal = Space.s4.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            // ölçekten değil: ikon kutusu 40 (iOS)
            Modifier.size(40.dp).panel(l.color.opacity(0.16), null),
            contentAlignment = Alignment.Center,
        ) { Icon(l.icon, l.color.color, size = 20.0) }
        Column(Modifier.weight(1f)) {
            Text(
                "KALDIĞIN YER",
                style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(Tracking.label).lineHeight(1.5), color = ThemeColor.violetText.color,
            )
            Text(l.title, style = AppText.ui(FontSize.md, FontWeight.bold).lineHeight(1.5), color = ThemeColor.text.color)
        }
        Text("›", Modifier.clearAndSetSemantics {}, style = AppText.ui(FontSize.xl), color = ThemeColor.violetText.color)
    }
}

@Composable
private fun LessonRow(l: Lesson, first: Boolean, onClick: () -> Unit) {
    val border = ThemeColor.border.color
    Row(
        Modifier.fillMaxWidth()
            .drawBehind {
                if (!first) drawLine(border, Offset(0f, Hairline.toPx() / 2), Offset(size.width, Hairline.toPx() / 2), Hairline.toPx())
            }
            .plainClick(onClick = onClick)
            .padding(vertical = Space.s3.dp, horizontal = Space.s4.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            // ölçekten değil: ikon kutusu 36 (iOS)
            Modifier.size(36.dp).panel(l.color.opacity(0.14), null),
            contentAlignment = Alignment.Center,
        ) { Icon(l.icon, l.color.color, size = 18.0) }
        Column(Modifier.weight(1f)) {
            Text(l.title, style = AppText.ui(FontSize.md, FontWeight.semibold).lineHeight(1.5), color = ThemeColor.text.color)
            Text(
                l.sub, style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text("›", Modifier.clearAndSetSemantics {}, style = AppText.ui(FontSize.lg), color = ThemeColor.textFaint.color)
    }
}

/** Tek bir ders: alt yazı ve dersin içeriği; dersin adı üst çubukta (AppRoot) */
@Composable
fun LessonScreen(model: AppModel) {
    observedModel()
    val lesson = Lessons.byId(model.lessonId)
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberMemoryScroll(model, AppView.lesson))
            .padding(start = Space.s4.dp, end = Space.s4.dp, top = Space.s2.dp, bottom = Space.s8.dp),
    ) {
        if (lesson != null) {
            Text(
                lesson.sub, Modifier.padding(start = Space.s0_5.dp, end = Space.s0_5.dp, bottom = Space.s4.dp),
                style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color,
            )
            LessonContent(model, lesson, model.settings.effectiveChordLevel)
        }
    }
}

/** Dersin içeriği (web lessons.tsx `render`); majör/minör formül listesi öğrencinin akor seviyesine göre uzar */
@Composable
private fun LessonContent(model: AppModel, lesson: Lesson, chordLevel: Int) {
    when (lesson.id) {
        "notes-treble" -> StaffStudyLesson(Clef.treble, accidentals = false)
        "notes-bass" -> StaffStudyLesson(Clef.bass, accidentals = false)
        "mnemonic-treble" -> MnemonicsLesson(Clef.treble)
        "mnemonic-bass" -> MnemonicsLesson(Clef.bass)
        "accidentals" -> Column(verticalArrangement = Arrangement.spacedBy(Space.s4.dp)) {
            StaffStudyLesson(Clef.treble, accidentals = true)
            AccidentalMemoView()
        }
        "rhythm-values" -> RhythmValuesLesson()
        "rhythm-rests" -> RestsCard()
        "rhythm-dotted" -> DottedCard()
        "rhythm-cities" -> CityRhythmLesson(model)
        "chords-build" -> ChordBuildLesson(chordLevel)
        "chords-1", "chords-2", "chords-3", "chords-4" -> ChordCardsLesson(lesson.id.last().digitToInt())
        "chords-fifths" -> CircleOfFifthsLesson()
        else -> Terms.groups.firstOrNull { "terms-${it.group}" == lesson.id }?.let { TermsLesson(it) }
    }
}
