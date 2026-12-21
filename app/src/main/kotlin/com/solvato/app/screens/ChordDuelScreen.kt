// Akor düellosu (iOS Screens/ChordDuelScreen.swift): kurulum (iki isim, akor seviyesi, Başlayalım; üst çubuk ve geri
// düğmesiyle) → oyun (ekran ikiye bölünür, üst yarı karşıdaki oyuncu için 180° ters; her yarıda akor ve şıklar) → sonuç
// (kazanan, skor, Çık / Rövanş). Oyun ve sonuçta üst çubuk gizli (NavBarState). Kurallar core DuelGame'de. Doğruda "ting"
// ve başarı, yanlışta "dum" ve hata titreşimi.
package com.solvato.app.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.solvato.app.Haptics
import com.solvato.app.Sound
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.notation.ChordStaffView
import com.solvato.app.notation.MultiPianoView
import com.solvato.app.observedModel
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.ButtonVariant
import com.solvato.app.ui.NavBarState
import com.solvato.app.ui.RoundCloseButton
import com.solvato.app.ui.Segmented
import com.solvato.app.ui.SegmentedSize
import com.solvato.app.ui.panel
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.popInOnAppear
import com.solvato.app.ui.rounded
import com.solvato.core.AppModel
import com.solvato.core.Brand
import com.solvato.core.BrandGradient
import com.solvato.core.Chord
import com.solvato.core.Chords
import com.solvato.core.DuelGame
import com.solvato.core.DuelQuestion
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.Paint
import com.solvato.core.PaletteColor
import com.solvato.core.Piano
import com.solvato.core.Radius
import com.solvato.core.Sounds
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Touch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChordDuelScreen(model: AppModel) {
    observedModel()
    // Kutulara yazılan adlar (boş gelir); oyunda boş olanın yerine varsayılan ad
    val typed = remember { mutableStateListOf("", "") }
    val names = DuelGame.playerNames(typed)
    var level by remember { mutableIntStateOf(model.settings.effectiveChordLevel) }
    var game by remember { mutableStateOf<DuelGame?>(null) }
    var confirmExit by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    fun start() {
        game = model.newDuel(level)
    }

    fun pick(p: Int, id: String) {
        val g = game?.copy() ?: return
        val r = g.pick(p, id)
        game = g
        when (r) {
            DuelGame.PickResult.correct -> {
                Sound.play(Sounds.correctChime)
                Haptics.success()
            }
            DuelGame.PickResult.wrong, DuelGame.PickResult.bothWrong -> {
                Sound.play(Sounds.wrongBuzz)
                Haptics.error()
            }
            DuelGame.PickResult.ignored -> Unit
        }
        if (r != DuelGame.PickResult.correct && r != DuelGame.PickResult.bothWrong) return
        val at = g.index
        scope.launch {
            delay((DuelGame.revealDelay * 1000).toLong())
            val cur = game ?: return@launch
            if (cur.index != at || !cur.reveal) return@launch
            game = cur.copy().also { it.advance() }
        }
    }

    // Oyun ve sonuçta üst çubuk gizli
    val playing = game != null
    DisposableEffect(playing) {
        NavBarState.hidden = playing
        onDispose { NavBarState.hidden = false }
    }
    SideEffect {
        model.roundHasAnswers = game?.hasAnswers ?: false
        model.roundAnswered = game?.index ?: 0
    }
    // Düello bitti: kullanım olayı (analitik.md)
    val finished = game?.finished ?: false
    LaunchedEffect(finished) {
        val g = game
        if (finished && g != null) model.trackDuelEnd(level, g.questions.size, g.scores.sum())
    }
    // ✕ ve sistem geri: bir şıkka basıldıysa onay açar; onay açıkken "Devam et" gibi kapatır
    var seenExit by remember { mutableIntStateOf(model.exitRequest) }
    if (model.exitRequest != seenExit) {
        SideEffect {
            seenExit = model.exitRequest
            val g = game
            if (confirmExit) confirmExit = false else if (g != null && !g.finished) confirmExit = true
        }
    }

    Box(Modifier.fillMaxSize().background(ThemeColor.bg.color)) {
        val g = game
        when {
            g == null -> Setup(typed, level, { level = it }, ::start)
            g.finished -> Result(g, names, { model.back() }, ::start)
            else -> Play(g, names, { model.exitRound() }, ::pick)
        }
        if (confirmExit && g != null) ExitDialog(g, {
            confirmExit = false
            model.stayInRound()
        }) { model.back() }
    }
}

// MARK: Kurulum
@Composable
private fun Setup(typed: MutableList<String>, level: Int, onLevel: (Int) -> Unit, onStart: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(start = Space.s5.dp, end = Space.s5.dp, top = Space.s2.dp, bottom = Space.s6.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3_5.dp),
    ) {
        Text(DuelGame.intro, style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color)
        for (i in 0..1) NameField(i, typed[i]) { typed[i] = it.take(DuelGame.nameLimit) }
        Text(
            "Akor seviyesi", Modifier.padding(top = Space.s1_5.dp),
            style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color,
        )
        Segmented(level, (1..4).map { it to Chords.levelLabels.getValue(it) }, SegmentedSize.sm, onLevel)
        Spacer(Modifier.weight(1f))
        val shape = rounded(Radius.lg)
        Text(
            "Başlayalım",
            Modifier.fillMaxWidth().cssGradient(BrandGradient.primaryFlat, shape).plainClick(onClick = onStart).padding(Space.s4.dp),
            style = AppText.ui(FontSize.md, FontWeight.bold).lineHeight(1.5), color = Brand.onPrimary.color, textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NameField(i: Int, value: String, onChange: (String) -> Unit) {
    val style = AppText.ui(FontSize.md).lineHeight(1.5).copy(color = ThemeColor.text.color)
    BasicTextField(
        value, onChange,
        Modifier.fillMaxWidth()
            // ölçekten değil: oyuncu renginde çerçeve 1,5 (iOS)
            .panel(ThemeColor.fillStrong.color, DuelGame.colors[i].color, borderWidth = 1.5.dp)
            .semantics { contentDescription = "${i + 1}. oyuncunun adı" },
        textStyle = style,
        singleLine = true,
        cursorBrush = SolidColor(PaletteColor.violet500.color),
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        decorationBox = { inner ->
            Box(Modifier.padding(vertical = Space.s3_5.dp, horizontal = Space.s4.dp)) {
                if (value.isEmpty()) Text(DuelGame.defaultNames[i], style = style.copy(color = ThemeColor.textFaint.color))
                inner()
            }
        },
    )
}

// MARK: Oyun
@Composable
private fun Play(g: DuelGame, names: List<String>, onClose: () -> Unit, onPick: (Int, String) -> Unit) {
    val q = g.current ?: return
    Column(Modifier.fillMaxSize().safeDrawingPadding()) {
        // TalkBack: iki oyuncunun alanı ayrı gruplar
        Box(Modifier.weight(1f).semantics { isTraversalGroup = true; paneTitle = "2. oyuncu" }) {
            DuelHalf(q, names[1], g.scores[1], DuelGame.colors[1], flipped = true, g.locked[1], g.reveal, g.picked[1]) { onPick(1, it) }
        }
        Row(
            Modifier.fillMaxWidth().background(ThemeColor.fill.color).padding(vertical = Space.s1.dp, horizontal = Space.s3_5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundCloseButton(onClose)
            Text(
                g.counter, Modifier.weight(1f),
                style = AppText.mono(FontSize.xs, FontWeight.bold), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
            )
            Spacer(Modifier.size(Touch.min.dp, Space.s0.dp))
        }
        Box(Modifier.weight(1f).semantics { isTraversalGroup = true; paneTitle = "1. oyuncu" }) {
            DuelHalf(q, names[0], g.scores[0], DuelGame.colors[0], flipped = false, g.locked[0], g.reveal, g.picked[0]) { onPick(0, it) }
        }
    }
}

/** Bir oyuncunun yarısı: alttaki oyuncu açık mor zeminde (üstteki düz), ad ve skor, akor (porte ya da basılı tuşlar), 2×2 şık */
@Composable
private fun DuelHalf(
    q: DuelQuestion,
    name: String,
    score: Int,
    color: PaletteColor,
    flipped: Boolean,
    locked: Boolean,
    reveal: Boolean,
    picked: String?,
    onPick: (String) -> Unit,
) {
    val line = color.color
    Column(
        Modifier.fillMaxSize()
            .rotate(if (flipped) 180f else 0f)
            // İki oyuncunun alanı göz ucuyla ayrışsın: alttaki oyuncu (1.) açık mor zeminde
            .background(if (flipped) androidx.compose.ui.graphics.Color.Transparent else PaletteColor.violet500.opacity(0.14))
            .drawBehind {
                // ölçekten değil: oyuncu rengindeki çizgi 3 (iOS)
                val h = 3.dp.toPx()
                // Döndürülmüş yarıda çizgi kendi "üst"ünde: ekranda alta (ortaya) gelir
                drawRect(line, Offset.Zero, androidx.compose.ui.geometry.Size(size.width, h))
            }
            .padding(vertical = Space.s2_5.dp, horizontal = Space.s3_5.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = AppText.ui(FontSize.md, FontWeight.heavy), color = color.color)
            Text("$score", style = AppText.mono(FontSize.xl, FontWeight.heavy), color = ThemeColor.text.color)
        }
        Box(
            Modifier.weight(1f).fillMaxWidth().clip(rounded(Radius.md)).background(ThemeColor.bg.color),
            contentAlignment = Alignment.Center,
        ) {
            if (q.type == DuelQuestion.Kind.staff) {
                ChordStaffView(q.chord, color = Paint.color((if (reveal) PaletteColor.green500 else PaletteColor.violet500).rgba), maxWidth = 230.0)
            } else {
                MultiPianoView(
                    Piano.multiKeys(emptySet(), emptyList(), false, Chords.litKeys(q.chord)),
                    Modifier.padding(top = Space.s1.dp, start = Space.s1_5.dp, end = Space.s1_5.dp, bottom = Space.s4.dp).scale(0.92f),
                    disabled = true,
                ) {}
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
            for (row in q.options.chunked(2)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
                    for (o in row) Box(Modifier.weight(1f)) { DuelOption(o, q, locked, reveal, picked, onPick) }
                    if (row.size == 1) Box(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun DuelOption(o: Chord, q: DuelQuestion, locked: Boolean, reveal: Boolean, picked: String?, onPick: (String) -> Unit) {
    val correct = o.id == q.chord.id
    val mine = picked == o.id
    val bg = if (reveal && correct) PaletteColor.green500.opacity(0.18) else if (mine) PaletteColor.red500.opacity(0.15) else ThemeColor.fill.color
    val bd = if (reveal && correct) PaletteColor.green500.color else if (mine) PaletteColor.red500.color else ThemeColor.border.color
    Column(
        Modifier.fillMaxWidth()
            .alpha(if (locked && !reveal) 0.45f else 1f)
            .panel(bg, bd)
            .plainClick(enabled = !locked && !reveal) { onPick(o.id) }
            .clearAndSetSemantics { contentDescription = "${o.name} ${o.symbol}" }
            .padding(vertical = Space.s2_5.dp, horizontal = Space.s1_5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(o.name, style = AppText.ui(FontSize.sm, FontWeight.bold), color = ThemeColor.textSoft.color, textAlign = TextAlign.Center)
        Text(o.symbol, Modifier.alpha(0.7f), style = AppText.mono(FontSize.xs), color = ThemeColor.textSoft.color, textAlign = TextAlign.Center)
    }
}

// MARK: Sonuç
@Composable
private fun Result(g: DuelGame, names: List<String>, onExit: () -> Unit, onRematch: () -> Unit) {
    Column(
        Modifier.fillMaxSize().safeDrawingPadding().padding(Space.s6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s2_5.dp, Alignment.CenterVertically),
    ) {
        Text("Düello bitti", style = AppText.ui(FontSize.md), color = ThemeColor.textMuted.color)
        Text(
            g.resultTitle(names), style = AppText.ui(FontSize.xxl, FontWeight.heavy),
            color = g.winner?.let { DuelGame.colors[it].color } ?: ThemeColor.text.color, textAlign = TextAlign.Center,
        )
        Text(g.scoreText, style = AppText.mono(FontSize.xl, FontWeight.heavy), color = ThemeColor.text.color)
        Row(
            // ölçekten değil: düğmeler en çok 320 (iOS)
            Modifier.widthIn(max = 320.dp).padding(top = Space.s4.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
        ) {
            val shape = rounded(Radius.md)
            Text(
                "Çık",
                Modifier.weight(1f).panel(ThemeColor.fillStrong.color).plainClick(onClick = onExit).padding(Space.s3_5.dp),
                style = AppText.ui(FontSize.md, FontWeight.bold).lineHeight(1.5), color = ThemeColor.textSecondary.color, textAlign = TextAlign.Center,
            )
            Text(
                "Rövanş",
                Modifier.weight(1f).cssGradient(BrandGradient.primaryFlat, shape).plainClick(onClick = onRematch).padding(Space.s3_5.dp),
                style = AppText.ui(FontSize.md, FontWeight.bold).lineHeight(1.5), color = Brand.onPrimary.color, textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ExitDialog(g: DuelGame, onStay: () -> Unit, onExit: () -> Unit) {
    Box(
        Modifier.fillMaxSize().background(ThemeColor.scrim.color).plainClick(onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            Modifier.padding(Space.s6.dp)
                // ölçekten değil: pencere en çok 340 (iOS)
                .widthIn(max = 340.dp)
                .popInOnAppear()
                .panel(radius = Radius.lg)
                .semantics { paneTitle = "Düellodan çık" }
                .padding(Space.s5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Düellodan çıkılsın mı?", style = AppText.ui(FontSize.lg, FontWeight.heavy), color = ThemeColor.text.color)
            Text(
                g.exitText, Modifier.padding(top = Space.s1_5.dp, bottom = Space.s4.dp),
                style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
                Box(Modifier.weight(1f)) { AppButton("Devam et", block = true, onClick = onStay) }
                Box(Modifier.weight(1f)) { AppButton("Çık", variant = ButtonVariant.secondary, block = true, onClick = onExit) }
            }
        }
    }
}
