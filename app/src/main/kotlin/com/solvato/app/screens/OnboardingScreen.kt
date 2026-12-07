// İlk açılış tanıtımı (iOS Screens/OnboardingScreen.swift; tanitim.md, kullanici-testi-revize.md madde 2): giriş ve ad →
// iki canlı deneme (Do, Sol; doğru tuştan 1 sn sonra kendiliğinden ilerler) → öğretmen sorusu → Ayarların (anahtar,
// seviye, günlük hedef, hatırlatma, gizlilik tek ekranda) → hazırsın. Üstte geri oku (ikinci adımdan itibaren), adım
// noktaları ve "Atla". "Ben öğretmenim" seçilirse sorudan sonra biter, öğretmen kodu ekranı açılır. Adım sırası ve
// metinler core OnboardingFlow'da. Girişteki gizlilik onayı işaretlenmeden "Başla" ve "Atla" çalışmaz; kutu kaydırılan
// içeriğin dışında, "Başla"nın üstünde durur. Sistem geri tuşu bir önceki adıma döner; ilk adımda uygulamadan çıkar.
// Hesap açıkken tanıtımdan önce karşılama ekranı (Misafir / Google; AccountWelcome): Misafir ya da yeni hesap tanıtımı
// başlatır, var olan hesaba giriş tanıtımı atlar. Tanıtımın ilk adımında sistem geri karşılamaya döner.
// Hatırlatma bildirimi de A5'te: o zamana kadar seçilen saat kaydedilir, bildirim kurulmaz.
package com.solvato.app.screens

import com.solvato.app.account.AccountChoice
import com.solvato.app.account.AccountChoiceMode
import com.solvato.app.account.AccountService
import com.solvato.app.account.LocalAccount
import com.solvato.core.AccountWelcome

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.invisibleToUser
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.solvato.app.LocalAnalytics
import com.solvato.app.isEnabled
import com.solvato.app.Haptics
import com.solvato.app.Sound
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.notation.MusicalStaffView
import com.solvato.app.notation.QuizPianoView
import com.solvato.app.observedModel
import com.solvato.app.rememberReminderEnabler
import com.solvato.app.ui.AppCard
import com.solvato.app.ui.BackButton
import com.solvato.app.ui.ChoiceCard
import com.solvato.app.ui.EaseOut
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Icon
import com.solvato.app.ui.Logo
import com.solvato.app.ui.Segmented
import com.solvato.app.ui.SettingsDivider
import com.solvato.app.ui.SolfiePose
import com.solvato.app.ui.SolfieSays
import com.solvato.app.ui.TimeRow
import com.solvato.app.ui.ToggleRow
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.reduceMotion
import com.solvato.app.ui.rounded
import com.solvato.core.AccessibilityText
import com.solvato.core.AccountText
import com.solvato.core.AnalyticsEvent
import com.solvato.core.AnalyticsText
import com.solvato.core.AnswerState
import com.solvato.core.AppModel
import com.solvato.core.BoxShadow
import com.solvato.core.BrandGradient
import com.solvato.core.Clef
import com.solvato.core.ClefChoice
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.LevelProgress
import com.solvato.core.Metrics
import com.solvato.core.OnboardingEnd
import com.solvato.core.OnboardingFlow
import com.solvato.core.OnboardingStep
import com.solvato.core.PaletteColor
import com.solvato.core.Piano
import com.solvato.core.Radius
import com.solvato.core.Sounds
import com.solvato.core.Space
import com.solvato.core.TeacherRole
import com.solvato.core.ThemeColor
import com.solvato.core.Touch
import kotlinx.coroutines.delay

private data class LevelOption(val label: String, val sub: String, val level: Int)

private val levels = listOf(
    LevelOption("Yeni başladım", "Temel notalar, ritim ve işaretler", 1),
    LevelOption("Bir süredir çalıyorum", "Tüm notalar, diyez/bemol, ek çizgiler", 2),
    LevelOption("Uzun süredir çalıyorum", "Tüm sorular, ileri ritim ve terimler", 3),
)

/** Giriş adımındaki simgeli listenin simgeleri ve renkleri (adlar OnboardingFlow.features) */
private val featureGlyphs = listOf("𝄞" to PaletteColor.blue400, "♩" to PaletteColor.amber400, "♬" to PaletteColor.green400, "◉" to PaletteColor.pink400)

private val clefs = listOf(ClefChoice.treble to "Sol", ClefChoice.bass to "Fa", ClefChoice.both to "İkisi de")

@Composable
fun OnboardingScreen(model: AppModel, onDone: (OnboardingEnd) -> Unit) {
    observedModel()
    val reduce = reduceMotion()
    var step by rememberSaveable { mutableStateOf(OnboardingStep.intro) }
    var level by rememberSaveable { mutableIntStateOf(0) }
    var goal by rememberSaveable { mutableIntStateOf(10) }
    var remind by rememberSaveable { mutableStateOf(true) }
    var hour by rememberSaveable { mutableIntStateOf(19) }
    var minute by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf("") }
    var clef by rememberSaveable { mutableStateOf(ClefChoice.treble) }
    var role by rememberSaveable { mutableStateOf(OnboardingFlow.initialRole(model.settings)) }
    /** Gizlilik kartındaki anahtar (değişince hemen kaydedilir) */
    val analytics = LocalAnalytics.current
    var share by remember { mutableStateOf(analytics.isEnabled(model)) }
    /** Girişteki gizlilik onayı (işaretlendiği gün AppModel'de saklanır) */
    var accepted by remember { mutableStateOf(model.privacyAccepted) }
    var showPrivacy by remember { mutableStateOf(false) }
    val reminders = rememberReminderEnabler()

    fun go(s: OnboardingStep) {
        step = s
    }

    /** Sonraki adım; öğretmen yolunda sorudan sonra tanıtım biter */
    fun next() {
        val n = OnboardingFlow.next(step, role)
        if (n != null) go(n) else onDone(if (role == TeacherRole.teacher) OnboardingEnd.teacher else OnboardingEnd.done)
    }

    // Karşılama (hesap açık, girişsiz, tanıtım ve karşılama daha önce bitmemiş)
    val account = LocalAccount.current?.takeIf { it.enabled }
    val hadWelcome = rememberSaveable { account != null && AccountWelcome.shows(true, account.isSignedIn, model.settings) }
    var welcome by rememberSaveable { mutableStateOf(hadWelcome) }

    /** Misafir seçildi, 13 yaş altı "Tamam" ya da hesap açıldı: karşılama bir daha çıkmaz, tanıtım başlar */
    fun closeWelcome() {
        model.editSettings { it.welcomeDone = true }
        welcome = false
    }

    if (welcome && account != null) {
        Box(
            Modifier.fillMaxSize().background(ThemeColor.bg.color).blockTouches()
                .semantics { paneTitle = AccountText.welcomeTitle },
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier.widthIn(max = Metrics.tabletColumn.dp).fillMaxSize().safeDrawingPadding()
                    .padding(top = Space.s5.dp, start = Space.s5.dp, end = Space.s5.dp, bottom = Space.s6.dp),
            ) {
                AccountChoice(model, account, AccountChoiceMode.welcome, onGuest = ::closeWelcome) { out ->
                    if (out == AccountService.Outcome.SignedIn) {
                        // Var olan hesap: ilerleme ve ayarlar geldi, tanıtım atlanır
                        onDone(OnboardingEnd.done)
                    } else {
                        // Yeni hesap açıldı: "Adın" kutusunda Google'ın verdiği ad (değiştirilebilir)
                        account.takeSuggestedName()?.let { name = it }
                        closeWelcome()
                    }
                }
            }
        }
        return
    }

    // Huni: her gösterilen adım (analitik.md)
    LaunchedEffect(step) { model.track(AnalyticsEvent.OnboardingStepEvent(step)) }
    // Sistem geri: bir önceki adım; ilk adımda karşılamaya (gösterildiyse), yoksa dinleyici kapalı (uygulamadan çıkar)
    BackHandler(enabled = OnboardingFlow.showsBack(step)) { go(OnboardingFlow.back(step)) }
    BackHandler(enabled = !OnboardingFlow.showsBack(step) && hadWelcome) { welcome = true }

    Box(
        Modifier.fillMaxSize()
            .background(ThemeColor.bg.color)
            .blockTouches()
            .semantics { paneTitle = "Hoş geldin" },
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            Modifier.widthIn(max = Metrics.tabletColumn.dp)
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(top = Space.s5.dp, start = Space.s5.dp, end = Space.s5.dp, bottom = Space.s6.dp),
        ) {
            TopRow(step, canSkip = step != OnboardingStep.intro || accepted, onBack = { go(OnboardingFlow.back(step)) }) {
                onDone(OnboardingEnd.skipped)
            }
            AnimatedContent(
                step,
                Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val d = if (reduce) 0 else 200
                    fadeIn(tween(d, easing = EaseOut)) togetherWith fadeOut(tween(d, easing = EaseOut))
                },
                label = "tanıtım adımı",
            ) { s ->
                Column(Modifier.fillMaxSize()) {
                    when (s) {
                        OnboardingStep.intro -> Intro(
                            name, { name = it.take(24) }, accepted,
                            onAccept = {
                                accepted = !accepted
                                model.setPrivacyAccepted(accepted)
                            },
                            onPrivacy = { showPrivacy = true },
                        ) {
                            model.editSettings { it.name = name.trim() }
                            next()
                        }
                        OnboardingStep.teacher -> Teacher(role, { role = it }) {
                            // Geri dönüp değiştirilirse son "Devam"daki seçim geçerli
                            model.editSettings { it.teacherRole = role }
                            next()
                        }
                        OnboardingStep.try1 -> TryStep(
                            "Do", 90, listOf(90), "Bu nota Do. Tuşunu bul.",
                            "Do, iki siyah tuşlu grubun solundaki beyaz tuştur. Bir daha dene.", model.revealAnswers, ::next,
                        )
                        OnboardingStep.try2 -> TryStep(
                            "Sol", 70, emptyList(), "Şimdi sen bul: bu hangi nota?",
                            "Sol anahtarının sarmal ortası ikinci çizgiyi sarar: bu çizgi Sol notasıdır. Tekrar dene.", model.revealAnswers, ::next,
                        )
                        OnboardingStep.setup -> Setup(
                            clef, { clef = it }, level, { level = it }, goal, { goal = it },
                            remind, { remind = !remind }, hour, minute, { h, m -> hour = h; minute = m },
                            share, {
                                share = !share
                                analytics?.setSharing(share)
                            },
                        ) {
                            model.editSettings {
                                it.clef = clef
                                it.level = levels[level].level
                                it.levelProgress = LevelProgress(0, 0)
                                it.dailyGoal = goal
                                it.reminderHour = hour
                                it.reminderMinute = minute
                            }
                            // Hatırlatma açıksa izin burada sorulur (Android 13+); verilmezse kapalı kalır
                            if (remind) {
                                reminders.enable(hour, minute) { ok ->
                                    model.editSettings { it.reminder = ok }
                                    next()
                                }
                            } else {
                                next()
                            }
                        }
                        OnboardingStep.done -> Done(goal) { onDone(OnboardingEnd.done) }
                    }
                }
            }
        }
    }
    if (showPrivacy) PrivacySheet(model) { showPrivacy = false }
}

/** Alttaki ekranlara dokunuş geçmesin (tanıtım Ana sayfanın üstünde durur) */
private fun Modifier.blockTouches(): Modifier = pointerInput(Unit) {
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
    }
}

/** Geri (ilk adımda görünmez ama yeri boş kalır), adım noktaları, "Atla" */
@Composable
private fun TopRow(step: OnboardingStep, canSkip: Boolean, onBack: () -> Unit, onSkip: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = Touch.min.dp).padding(bottom = Space.s1_5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val showsBack = OnboardingFlow.showsBack(step)
        Box(
            Modifier.alpha(if (showsBack) 1f else 0f)
                .then(if (showsBack) Modifier else Modifier.clearAndSetSemantics { invisibleToUser() }),
        ) { BackButton { if (showsBack) onBack() } }
        Spacer(Modifier.weight(1f).widthIn(min = Space.s2.dp))
        Row(
            Modifier.clearAndSetSemantics { },
            horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
        ) {
            for (k in OnboardingFlow.steps) {
                // ölçekten değil: nokta 6, şimdiki adım 18 (web)
                val w by animateDpAsState(if (k == step) 18.dp else 6.dp, tween(200, easing = EaseOut), label = "adım")
                Box(
                    // ölçekten değil: nokta yüksekliği 6 (web)
                    Modifier.size(width = w, height = 6.dp).background(
                        if (k.rawValue <= step.rawValue) PaletteColor.violet500.color else ThemeColor.fillStronger.color, CircleShape,
                    ),
                )
            }
        }
        Spacer(Modifier.weight(1f).widthIn(min = Space.s2.dp))
        if (step != OnboardingStep.done) {
            // Girişte gizlilik onayı işaretlenmeden atlanamaz
            Text(
                "Atla",
                Modifier.alpha(if (canSkip) 1f else 0.4f)
                    .plainClick(enabled = canSkip, onClick = onSkip)
                    .padding(vertical = Space.s2_5.dp, horizontal = Space.s1.dp),
                style = AppText.ui(FontSize.md),
                color = ThemeColor.textMuted.color,
            )
        } else {
            Spacer(Modifier.width(Touch.min.dp))
        }
    }
}

@Composable
private fun Title(s: String, modifier: Modifier = Modifier) {
    Text(
        s, modifier.semantics { heading() },
        style = AppText.ui(FontSize.xl, FontWeight.heavy).tracking(-0.03), color = ThemeColor.text.color,
    )
}

@Composable
private fun SectionTitle(s: String) {
    Text(
        s, Modifier.padding(top = Space.s2_5.dp).semantics { heading() },
        style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color,
    )
}

/** Mor ana düğme (tanıtım ve deneme adımları) */
@Composable
private fun Primary(title: String, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = rounded(Radius.lg)
    Box(
        Modifier.fillMaxWidth()
            .alpha(if (enabled) 1f else 0.45f)
            .plainClick(enabled = enabled, onClick = onClick)
            // iOS shadow(violet600 .45, radius 10, y 4)
            .boxShadow(BoxShadow(4.0, 20.0, PaletteColor.violet600.rgba.opacity(0.45)), shape)
            .cssGradient(BrandGradient.primaryFlat, shape)
            .padding(Space.s4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = AppText.ui(FontSize.md, FontWeight.bold), color = PaletteColor.violet100.color)
    }
}

// MARK: Adımlar

@Composable
private fun ColumnScope.Intro(
    name: String,
    onName: (String) -> Unit,
    accepted: Boolean,
    onAccept: () -> Unit,
    onPrivacy: () -> Unit,
    onStart: () -> Unit,
) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(top = Space.s3.dp, bottom = Space.s4.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s4.dp),
    ) {
        Logo(48.0)
        Text(
            OnboardingFlow.introTitle, Modifier.semantics { heading() },
            style = AppText.ui(FontSize.xxl, FontWeight.heavy).tracking(-0.03), color = ThemeColor.text.color,
        )
        Text(
            "Solfado, piyano öğrencileri için kısa pratik turları: nota, ritim, akor ve kulak. Ne kadar ilerlediğini de gösterir.",
            style = AppText.ui(FontSize.md).lineHeight(1.5), color = ThemeColor.textSoft.color,
        )
        // Basılacakmış gibi görünmeyen düz liste: çerçeve, zemin ve gölge yok; TalkBack tek öğe
        Column(
            Modifier.clearAndSetSemantics { contentDescription = OnboardingFlow.featuresLabel },
            verticalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
        ) {
            OnboardingFlow.features.forEachIndexed { i, label ->
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        featureGlyphs[i].first, Modifier.width(Space.s6.dp), style = AppText.ui(FontSize.lg),
                        color = featureGlyphs[i].second.color, textAlign = TextAlign.Center,
                    )
                    Text(label, style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color)
                }
            }
        }
        NameField(name, onName, Modifier.padding(top = Space.s1_5.dp))
    }
    // Kaydırılan içeriğin dışında, "Başla"nın hemen üstünde: küçük ekranda da hep görünür (3 Aralık)
    Consent(accepted, onAccept, onPrivacy)
    Primary("Başla", enabled = accepted, onClick = onStart)
}

@Composable
private fun NameField(name: String, onName: (String) -> Unit, modifier: Modifier) {
    val shape = rounded(Radius.lg)
    val label = "Adın (isteğe bağlı)"
    BasicTextField(
        name, onName,
        modifier.fillMaxWidth().semantics { contentDescription = label },
        textStyle = AppText.ui(FontSize.md).copy(color = ThemeColor.text.color),
        singleLine = true,
        cursorBrush = SolidColor(PaletteColor.violet500.color),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth()
                    .background(ThemeColor.fillStrong.color, shape)
                    .border(Hairline, ThemeColor.borderStrong.color, shape)
                    .padding(vertical = Space.s3_5.dp, horizontal = Space.s4.dp),
            ) {
                if (name.isEmpty()) Text(label, style = AppText.ui(FontSize.md), color = ThemeColor.textFaint.color)
                inner()
            }
        },
    )
}

/** Gizlilik onayı: işaret kutusu ve altında metni açan bağlantı */
@Composable
private fun Consent(accepted: Boolean, onAccept: () -> Unit, onPrivacy: () -> Unit) {
    Column(Modifier.padding(top = Space.s1.dp), verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .heightIn(min = Touch.min.dp)
                .plainClick(role = Role.Checkbox, onClick = onAccept)
                .clearAndSetSemantics {
                    contentDescription = OnboardingFlow.consentLabel
                    role = Role.Checkbox
                    toggleableState = ToggleableState(accepted)
                    onClick { onAccept(); true }
                },
            horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
        ) {
            val box = rounded(Radius.sm)
            Box(
                // ölçekten değil: kutu 24, çerçeve 1,5 (iOS)
                Modifier.size(24.dp)
                    .background(if (accepted) PaletteColor.violet500.color else ThemeColor.fillStrong.color, box)
                    .border((Hairline * 1.5f), if (accepted) PaletteColor.violet500.color else ThemeColor.borderStrong.color, box),
                contentAlignment = Alignment.Center,
            ) {
                if (accepted) Icon(IconName.check, PaletteColor.white.color, size = 14.0, strokeWidth = 3.0)
            }
            Text(
                OnboardingFlow.consentText, Modifier.weight(1f),
                style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color,
            )
        }
        Box(
            Modifier.heightIn(min = Touch.min.dp).padding(start = Space.s9.dp)
                .plainClick(onClick = onPrivacy)
                .semantics { contentDescription = OnboardingFlow.consentLink },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                OnboardingFlow.consentLink + " ›", Modifier.clearAndSetSemantics { },
                style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.violetText.color,
            )
        }
    }
}

@Composable
private fun ColumnScope.Teacher(role: TeacherRole, onRole: (TeacherRole) -> Unit, onNext: () -> Unit) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
        Title("Bir öğretmenle mi çalışıyorsun?", Modifier.padding(bottom = Space.s1_5.dp))
        for (r in OnboardingFlow.roles) ChoiceCard(role == r.role, r.title, r.sub) { onRole(r.role) }
    }
    Primary("Devam", onClick = onNext)
}

@Composable
private fun ColumnScope.Setup(
    clef: ClefChoice, onClef: (ClefChoice) -> Unit,
    level: Int, onLevel: (Int) -> Unit,
    goal: Int, onGoal: (Int) -> Unit,
    remind: Boolean, onRemind: () -> Unit,
    hour: Int, minute: Int, onTime: (Int, Int) -> Unit,
    share: Boolean, onShare: () -> Unit,
    onNext: () -> Unit,
) {
    Column(
        Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(top = Space.s2.dp, bottom = Space.s4.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
    ) {
        Title("Ayarların")
        Text(
            "Hepsini sonra Ayarlar'dan değiştirebilirsin.",
            style = AppText.ui(FontSize.md).lineHeight(1.5), color = ThemeColor.textMuted.color,
        )
        SectionTitle("Hangi anahtarı okuyorsun?")
        Segmented(clef, clefs, onChange = onClef)
        SectionTitle("Piyanoda neredesin?")
        levels.forEachIndexed { k, l -> ChoiceCard(level == k, l.label, l.sub) { onLevel(k) } }
        SectionTitle("Günlük hedefin")
        Segmented(goal, listOf(10, 20, 30).map { it to "$it soru" }, onChange = onGoal)
        SectionTitle("Hatırlatma")
        AppCard(padding = 0.0) {
            Column {
                ToggleRow("Günlük hatırlatma", "Her gün aynı saatte bildirim", remind, onRemind)
                if (remind) {
                    SettingsDivider()
                    TimeRow("Hatırlatma saati", hour, minute, onTime)
                }
            }
        }
        // Kullanım verisi (analitik.md): açık gelir
        SectionTitle(AnalyticsText.cardTitle)
        AppCard(padding = 0.0) { ToggleRow(AnalyticsText.toggle, AnalyticsText.toggleSub, share, onShare) }
    }
    Primary("Devam", onClick = onNext)
}

@Composable
private fun ColumnScope.Done(goal: Int, onStart: () -> Unit) {
    Column(
        Modifier.weight(1f).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(Modifier.padding(bottom = Space.s5.dp)) { SolfieSays("Her gün birlikte çalışalım!", size = 104.0, pose = SolfiePose.cheer) }
        Title("Hazırsın", Modifier.padding(bottom = Space.s3.dp))
        Text(
            "Günde $goal soru yeter. Doğru cevapladıkça yeni sorular açılır.",
            // ölçekten değil: metin en çok 300 (iOS)
            Modifier.widthIn(max = 300.dp),
            style = AppText.ui(FontSize.md).lineHeight(1.55), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
        )
    }
    Primary("Başlayalım", onClick = onStart)
}

/**
 * Canlı deneme: gerçek porte, gerçek klavye; doğru tuşu bulunca 1 sn sonra kendiliğinden sonraki adıma geçer. Yanlış
 * tuşun uyarısı ekranda kalır, yalnız yeni bir tuşa basınca değişir.
 */
@Composable
private fun ColumnScope.TryStep(note: String, noteY: Int, ledger: List<Int>, title: String, helpWrong: String, reveal: Boolean, onPass: () -> Unit) {
    var state by remember { mutableStateOf(AnswerState.pending) }
    var picked by remember { mutableStateOf<String?>(null) }
    // Web 21vh (en çok 190): vh pencerenin yüksekliği
    val screenHeight = LocalConfiguration.current.screenHeightDp.toDouble()
    // Doğrudan 1 sn sonra kendiliğinden sonraki adım; adımdan çıkılırsa (geri, atla) iptal olur
    LaunchedEffect(state) {
        if (state != AnswerState.correct) return@LaunchedEffect
        delay((OnboardingFlow.autoAdvanceDelay * 1000).toLong())
        onPass()
    }
    fun answer(n: String) {
        if (state == AnswerState.correct) return
        picked = n
        if (n == note) {
            state = AnswerState.correct
            Sound.play(Sounds.correctChime)
            Haptics.success()
        } else {
            state = AnswerState.wrong
            Sound.play(Sounds.wrongBuzz)
            Haptics.error()
        }
    }
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s3_5.dp)) {
        Title(title)
        val shape = rounded(Radius.lg)
        Box(
            // ölçekten değil: porte kutusu en az 170 (iOS); iOS'taki gibi kalan yeri doldurur (porte esnek, boşluk değil)
            Modifier.fillMaxWidth().weight(1f).heightIn(min = 170.dp)
                .background(ThemeColor.fill.color, shape).border(Hairline, ThemeColor.border.color, shape),
            contentAlignment = Alignment.Center,
        ) {
            MusicalStaffView(Clef.treble, noteY, ledgerLines = ledger, label = AccessibilityText.noteStaff(Clef.treble))
        }
        // ölçekten değil: mesaj alanı en az 48 (iOS)
        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            when (state) {
                AnswerState.correct -> Text(
                    "Doğru! Bu nota $note.", style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.greenText.color,
                )
                AnswerState.wrong -> Text(helpWrong, style = AppText.ui(FontSize.md).lineHeight(1.45), color = ThemeColor.redText.color)
                AnswerState.pending -> Text(
                    "Piyano tuşlarından birine dokun.", style = AppText.ui(FontSize.md).lineHeight(1.45), color = ThemeColor.textMuted.color,
                )
            }
        }
        QuizPianoView(
            Piano.quizKeys(answerState = state.rawValue, selectedNote = picked, showLabels = true),
            Piano.quizHeight(screenHeight, tall = false),
            // Doğru bulununca klavye kapanır; yanlıştan sonra hemen yeni tuşa basılabilir
            disabled = state == AnswerState.correct,
            isCorrect = if (reveal) { a -> a == note } else null,
        ) { k -> answer(k.answer) }
    }
}
