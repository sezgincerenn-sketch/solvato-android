// Ritmi Tut (iOS Screens/RhythmTapScreen.swift): tek ölçülük ritim; metronomla dört vuruş sayılır, öğrenci ritmi
// dokunarak çalar. Üstte 6 bölüm ve tempo, partisyon ve zaman şeridi, sayma ışıkları, büyük dokunma alanı, Dinle / Başla;
// sonuçta "5/6 vuruş yerinde · %72". Akış core RhythmTapRound'da (testli). Zaman ses saatiyle (Sound.now): tıklar ve
// dinlerken notalar önceden zamanlanır, dokunuş aynı saatle ölçülür, çıkış gecikmesi düşülür. Çıkış onayı açılınca
// deneme ve sesler durur.
package com.solvato.app.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.solvato.app.Haptics
import com.solvato.app.Sound
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.notation.NotationView
import com.solvato.app.observedModel
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.ButtonVariant
import com.solvato.app.ui.ExitConfirm
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.RoundCloseButton
import com.solvato.app.ui.panel
import com.solvato.app.ui.rememberAnnouncer
import com.solvato.app.ui.rounded
import com.solvato.core.AccessibilityText
import com.solvato.core.AppModel
import com.solvato.core.CategoryColor
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.RhythmTap
import com.solvato.core.RhythmTapRound
import com.solvato.core.Sounds
import com.solvato.core.Space
import com.solvato.core.SpecialRound
import com.solvato.core.TapGrade
import com.solvato.core.TapResult
import com.solvato.core.ThemeColor
import com.solvato.core.Tracking
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

@Composable
fun RhythmTapScreen(model: AppModel) {
    observedModel()
    var round by remember { mutableStateOf(model.newRhythmRound()) }
    var showExit by remember { mutableStateOf(false) }
    // Her Dinle / Başla yeni bir kare döngüsü başlatır; 0 döngü yok
    var loop by remember { mutableIntStateOf(0) }
    val announcer = rememberAnnouncer()
    val accent = CategoryColor.rhythm.base

    fun <T> update(change: (RhythmTapRound) -> T): T {
        val r = round.copy()
        val out = change(r)
        round = r
        return out
    }

    fun start(mode: RhythmTapRound.Mode) {
        Sound.stopAll()
        val plan = update { it.start(mode, Sound.now) }
        for (c in plan.clicks) Sound.play(Sounds.click(c.accent), at = c.at)
        for (b in plan.beats) Sound.play(Sounds.beat, at = b)
        loop += 1
    }

    // Dokunuş: önce ölçülür, sonra güçlü titreşim (ölçümü geciktirmesin)
    fun tap() {
        if (round.tapStarts) {
            start(RhythmTapRound.Mode.play)
            return
        }
        val p = round.phase
        if (p != RhythmTapRound.Phase.play && p != RhythmTapRound.Phase.countin) return
        update { it.tap(Sound.now - Sound.latency) }
        Haptics.beat()
    }

    fun askExit() {
        loop = 0
        if (round.busy) Sound.stopAll()
        update { it.interrupt() }
        showExit = true
    }

    // Görsel sayma ve oynatma çizgisi duyulan anı izler
    LaunchedEffect(loop) {
        if (loop == 0) return@LaunchedEffect
        while (true) {
            withFrameNanos { }
            if (update { it.tick(Sound.now - Sound.latency) }) break
        }
    }
    // Sonuç: başlık ve ipucu TalkBack'te duyurulur
    val done = round.phase == RhythmTapRound.Phase.result
    LaunchedEffect(done) {
        val s = round.summary
        if (done && s != null) announcer.post(s.main + s.pct + (round.hint?.let { ". $it" } ?: ""))
    }
    // Yalnız ritim çalarken susturulur: "Turu bitir"le açılan sonuç ekranının sesi kesilmesin
    val current by rememberUpdatedState(round)
    DisposableEffect(Unit) {
        onDispose { if (current.busy) Sound.stopAll() }
    }
    // ✕ ve sistem geri: denenmiş ritim varsa onay açar; onay açıkken "Devam et" gibi kapatır
    var seenExit by remember { mutableIntStateOf(model.exitRequest) }
    if (model.exitRequest != seenExit) {
        SideEffect {
            seenExit = model.exitRequest
            if (showExit) showExit = false else askExit()
        }
    }
    SideEffect {
        model.roundHasAnswers = round.hasAnswers
        model.roundAnswered = round.answeredCount
    }

    val r = round
    Box(Modifier.fillMaxSize().background(ThemeColor.bg.color)) {
        Column(
            Modifier.fillMaxSize().safeDrawingPadding()
                .padding(start = Space.s4.dp, end = Space.s4.dp, top = Space.s3.dp, bottom = Space.s4.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
        ) {
            TopBar(r) { model.exitRound() }
            Column(verticalArrangement = Arrangement.spacedBy(Space.s1.dp)) {
                Text(
                    r.header.uppercase(Locale.forLanguageTag("tr")),
                    style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(Tracking.label),
                    color = CategoryColor.rhythm.text.color,
                )
                Text(r.title, style = AppText.ui(FontSize.lg, FontWeight.bold), color = ThemeColor.text.color)
            }
            Column(
                Modifier.fillMaxWidth().panel(ThemeColor.fill.color, radius = Radius.lg).padding(vertical = Space.s3.dp),
                verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
            ) {
                NotationView(
                    r.notation, maxW = 340.0,
                    Modifier.padding(horizontal = Space.s2.dp).align(Alignment.CenterHorizontally)
                        .clearAndSetSemantics { contentDescription = AccessibilityText.rhythmStaff; role = Role.Image },
                )
                RhythmTimeline(r.score, r.result, r.bpm, r.progress, Modifier.padding(horizontal = Space.s3.dp))
            }
            // ölçekten değil: sayma ışıkları ile sonuç yazısı aynı yükseklikte (iOS 64)
            Box(Modifier.fillMaxWidth().heightIn(min = 64.dp), contentAlignment = Alignment.CenterStart) {
                Middle(r)
            }
            Spacer(Modifier.weight(1f))
            Bottom(
                r, model.settings.soundKeys,
                onSoundOn = { model.editSettings { it.soundKeys = true } },
                onStart = ::start,
                onTap = ::tap,
                onNext = {
                    val answers = update { it.finishPattern() }
                    if (answers != null) model.completeSpecial(SpecialRound.rhythmtap, answers)
                },
            )
        }
        if (showExit) ExitConfirm(onStay = { showExit = false; model.stayInRound() }, onExit = { model.back() })
    }
}

// MARK: Üst çubuk
@Composable
private fun TopBar(round: RhythmTapRound, onClose: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.s3.dp), verticalAlignment = Alignment.CenterVertically) {
        RoundCloseButton(onClose)
        Row(
            Modifier.weight(1f).clearAndSetSemantics {
                contentDescription = "${round.index + 1}. ritim, ${RhythmTap.roundLength} ritimden"
            },
            horizontalArrangement = Arrangement.spacedBy(Space.s1.dp),
        ) {
            for (s in round.segments) {
                val c = when (s) {
                    RhythmTapRound.Segment.passed -> PaletteColor.green500.color
                    RhythmTapRound.Segment.failed -> PaletteColor.amber500.color
                    RhythmTapRound.Segment.current -> CategoryColor.rhythm.base.color
                    RhythmTapRound.Segment.upcoming -> ThemeColor.fillStrong.color
                }
                // ölçekten değil: ilerleme bölümü kalınlığı 6 (iOS)
                Box(Modifier.weight(1f).height(6.dp).background(c, CircleShape))
            }
        }
        Text("${round.bpm} BPM", style = AppText.mono(FontSize.sm), color = ThemeColor.textMuted.color)
    }
}

// MARK: Sonuç ya da sayma
@Composable
private fun Middle(round: RhythmTapRound) {
    val s = round.summary
    if (round.phase == RhythmTapRound.Phase.result && s != null) {
        val pctColor = if (round.result?.passed == true) ThemeColor.greenText.color else ThemeColor.amberText.color
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
            Text(
                buildAnnotatedString {
                    append(s.main)
                    withStyle(SpanStyle(color = pctColor)) { append(s.pct) }
                },
                style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color,
            )
            Text(round.hint ?: "", style = AppText.ui(FontSize.sm).lineHeight(1.4), color = ThemeColor.textMuted.color)
        }
    } else {
        // Sayma "1, 2, 3, 4" TalkBack'te okunmaz (tıklar zaten duyuluyor)
        Row(
            Modifier.fillMaxWidth().clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(Space.s3.dp, Alignment.CenterHorizontally),
        ) {
            for (n in 1..4) {
                val on = round.count == n
                Box(
                    // ölçekten değil: sayma ışığı 40 (iOS)
                    Modifier.scale(if (on) 1.15f else 1f).size(40.dp)
                        .background(if (on) CategoryColor.rhythm.base.color else ThemeColor.fillStrong.color, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "$n", style = AppText.monoFixed(FontSize.md, FontWeight.heavy),
                        color = if (on) PaletteColor.white.color else ThemeColor.textMuted.color,
                    )
                }
            }
        }
    }
}

// MARK: Alt kısım
@Composable
private fun Bottom(
    round: RhythmTapRound,
    soundOn: Boolean,
    onSoundOn: () -> Unit,
    onStart: (RhythmTapRound.Mode) -> Unit,
    onTap: () -> Unit,
    onNext: () -> Unit,
) {
    when {
        !soundOn -> Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            Text(
                "Bu oyun metronomla oynanır; ses kapalı.", Modifier.fillMaxWidth(),
                style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
            )
            AppButton("Sesi aç", block = true, onClick = onSoundOn)
        }
        round.phase == RhythmTapRound.Phase.result -> Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            AppButton("Tekrar dene", Modifier.weight(1f), variant = ButtonVariant.secondary, block = true) { onStart(RhythmTapRound.Mode.play) }
            AppButton(if (round.isLast) "Turu bitir" else "Sıradaki", Modifier.weight(1f), block = true, onClick = onNext)
        }
        else -> Column(verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
            TapArea(round, onTap)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                AppButton("Dinle", Modifier.weight(1f), variant = ButtonVariant.secondary, block = true, disabled = round.busy) {
                    onStart(RhythmTapRound.Mode.listen)
                }
                AppButton("Başla", Modifier.weight(1f), block = true, disabled = round.busy) { onStart(RhythmTapRound.Mode.play) }
            }
        }
    }
}

@Composable
private fun TapArea(round: RhythmTapRound, onTap: () -> Unit) {
    val active = round.phase == RhythmTapRound.Phase.play || round.phase == RhythmTapRound.Phase.countin
    val enabled = active || round.tapStarts
    val tap by rememberUpdatedState(onTap)
    val on by rememberUpdatedState(enabled)
    val shape = rounded(Radius.lg)
    val accent = CategoryColor.rhythm.base
    val fill = if (active) accent.opacity(0.16 + (round.pulse % 2) * 0.12) else ThemeColor.fill.color
    val stroke = if (round.busy && round.phase != RhythmTapRound.Phase.listen) accent.color else ThemeColor.border.color
    val fg = when {
        active -> CategoryColor.rhythm.text.color
        round.tapStarts -> ThemeColor.textSecondary.color
        else -> ThemeColor.textMuted.color
    }
    val label = if (round.tapStarts) round.tapLabel else "Buraya dokun"
    Box(
        Modifier.fillMaxWidth()
            // ölçekten değil: dokunma alanı 150 yüksek (iOS)
            .height(150.dp)
            .clip(shape)
            .background(fill)
            // ölçekten değil: dokunma alanı çerçevesi 2 (iOS)
            .border(2.dp, stroke, shape)
            // Parmak değdiği an sayılır; her parmak ayrı vuruş (sırayla iki parmakla vurulabilir).
            // Tur başlamadan dokunmak turu başlatır (Başla gibi)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent()
                        for (c in e.changes) {
                            if (c.changedToDown()) {
                                c.consume()
                                if (on) tap()
                            }
                        }
                    }
                }
            }
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.Button
                onClick { tap(); true }
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            round.tapLabel, Modifier.padding(horizontal = Space.s4.dp),
            style = AppText.ui(FontSize.xl, FontWeight.heavy), color = fg, textAlign = TextAlign.Center,
        )
    }
}

/**
 * Ritim şeridi: vuruş çizgileri, olması gereken anlar (mor), sonuçta dokunuşlar (yeşil tam, amber yakın), kaçan nota
 * (kesikli kırmızı halka), fazla dokunuş (×); çalarken oynatma çizgisi (iOS RhythmTimelineView)
 */
@Composable
private fun RhythmTimeline(score: String, result: TapResult?, bpm: Int, progress: Double?, modifier: Modifier = Modifier) {
    val beatLine = ThemeColor.borderStrong.color
    val onset = CategoryColor.rhythm.base.opacity(0.9)
    val playhead = ThemeColor.text.color
    val onsets = remember(score) { RhythmTap.onsets(score) }
    BoxWithConstraints(
        modifier.fillMaxWidth()
            // ölçekten değil: şerit yüksekliği 56 (iOS)
            .height(56.dp)
            .panel(ThemeColor.fill.color)
            .clearAndSetSemantics { },
    ) {
        val wDp = maxWidth.value.toDouble()
        val xDp = { b: Double -> max(-0.25, min(4.25, b)) / 4 * wDp }
        val beatMs = 60000.0 / bpm
        Canvas(Modifier.fillMaxSize()) {
            val k = density
            val h = size.height
            val x = { b: Double -> (xDp(b) * k).toFloat() }
            for (b in 1..3) {
                drawRect(beatLine, Offset(x(b.toDouble()), 8 * k), Size(1 * k, h - 16 * k))
            }
            for (b in onsets) {
                // Vuruş çizgisi: 4 genişlikte yarım köşe
                drawRoundRect(onset, Offset(x(b) - 2 * k, 6 * k), Size(4 * k, 18 * k), CornerRadius(2 * k))
            }
            if (result != null) {
                val cy = h - 8 * k - 7 * k
                for (n in result.notes) {
                    val d = n.deltaMs
                    if (d != null) drawCircle(gradeColor(n.grade), 7 * k, Offset(x(n.beat + d / beatMs), cy))
                    if (n.grade == TapGrade.miss) {
                        drawCircle(
                            PaletteColor.red500.color, 6 * k, Offset(x(n.beat), cy),
                            style = Stroke(2 * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3 * k, 2 * k))),
                        )
                    }
                }
            }
            if (progress != null) drawRect(playhead, Offset(x(progress * 4) - 1 * k, 0f), Size(2 * k, h))
        }
        result?.extra?.forEach { b ->
            Text(
                "×",
                // ölçekten değil: × işaretinin yeri şerit çizimine göre (iOS)
                Modifier.offset(x = (xDp(b) - 7).dp, y = (56 - 6 - 16 - 4).dp),
                style = AppText.uiFixed(FontSize.md, FontWeight.heavy), color = PaletteColor.red500.color,
            )
        }
    }
}

private fun gradeColor(g: TapGrade): Color = when (g) {
    TapGrade.perfect -> PaletteColor.green500.color
    TapGrade.good -> PaletteColor.amber500.color
    TapGrade.miss -> PaletteColor.red500.color
}
