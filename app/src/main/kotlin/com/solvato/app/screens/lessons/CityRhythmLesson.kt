// Öğren › Ritim › "Şehirlerle ritim" (iOS Screens/Lessons/CityRhythmLesson.swift): yedi satır (nota grubu, vuruş
// dairesi, heceli şehir adı). Satıra dokununca kalıp hemen, tıkla birlikte dört kez çalar; çalan hece ve dairenin dilimi
// yanar. "Birlikte vur" Ritmi Tut'taki gibi dokunma alanı açar, sonuçta "8/12 vuruş yerinde". XP ve istatistik vermez.
// Veri ve akış core CityRhythm / CityRhythmSession (testli); zaman ses saatiyle (RhythmTapScreen gibi).
package com.solvato.app.screens.lessons

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.solvato.app.Haptics
import com.solvato.app.Sound
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.compose
import com.solvato.app.design.opacity
import com.solvato.app.notation.DrawingView
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.BeatCountLights
import com.solvato.app.ui.ButtonVariant
import com.solvato.app.ui.panel
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rounded
import com.solvato.core.AccessibilityText
import com.solvato.core.AppModel
import com.solvato.core.CategoryColor
import com.solvato.core.CityPattern
import com.solvato.core.CityRhythm
import com.solvato.core.CityRhythmSession
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.NotationLayout
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Sounds
import com.solvato.core.Space
import com.solvato.core.ThemeColor

@Composable
fun CityRhythmLesson(model: AppModel) {
    var session by remember { mutableStateOf(CityRhythmSession()) }
    // Her çalma yeni bir kare döngüsü başlatır; 0 döngü yok
    var loop by remember { mutableIntStateOf(0) }
    val accent = CategoryColor.rhythm.base

    fun <T> update(change: (CityRhythmSession) -> T): T {
        val s = session.copy()
        val out = change(s)
        session = s
        return out
    }

    fun start(mode: CityRhythmSession.Mode, index: Int? = null) {
        Sound.stopAll()
        val plan = update { it.start(mode, index, Sound.now) }
        for (c in plan.clicks) Sound.play(Sounds.click(c.accent), at = c.at)
        for (b in plan.beats) Sound.play(Sounds.beat, at = b)
        loop += 1
    }

    fun tap() {
        if (!session.busy) return
        update { it.tap(Sound.now - Sound.latency) }
        Haptics.beat()
    }

    fun finish() {
        loop = 0
        if (session.busy) Sound.stopAll()
        update { it.stop() }
    }

    LaunchedEffect(loop) {
        if (loop == 0) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            if (update { it.tick(Sound.now - Sound.latency) }) break
        }
    }
    val current by rememberUpdatedState(session)
    DisposableEffect(Unit) {
        onDispose { if (current.busy) Sound.stopAll() }
    }

    val s = session
    Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        MemoSub(CityRhythm.intro)
        Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            CityRhythm.patterns.forEachIndexed { i, p ->
                val selected = s.selected == i
                CityRow(p, selected, if (selected && s.busy) s.activeNote else null) {
                    if (!s.tapping) start(CityRhythmSession.Mode.listen, i)
                }
            }
        }
        Column(Modifier.padding(top = Space.s2.dp), verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            if (!model.settings.soundKeys) {
                Text(
                    CityRhythmSession.soundOff, Modifier.fillMaxWidth(),
                    style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
                )
                AppButton("Sesi aç", block = true) { model.editSettings { it.soundKeys = true } }
            }
            val summary = s.summary
            when {
                s.phase == CityRhythmSession.Phase.result && summary != null -> {
                    Text(summary, Modifier.fillMaxWidth(), style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                        AppButton(CityRhythmSession.again, Modifier.weight(1f), variant = ButtonVariant.secondary, block = true) {
                            start(CityRhythmSession.Mode.tap)
                        }
                        AppButton(CityRhythmSession.done, Modifier.weight(1f), block = true) { finish() }
                    }
                }
                s.tapping -> {
                    BeatCountLights(s.count, accent)
                    TapArea(s, ::tap)
                }
                else -> AppButton(CityRhythmSession.tapButton, block = true) { start(CityRhythmSession.Mode.tap) }
            }
        }
    }
}

@Composable
private fun CityRow(p: CityPattern, selected: Boolean, active: Int?, onClick: () -> Unit) {
    val accent = CategoryColor.rhythm.base
    val drawing = remember(p.beat) { NotationLayout.rhythmFigure(p.beat) }
    Row(
        Modifier.fillMaxWidth()
            .panel(if (selected) accent.opacity(0.1) else ThemeColor.surface.color, if (selected) accent.opacity(0.5) else ThemeColor.border.color)
            .plainClick(onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = AccessibilityText.cityRhythm(p)
                role = Role.Button
                this.selected = selected
                onClick { onClick(); true }
            }
            .padding(vertical = Space.s2_5.dp, horizontal = Space.s3_5.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // ölçekten değil: nota grubu sütunu, en geniş grup (dört onaltılık) sığar (iOS 64)
        Box(Modifier.width(64.dp), contentAlignment = Alignment.Center) { DrawingView(drawing) }
        // ölçekten değil: vuruş dairesi 30 (iOS)
        BeatCircle(p.durations, active, accent, Modifier.size(30.dp))
        Text(syllables(p, active), Modifier.weight(1f), style = AppText.ui(FontSize.lg), color = ThemeColor.text.color)
    }
}

/** "An·ka·ra": vuruşa düşen hece kalın, çalan hece ritim renginde */
@Composable
private fun syllables(p: CityPattern, active: Int?) = buildAnnotatedString {
    val muted = ThemeColor.textMuted.color
    val text = ThemeColor.text.color
    val lit = CategoryColor.rhythm.text.color
    p.syllables.forEachIndexed { i, syl ->
        if (i > 0) withStyle(SpanStyle(color = muted)) { append("·") }
        val w = if (i == p.stressed) FontWeight.heavy else FontWeight.regular
        withStyle(SpanStyle(color = if (active == i) lit else text, fontWeight = w.compose)) { append(syl) }
    }
}

/** Vuruş dairesi: bir vuruşun nasıl bölündüğü (dilimler notaların süresi kadar); çalan dilim dolu */
@Composable
private fun BeatCircle(durations: List<Double>, lit: Int?, color: PaletteColor, modifier: Modifier) {
    val sep = ThemeColor.surface.color
    val on = color.color
    val off = color.opacity(0.18)
    val ring = color.opacity(0.6)
    Canvas(modifier.clearAndSetSemantics { }) {
        val k = density
        val r = size.minDimension / 2 - 1 * k
        val c = Offset(size.width / 2, size.height / 2)
        val topLeft = Offset(c.x - r, c.y - r)
        val box = Size(2 * r, 2 * r)
        var start = 0.0
        durations.forEachIndexed { i, d ->
            val fill = if (lit == i) on else off
            if (durations.size == 1) {
                drawCircle(fill, r, c)
            } else {
                val a0 = (-90 + start * 360).toFloat()
                val sweep = (d * 360).toFloat()
                drawArc(fill, a0, sweep, true, topLeft, box)
                drawArc(sep, a0, sweep, true, topLeft, box, style = Stroke(1.5f * k))
            }
            start += d
        }
        drawCircle(ring, r, c, style = Stroke(1 * k))
    }
}

@Composable
private fun TapArea(session: CityRhythmSession, onTap: () -> Unit) {
    val tap by rememberUpdatedState(onTap)
    val shape = rounded(Radius.lg)
    val accent = CategoryColor.rhythm.base
    Box(
        Modifier.fillMaxWidth()
            // ölçekten değil: dokunma alanı 150 yüksek (iOS, Ritmi Tut)
            .height(150.dp)
            .clip(shape)
            .background(accent.opacity(0.16 + (session.pulse % 2) * 0.12))
            // ölçekten değil: dokunma alanı çerçevesi 2 (iOS)
            .border(2.dp, accent.color, shape)
            // Parmak değdiği an sayılır (Ritmi Tut gibi)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        for (c in e.changes) {
                            if (c.changedToDown()) {
                                c.consume()
                                tap()
                            }
                        }
                    }
                }
            }
            .clearAndSetSemantics {
                contentDescription = AccessibilityText.cityTapArea
                role = Role.Button
                onClick { tap(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            session.tapLabel, Modifier.padding(horizontal = Space.s4.dp),
            style = AppText.ui(FontSize.xl, FontWeight.heavy), color = CategoryColor.rhythm.text.color, textAlign = TextAlign.Center,
        )
    }
}
