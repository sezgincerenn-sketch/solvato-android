// Akor turu (iOS Screens/ChordQuizScreen.swift): üstte çıkış, adım noktaları ve XP; soru kartı (tür etiketi, seviye, sağ
// üstte "İpucu", soru, isteğe bağlı 15 sn halkası, "Dinle", porte / basılı klavye / akor adı); kartın altında sabit mesaj
// alanı; şıklar ya da akor klavyesi ve "Seçilen" satırı; altta ana düğme. Akış ve yazılar core ChordRound'da. Her soru
// açılınca akor bir kez arpej çalar; doğruda başarı, yanlışta ve süre dolunca hata titreşimi. Telefon yan çevrilince solda
// soru kartı, sağda şıklar ya da klavye ve ana düğme.
package com.solvato.app.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solvato.app.Haptics
import com.solvato.app.Sound
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.notation.ChordStaffView
import com.solvato.app.notation.MultiPianoView
import com.solvato.app.observedModel
import com.solvato.app.ui.ExitConfirm
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.HintButton
import com.solvato.app.ui.Icon
import com.solvato.app.ui.QuizMessageArea
import com.solvato.app.ui.RotateHintView
import com.solvato.app.ui.RoundCloseButton
import com.solvato.app.ui.RoundDotsView
import com.solvato.app.ui.correctPulse
import com.solvato.app.ui.isTablet
import com.solvato.app.ui.labeledClick
import com.solvato.app.ui.panel
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.reduceMotion
import com.solvato.app.ui.rememberAnnouncer
import com.solvato.app.ui.rounded
import com.solvato.app.ui.shake
import com.solvato.core.AccessibilityText
import com.solvato.core.AppModel
import com.solvato.core.BoxShadow
import com.solvato.core.Brand
import com.solvato.core.BrandGradient
import com.solvato.core.ChordQuestionType
import com.solvato.core.ChordRound
import com.solvato.core.Chords
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.Paint
import com.solvato.core.PaletteColor
import com.solvato.core.Piano
import com.solvato.core.Pitch
import com.solvato.core.QuizMessage
import com.solvato.core.Radius
import com.solvato.core.SpecialRound
import com.solvato.core.Sounds
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.answerAnnouncement
import com.solvato.core.dots
import com.solvato.core.hintAvailable
import com.solvato.core.message
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Kaydırmasız düzenin en büyük yazı ölçeği (iOS Dinamik Yazı xLarge) */
private const val fitScale = 1.12f

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChordQuizScreen(model: AppModel) {
    observedModel()
    val config = LocalConfiguration.current
    val land = !isTablet() && config.screenWidthDp > config.screenHeightDp
    val tablet = isTablet()
    val fitsScreen = LocalDensity.current.fontScale <= fitScale
    val screenH = config.screenHeightDp.toDouble()
    /** Karttaki basılı klavye ("Tuşlardan bul") ve "Akoru bas" klavyesi: küçük ekranda kısalır */
    val cardPianoHeight = if (land) Piano.multiHeight else min(Piano.multiHeight, (screenH * 0.16).roundToInt().toDouble())
    val buildPianoHeight = if (land) Piano.multiHeight else min(Piano.multiHeight, (screenH * 0.19).roundToInt().toDouble())
    val timerOn = remember { model.settings.timer }

    var round by remember { mutableStateOf(model.newChordRound()) }
    var showExit by remember { mutableStateOf(false) }
    var shownAt by remember { mutableLongStateOf(System.nanoTime()) }
    var playing by remember { mutableStateOf(false) }
    var rotateHint by remember { mutableStateOf(model.persistence.rotateHintCount() < 3) }
    val scope = rememberCoroutineScope()
    val announcer = rememberAnnouncer()

    fun <T> update(change: (ChordRound) -> T): T {
        val r = round.copy()
        val out = change(r)
        round = r
        return out
    }
    fun elapsed(): Int = ((System.nanoTime() - shownAt) / 1_000_000).toInt()

    /** Akoru arpej çalar: notalar 0,22 sn arayla (web listenChord(true)); çalarken düğme koyulaşır */
    fun listen() {
        if (playing) return
        playing = true
        val notes = round.question.chord.notes
        Sound.play(Sounds.notes(notes.map { Pitch(Chords.pcKey[it.pc], it.octave) }, gap = 0.22))
        scope.launch {
            delay(notes.size * 220L + 300)
            playing = false
        }
    }

    fun advance() {
        val answers = update { it.advance() }
        if (answers != null) model.completeSpecial(SpecialRound.chords, answers) else shownAt = System.nanoTime()
    }

    fun main() {
        if (round.pending) {
            val correct = update { it.check(elapsed()) }
            round.answerAnnouncement?.let { announcer.post(it) }
            if (correct) {
                Haptics.success()
                val at = round.index
                scope.launch {
                    delay(1500)
                    if (round.index == at && !round.pending) advance()
                }
            } else if (round.state == ChordRound.State.wrong) {
                Haptics.error()
            }
        } else {
            advance()
        }
    }

    fun timeout() {
        if (!round.pending) return
        update { it.timeout(elapsed()) }
        Haptics.error()
        round.answerAnnouncement?.let { announcer.post(it) }
    }

    // Soru açılınca akor bir kez çalınır (0,35 sn sonra; Ses kapalıysa Sound çalmaz)
    LaunchedEffect(round.index) {
        delay(350)
        listen()
    }
    LaunchedEffect(land) {
        if (!land) return@LaunchedEffect
        model.persistence.bumpRotateHint(done = true)
        rotateHint = false
    }
    // Sistem geri tuşu çıkış onayını açar
    var seenExit by remember { mutableIntStateOf(model.exitRequest) }
    if (model.exitRequest != seenExit) {
        SideEffect {
            seenExit = model.exitRequest
            showExit = !showExit
        }
    }
    // Cevap verildiyse ✕ ve geri onay açar; yoksa sormadan çıkılır
    SideEffect {
        model.roundHasAnswers = round.hasAnswers
        model.roundAnswered = round.answeredCount
    }

    val r = round
    val card: @Composable () -> Unit = {
        QuestionCard(r, timerOn, playing, cardPianoHeight, ::listen, ::timeout) { update { it.showFormula = !it.showFormula } }
    }
    val message: @Composable () -> Unit = {
        Box {
            QuizMessageArea(r.message)
            if (!land && !tablet && rotateHint && r.usesPiano && r.message == QuizMessage.None) {
                RotateHintView(inset = false) { rotateHint = false }
            }
        }
    }
    val answers: @Composable () -> Unit = {
        key(r.index) {
            if (r.usesPiano) {
                PianoArea(r, buildPianoHeight, { update { it.clearKeys() } }) { k -> update { it.toggleKey(k) } }
            } else {
                Options(r, model.revealAnswers) { id -> update { it.choose(id) } }
            }
        }
    }

    Box(Modifier.fillMaxSize().background(ThemeColor.bg.color)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            TopBar(r) { model.exitRound() }
            when {
                land -> Row(Modifier.weight(1f).padding(horizontal = Space.s4.dp), horizontalArrangement = Arrangement.spacedBy(Space.s3_5.dp)) {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                        Box(Modifier.padding(bottom = Space.s2.dp)) { card() }
                        Box(Modifier.padding(bottom = Space.s2.dp)) { message() }
                    }
                    Column(Modifier.weight(1f)) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = Space.s2.dp)) { answers() }
                        BottomBar(r, ::main)
                    }
                }
                fitsScreen -> {
                    Column(Modifier.weight(1f).padding(horizontal = Space.s4.dp)) {
                        Box(Modifier.weight(1f, fill = false).padding(bottom = Space.s2.dp)) { card() }
                        Box(Modifier.padding(bottom = Space.s2.dp)) { message() }
                        answers()
                    }
                    BottomBar(r, ::main)
                }
                else -> {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = Space.s4.dp, end = Space.s4.dp, bottom = Space.s2.dp)) {
                        Box(Modifier.padding(bottom = Space.s2.dp)) { card() }
                        Box(Modifier.padding(bottom = Space.s2.dp)) { message() }
                        answers()
                    }
                    BottomBar(r, ::main)
                }
            }
        }
        if (showExit) ExitConfirm(onStay = { showExit = false; model.stayInRound() }, onExit = { model.back() })
    }
}

// MARK: Üst çubuk
@Composable
private fun TopBar(round: ChordRound, onClose: () -> Unit) {
    val pill = rounded(Radius.pill)
    Row(
        Modifier.fillMaxWidth().padding(top = Space.s3_5.dp, start = Space.s4.dp, end = Space.s4.dp, bottom = Space.s2_5.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundCloseButton(onClose)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Space.s0_5.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            RoundDotsView(round.dots, round.index, currentWidth = 14.0, width = 5.0, spacing = Space.s0_5, upcoming = ThemeColor.fillStrong)
            Text(
                "${round.index + 1}/${round.questions.size}",
                Modifier.padding(start = Space.s1.dp).clearAndSetSemantics {},
                style = AppText.mono(FontSize.sm, FontWeight.bold), color = ThemeColor.textMuted.color,
            )
        }
        Text(
            "${round.score} XP",
            Modifier.background(PaletteColor.violet500.opacity(0.12), pill)
                .border(Hairline, PaletteColor.violet500.opacity(0.25), pill)
                .padding(vertical = Space.s1.dp, horizontal = Space.s2_5.dp),
            style = AppText.mono(FontSize.sm, FontWeight.bold), color = ThemeColor.violetText.color,
        )
    }
}

// MARK: Soru kartı
@Composable
private fun QuestionCard(
    round: ChordRound,
    timerOn: Boolean,
    playing: Boolean,
    pianoHeight: Double,
    onListen: () -> Unit,
    onTimeout: () -> Unit,
    onHint: () -> Unit,
) {
    val q = round.question
    val c = q.chord
    val pill = rounded(Radius.pill)
    Column(
        Modifier.fillMaxWidth().panel(radius = Radius.lg)
            .padding(start = Space.s4.dp, end = Space.s4.dp, top = Space.s3_5.dp, bottom = Space.s3.dp),
    ) {
        Row(Modifier.padding(bottom = Space.s2_5.dp), horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                round.typeTag,
                Modifier.background(PaletteColor.violet500.opacity(0.14), pill).border(Hairline, PaletteColor.violet500.opacity(0.3), pill)
                    .padding(vertical = Space.s0_5.dp, horizontal = Space.s2_5.dp),
                style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(0.1), color = ThemeColor.violetText.color,
            )
            Text(round.levelLabel, Modifier.weight(1f), style = AppText.ui(FontSize.xs, FontWeight.semibold), color = ThemeColor.textMuted.color)
            // Cevaptan sonra gizlenir ama yeri kalır (kart boyu değişmesin)
            val avail = round.hintAvailable
            Box(Modifier.alpha(if (avail) 1f else 0f).then(if (avail) Modifier else Modifier.clearAndSetSemantics {})) {
                HintButton(round.showFormula) { if (avail) onHint() }
            }
        }
        Row(Modifier.padding(bottom = Space.s2_5.dp), horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalAlignment = Alignment.Top) {
            Text(
                round.prompt, Modifier.weight(1f).semantics { heading() },
                style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.textSecondary.color,
            )
            if (timerOn) key(round.index) { CountdownRing(ChordRound.timerSeconds, round.pending, onTimeout) }
            val d = if (reduceMotion()) 0 else 150
            val fill by animateColorAsState(PaletteColor.violet500.opacity(if (playing) 0.25 else 0.12), tween(d), label = "dinle")
            val stroke by animateColorAsState(PaletteColor.violet500.opacity(if (playing) 0.55 else 0.25), tween(d), label = "dinle-cerceve")
            Row(
                Modifier.panel(fill, stroke).labeledClick(AccessibilityText.listen, onListen)
                    .padding(vertical = Space.s1_5.dp, horizontal = Space.s3.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(IconName.speaker, ThemeColor.violetText.color, size = 16.0)
                Text("Dinle", style = AppText.ui(FontSize.sm, FontWeight.bold), color = ThemeColor.violetText.color)
            }
        }
        when (q.type) {
            ChordQuestionType.staff -> Box(
                Modifier.fillMaxWidth().panel(ThemeColor.bg.color).padding(top = Space.s1_5.dp, start = Space.s2.dp, end = Space.s2.dp),
                contentAlignment = Alignment.Center,
            ) {
                ChordStaffView(c, color = Paint.color(if (round.state == ChordRound.State.correct) PaletteColor.green500.rgba else PaletteColor.violet500.rgba))
            }
            ChordQuestionType.keys -> MultiPianoView(
                round.pianoKeys, Modifier.padding(top = Space.s1.dp, start = Space.s0_5.dp, end = Space.s0_5.dp, bottom = Space.s2_5.dp),
                disabled = true, height = pianoHeight,
            ) {}
            ChordQuestionType.build -> Column(
                Modifier.fillMaxWidth().panel(ThemeColor.bg.color).padding(vertical = Space.s2_5.dp, horizontal = Space.s3.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
            ) {
                Text(c.name, style = AppText.ui(FontSize.xxl, FontWeight.heavy).tracking(-0.02), color = ThemeColor.text.color, textAlign = TextAlign.Center)
                Text(c.symbol, style = AppText.mono(FontSize.lg, FontWeight.bold), color = ThemeColor.violetText.color)
            }
        }
    }
}

/** 15 sn geri sayım halkası (web CountdownRing); cevap verilince olduğu yerde durur */
@Composable
private fun CountdownRing(seconds: Int, running: Boolean, onTimeout: () -> Unit) {
    val announcer = rememberAnnouncer()
    val isRunning by rememberUpdatedState(running)
    val timeout by rememberUpdatedState(onTimeout)
    var left by remember { mutableIntStateOf(seconds) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        var tick = 0
        while (isActive && left > 0) {
            tick += 1
            val wait = tick * 1000L - (System.nanoTime() - start) / 1_000_000
            if (wait > 0) delay(wait)
            if (!isRunning) break
            left = max(0, seconds - tick)
            if (AccessibilityText.announcesTime(left)) announcer.post("$left")
            if (left == 0) timeout()
        }
    }
    val pct = left.toFloat() / seconds
    val col = (if (pct > 0.5f) PaletteColor.green500 else if (pct > 0.25f) PaletteColor.amber500 else PaletteColor.red500).color
    val shown by animateFloatAsState(pct, tween(1000, easing = LinearEasing), label = "halka")
    val track = ThemeColor.fillStrong.color
    Box(
        // ölçekten değil: halka kutusu 52, halka 40, çizgi 4 (iOS)
        Modifier.size(52.dp).clearAndSetSemantics { contentDescription = AccessibilityText.timeLeft(left) },
        contentAlignment = Alignment.Center,
    ) {
        // ölçekten değil: halka 40 (iOS)
        Canvas(Modifier.size(40.dp)) {
            // ölçekten değil: çizgi 4 (iOS)
            val w = 4.dp.toPx()
            val inset = w / 2
            val sz = androidx.compose.ui.geometry.Size(size.width - w, size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), sz, style = Stroke(w))
            drawArc(col, -90f, 360f * shown, false, Offset(inset, inset), sz, style = Stroke(w, cap = StrokeCap.Round))
        }
        Text("$left", style = AppText.monoFixed(FontSize.sm, FontWeight.heavy), color = col)
    }
}

// MARK: Şıklar
@Composable
private fun Options(round: ChordRound, reveal: Boolean, onChoose: (String) -> Unit) {
    Column(Modifier.padding(bottom = Space.s3_5.dp), verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
        for (row in round.question.options.chunked(2)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                for (opt in row) {
                    val st = round.optionState(opt.id)
                    val bg: androidx.compose.ui.graphics.Color
                    val border: androidx.compose.ui.graphics.Color
                    val fg: androidx.compose.ui.graphics.Color
                    val glow: PaletteColor?
                    when (st) {
                        ChordRound.OptionState.chosen -> { bg = PaletteColor.violet500.opacity(0.14); border = PaletteColor.violet500.opacity(0.4); fg = ThemeColor.violetTextSoft.color; glow = PaletteColor.violet500 }
                        ChordRound.OptionState.correct, ChordRound.OptionState.reveal -> { bg = PaletteColor.green500.opacity(0.14); border = PaletteColor.green500.color; fg = ThemeColor.greenText.color; glow = PaletteColor.green500 }
                        ChordRound.OptionState.wrong -> { bg = PaletteColor.red500.opacity(0.12); border = PaletteColor.red500.color; fg = ThemeColor.redText.color; glow = PaletteColor.red500 }
                        ChordRound.OptionState.idle -> { bg = ThemeColor.fill.color; border = ThemeColor.border.color; fg = ThemeColor.textSecondary.color; glow = null }
                    }
                    val shape = rounded(Radius.lg)
                    Column(
                        Modifier.weight(1f)
                            .shake(if (st == ChordRound.OptionState.wrong) 1 else 0)
                            .correctPulse(if (st == ChordRound.OptionState.correct) 1 else 0, Radius.lg)
                            .then(if (glow != null) Modifier.boxShadow(BoxShadow(0.0, 12.0, glow.rgba.opacity(if (st == ChordRound.OptionState.chosen) 0.25 else 0.3)), shape) else Modifier)
                            .panel(bg, border, Radius.lg)
                            .plainClick(enabled = round.pending) { onChoose(opt.id) }
                            .then(if (st == ChordRound.OptionState.chosen) Modifier.semantics { selected = true } else Modifier)
                            .then(if (reveal && opt.id == round.question.chord.id) Modifier.testTag("dogru-cevap") else Modifier)
                            // En az 60, iç boşluk dahil (web min-height, border-box)
                            // ölçekten değil: şık en az 60 (iOS)
                            .heightIn(min = 60.dp)
                            .padding(vertical = Space.s3_5.dp, horizontal = Space.s3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp, Alignment.CenterVertically),
                    ) {
                        Text(opt.name, style = AppText.ui(FontSize.md, FontWeight.bold), color = fg, textAlign = TextAlign.Center)
                        Text(opt.symbol, Modifier.alpha(0.7f), style = AppText.mono(FontSize.sm, FontWeight.semibold), color = fg, textAlign = TextAlign.Center)
                    }
                }
                if (row.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

// MARK: Akoru bas
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PianoArea(round: ChordRound, height: Double, onClear: () -> Unit, onToggle: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
        Row(
            Modifier.fillMaxWidth().panel(ThemeColor.fill.color).padding(vertical = Space.s2.dp, horizontal = Space.s3_5.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).semantics(mergeDescendants = true) {},
                horizontalArrangement = Arrangement.spacedBy(Space.s2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("SEÇİLEN", style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(0.06), color = ThemeColor.textSubtle.color)
                FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(Space.s1.dp), verticalArrangement = Arrangement.spacedBy(Space.s1.dp)) {
                    if (round.selectedKeys.isEmpty()) {
                        Text(round.emptyKeysText, style = AppText.ui(FontSize.xs), color = ThemeColor.textSubtle.color)
                    } else {
                        val pill = rounded(Radius.pill)
                        for (k in round.selectedKeys) {
                            Text(
                                k,
                                Modifier.background(PaletteColor.violet500.opacity(0.15), pill).border(Hairline, PaletteColor.violet500.opacity(0.35), pill)
                                    .padding(vertical = Space.s0_5.dp, horizontal = Space.s2.dp),
                                style = AppText.mono(FontSize.sm, FontWeight.bold), color = ThemeColor.violetText.color,
                            )
                        }
                    }
                }
            }
            if (round.selectedKeys.isNotEmpty() && round.pending) {
                Text(
                    "✕ Temizle", Modifier.plainClick(onClick = onClear),
                    style = AppText.ui(FontSize.sm), color = ThemeColor.textSubtle.color,
                )
            }
        }
        MultiPianoView(
            round.pianoKeys, Modifier.padding(start = Space.s0_5.dp, end = Space.s0_5.dp, bottom = Space.s2.dp),
            disabled = !round.pending, height = height,
        ) { k -> onToggle(k.note) }
    }
}

// MARK: Alt çubuk
@Composable
private fun BottomBar(round: ChordRound, onMain: () -> Unit) {
    val active = !round.pending || round.canCheck
    val shape = rounded(Radius.lg)
    val border = ThemeColor.border.color
    Box(
        Modifier.fillMaxWidth()
            .background(ThemeColor.overlay.color)
            .drawBehind { drawLine(border, Offset(0f, Hairline.toPx() / 2), Offset(size.width, Hairline.toPx() / 2), Hairline.toPx()) }
            .padding(top = Space.s2_5.dp, start = Space.s4.dp, end = Space.s4.dp, bottom = Space.s3.dp),
    ) {
        Box(
            Modifier.fillMaxWidth()
                .then(
                    if (active) {
                        Modifier.boxShadow(BoxShadow(4.0, 20.0, PaletteColor.violet600.rgba.opacity(0.45)), shape).cssGradient(BrandGradient.primaryFlat, shape)
                    } else {
                        Modifier.background(ThemeColor.fill.color, shape)
                    },
                )
                .plainClick(enabled = active, onClick = onMain)
                // ölçekten değil: ana düğme en az 52 (iOS)
                .heightIn(min = 52.dp)
                .padding(horizontal = Space.s3_5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                round.buttonTitle,
                style = AppText.ui(FontSize.md, FontWeight.heavy).tracking(-0.01),
                color = if (active) Brand.onPrimary.color else ThemeColor.textFaint.color,
                textAlign = TextAlign.Center,
            )
        }
    }
}
