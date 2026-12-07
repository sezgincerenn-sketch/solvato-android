// Öğren › Notalar dersleri (iOS Screens/Lessons/NoteLessons.swift): Sol/Fa anahtarı notaları ve Diyez-bemol (‹ › ile
// gezinme, porte, mini piyano), ezber cümleleri (renkli porte, tekerleme, aynı renkte klavye), diyez/bemol ezber kartları.
// Kurallar ve veri core NoteStudy / Mnemonics'te. Oklarla geçince, tuşlara ve "Dinle"ye dokununca notalar çalar.
package com.solvato.app.screens.lessons

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solvato.app.Sound
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.notation.DrawingView
import com.solvato.app.notation.MusicalStaffView
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Icon
import com.solvato.app.ui.Segmented
import com.solvato.app.ui.SegmentedSize
import com.solvato.app.ui.labeledClick
import com.solvato.app.ui.panel
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rounded
import com.solvato.core.Accidental
import com.solvato.core.AccidentalMemoContent
import com.solvato.core.Accidentals
import com.solvato.core.Clef
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.MnemonicCard
import com.solvato.core.Mnemonics
import com.solvato.core.NoteColors
import com.solvato.core.NoteStudy
import com.solvato.core.PaletteColor
import com.solvato.core.Piano
import com.solvato.core.RGBA
import com.solvato.core.Radius
import com.solvato.core.Sounds
import com.solvato.core.Space
import com.solvato.core.StaffStudyState
import com.solvato.core.ThemeColor

/** Ders: Sol / Fa anahtarı notaları ve Diyez-bemol (web StaffStudy) */
@Composable
fun StaffStudyLesson(clef: Clef, accidentals: Boolean) {
    var st by remember(clef, accidentals) { mutableStateOf(StaffStudyState(clef, accidentals)) }
    fun edit(f: (StaffStudyState) -> Unit) { st = st.copy().also(f) }
    // ‹ › ile geçer ve yeni notayı çalar (web go)
    fun go(d: Int) {
        edit { it.go(d) }
        Sound.note(st.playPitch.name, st.playPitch.octave)
    }
    val color = NoteColors.byName[st.note.name]
    Column(verticalArrangement = Arrangement.spacedBy(Space.s4.dp)) {
        if (st.accidentalsMode) {
            Segmented(st.acc ?: Accidental.sharp, listOf(Accidental.sharp to "♯ Diyez", Accidental.flat to "♭ Bemol"), SegmentedSize.sm) { a ->
                edit { it.setAcc(a) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp), verticalAlignment = Alignment.CenterVertically) {
            Arrow("‹", "Önceki nota") { go(-1) }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(st.counter, style = AppText.mono(FontSize.xs), color = ThemeColor.textSubtle.color)
                Text(
                    "Oklarla ya da piyanoda bir tuşa basarak gez",
                    style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
                )
            }
            Arrow("›", "Sonraki nota") { go(1) }
        }
        Column(
            Modifier.fillMaxWidth().panel(radius = Radius.lg).padding(Space.s5.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    // ölçekten değil: rozet 44 (iOS)
                    Modifier.size(44.dp).panel((color ?: PaletteColor.violet600).opacity(0x22 / 255.0), null),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(st.badge, style = AppText.uiFixed(FontSize.lg, FontWeight.heavy), color = color?.color ?: ThemeColor.violetText.color)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
                    Text(st.title, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.textSoft.color)
                    Text(st.desc, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
                }
            }
            Box(Modifier.fillMaxWidth().panel(ThemeColor.staffPanel.color), contentAlignment = Alignment.Center) {
                MusicalStaffView(st.clef, st.note.y, ledgerLines = st.note.ledger, accidental = st.acc)
            }
            MiniPiano(st, (color ?: PaletteColor.violet400).rgba) { n, o, sharp -> edit { it.pick(n, o, sharp) } }
        }
    }
}

@Composable
private fun Arrow(t: String, label: String, onClick: () -> Unit) {
    Box(
        // ölçekten değil: ok düğmesi 48 (iOS)
        Modifier.size(48.dp).panel(ThemeColor.fillStrong.color).labeledClick(label, onClick),
        contentAlignment = Alignment.Center,
    ) { Text(t, style = AppText.uiFixed(FontSize.xl), color = ThemeColor.textSecondary.color) }
}

/** Üst kenarı olmayan çerçeve (web border-top: none) */
private fun Modifier.sidesAndBottom(c: Color): Modifier = drawBehind {
    val w = Hairline.toPx()
    val i = w / 2
    drawLine(c, Offset(i, 0f), Offset(i, size.height - i), w)
    drawLine(c, Offset(i, size.height - i), Offset(size.width - i, size.height - i), w)
    drawLine(c, Offset(size.width - i, size.height - i), Offset(size.width - i, 0f), w)
}

private fun bottomRounded(r: Dp) = RoundedCornerShape(bottomStart = r, bottomEnd = r)

/** Seçili notayı gösteren sabit klavye (web shared.tsx MiniPiano) */
@Composable
private fun MiniPiano(st: StaffStudyState, color: RGBA, onPick: (String, Int, Boolean) -> Unit) {
    // Tuşun sesi her zaman; geçilebilen tuşta o notaya geçilir (web shared.tsx press)
    fun press(n: String, o: Int, sharp: Boolean) {
        Sound.note(if (sharp) "$n#" else n, o)
        if (st.available(n, o, sharp)) onPick(n, o, sharp)
    }
    val hi = st.highlighted
    val c = color.color
    Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Piyanoda:", Modifier.weight(1f), style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
            Text(
                st.keyName,
                Modifier.panel(color.opacity(0x22 / 255.0).color, color.opacity(0x55 / 255.0).color, Radius.sm)
                    .padding(vertical = Space.s0_5.dp, horizontal = Space.s2_5.dp),
                style = AppText.ui(FontSize.sm, FontWeight.bold), color = c,
            )
        }
        BoxWithConstraints(
            Modifier.fillMaxWidth()
                // ölçekten değil: klavye 96 (iOS)
                .height(96.dp)
                .clip(rounded(Radius.sm))
                .background(ThemeColor.bg.color),
        ) {
            val kw = maxWidth / st.whites
            val h = maxHeight
            val slate400 = PaletteColor.slate400.color
            for (i in 0 until st.whites) {
                val n = NoteStudy.pianoOrder[i % 7]
                val o = st.startOctave + i / 7
                val on = hi.name == n && hi.octave == o && !hi.black
                val ok = st.available(n, o, false)
                Box(
                    Modifier.offset(x = kw * i).width(kw).fillMaxHeight()
                        .background(if (on) c else if (ok) PaletteColor.slate50.color else PaletteColor.slate300.color)
                        .sidesAndBottom(slate400)
                        .labeledClick("$n$o") { press(n, o, false) },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Text(
                        if (n == "Do") "$n$o" else n,
                        Modifier.padding(bottom = Space.s1.dp),
                        style = AppText.ui(FontSize.xs, FontWeight.bold), maxLines = 1, softWrap = false,
                        color = if (on) PaletteColor.white.color else if (ok) PaletteColor.slate600.color else PaletteColor.slate500.color,
                    )
                }
            }
            for (i in (0 until st.whites - 1).filter { (it % 7) in NoteStudy.blackAfter }) {
                val n = NoteStudy.pianoOrder[i % 7]
                val o = st.startOctave + i / 7
                val on = hi.name == n && hi.octave == o && hi.black
                val ok = st.available(n, o, true)
                // ölçekten değil: siyah tuşun alt köşeleri 4 (iOS)
                val shape = bottomRounded(4.dp)
                Box(
                    Modifier.offset(x = kw * (i + 1) - kw * 0.3f).width(kw * 0.6f).height(h * 0.6f)
                        .alpha(if (on || ok || !st.accidentalsMode) 1f else 0.55f)
                        // ölçekten değil: parıltı 5 (iOS)
                        .then(if (on) Modifier.shadow(5.dp, shape, ambientColor = c, spotColor = c) else Modifier)
                        .background(if (on) c else Piano.diagramBlack.color, shape)
                        // ölçekten değil: seçili tuşun beyaz çerçevesi 2 (iOS)
                        .then(if (on) Modifier.border(2.dp, PaletteColor.white.color, shape) else Modifier)
                        .labeledClick("$n#$o") { press(n, o, true) },
                )
            }
        }
        Text(st.hint, style = AppText.ui(FontSize.xs).lineHeight(1.5), color = ThemeColor.textSubtle.color)
    }
}

/** Ders: Ezber cümleleri (web MnemonicsStudy) */
@Composable
fun MnemonicsLesson(clef: Clef) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        for (card in Mnemonics.cards(clef)) MnemonicCardView(card, clef)
    }
}

@Composable
private fun MnemonicCardView(card: MnemonicCard, clef: Clef) {
    Column(
        Modifier.fillMaxWidth().panel(radius = Radius.lg)
            .padding(start = Space.s3_5.dp, end = Space.s3_5.dp, top = Space.s3_5.dp, bottom = Space.s4.dp),
    ) {
        Row(Modifier.padding(bottom = Space.s1.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(card.cardTitle, Modifier.weight(1f), style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
            Row(
                Modifier.panel(PaletteColor.violet500.opacity(0.12), PaletteColor.violet500.opacity(0.3), Radius.sm)
                    // Notalar 260 ms arayla (web MemoCard playAll)
                    .labeledClick("Notaları sırayla çal") { Sound.play(Sounds.notes(card.pitches(clef), gap = 0.26)) }
                    .padding(vertical = Space.s1_5.dp, horizontal = Space.s2_5.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.s1.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(IconName.speaker, ThemeColor.violetText.color, size = 14.0)
                Text("Dinle", style = AppText.ui(FontSize.sm, FontWeight.bold), color = ThemeColor.violetText.color)
            }
        }
        // Notaya dokununca çalar (web MemoCard: her notanın <g onClick>'i); çizim 300×118 kutuya sığdırılmış
        Box(
            Modifier.fillMaxWidth()
                .clearAndSetSemantics {
                    contentDescription = "${card.title}: ${card.noteNames.joinToString(", ")}"
                    role = Role.Image
                }
                .pointerInput(card) {
                    detectTapGestures { p ->
                        val w = size.width.toDouble() / density
                        val hh = size.height.toDouble() / density
                        val k = minOf(w / 300, hh / 118)
                        val x = (p.x / density - (w - 300 * k) / 2) / k
                        Mnemonics.noteIndex(card, x)?.let { i ->
                            val pitch = card.pitches(clef)[i]
                            Sound.note(pitch.name, pitch.octave)
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) { DrawingView(Mnemonics.staff(card, clef)) }
        MnemonicLine(card)
        MnemonicKeyboard(card)
    }
}

/** Tekerleme: her kelimenin notayı veren hecesi o notanın renginde, kalın */
@Composable
private fun MnemonicLine(card: MnemonicCard) {
    val heavy = AppText.ui(FontSize.md, FontWeight.heavy).toSpanStyle()
    val text = buildAnnotatedString {
        var c = 0
        card.words.forEachIndexed { i, (head, rest) ->
            if (i > 0) append(" ")
            if (head.isNotEmpty()) {
                val color = card.letterColors.getOrNull(c) ?: PaletteColor.violet400
                c += 1
                withStyle(heavy.copy(color = color.color)) { append(head) }
            }
            append(rest)
        }
    }
    Text(
        text, Modifier.padding(top = Space.s1_5.dp),
        style = AppText.ui(FontSize.md).lineHeight(1.4), color = ThemeColor.textSecondary.color,
    )
}

@Composable
private fun MnemonicKeyboard(card: MnemonicCard) {
    BoxWithConstraints(
        Modifier.padding(top = Space.s2_5.dp).fillMaxWidth()
            // ölçekten değil: klavye 46 (iOS)
            .height(46.dp)
            .clip(rounded(Radius.xs)),
    ) {
        val w = maxWidth / 7
        val h = maxHeight
        val slate400 = PaletteColor.slate400.color
        Row(Modifier.fillMaxWidth().fillMaxHeight()) {
            for (n in NoteStudy.pianoOrder) {
                val i = card.noteNames.indexOf(n)
                val c = if (i >= 0) card.color(i) else null
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .background(c?.color ?: PaletteColor.slate50.color)
                        .sidesAndBottom(slate400)
                        .labeledClick("$n tuşu") { Sound.note(n, 4) },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Text(
                        n, Modifier.padding(bottom = Space.s0_5.dp),
                        style = AppText.uiFixed(FontSize.xs, FontWeight.heavy),
                        color = if (c != null) PaletteColor.slate900.color else ThemeColor.textMuted.color,
                    )
                }
            }
        }
        for (b in NoteStudy.blackAfter) {
            Box(
                Modifier.offset(x = w * (b + 1) - w * 0.3f).width(w * 0.6f).height(h * 0.52f)
                    // ölçekten değil: siyah tuşun alt köşeleri 3 (iOS)
                    .background(Piano.diagramBlack.color, bottomRounded(3.dp))
                    .clearAndSetSemantics {},
            )
        }
    }
}

/** Diyez ve bemol dersinin alt kısmı (web AccidentalMemo) */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccidentalMemoView() {
    var active by remember { mutableStateOf<String?>(null) }
    val bold = AppText.ui(FontSize.sm, FontWeight.bold).toSpanStyle()
    Column(verticalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
        MemoLabel("DİYEZ ♯ VE BEMOL ♭")
        Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            MemoBlock {
                BlockTitle("Kural")
                BodyText(
                    buildAnnotatedString {
                        append("♯ diyez notayı yarım ses ")
                        withStyle(bold) { append("yükseltir") }
                        append(" (sağdaki tuşa), ♭ bemol ")
                        withStyle(bold) { append("alçaltır") }
                        append(" (soldaki tuşa). İşaret notanın önüne yazılır. Mi–Fa ve Si–Do arasında siyah tuş yoktur.")
                    },
                )
            }
            MemoBlock {
                BlockTitle("Diyez ve bemol sırası")
                Order(AccidentalMemoContent.sharpOrder, "♯")
                Order(AccidentalMemoContent.flatOrder, "♭")
                BodyText(
                    buildAnnotatedString { append("Bemol sırası, diyez sırasının tersidir.") },
                    ThemeColor.textMuted, Modifier.padding(top = Space.s1_5.dp),
                )
            }
            MemoBlock {
                BlockTitle("Siyah tuşlar — dokun ve dinle")
                BodyText(buildAnnotatedString { append("Her siyah tuşun iki adı vardır (aynı ses).") })
                // Web flex "1 1 30%": satırda 3 düğme, son satırdakiler kalan genişliğe yayılır (5 tuş: 3 + 2)
                Column(Modifier.padding(top = Space.s2.dp), verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                    for (row in AccidentalMemoContent.blackKeys.chunked(3)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                            for (k in row) {
                                val on = active == k
                                Box(
                                    Modifier.weight(1f)
                                        .panel(
                                            if (on) PaletteColor.violet600.opacity(0.3) else ThemeColor.bg.color,
                                            if (on) PaletteColor.violet400.color else ThemeColor.border.color,
                                            // ölçekten değil: çerçeve 1,5 (iOS)
                                            borderWidth = 1.5.dp,
                                        )
                                        .plainClick {
                                            active = k
                                            Sound.note(k, 4)
                                        }
                                        .padding(vertical = Space.s3.dp, horizontal = Space.s1_5.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        Accidentals.blackKeyLabel(k), style = AppText.ui(FontSize.sm, FontWeight.bold),
                                        color = ThemeColor.textSoft.color, maxLines = 1, softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoBlock(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().panel().padding(vertical = Space.s3_5.dp, horizontal = Space.s4.dp), content = content)
}

@Composable
private fun BlockTitle(t: String) =
    Text(t, style = AppText.ui(FontSize.md, FontWeight.bold).lineHeight(1.6), color = ThemeColor.textSoft.color)

@Composable
private fun BodyText(t: androidx.compose.ui.text.AnnotatedString, color: ThemeColor = ThemeColor.textSecondary, modifier: Modifier = Modifier) =
    Text(t, modifier, style = AppText.ui(FontSize.sm).lineHeight(1.6), color = color.color)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Order(names: List<String>, sym: String) {
    FlowRow(
        Modifier.padding(top = Space.s1_5.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
    ) {
        for (n in names) {
            Text(
                n + sym,
                Modifier.background(PaletteColor.violet600.opacity(0.18), rounded(Radius.sm))
                    .padding(vertical = Space.s1_5.dp, horizontal = Space.s2_5.dp),
                style = AppText.ui(FontSize.sm, FontWeight.bold), color = ThemeColor.violetTextSoft.color,
            )
        }
    }
}
