// Öğren › Akorlar dersleri (iOS Screens/Lessons/ChordLessons.swift): "Majör ve minör nasıl kurulur" (şema klavye,
// formüller) ve "Akor kartları" (kök filtresi, çevrilen kart, şerit klavye; tablette iki sütun). İçerik ve kurallar core
// ChordStudy / Diagrams'ta. Şema klavyeye ve kartlardaki düğmelere dokununca akor çalar (birlikte ya da 200 ms arayla).
package com.solvato.app.screens.lessons

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.zIndex
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solvato.app.Sound
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.notation.ChordStaffView
import com.solvato.app.notation.DrawingView
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Icon
import com.solvato.app.ui.bezier
import com.solvato.app.ui.isTablet
import com.solvato.app.ui.labeledClick
import com.solvato.app.ui.panel
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.reduceMotion
import com.solvato.app.ui.rounded
import com.solvato.core.BoxShadow
import com.solvato.core.ChordCardInfo
import com.solvato.core.ChordStudy
import com.solvato.core.Chords
import com.solvato.core.Diagrams
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.NoteColors
import com.solvato.core.Paint
import com.solvato.core.PaletteColor
import com.solvato.core.Piano
import com.solvato.core.Pitch
import com.solvato.core.RGBA
import com.solvato.core.Radius
import com.solvato.core.Sounds
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private fun hexA(c: RGBA, byte: Int): Color = c.opacity(byte / 255.0).color

/** Şema klavye (web KeyIntervals): dokununca akor çalınır */
@Composable
fun KeyIntervalsView(semis: List<Int>, color: RGBA, names: List<String>? = null) {
    Box(
        Modifier.fillMaxWidth().labeledClick("Akoru dinle") {
            // Notalar 200 ms arayla (web MemoVisuals KeyIntervals)
            Sound.play(Sounds.notes(semis.map { Pitch(Chords.pcKey[it % 12], 4 + it / 12) }, gap = 0.2))
        },
        contentAlignment = Alignment.Center,
    ) { DrawingView(Diagrams.keyIntervals(semis, color, names)) }
}

/** Ders: Majör ve minör nasıl kurulur */
@Composable
fun ChordBuildLesson(level: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
        MemoCard("Majör ve minör") {
            MemoSub("Kökten başla, birer tuş atlayarak üç nota bas. Kemerdeki sayı iki nota arasındaki yarım ses.")
            ChordRow("Do majör", "C", listOf(0, 4, 7), listOf("Do", "Mi", "Sol"), PaletteColor.violet500, "4 + 3 · parlak")
            ChordRow("Do minör", "Cm", listOf(0, 3, 7), listOf("Do", "Mi♭", "Sol"), PaletteColor.red400, "3 + 4 · hüzünlü")
        }
        MemoCard("Formüller") {
            MemoSub("Her kökte aynı sayıları say. Örnekler Do'dan.", Modifier.padding(bottom = Space.s1.dp))
            Formula("Majör", "C", "4 + 3", "Do – Mi – Sol", PaletteColor.violet500)
            Formula("Minör", "Cm", "3 + 4", "Do – Mi♭ – Sol", PaletteColor.red400)
            if (level >= 3) {
                Formula("Majör 7", "Cmaj7", "4 + 3 + 4", "Do – Mi – Sol – Si", PaletteColor.blue400)
                Formula("Dominant 7", "C7", "4 + 3 + 3", "Do – Mi – Sol – Si♭", PaletteColor.amber500)
                Formula("Minör 7", "Cm7", "3 + 4 + 3", "Do – Mi♭ – Sol – Si♭", PaletteColor.green400)
            }
            if (level >= 4) {
                Formula("Eksik", "Cdim", "3 + 3", "Do – Mi♭ – Sol♭", PaletteColor.orange400)
                Formula("Artık", "Caug", "4 + 4", "Do – Mi – Sol#", PaletteColor.pink500)
                Formula("Yarı eksik", "Cm7♭5", "3 + 3 + 4", "Do – Mi♭ – Sol♭ – Si♭", PaletteColor.violet400)
                Formula("Eksik 7", "Cdim7", "3 + 3 + 3", "Do – Mi♭ – Sol♭ – Si♭♭", PaletteColor.orange500)
                Formula("sus2 / sus4", "Csus2 · Csus4", "2 + 5 · 5 + 2", "Do – Re – Sol · Do – Fa – Sol", PaletteColor.cyan400)
                Formula("9'lu / 13'lü", "C9 · C13", "dom. 7 + 9 · + 13", "Do – Mi – Sol – Si♭ – Re · Do – Mi – Si♭ – La", PaletteColor.amber400)
            }
            if (level >= 2) {
                MemoSub("Kök siyah tuş olsa da aynı: Re♭ majör = Re♭ – Fa – La♭ (4 + 3).", Modifier.padding(top = Space.s2.dp))
            }
        }
        MemoCard("Yarım ses") {
            MemoSub("Yan yana iki tuş arası 1 yarım ses. Mi–Fa ve Si–Do arasında siyah tuş yok, aralarında da 1 yarım ses var.")
        }
    }
}

@Composable
private fun NameSym(name: String, sym: String, color: PaletteColor, weight: FontWeight, modifier: Modifier = Modifier) {
    val sym2 = AppText.mono(FontSize.xs).toSpanStyle().copy(color = color.opacity(0.8))
    Text(
        buildAnnotatedString {
            append(name)
            append(" ")
            withStyle(sym2) { append(sym) }
        },
        modifier, style = AppText.ui(FontSize.md, weight), color = color.color,
    )
}

@Composable
private fun ChordRow(name: String, sym: String, semis: List<Int>, names: List<String>, color: PaletteColor, note: String) {
    Column(Modifier.padding(top = Space.s2_5.dp), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalAlignment = Alignment.Bottom) {
            NameSym(name, sym, color, FontWeight.heavy, Modifier.weight(1f).alignByBaseline())
            Text(note, Modifier.alignByBaseline(), style = AppText.ui(FontSize.xs), color = ThemeColor.textMuted.color)
        }
        KeyIntervalsView(semis, color.rgba, names)
    }
}

@Composable
private fun Formula(name: String, sym: String, gaps: String, notes: String, color: PaletteColor) {
    val border = ThemeColor.border.color
    Column(
        Modifier.fillMaxWidth()
            .drawBehind { drawLine(border, Offset(0f, Hairline.toPx() / 2), Offset(size.width, Hairline.toPx() / 2), Hairline.toPx()) }
            .padding(vertical = Space.s2_5.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            NameSym(name, sym, color, FontWeight.bold, Modifier.weight(1f).alignByBaseline())
            Text(
                gaps, Modifier.alignByBaseline(),
                style = AppText.mono(FontSize.sm, FontWeight.bold), color = ThemeColor.textSoft.color, textAlign = TextAlign.End,
            )
        }
        Text(notes, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
    }
}

/** Ders: Akor kartları (seviye sabit): kök filtresi ve kartlar; tablette iki sütun */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChordCardsLesson(level: Int) {
    var rootFilter by remember(level) { mutableStateOf<String?>(null) }
    val active = ChordStudy.activeRoot(level, rootFilter)
    val cards = ChordStudy.filtered(level, rootFilter)
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp), verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
            Pill("Tümü", active == null, Space.s3) { rootFilter = "*" }
            for (r in ChordStudy.roots(level)) Pill(r, active == r, Space.s2_5) { rootFilter = r }
        }
        if (isTablet()) {
            for (pair in cards.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
                    for (c in pair) Box(Modifier.weight(1f)) { ChordCardView(c) }
                    if (pair.size == 1) Box(Modifier.weight(1f))
                }
            }
        } else {
            for (c in cards) ChordCardView(c)
        }
    }
}

@Composable
private fun Pill(t: String, on: Boolean, hPad: Double, onClick: () -> Unit) {
    Text(
        t,
        Modifier
            .background(if (on) PaletteColor.violet500.opacity(0.2) else ThemeColor.fill.color, CircleShape)
            .border(Hairline, if (on) PaletteColor.violet500.opacity(0.4) else ThemeColor.border.color, CircleShape)
            .clip(CircleShape)
            .plainClick(onClick = onClick)
            .then(if (on) Modifier.semantics { selected = true } else Modifier)
            .padding(vertical = Space.s1.dp, horizontal = hPad.dp),
        style = AppText.mono(FontSize.sm, FontWeight.bold), color = if (on) ThemeColor.violetText.color else ThemeColor.textMuted.color,
    )
}

/** Kartın dönüş eğrisi ve süresi (web; yüzler dönüşün yarısında yer değiştirir) */
private val FlipEase = bezier(0.16, 1.0, 0.3, 1.0)
private const val flipMillis = 550

/** Çevrilen akor kartı: önde porte, şerit klavye, formül, parmak; arkada akor yapısı ve örnek diziler */
@Composable
fun ChordCardView(card: ChordCardInfo) {
    var flipped by remember(card.chord.id) { mutableStateOf(false) }
    var playing by remember(card.chord.id) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val turn by animateFloatAsState(
        if (flipped) 180f else 0f, tween(if (reduceMotion()) 0 else flipMillis, easing = FlipEase), label = "flip",
    )
    // Akoru çalar: birlikte ya da 200 ms arayla arpej (web ChordCard playChord); çalarken düğme renklenir
    fun play(arpeggio: Boolean) {
        if (playing) return
        playing = true
        val n = card.chord.notes
        Sound.play(Sounds.notes(card.playKeys.zip(n).map { (k, note) -> Pitch(k, note.octave) }, gap = if (arpeggio) 0.2 else 0.0))
        scope.launch {
            delay(if (arpeggio) n.size * 200L + 300 else 600)
            playing = false
        }
    }
    val toggle = { flipped = !flipped }
    Box(
        Modifier.fillMaxWidth()
            // ölçekten değil: kart yüksekliği 470 (iOS)
            .height(470.dp)
            .padding(bottom = Space.s1.dp)
            .plainClick(onClick = toggle)
            .semantics { onClick(label = if (flipped) "Kartın önüne dön" else "Örnek diziler için çevir") { toggle(); true } },
    ) {
        val c = card.color
        if (turn < 90f) {
            Face(c, 0x33, 0x18, 24.0, Space.s2_5, Modifier.graphicsLayer { rotationY = turn; cameraDistance = 12 * density }) {
                Front(card, playing) { play(false) }
            }
        } else {
            Face(c, 0x44, 0x28, 28.0, Space.s3, Modifier.graphicsLayer { rotationY = turn - 180f; cameraDistance = 12 * density }) {
                Back(card) { play(true) }
            }
        }
    }
}

@Composable
private fun Face(c: RGBA, border: Int, glow: Int, glowRadius: Double, spacing: Double, modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = rounded(Radius.lg)
    Column(
        modifier.fillMaxSize()
            .boxShadow(BoxShadow(0.0, glowRadius, c.opacity(glow / 255.0)), shape)
            .panel(ThemeColor.surface.color, hexA(c, border), Radius.lg)
            .padding(Space.s4.dp),
        verticalArrangement = Arrangement.spacedBy(spacing.dp),
        content = content,
    )
}

private val tr = Locale.forLanguageTag("tr")

@Composable
private fun Caption(t: String, tracking: Double = 0.07, modifier: Modifier = Modifier) = Text(
    t.uppercase(tr), modifier, style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(tracking), color = ThemeColor.textMuted.color,
)

@Composable
private fun Inset(h: Double, v: Double, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().then(modifier).panel(ThemeColor.bg.color).padding(horizontal = h.dp, vertical = v.dp), content = content)
}

@Composable
private fun ColumnScope.Front(card: ChordCardInfo, playing: Boolean, onPlay: () -> Unit) {
    val c = card.color
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp), verticalAlignment = Alignment.Top) {
        val small = AppText.ui(FontSize.xs, FontWeight.semibold).toSpanStyle().copy(color = ThemeColor.textMuted.color)
        Text(
            buildAnnotatedString {
                append("${card.rootTR} ${card.nameTR} ")
                withStyle(small) { append("(${card.chord.symbol})") }
            },
            Modifier.weight(1f),
            style = AppText.ui(FontSize.md, FontWeight.heavy).tracking(-0.02), color = ThemeColor.text.color,
        )
        val d = if (reduceMotion()) 0 else 150
        val fill by animateColorAsState(if (playing) hexA(c, 0x33) else ThemeColor.fillStrong.color, tween(d), label = "fill")
        val stroke by animateColorAsState(if (playing) c.color else ThemeColor.fillStronger.color, tween(d), label = "stroke")
        val tri by animateColorAsState(if (playing) c.color else ThemeColor.textFaint.color, tween(d), label = "tri")
        Box(
            // ölçekten değil: düğme 34 (iOS)
            Modifier.size(34.dp).panel(fill, stroke, Radius.sm).labeledClick("Akoru dinle", onPlay),
            contentAlignment = Alignment.Center,
        ) {
            // ölçekten değil: üçgen 13 (iOS)
            Canvas(Modifier.size(13.dp)) {
                val s = size.width / 24
                drawPath(Path().apply { moveTo(5 * s, 3 * s); lineTo(19 * s, 12 * s); lineTo(5 * s, 21 * s); close() }, tri)
            }
        }
    }
    Box(
        Modifier.fillMaxWidth().panel(ThemeColor.bg.color)
            .padding(start = Space.s2.dp, end = Space.s2.dp, top = Space.s2.dp, bottom = Space.s0_5.dp),
        contentAlignment = Alignment.Center,
    ) { ChordStaffView(card.chord, color = Paint.color(c), maxWidth = 280.0) }
    // ölçekten değil: iç boşluk 12/10 (iOS)
    Inset(12.0, 10.0) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
            Caption("Piyano Tuşları", 0.08)
            ChordPianoStrip(card)
        }
    }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
        Column(
            Modifier.weight(1f).fillMaxHeight().panel(hexA(c, 0x0E), hexA(c, 0x22))
                .padding(vertical = Space.s2.dp, horizontal = Space.s2_5.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
        ) {
            Caption("Formül")
            Text(card.interval, style = AppText.ui(FontSize.sm, FontWeight.semibold).lineHeight(1.4), color = c.color)
        }
        Column(
            // ölçekten değil: parmak kutusu en az 72 (iOS)
            Modifier.widthIn(min = 72.dp).fillMaxHeight().panel(ThemeColor.fill.color)
                .padding(vertical = Space.s2.dp, horizontal = Space.s2_5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
        ) {
            Caption("Parmak")
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s1.dp)) {
                for (f in card.fingers) {
                    Box(
                        // ölçekten değil: parmak rozeti 22 (iOS)
                        Modifier.size(22.dp).panel(hexA(c, 0x22), hexA(c, 0x44), Radius.sm),
                        contentAlignment = Alignment.Center,
                    ) { Text(f, style = AppText.monoFixed(FontSize.sm, FontWeight.heavy), color = c.color) }
                }
            }
        }
    }
    Text(
        "Örnek diziler için çevir →",
        // ölçekten değil: yukarı 4 (iOS -4)
        Modifier.fillMaxWidth().offset(y = (-4).dp),
        style = AppText.ui(FontSize.xs), color = ThemeColor.textMuted.color, textAlign = TextAlign.End,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColumnScope.Back(card: ChordCardInfo, onArpeggio: () -> Unit) {
    val c = card.color
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Akor yapısı ve örnek diziler", Modifier.weight(1f), style = AppText.ui(FontSize.md, FontWeight.heavy), color = ThemeColor.text.color)
        Text("← geri", style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
    }
    // ölçekten değil: iç boşluk 14/12 (iOS)
    Inset(14.0, 12.0) {
        Caption("Akor Yapısı", modifier = Modifier.padding(bottom = Space.s2.dp))
        FlowRow(
            Modifier.padding(bottom = Space.s2.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
        ) {
            for ((n, iv) in card.chord.noteNames.zip(card.intervalNames)) {
                val nc = NoteColors.byName[n]?.rgba ?: c
                Column(
                    Modifier.panel(hexA(nc, 0x18), hexA(nc, 0x35)).padding(vertical = Space.s1_5.dp, horizontal = Space.s3_5.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
                ) {
                    Text(n, style = AppText.mono(FontSize.md, FontWeight.heavy), color = nc.color)
                    if (iv.isNotEmpty()) Text(iv, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
                }
            }
        }
        Text("${card.chord.formula} · ${card.interval}", style = AppText.ui(FontSize.sm), color = ThemeColor.textSubtle.color)
    }
    // ölçekten değil: iç boşluk 14/12 (iOS)
    Inset(14.0, 12.0, Modifier.weight(1f)) {
        Caption("Sık kullanılan diziler", modifier = Modifier.padding(bottom = Space.s2_5.dp))
        Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            card.progressions.forEachIndexed { i, p ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${i + 1}",
                        Modifier.panel(hexA(c, 0x18), hexA(c, 0x33), Radius.xs).padding(vertical = Space.s0_5.dp, horizontal = Space.s1_5.dp),
                        style = AppText.ui(FontSize.sm, FontWeight.bold), color = c.color,
                    )
                    Text(p, style = AppText.mono(FontSize.sm, FontWeight.bold).tracking(0.05), color = ThemeColor.textSecondary.color)
                }
            }
        }
    }
    val shape = rounded(Radius.md)
    Row(
        Modifier.fillMaxWidth()
            .cssGradient(listOf(hexA(c, 0x33), hexA(c, 0x18)), shape)
            .border(Hairline, hexA(c, 0x44), shape)
            .plainClick(onClick = onArpeggio)
            .padding(Space.s2_5.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(IconName.speaker, c.color, size = 15.0, modifier = Modifier.padding(end = Space.s1_5.dp))
        Text("Arpej Dinle", Modifier.padding(start = Space.s1_5.dp), style = AppText.ui(FontSize.sm, FontWeight.bold), color = c.color)
    }
}

/** Bir oktavlık şerit klavye: akorun tuşları renkli ve adlı (web ChordPianoStrip) */
@Composable
private fun ChordPianoStrip(card: ChordCardInfo) {
    val c = card.color
    val labels = card.keyLabels
    val keys = card.chord.keys
    BoxWithConstraints(
        Modifier
            // ölçekten değil: şerit 56 yüksek, en çok 280 geniş (iOS)
            .widthIn(max = 280.dp).fillMaxWidth().height(56.dp)
            .clearAndSetSemantics {
                contentDescription = "Piyano tuşları: " + card.stripLabels.joinToString(", ")
                role = Role.Image
            },
    ) {
        val w = maxWidth / 7
        val h = maxHeight
        Row(Modifier.fillMaxSize()) {
            for (n in listOf("Do", "Re", "Mi", "Fa", "Sol", "La", "Si")) {
                val on = n in keys
                // ölçekten değil: beyaz tuşun alt köşeleri 5 (iOS)
                val shape = bottomRounded(5.dp)
                Box(
                    Modifier.weight(1f).fillMaxHeight().zIndex(if (on) 1f else 0f)
                        .then(if (on) Modifier.boxShadow(BoxShadow(0.0, 12.0, c.opacity(0x66 / 255.0)), shape) else Modifier)
                        .background(
                            Brush.verticalGradient(
                                if (on) listOf(hexA(c, 0x44), hexA(c, 0x22)) else listOf(PaletteColor.slate50.color, PaletteColor.slate200.color),
                            ),
                            shape,
                        )
                        .then(
                            if (on) Modifier else Modifier.drawBehind {
                                // inset 0 -3px 0 rgba(0,0,0,0.15)
                                // ölçekten değil: alt gölge 3 (iOS)
                                val t = 3.dp.toPx()
                                drawRect(Color.Black.copy(alpha = 0.15f), Offset(0f, size.height - t), Size(size.width, t))
                            },
                        )
                        .border(Hairline, PaletteColor.slate800.color, shape)
                        // ölçekten değil: seçili tuşun çerçevesi 1,5 (iOS)
                        .then(if (on) Modifier.border(1.5.dp, c.color, shape) else Modifier),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    if (on) {
                        Text(
                            labels[n] ?: n, Modifier.padding(bottom = Space.s1.dp),
                            style = AppText.uiFixed(FontSize.xs, FontWeight.heavy), color = c.color, softWrap = false,
                        )
                    }
                }
            }
        }
        for ((bk, idx) in listOf("Do#" to 0, "Re#" to 1, "Fa#" to 3, "Sol#" to 4, "La#" to 5)) {
            val on = bk in keys
            // ölçekten değil: siyah tuşun alt köşeleri 4 (iOS)
            val shape = bottomRounded(4.dp)
            Box(
                Modifier.offset(x = w * (idx + 1) - w * 0.32f).width(w * 0.62f).height(h * 0.6f).zIndex(2f)
                    .then(if (on) Modifier.boxShadow(BoxShadow(0.0, 10.0, c.opacity(0x88 / 255.0)), shape) else Modifier)
                    .background(if (on) c.color else Piano.diagramBlack.color, shape)
                    .border(Hairline, if (on) c.color else PaletteColor.slate900.color, shape),
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (on) {
                    Text(
                        labels[bk] ?: bk, Modifier.padding(bottom = Space.s0_5.dp).wrapContentWidth(unbounded = true),
                        style = AppText.uiFixed(FontSize.xs, FontWeight.heavy), color = PaletteColor.slate900.color, softWrap = false,
                    )
                }
            }
        }
    }
}

private fun bottomRounded(r: Dp) = RoundedCornerShape(bottomStart = r, bottomEnd = r)

