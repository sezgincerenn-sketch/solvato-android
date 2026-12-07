// İlerleme sekmesi (iOS Screens/ProgressScreen.swift): dönem kartı (içinde Bu hafta / Bu ay / Tümü seçici; doğruluk,
// süre, tur, soru) · Serin (bu haftanın günleri) · Konular (hep tüm zamanlar) · Zorlandığın notalar · Son turlar.
// Seçici yalnız kendi kartını değiştirir. Telefonda tek sütun, tablette iki bağımsız sütun. Haftalık rapor büyük
// başlığın sağındaki paylaş simgesinden gönderilir (AppRoot). Yazılar ve kurallar core ProgressContent'te.
package com.solvato.app.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.barColors
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.opacity
import com.solvato.app.notation.MusicalStaffView
import com.solvato.app.observedModel
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Icon
import com.solvato.app.ui.PlayPath
import com.solvato.app.ui.ScoreRing
import com.solvato.app.ui.SegmentTrack
import com.solvato.app.ui.StatTile
import com.solvato.app.ui.Stars
import com.solvato.app.ui.SvgShape
import com.solvato.app.ui.isTablet
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rememberMemoryScroll
import com.solvato.app.ui.rounded
import com.solvato.core.AccuracyPeriod
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.BoxShadow
import com.solvato.core.Brand
import com.solvato.core.BrandGradient
import com.solvato.core.Clef
import com.solvato.core.FilterCategory
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.PaletteColor
import com.solvato.core.ProgressContent
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Touch
import com.solvato.core.WeakNote

@Composable
fun ProgressScreen(model: AppModel) {
    observedModel()
    val c = ProgressContent(model.stats, model.settings, model.now)
    var period by remember { mutableStateOf<AccuracyPeriod?>(null) }
    var allRounds by remember { mutableStateOf(false) }
    // Sekmeye her gelişte baştan: dönem ve tur listesi varsayılanında
    LaunchedEffect(model.nav.rootTab) {
        if (model.nav.rootTab == AppView.dashboard) {
            period = null
            allRounds = false
        }
    }
    val pad = Modifier.padding(start = Space.s4.dp, end = Space.s4.dp, top = Space.s2.dp, bottom = Space.s7.dp)
    Column(Modifier.fillMaxSize().verticalScroll(rememberMemoryScroll(model, AppView.dashboard))) {
        when {
            !c.hasAnswers -> Box(Modifier.padding(horizontal = Space.s4.dp).padding(top = Space.s2.dp)) {
                EmptyProgress { model.go(AppView.home) }
            }
            isTablet() -> Row(pad, horizontalArrangement = Arrangement.spacedBy(Space.s4.dp), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s4.dp)) {
                    Summary(c, period) { period = it }
                    Weak(model, c)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s4.dp)) {
                    WeekCard(c)
                    Topics(model, c)
                    Rounds(model, c, allRounds) { allRounds = !allRounds }
                }
            }
            else -> Column(pad, verticalArrangement = Arrangement.spacedBy(Space.s4.dp)) {
                Summary(c, period) { period = it }
                WeekCard(c)
                Topics(model, c)
                Weak(model, c)
                Rounds(model, c, allRounds) { allRounds = !allRounds }
            }
        }
    }
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    val shape = rounded(Radius.lg)
    Column(
        Modifier.fillMaxWidth()
            .background(ThemeColor.surface.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .padding(Space.s4.dp),
        content = content,
    )
}

@Composable
private fun CardTitle(s: String) = Text(s, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)

// MARK: Dönem

/** Doğruluk halkası ve Süre · Tur · Soru kutuları, seçilen döneme göre */
@Composable
private fun Summary(c: ProgressContent, period: AccuracyPeriod?, onPeriod: (AccuracyPeriod) -> Unit) {
    val p = period ?: c.defaultPeriod
    val a = c.accuracy(p)
    Card {
        Box(Modifier.padding(bottom = Space.s4.dp)) { SegmentTrack(p, AccuracyPeriod.entries.map { it to it.label }, onPeriod) }
        val pct = a.pct
        if (pct == null) {
            Box(Modifier.padding(bottom = Space.s1_5.dp)) { CardTitle("Doğruluk") }
            Text(a.empty, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s4.dp), verticalAlignment = Alignment.CenterVertically) {
                // ölçekten değil: halka 88 (iOS)
                ScoreRing(a.correct, a.total, size = 88.0, label = "%$pct", color = PaletteColor.violet500)
                Column(verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
                    CardTitle("Doğruluk")
                    Text(a.summary, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
                    a.delta?.let { Text(it, style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.greenText.color) }
                    a.lowNote?.let { Text(it, style = AppText.ui(FontSize.sm), color = ThemeColor.textSubtle.color) }
                }
            }
        }
        Row(
            Modifier.padding(top = Space.s3_5.dp).height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(Space.s2.dp),
        ) {
            for (t in c.totals(p)) StatTile(t.value, t.label, Modifier.weight(1f))
        }
    }
}

// MARK: Konular

@Composable
private fun Topics(model: AppModel, c: ProgressContent) {
    Card {
        CardTitle("Konular")
        c.topics.forEachIndexed { i, t ->
            val open = {
                if (t.key == "chords") model.go(AppView.chordquiz) else model.startQuiz(FilterCategory.from(t.key) ?: FilterCategory.all)
            }
            val border = ThemeColor.border.color
            Row(
                Modifier.fillMaxWidth()
                    .heightIn(min = Touch.min.dp)
                    // İlk satırın üstünde çizgi yok, sonrakiler arasında var
                    .drawBehind { if (i > 0) drawRect(border, size = Size(size.width, Hairline.toPx())) }
                    .plainClick(onClick = open)
                    .clearAndSetSemantics {
                        contentDescription = t.accessibility
                        role = Role.Button
                        onClick { open(); true }
                    }
                    .padding(vertical = Space.s1_5.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(t.label, style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.text.color)
                    t.note?.let { Text(it, style = AppText.ui(FontSize.xs), color = ThemeColor.textMuted.color) }
                }
                // ölçekten değil: çubuk 64×6 (iOS)
                Box(Modifier.size(width = 64.dp, height = 6.dp).clip(CircleShape).background(ThemeColor.fill.color)) {
                    val p = t.pct
                    if (p != null) {
                        Box(
                            // ölçekten değil: iOS çizim ölçüsü
                            Modifier.fillMaxWidth(p / 100f).height(6.dp).clip(CircleShape)
                                .background(Brush.horizontalGradient(t.color.barColors)),
                        )
                    }
                }
                Text(
                    t.pct?.let { "%$it" } ?: "—",
                    // ölçekten değil: yüzde sütunu 40 (iOS)
                    Modifier.width(40.dp),
                    style = AppText.mono(FontSize.sm, FontWeight.bold),
                    color = if (t.pct == null) ThemeColor.textFaint.color else t.color.text.color,
                    maxLines = 1, softWrap = false, textAlign = TextAlign.End,
                )
                StudyPill()
            }
        }
    }
}

/** Konu satırının sağındaki küçük mor hap "Çalış ▶" (satırın tamamı basılır) */
@Composable
private fun StudyPill() {
    Row(
        Modifier.background(PaletteColor.violet500.opacity(0.16), CircleShape)
            .padding(vertical = Space.s1.dp, horizontal = Space.s2_5.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s1.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Çalış", style = AppText.ui(FontSize.xs, FontWeight.bold), color = ThemeColor.violetTextSoft.color, maxLines = 1, softWrap = false)
        // ölçekten değil: oynat simgesi 9 (iOS)
        SvgShape(PlayPath, Modifier.size(9.dp), fill = ThemeColor.violetTextSoft.color)
    }
}

// MARK: Zorlandığın notalar

@Composable
private fun Weak(model: AppModel, c: ProgressContent) {
    if (c.weak.isEmpty()) return
    Card {
        CardTitle("Zorlandığın notalar")
        Column(
            Modifier.padding(top = Space.s2_5.dp, bottom = Space.s3_5.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s2.dp),
        ) {
            for (row in c.weak.chunked(3)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                    for (n in row) WeakTile(n, Modifier.weight(1f))
                    repeat(3 - row.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
        AppButton("Bu notaları çalış", block = true) { model.startWeakPractice(c.weak.map { it.key }) }
    }
}

@Composable
private fun WeakTile(n: WeakNote, modifier: Modifier) {
    val shape = rounded(Radius.md)
    Column(
        modifier
            .background(ThemeColor.fill.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .clearAndSetSemantics { contentDescription = "${if (n.clef == Clef.treble) "Sol" else "Fa"} anahtarında ${n.note}, yüzde ${n.pct}" }
            .padding(top = Space.s1_5.dp, start = Space.s2.dp, end = Space.s2.dp, bottom = Space.s2.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
    ) {
        MusicalStaffView(n.clef, n.noteY, ledgerLines = n.ledgerLines, accidental = n.accidental, maxHeight = 72.0)
        Text(
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, color = ThemeColor.text.color)) { append(n.note) }
                append(" %${n.pct}")
            },
            style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color,
        )
    }
}

// MARK: Son turlar

@Composable
private fun Rounds(model: AppModel, c: ProgressContent, all: Boolean, onToggle: () -> Unit) {
    if (c.rounds.isEmpty()) return
    Card {
        Row(Modifier.fillMaxWidth().padding(bottom = Space.s1.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) { CardTitle("Son turlar") }
            if (c.rounds.size > 3) {
                Text(
                    if (all) "Daha az" else "Tümünü göster",
                    Modifier.plainClick(onClick = onToggle).padding(Space.s1_5.dp),
                    style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.violetText.color,
                )
            }
        }
        c.rounds.take(if (all) 30 else 3).forEachIndexed { i, r ->
            // Satıra dokununca aynı konudan yeni tur (R17)
            RoundRow(i, r) { replay(model, r.replay, c.weak) }
        }
    }
}

private fun replay(model: AppModel, r: ProgressContent.RoundReplay, weak: List<WeakNote>) {
    when (r) {
        is ProgressContent.RoundReplay.Quiz -> model.startQuiz(r.category)
        ProgressContent.RoundReplay.Chords -> model.go(AppView.chordquiz)
        ProgressContent.RoundReplay.RhythmTap -> model.go(AppView.rhythmtap)
        ProgressContent.RoundReplay.Games -> model.go(AppView.games)
        ProgressContent.RoundReplay.Weak -> if (weak.isEmpty()) model.startQuiz(FilterCategory.all) else model.startWeakPractice(weak.map { it.key })
    }
}

@Composable
private fun RoundRow(i: Int, r: ProgressContent.Round, onClick: () -> Unit) {
    val border = ThemeColor.border.color
    Row(
        Modifier.fillMaxWidth()
            .drawBehind { if (i > 0) drawRect(border, size = Size(size.width, Hairline.toPx())) }
            .plainClick(label = "Aynı konudan yeni tur", onClick = onClick)
            .padding(vertical = Space.s2.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Stars(r.stars, size = 11.0)
        Column(Modifier.weight(1f)) {
            Text(r.label, style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.text.color)
            Text(r.`when`, style = AppText.ui(FontSize.xs), color = ThemeColor.textSubtle.color)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(r.score, style = AppText.mono(FontSize.sm, FontWeight.bold), color = ThemeColor.text.color)
            r.time?.let { Text(it, style = AppText.mono(FontSize.xs), color = ThemeColor.textSubtle.color) }
        }
        Text("›", Modifier.clearAndSetSemantics { }, style = AppText.ui(FontSize.lg), color = ThemeColor.textFaint.color)
    }
}

// MARK: Serin

/** Bu hafta: seri ve bugünkü dürtme, 7 günlük şerit, özet */
@Composable
private fun WeekCard(c: ProgressContent) {
    val shape = rounded(Radius.lg)
    Column(
        Modifier.fillMaxWidth()
            .background(ThemeColor.fill.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .padding(Space.s4.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            // Başlık "Serin": üstteki dönem seçicinin "Bu hafta"sıyla karışmasın (Ceren, 3 Aralık)
            Text("Serin", Modifier.weight(1f), style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
            Text(c.report.range, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s3.dp), verticalAlignment = Alignment.CenterVertically) {
            val on = c.report.streak > 0
            Box(
                // ölçekten değil: ikon kutusu 40 (iOS)
                Modifier.size(40.dp).background(PaletteColor.orange500.opacity(if (on) 0.16 else 0.08), rounded(Radius.md)),
                contentAlignment = Alignment.Center,
            ) { Icon(IconName.flame, ThemeColor.orangeText.color, size = 22.0, fill = on) }
            Column {
                Text(c.streakTitle, style = AppText.ui(FontSize.lg, FontWeight.heavy), color = ThemeColor.text.color)
                Text(c.streakNudge, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
            }
        }
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = c.weekLabel },
            horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
        ) {
            for (d in c.weekDays) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s1.dp)) {
                    DayDot(d)
                    Text(
                        d.label, style = AppText.ui(FontSize.xs, if (d.isToday) FontWeight.bold else FontWeight.regular),
                        color = (if (d.isToday) ThemeColor.text else ThemeColor.textSubtle).color, maxLines = 1, softWrap = false,
                    )
                }
            }
        }
        Text(c.weekSummary, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
    }
}

@Composable
private fun DayDot(d: ProgressContent.WeekDay) {
    val green = PaletteColor.green500.color
    val fillStrong = ThemeColor.fillStrong.color
    val border = ThemeColor.border.color
    Box(
        // ölçekten değil: gün noktası 30 (iOS)
        Modifier.size(30.dp).alpha(if (d.future) 0.5f else 1f).drawBehind {
            val r = size.minDimension / 2
            fun ring(color: androidx.compose.ui.graphics.Color, w: Float, dash: Boolean) = drawCircle(
                color, r - w / 2,
                // ölçekten değil: iOS çizim ölçüsü
                style = Stroke(w, pathEffect = if (dash) PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx())) else null),
            )
            when {
                d.goalMet -> drawCircle(green)
                d.worked -> {
                    drawCircle(PaletteColor.green500.opacity(0.15))
                    // ölçekten değil: iOS çizim ölçüsü
                    ring(green, 2.dp.toPx(), false)
                }
                d.isToday -> {
                    drawCircle(fillStrong)
                    // ölçekten değil: iOS çizim ölçüsü
                    ring(green, 2.dp.toPx(), true)
                }
                else -> {
                    drawCircle(fillStrong)
                    ring(border, Hairline.toPx(), d.future)
                }
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        if (d.goalMet) Icon(IconName.check, PaletteColor.white.color, size = 16.0, strokeWidth = 3.0)
    }
}

// MARK: Boş

/** Hiç tur yokken: çizim, "İstatistiklerin burada görünecek", "İlk tura başla" */
@Composable
private fun EmptyProgress(onStart: () -> Unit) {
    val line = ThemeColor.textDisabled.color
    val v = ThemeColor.violetText.color
    Column(Modifier.fillMaxWidth().padding(Space.s7.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        // ölçekten değil: çizim 168×120 (web svg)
        Canvas(Modifier.size(width = 168.dp, height = 120.dp).clearAndSetSemantics { }) {
            val s = size.width / 168
            for (y in listOf(30f, 42f, 54f, 66f, 78f)) drawLine(line, Offset(8 * s, y * s), Offset(160 * s, y * s), 1.4f * s, StrokeCap.Round)
            for ((x, y, h) in listOf(Triple(26f, 62f, 34f), Triple(58f, 44f, 52f), Triple(90f, 28f, 68f))) {
                drawRoundRect(
                    v, Offset(x * s, y * s), Size(20 * s, h * s), CornerRadius(5 * s),
                    style = Stroke(2 * s, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5 * s, 4 * s))),
                )
            }
            rotate(-20f, Offset(132 * s, 66 * s)) { drawOval(v, Offset((132 - 9) * s, (66 - 6.4f) * s), Size(18 * s, 12.8f * s)) }
            val stem = Path().apply {
                moveTo(140 * s, 64 * s)
                lineTo(140 * s, 28 * s)
                cubicTo(150 * s, 32 * s, 152 * s, 40 * s, 148 * s, 46 * s)
            }
            drawPath(stem, v, style = Stroke(2.4f * s, cap = StrokeCap.Round))
        }
        Text(
            "İstatistiklerin burada görünecek", Modifier.padding(top = Space.s4.dp, bottom = Space.s2.dp),
            style = AppText.ui(FontSize.xl, FontWeight.heavy), color = ThemeColor.text.color, textAlign = TextAlign.Center,
        )
        Text(
            "İlk turunu çöz; doğruluğun, serin ve zorlandığın notalar burada görünsün.",
            // ölçekten değil: metin en çok 280 (iOS)
            Modifier.widthIn(max = 280.dp).padding(bottom = Space.s5.dp),
            style = AppText.ui(FontSize.md), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
        )
        val shape = rounded(Radius.lg)
        Text(
            "İlk tura başla",
            Modifier.plainClick(onClick = onStart)
                .boxShadow(BoxShadow(4.0, 20.0, PaletteColor.violet600.rgba.opacity(0.45)), shape)
                .cssGradient(BrandGradient.primaryFlat, shape)
                .padding(vertical = Space.s3_5.dp, horizontal = Space.s7.dp),
            style = AppText.ui(FontSize.md, FontWeight.bold), color = Brand.onPrimary.color,
        )
    }
}
