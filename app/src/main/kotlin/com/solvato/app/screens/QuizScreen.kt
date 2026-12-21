// Soru turu (iOS Screens/QuizScreen.swift, web src/screens/QuizSession.tsx): üstte çıkış, adım noktaları ve doğru sayısı;
// soru kartı (porte, ritim, terim, yazım, kulak); altta klavye ya da şıklar; yanlışta açıklama ve "Sıradaki". Akış ve
// bütün yazılar çekirdekteki QuizRound'dan (testli); burada yalnız çizim. Tablette 2 oktav, yan ekranda 3 oktav ve iki
// sütun. Kartın boyu cevaptan ve ipucundan bağımsız; mesaj alanı, süre çubuğu ve "Sıradaki"nin yeri hep ayrılır.
// Doğruda "ting" + başarı titreşimi + şıkta yeşil nabız + notanın zıplaması; yanlışta "dum" + hata titreşimi + sallanma.
// Telefonda klavyeyle cevaplarken ilk 3 turda "yan çevir" ipucu (6 sn; yan çevrilince bir daha çıkmaz).
package com.solvato.app.screens

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableDoubleStateOf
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTag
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
import com.solvato.app.notation.MusicalStaffView
import com.solvato.app.notation.NotationView
import com.solvato.app.notation.QuizPianoView
import com.solvato.app.observedModel
import com.solvato.app.ui.EaseOut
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
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.popInOnAppear
import com.solvato.app.ui.reduceMotion
import com.solvato.app.ui.rememberAnnouncer
import com.solvato.app.ui.rounded
import com.solvato.app.ui.shake
import com.solvato.app.ui.streakFlare
import com.solvato.core.AccessibilityText
import com.solvato.core.AnswerState
import com.solvato.core.AppModel
import com.solvato.core.Brand
import com.solvato.core.BoxShadow
import com.solvato.core.BrandGradient
import com.solvato.core.CategoryColor
import com.solvato.core.EarPrompt
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.InputMode
import com.solvato.core.NotationLayout
import com.solvato.core.PaletteColor
import com.solvato.core.Piano
import com.solvato.core.Question
import com.solvato.core.QuestionCategory
import com.solvato.core.QuizMessage
import com.solvato.core.QuizRound
import com.solvato.core.Radius
import com.solvato.core.Sounds
import com.solvato.core.Space
import com.solvato.core.Staves
import com.solvato.core.ThemeColor
import com.solvato.core.answerAnnouncement
import com.solvato.core.dots
import com.solvato.core.message
import com.solvato.core.promptAccessibilityLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

/** Ekranın ölçüleri (iOS QuizScreen'deki sabitler) */
private object QuizMetrics {
    /** iPad / tablet yatay iki sütun eşiği (web tabletLand ≥ 900 px) */
    const val wideMin = 900.0
    /** Kaydırmasız düzenin en büyük yazı ölçeği (iOS Dinamik Yazı xLarge) */
    const val fitScale = 1.12f
    /** Yan düzende sütunlar arası (Space.s3_5) ve yatay kenarlar (2 × Space.s4) */
    const val sideGutter = 14.0 + 32.0
    /** Kulak düğmesi dar kartta küçülür */
    const val earCompactCard = 190.0
}

@Composable
fun QuizScreen(model: AppModel, questions: List<Question>, noHints: Boolean = false, timerSeconds: Int? = null) {
    observedModel()
    val config = LocalConfiguration.current
    val tabletDevice = isTablet()
    val widthDp = config.screenWidthDp.toDouble()
    val heightDp = config.screenHeightDp.toDouble()
    val landscape = widthDp > heightDp
    /** İki sütun ve 3 oktav: telefon yan çevrilmiş ya da tablet yatay ve en az 900 dp (web useTwoColumn) */
    val land = (!tabletDevice && landscape) || (tabletDevice && landscape && widthDp >= QuizMetrics.wideMin)
    val tablet = tabletDevice
    val octaves = if (land) 3 else if (tablet) 2 else 1
    /** Dikey ekranda her şey kaydırmadan sığar (çok büyük yazıda kaydırılır) */
    val fitsScreen = LocalDensity.current.fontScale <= QuizMetrics.fitScale
    /** Web'deki vh: pencerenin tam yüksekliği */
    val screenHeight = heightDp

    var round by remember {
        mutableStateOf(
            QuizRound(
                questions, octaves, prefersPiano = model.settings.inputMode == InputMode.piano,
                keyLabels = model.settings.keyLabels, noHints = noHints,
            ).also { r ->
                // Sistem uygulamayı kapatıp açtıysa kalınan sorudan (AppRestore)
                model.quizResume?.takeIf { it.token == model.quizToken }?.let { r.resume(it) }
            },
        )
    }
    var showExit by remember { mutableStateOf(false) }
    var flare by remember { mutableStateOf(false) }
    var startedAt by remember { mutableLongStateOf(System.nanoTime()) }
    var rotateHint by remember {
        mutableStateOf(model.settings.inputMode == InputMode.piano && model.persistence.rotateHintCount() < 3)
    }
    var cardHeight by remember { mutableDoubleStateOf(400.0) }
    val scope = rememberCoroutineScope()
    val announcer = rememberAnnouncer()

    /** Değer kopyası üzerinde değiştirip durumu yeniler (Swift'te @State struct) */
    fun <T> update(change: (QuizRound) -> T): T {
        val r = round.copy()
        val out = change(r)
        round = r
        return out
    }
    fun elapsed(): Int = ((System.nanoTime() - startedAt) / 1_000_000).toInt()

    fun next() {
        val results = update { it.advance() }
        if (results != null) {
            model.completeQuiz(results)
        } else {
            startedAt = System.nanoTime()
            model.quizResume = round.resumePoint(model.quizToken)
        }
    }

    fun finish(outcome: QuizRound.Outcome) {
        // TalkBack: "Doğru" / "Yanlış. Doğru cevap: Sol" / "Süre doldu. Doğru cevap: Sol"
        if (outcome != QuizRound.Outcome.Ignored) round.answerAnnouncement?.let { announcer.post(it) }
        when (outcome) {
            is QuizRound.Outcome.Correct -> {
                Sound.play(Sounds.correctChime)
                Haptics.success()
                if (outcome.flare) flare = true
                // Doğru cevapta 0,7 sn sonra sıradaki soru (alev de o kadar görünür)
                scope.launch {
                    delay(700)
                    flare = false
                    next()
                }
            }
            QuizRound.Outcome.Wrong -> {
                Sound.play(Sounds.wrongBuzz)
                Haptics.error()
            }
            QuizRound.Outcome.Ignored -> Unit
        }
    }

    LaunchedEffect(octaves) { if (round.octaves != octaves) update { it.octaves = octaves } }
    // İpucu gösterildiyse sayaç bir artar; 6 sn sonra kapanır; telefon yan çevrilince bir daha çıkmaz
    LaunchedEffect(Unit) { if (rotateHint) model.persistence.bumpRotateHint() }
    LaunchedEffect(rotateHint) {
        if (!rotateHint) return@LaunchedEffect
        delay(6000)
        rotateHint = false
    }
    LaunchedEffect(land) {
        if (!land) return@LaunchedEffect
        model.persistence.bumpRotateHint(done = true)
        rotateHint = false
    }
    // Sistem geri tuşu çıkış onayını açar (AppModel.exitRound → requestExit)
    var seenExit by remember { mutableIntStateOf(model.exitRequest) }
    if (model.exitRequest != seenExit) {
        SideEffect {
            seenExit = model.exitRequest
            showExit = !showExit
        }
    }
    // Cevap verildiyse ✕ ve geri onay açar; yoksa sormadan çıkılır (tur-ekranlari.md)
    SideEffect {
        model.roundHasAnswers = round.hasAnswers
        model.roundAnswered = round.answeredCount
    }

    val parts = QuizParts(
        model = model, round = round, land = land, tablet = tablet, screenHeight = screenHeight,
        cardHeight = cardHeight, rotateHint = rotateHint, timerSeconds = timerSeconds,
        onCardHeight = { cardHeight = it },
        onToggleHint = { update { it.showHint = !it.showHint } },
        onCloseRotateHint = { rotateHint = false },
        onAnswer = { a -> finish(update { it.answer(a, elapsed()) }) },
        onTimeout = { finish(update { it.timeout(elapsed()) }) },
        onNext = { next() },
    )

    Box(Modifier.fillMaxSize().background(ThemeColor.bg.color)) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
            val width = maxWidth.value.toDouble()
            Column(Modifier.fillMaxSize()) {
                TopBar(model, round, flare)
                if (timerSeconds != null) {
                    // Cevaptan sonra yeri boş kalır (soru alanı kaymasın)
                    key(round.index) {
                        TimerBar(round.seconds(timerSeconds), running = round.answerState == AnswerState.pending, onTimeout = parts.onTimeout)
                    }
                }
                when {
                    land && !round.usesPiano -> {
                        // Yan düzen, şıklı soru: solda soru başlığı ve kartı, sağda şıklar ve "Sıradaki"; ikisi ayrı kayar
                        Row(
                            Modifier.weight(1f).padding(start = Space.s4.dp),
                            horizontalArrangement = Arrangement.spacedBy(Space.s3_5.dp),
                        ) {
                            Column(
                                Modifier.width(((width - QuizMetrics.sideGutter) * 0.5).dp)
                                    .verticalScroll(rememberScrollState())
                                    .padding(bottom = Space.s3.dp),
                            ) {
                                parts.Header(compact = false)
                                parts.PromptCard()
                                Box(Modifier.padding(top = Space.s2.dp)) { parts.MessageArea() }
                            }
                            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { parts.AnswerArea() }
                        }
                    }
                    land -> {
                        // Yan düzen, klavyeli soru: solda soru, kalan yüksekliği dolduran mesaj alanı ve "Sıradaki"; sağda
                        // kart; klavye altta tam genişlikte. Klavyenin altında "Sıradaki" için yer ayrılmaz.
                        Row(
                            Modifier.weight(1f).padding(horizontal = Space.s4.dp),
                            horizontalArrangement = Arrangement.spacedBy(Space.s3_5.dp),
                        ) {
                            Column(
                                Modifier.width(((width - QuizMetrics.sideGutter) * 0.45).dp).fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(Space.s2.dp),
                            ) {
                                parts.Header(compact = true)
                                QuizMessageArea(round.message, Modifier.weight(1f), flexible = true)
                                Box(Modifier.padding(bottom = Space.s1.dp)) { parts.NextSlot() }
                            }
                            Box(Modifier.weight(1f).fillMaxHeight()) { parts.PromptCard(fillHeight = true) }
                        }
                        Box(Modifier.padding(top = Space.s1_5.dp)) { parts.AnswerArea(withNext = false) }
                    }
                    fitsScreen -> {
                        // Kaydırmasız düzen: kart kalan yere göre küçülür; mesaj alanı, klavye/şıklar ve "Sıradaki"nin
                        // yeri sabit, ekran kaymaz ve kaydırılmaz
                        Column(Modifier.weight(1f).padding(horizontal = Space.s4.dp)) {
                            parts.Header(compact = false)
                            Box(Modifier.weight(1f, fill = false).padding(bottom = Space.s2.dp)) { parts.PromptCard(fit = true) }
                            parts.MessageArea()
                        }
                        parts.AnswerArea()
                    }
                    else -> {
                        // Çok büyük yazıda kaydırılabilir düzen; ipucu ya da sonuç gelince mesaj görünecek kadar kayar
                        val scroll = rememberScrollState()
                        val message = round.message
                        LaunchedEffect(message) {
                            if (message == QuizMessage.None) return@LaunchedEffect
                            delay(120)
                            scroll.animateScrollTo(scroll.maxValue, tween(250, easing = EaseOut))
                        }
                        Column(Modifier.weight(1f).verticalScroll(scroll).padding(horizontal = Space.s4.dp)) {
                            parts.Header(compact = false)
                            Box(Modifier.padding(bottom = Space.s2.dp)) { parts.PromptCard() }
                            Box(Modifier.padding(bottom = Space.s2.dp)) { parts.MessageArea() }
                        }
                        parts.AnswerArea()
                    }
                }
            }
        }
        if (showExit) ExitConfirm(onStay = { showExit = false; model.stayInRound() }, onExit = { model.back() })
    }
}

// MARK: Üst çubuk

@Composable
private fun TopBar(model: AppModel, round: QuizRound, flare: Boolean) {
    observedModel()
    val pill = rounded(Radius.pill)
    Box(
        Modifier.fillMaxWidth()
            .padding(top = Space.s3_5.dp, start = Space.s4.dp, end = Space.s4.dp, bottom = Space.s2_5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp), verticalAlignment = Alignment.CenterVertically) {
            RoundDotsView(round.dots, round.index)
            Text(
                "${round.index + 1}/${round.questions.size}",
                Modifier.padding(start = Space.s0_5.dp).clearAndSetSemantics { },
                style = AppText.mono(FontSize.sm, FontWeight.bold),
                color = ThemeColor.textMuted.color,
            )
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            RoundCloseButton { model.exitRound() }
            Box(Modifier.weight(1f))
            Box(contentAlignment = Alignment.TopCenter) {
                Text(
                    "✓ ${round.score}",
                    Modifier.background(PaletteColor.green500.opacity(0.1), pill)
                        .border(Hairline, PaletteColor.green500.opacity(0.25), pill)
                        .padding(vertical = Space.s1.dp, horizontal = Space.s2_5.dp)
                        .clearAndSetSemantics { contentDescription = "${round.score} doğru" },
                    style = AppText.mono(FontSize.sm, FontWeight.bold),
                    color = ThemeColor.greenText.color,
                )
                if (flare) {
                    // ölçekten değil: alev skorun 24 üstünden yükselir
                    Box(Modifier.offset(y = (-24).dp).streakFlare()) {
                        Icon(IconName.flame, ThemeColor.orangeText.color, size = 20.0, fill = true)
                    }
                }
            }
        }
    }
}

// MARK: Soru, kart, mesaj, cevap

/** Ekranın parçaları; durum QuizScreen'de, burada yalnız çizim */
private class QuizParts(
    val model: AppModel,
    val round: QuizRound,
    val land: Boolean,
    val tablet: Boolean,
    val screenHeight: Double,
    val cardHeight: Double,
    val rotateHint: Boolean,
    val timerSeconds: Int?,
    val onCardHeight: (Double) -> Unit,
    val onToggleHint: () -> Unit,
    val onCloseRotateHint: () -> Unit,
    val onAnswer: (String) -> Unit,
    val onTimeout: () -> Unit,
    val onNext: () -> Unit,
) {
    /** `compact`: yan düzende klavyeli soruda konu etiketi yok, soru bir boy küçük (mesaj alanına yer kalsın) */
    @Composable
    fun Header(compact: Boolean) {
        val cc = round.categoryColor
        val size = if (compact) FontSize.md else FontSize.lg
        val pill = rounded(Radius.pill)
        Column {
            if (!compact) {
                Text(
                    round.categoryLabel,
                    Modifier.padding(bottom = Space.s2.dp)
                        .background(cc.base.opacity(0.14), pill)
                        .border(Hairline, cc.base.opacity(0.2), pill)
                        .padding(vertical = Space.s1.dp, horizontal = Space.s2_5.dp),
                    style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(0.1),
                    color = cc.text.color,
                )
            }
            Text(
                round.question.questionText,
                Modifier.padding(bottom = (if (compact) 0.0 else Space.s3).dp).semantics { heading() },
                style = AppText.ui(size, FontWeight.bold).tracking(-0.02),
                color = ThemeColor.text.color,
            )
        }
    }

    /**
     * Soru kartı. Boy cevaptan ve ipucundan bağımsız (revize-2 §2): yalnız soru türüne ve ekrana göre. `fit`: kaydırmasız
     * düzende kart kalan yeri doldurur (en çok eski boyu kadar), içerik sığacak kadar küçülür. `fillHeight`: yan düzende
     * klavyeli soruda kart sütunun boyu kadar.
     */
    @Composable
    fun PromptCard(fit: Boolean = false, fillHeight: Boolean = false) {
        val q = round.question
        val writing = q.category == QuestionCategory.writing
        val minH = when {
            writing -> 0.0
            round.isNote -> if (land) 0.0 else min(400.0, max(240.0, screenHeight * 0.44))
            land -> 140.0
            else -> min(340.0, max(200.0, screenHeight * 0.38))
        }
        val flexible = fit && !writing
        val shape = rounded(Radius.lg)
        val density = LocalDensity.current
        key(round.index) {
            Box(
                Modifier.popInOnAppear()
                    .fillMaxWidth()
                    .then(
                        when {
                            fillHeight -> Modifier.fillMaxHeight()
                            flexible -> Modifier.heightIn(max = minH.dp).fillMaxHeight()
                            else -> Modifier.heightIn(min = minH.dp)
                        },
                    )
                    .onSizeChanged { onCardHeight(with(density) { it.height.toDp().value.toDouble() }) }
                    .clip(shape)
                    .background(ThemeColor.paper.color, shape)
                    .border(Hairline, ThemeColor.border.color, shape),
            ) {
                Box(
                    Modifier.fillMaxWidth()
                        .then(if (fillHeight || flexible || minH > 0) Modifier.matchParentSize() else Modifier)
                        .then(if (writing) Modifier.padding(vertical = Space.s3.dp, horizontal = Space.s3_5.dp) else Modifier),
                    contentAlignment = Alignment.Center,
                ) { PromptContent() }
                if (round.hintAvailable) {
                    HintButton(
                        round.showHint,
                        Modifier.align(Alignment.TopEnd).padding(top = Space.s2_5.dp, end = Space.s3.dp),
                        onClick = onToggleHint,
                    )
                }
            }
        }
    }

    @Composable
    private fun PromptContent() {
        val q = round.question
        when (q.category) {
            QuestionCategory.ear -> q.ear?.let { ear ->
                EarPromptView(
                    ear, round.answerState, model.settings.soundKeys, compact = cardHeight < QuizMetrics.earCompactCard,
                ) { model.editSettings { it.soundKeys = true } }
            }
            QuestionCategory.writing -> Text(
                "Dört yazımdan sadece biri doğru. Doğru olanı seç.",
                style = AppText.ui(FontSize.sm),
                color = ThemeColor.textMuted.color,
                textAlign = TextAlign.Center,
            )
            QuestionCategory.noteIdentification -> {
                val y = q.noteY
                val clef = q.clef
                if (y != null && clef != null) {
                    MusicalStaffView(
                        clef, y,
                        ledgerLines = q.ledgerLines ?: emptyList(),
                        accidental = q.accidental,
                        feedback = when (round.answerState) {
                            AnswerState.correct -> Staves.Feedback.correct
                            AnswerState.wrong -> Staves.Feedback.wrong
                            AnswerState.pending -> null
                        },
                        maxHeight = if (land) 130.0 else null,
                        // "Porte: Sol anahtarı, bir nota": notanın adı ve yeri okunmaz
                        label = round.promptAccessibilityLabel ?: "",
                    )
                }
            }
            QuestionCategory.rhythm -> {
                val score = q.score ?: NotationLayout.rhythmScore(q.rhythmType ?: "", q.displayText)
                if (score != null) {
                    NotationView(
                        score, if (q.score == null) 220.0 else null,
                        Modifier.padding(horizontal = Space.s3.dp).clearAndSetSemantics {
                            contentDescription = AccessibilityText.rhythmStaff
                            role = Role.Image
                        },
                    )
                } else {
                    Text(
                        q.displayText ?: "",
                        Modifier.padding(vertical = Space.s3.dp),
                        style = AppText.ui(FontSize.xl, FontWeight.bold),
                        color = ThemeColor.notation.color,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            QuestionCategory.musicalTerms -> {
                val score = round.termScore
                if (score != null) {
                    // Terimin kendisi okunur (cevap değil)
                    NotationView(
                        score, null,
                        Modifier.padding(horizontal = Space.s3.dp).clearAndSetSemantics {
                            contentDescription = round.promptAccessibilityLabel ?: ""
                            role = Role.Image
                        },
                    )
                } else {
                    val t = round.termText
                    Text(
                        t,
                        Modifier.padding(vertical = Space.s3.dp),
                        style = AppText.termFixed(if (t.length <= 4) 72.0 else 38.4, FontWeight.regular).copy(
                            shadow = Shadow(PaletteColor.violet500.opacity(0.4), blurRadius = 24f),
                        ),
                        color = ThemeColor.termSymbol.color,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }

    /** Kartın altındaki sabit alan: ipucu, doğru, yanlış, süre doldu; cevaptan önce boşken "yan çevir" ipucu */
    @Composable
    fun MessageArea() {
        Box {
            QuizMessageArea(round.message)
            if (!land && !tablet && rotateHint && round.usesPiano && round.message == QuizMessage.None) {
                RotateHintView(inset = false, onClose = onCloseRotateHint)
            }
        }
    }

    /** `withNext`: "Sıradaki"nin yeri klavyenin/şıkların altında (yan düzende klavyeli soruda sol sütunda) */
    @Composable
    fun AnswerArea(withNext: Boolean = true) {
        Column(Modifier.fillMaxWidth().background(ThemeColor.bg.color)) {
            if (round.usesPiano) {
                val r = round
                QuizPianoView(
                    r.pianoKeys,
                    Piano.quizHeight(screenHeight, tall = land),
                    Modifier.padding(start = Space.s2_5.dp, end = Space.s2_5.dp, bottom = Space.s3.dp),
                    disabled = r.answerState != AnswerState.pending,
                    isCorrect = if (model.revealAnswers) { a -> r.isCorrectAnswer(a) } else null,
                ) { k -> onAnswer(k.answer) }
            } else {
                Choices()
            }
            if (withNext) {
                Box(Modifier.padding(top = Space.s2.dp, start = Space.s4.dp, end = Space.s4.dp, bottom = Space.s3.dp)) { NextSlot() }
            }
        }
    }

    /**
     * "Sıradaki"nin yeri hep ayrılır: yanlış cevapta klavye/şıklar yukarı kaymaz (revize-2 §2). Gizliyken düğme değil,
     * aynı boyda görünmez yer tutucu (TalkBack ve testler düğmeyi görmesin).
     */
    @Composable
    fun NextSlot() {
        val shown = round.answerState == AnswerState.wrong
        val shape = rounded(Radius.lg)
        Text(
            round.nextTitle,
            Modifier.fillMaxWidth()
                .alpha(if (shown) 1f else 0f)
                .then(
                    if (shown) {
                        Modifier.plainClick(role = Role.Button, onClick = onNext)
                    } else {
                        Modifier.semantics { invisibleToUser() }
                    },
                )
                .boxShadow(BoxShadow(4.0, 20.0, PaletteColor.violet600.rgba.opacity(0.45)), shape)
                .cssGradient(BrandGradient.primaryFlat, shape)
                .border(Hairline, PaletteColor.violet500.opacity(0.3), shape)
                .padding(Space.s3_5.dp),
            style = AppText.ui(FontSize.md, FontWeight.bold).tracking(-0.01),
            color = Brand.onPrimary.color,
            textAlign = TextAlign.Center,
        )
    }

    /** İki sütun şık; doğruda yeşil nabız, yanlışta sallanma, kaçırılan doğru "✓" ile */
    @Composable
    private fun Choices() {
        val q = round.question
        key(round.index) {
            Column(
                Modifier.padding(start = Space.s4.dp, end = Space.s4.dp, bottom = Space.s4.dp),
                verticalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
            ) {
                for (row in q.options.chunked(2)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp), verticalAlignment = Alignment.CenterVertically) {
                        for (opt in row) Box(Modifier.weight(1f)) { Choice(q, opt) }
                        if (row.size == 1) Box(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    @Composable
    private fun Choice(q: Question, opt: String) {
        val state = round.optionState(opt)
        val shape = rounded(Radius.lg)
        val (bg, border, fg) = when (state) {
            QuizRound.OptionState.correct, QuizRound.OptionState.reveal ->
                Triple(PaletteColor.green500.opacity(0.15), PaletteColor.green500.color, ThemeColor.greenText.color)
            QuizRound.OptionState.wrong ->
                Triple(PaletteColor.red500.opacity(0.13), PaletteColor.red500.color, ThemeColor.redText.color)
            QuizRound.OptionState.idle -> Triple(ThemeColor.fill.color, ThemeColor.border.color, ThemeColor.textSecondary.color)
        }
        val glow = when (state) {
            QuizRound.OptionState.correct, QuizRound.OptionState.reveal -> PaletteColor.green500.rgba.opacity(0.35)
            QuizRound.OptionState.wrong -> PaletteColor.red500.rgba.opacity(0.3)
            QuizRound.OptionState.idle -> null
        }
        val pending = round.answerState == AnswerState.pending
        Box(
            Modifier.shake(if (state == QuizRound.OptionState.wrong) 1 else 0)
                .correctPulse(if (state == QuizRound.OptionState.correct) 1 else 0, Radius.lg)
                .fillMaxWidth()
                .then(if (glow != null) Modifier.boxShadow(BoxShadow(0.0, 14.0, glow), shape) else Modifier)
                .plainClick(enabled = pending, role = Role.Button) { onAnswer(opt) }
                .background(bg, shape)
                .border(Hairline, border, shape)
                .then(
                    // Yalnız test senaryosunda (mağaza görselleri): doğru şık test kimliği alır, görünmez
                    if (model.revealAnswers && round.isCorrectAnswer(opt)) Modifier.semantics { testTag = "dogru-cevap" } else Modifier,
                ),
            contentAlignment = Alignment.Center,
        ) {
            val score = q.optionScores?.get(opt)
            if (score != null) {
                Box(
                    // ölçekten değil: notalı şıkkın en az boyu 100
                    Modifier.fillMaxWidth().heightIn(min = 100.dp)
                        .padding(vertical = Space.s2.dp, horizontal = Space.s1_5.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    NotationView(score, 170.0)
                    Text(
                        opt,
                        Modifier.align(Alignment.TopStart).offset(x = Space.s1.dp).alpha(0.7f),
                        style = AppText.ui(FontSize.xs, FontWeight.bold),
                        color = fg,
                    )
                }
            } else {
                Text(
                    opt,
                    // ölçekten değil: şıkkın en az boyu 64
                    Modifier.fillMaxWidth().heightIn(min = 64.dp)
                        .padding(vertical = Space.s4.dp, horizontal = Space.s3_5.dp),
                    style = AppText.ui(FontSize.md, FontWeight.semibold),
                    color = fg,
                    textAlign = TextAlign.Center,
                )
            }
            if (state == QuizRound.OptionState.reveal) {
                Text(
                    "✓",
                    Modifier.align(Alignment.CenterEnd).padding(end = Space.s3.dp),
                    style = AppText.ui(FontSize.sm),
                    color = ThemeColor.greenText.color,
                )
            }
        }
    }
}

// MARK: Zaman çubuğu

/** Zaman yarışı çubuğu: kalan saniye ve daralan çizgi; süre dolunca onTimeout (web TimerBar) */
@Composable
private fun TimerBar(seconds: Int, running: Boolean, onTimeout: () -> Unit) {
    val announcer = rememberAnnouncer()
    val isRunning by rememberUpdatedState(running)
    val timeout by rememberUpdatedState(onTimeout)
    var left by remember { mutableIntStateOf(seconds) }
    // Tıklar başlangıç anına bağlı: ekran yeniden çizilse de sayaç tam saniyelerde ilerler (web setInterval 1 sn)
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        var tick = 0
        while (isActive && left > 0) {
            tick += 1
            val wait = tick * 1000L - (System.nanoTime() - start) / 1_000_000
            if (wait > 0) delay(wait)
            if (!isRunning) break
            left = max(0, seconds - tick)
            // TalkBack: her saniye değil, yalnız son 3 saniye
            if (AccessibilityText.announcesTime(left)) announcer.post("$left")
            if (left == 0) timeout()
        }
    }
    val frac = left.toFloat() / max(seconds, 1)
    val pct = frac * 100
    val color = (if (pct > 50) PaletteColor.green500 else if (pct > 25) PaletteColor.amber500 else PaletteColor.red500).color
    val shown by androidx.compose.animation.core.animateFloatAsState(frac, tween(1000, easing = androidx.compose.animation.core.LinearEasing), label = "sure")
    val pill = rounded(Radius.pill)
    Row(
        Modifier.fillMaxWidth()
            .padding(start = Space.s4.dp, end = Space.s4.dp, bottom = Space.s2.dp)
            .alpha(if (running) 1f else 0f)
            .clearAndSetSemantics { if (running) contentDescription = AccessibilityText.timeLeft(left) else invisibleToUser() },
        horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$left",
            Modifier.widthIn(min = Space.s4.dp),
            style = AppText.mono(FontSize.sm, FontWeight.bold),
            color = color,
        )
        // ölçekten değil: çizgi kalınlığı 3
        Box(Modifier.weight(1f).height(3.dp).background(ThemeColor.fillStrong.color, pill)) {
            Box(Modifier.fillMaxWidth(shown).fillMaxHeight().background(color, pill))
        }
    }
}

// MARK: Kulak sorusu

/**
 * Kulak sorusunun üst alanı (web EarPrompt): açılınca 0,35 sn sonra bir kez çalar; dokununca tekrar. Nota → referans Do,
 * ara, soru notası; akor → notalar tek tek, sonra birlikte. Çalarken halka yayılır. Ses kapalıysa "Sesi aç".
 */
@Composable
fun EarPromptView(
    prompt: EarPrompt,
    answerState: AnswerState,
    soundOn: Boolean,
    compact: Boolean = false,
    onEnableSound: () -> Unit,
) {
    var playing by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    val base = CategoryColor.ear.base
    val pending = answerState == AnswerState.pending
    // ölçekten değil: kulak düğmesi 104 / 64 (web)
    val size = if (pending && !compact) 104.0 else 64.0

    fun play() {
        val ear = Sounds.ear(prompt)
        Sound.play(ear.voices)
        playing += 1
        val token = playing
        scope.launch {
            delay((ear.duration * 1000).toLong())
            if (playing == token) playing = 0
        }
    }

    if (!soundOn) {
        Column(Modifier.padding(Space.s5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Ses kapalı", style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color, textAlign = TextAlign.Center)
            Text(
                "Kulak soruları için sesi açman gerek.",
                Modifier.padding(top = Space.s1.dp, bottom = Space.s3_5.dp),
                style = AppText.ui(FontSize.sm),
                color = ThemeColor.textMuted.color,
                textAlign = TextAlign.Center,
            )
            Box(
                Modifier.heightIn(min = com.solvato.core.Touch.min.dp)
                    .plainClick(role = Role.Button, onClick = onEnableSound)
                    .background(PaletteColor.violet600.color, rounded(Radius.pill))
                    .padding(horizontal = Space.s5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Sesi aç", style = AppText.ui(FontSize.md, FontWeight.bold), color = PaletteColor.white.color)
            }
        }
        return
    }
    // Soru açılınca kendiliğinden bir kez
    LaunchedEffect(prompt) {
        delay(350)
        play()
    }
    Column(
        Modifier.padding(vertical = (if (pending && !compact) Space.s4 else Space.s2).dp, horizontal = Space.s4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((if (pending) Space.s3_5 else Space.s2).dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (playing > 0) EarPulse(base.color, Modifier.size((size + 16).dp))
            Box(
                Modifier.size(size.dp)
                    .plainClick(role = Role.Button, label = AccessibilityText.listen) { play() }
                    .background(base.opacity(if (playing > 0) 0.22 else 0.12), CircleShape)
                    // ölçekten değil: halka kalınlığı 2
                    .border(2.dp, base.opacity(0.5), CircleShape)
                    .clearAndSetSemantics {
                        // "Dinle, düğme": notanın adı okunmaz
                        contentDescription = AccessibilityText.listen
                        role = Role.Button
                        onClick { play(); true }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(IconName.speaker, CategoryColor.ear.text.color, size = Math.round(size * 0.42).toDouble())
            }
        }
        Text(
            when {
                !pending -> "Bir daha dinlemek için dokun"
                prompt is EarPrompt.Note -> "Tekrar dinlemek için dokun"
                else -> "Notalar tek tek, sonra birlikte çalınır · tekrar dinlemek için dokun"
            },
            style = AppText.ui(FontSize.sm),
            color = ThemeColor.textMuted.color,
            textAlign = TextAlign.Center,
            maxLines = if (compact) 1 else Int.MAX_VALUE,
        )
    }
}

/** Çalarken düğmenin çevresinde yayılan halka (web earPulse: 1 sn, 0,92 → 1,25, saydamlaşarak, sürekli) */
@Composable
private fun EarPulse(color: Color, modifier: Modifier) {
    val reduce = reduceMotion()
    val e = if (reduce) 0f else {
        val tr = rememberInfiniteTransition(label = "kulak")
        val v by tr.animateFloat(0f, 1f, infiniteRepeatable(tween(1000, easing = EaseOut)), label = "kulak")
        v
    }
    val s = if (reduce) 1f else 0.92f + (1.25f - 0.92f) * e
    val a = if (reduce) 1f else 0.9f * (1 - e)
    Box(
        modifier.graphicsLayer {
            scaleX = s
            scaleY = s
            alpha = a
        }.drawBehind {
            // ölçekten değil: halka kalınlığı 2
            val w = 2.dp.toPx()
            drawCircle(color.copy(alpha = color.alpha * 0.45f), size.minDimension / 2 - w / 2, style = Stroke(w))
        },
    )
}
