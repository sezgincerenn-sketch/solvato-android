// Uygulamanın kök görünümü (iOS AppRoot.swift). Sekme kökleri (Ana sayfa, İlerleme, Öğren, Profil) altta sekme çubuğuyla
// (tablette üstte kapsül); alt ekranlar sekmelerin üstünde, üst çubuklu ve çubuksuz (gezinme.md), sağdan kayarak açılır.
// Turlar (soru, akor, Ritmi Tut) ve tur sonucu tam ekran katman. Yol AppModel.nav'dan gelir.
// Sistem geri tuşu ve hareketi (android.md "Geri tuşu"): AppModel.systemBack; açık pencere, çıkış onayı ve tanıtım kendi
// geri dinleyicileriyle önce karşılar. Ana sayfada dinleyici kapalıdır: Android 13+ geri önizlemesi uygulamadan çıkışı
// gösterir. Telefonda yalnız soru ve akor turu yan döner (G-02); tablet her yönde. Tablette içerik en çok 1100 dp.
package com.solvato.app

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.solvato.app.widget.WidgetBridge
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.platform.LocalConfiguration
import com.solvato.app.design.AppTypeSize
import com.solvato.app.design.LocalAppearance
import com.solvato.app.design.TypeSizeLimit
import com.solvato.app.design.color
import com.solvato.app.screens.ChallengeGameScreen
import com.solvato.app.screens.ChordDuelScreen
import com.solvato.app.screens.ChordQuizScreen
import com.solvato.app.screens.DailyGameScreen
import com.solvato.app.screens.GameResultScreen
import com.solvato.app.screens.GamesListScreen
import com.solvato.app.screens.LessonScreen
import com.solvato.app.account.LocalAccount
import com.solvato.app.screens.ContactScreen
import com.solvato.app.ui.ConfirmDialog
import com.solvato.app.screens.RhythmTapScreen
import com.solvato.app.screens.StudyScreen
import com.solvato.app.screens.CelebrationView
import com.solvato.app.screens.HomeScreen
import com.solvato.app.screens.HelpScreen
import com.solvato.app.screens.NotesSettingsScreen
import com.solvato.app.screens.ProfileScreen
import com.solvato.app.screens.SettingsScreen
import com.solvato.app.screens.TeacherScreen
import com.solvato.app.ui.rememberAnnouncer
import com.solvato.app.ui.ToastView
import com.solvato.app.ui.SettingsGear
import com.solvato.app.screens.LegalPage
import com.solvato.app.screens.LegalScreen
import com.solvato.app.screens.OnboardingScreen
import com.solvato.app.screens.SplashScreen
import androidx.compose.ui.semantics.clearAndSetSemantics
import com.solvato.app.ui.CoachState
import com.solvato.app.ui.CoachmarkView
import com.solvato.app.ui.LocalCoach
import com.solvato.core.CoachStep
import com.solvato.app.screens.QuizScreen
import com.solvato.app.screens.ResultScreen
import com.solvato.app.ui.BottomTabs
import com.solvato.app.ui.LargeTitle
import com.solvato.app.ui.NavBar
import com.solvato.app.ui.NavTab
import com.solvato.app.ui.TabMetrics
import com.solvato.app.ui.TabletColumn
import com.solvato.app.ui.TopTabs
import com.solvato.app.ui.WhatsNewDialog
import com.solvato.app.ui.isTablet
import com.solvato.core.AccountText
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.Appearance
import com.solvato.core.Lessons
import com.solvato.core.Metrics
import com.solvato.core.TeacherSection
import com.solvato.core.Sounds
import com.solvato.core.ThemeColor

@Composable
fun AppRoot() {
    val model = observedModel()
    val v = model.nav.current
    val activity = LocalContext.current as? Activity
    val tablet = isTablet()
    val light = LocalAppearance.current == Appearance.light
    val view = LocalView.current

    // Durum ve gezinme çubuğu simgeleri temaya göre (kenardan kenara)
    SideEffect {
        activity?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = light
                isAppearanceLightNavigationBars = light
            }
        }
    }
    // Ekran yönü: telefonda yalnız soru ve akor turu yan döner
    SideEffect {
        activity?.requestedOrientation = when {
            tablet -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            v.allowsLandscape -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
            else -> ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        }
    }
    // Telefon yan çevrilince durum çubuğu gizlenir (iPhone'da da yan düzende görünmez); soru ekranındaki mesaj alanına yer
    // kalır (Ceren, 14 Aralık: ipucu kesiliyordu). Kenardan kaydırınca bir süre görünür. Dik ekranda ya da tablette geri gelir.
    val landscapePhone = !tablet && LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
    SideEffect {
        activity?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                if (landscapePhone) {
                    systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    hide(WindowInsetsCompat.Type.statusBars())
                } else {
                    show(WindowInsetsCompat.Type.statusBars())
                }
            }
        }
    }
    // Toplam çalışma süresi (iOS AppRoot): turlarda, oyunlarda ve derslerde, uygulama öndeyken sayılır. Ekran değişince
    // o ana kadarki süre eklenir; öne gelme ve arka plana geçme MainActivity onStart/onStop'ta (Android'de eksikti;
    // 15 Aralık: panelde süre hep 0'dı)
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(v) {
        model.updateStudyClock(lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED), System.currentTimeMillis() / 1000.0)
    }
    // Ana sayfa ipuçları: Ana sayfada, açılış/tanıtım/kutlama kapalıyken, bir kez (settings.coachDone)
    val coach = androidx.compose.runtime.remember { CoachState() }
    var coachIndex by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val showCoach = v == AppView.home && !model.showSplash && !model.showOnboarding && model.celebrate == null && !model.settings.coachDone
    SideEffect { coach.target = if (showCoach) CoachStep.home[coachIndex].target else null }

    // Ayarlar › Ses / Titreşim (G-07, G-08): kapalıysa hiçbir ses ya da titreşim yok
    SideEffect {
        if (Sound.enabled != model.settings.soundKeys) Sound.enabled = model.settings.soundKeys
        Haptics.enabled = model.settings.haptics
    }
    // Tur bitti: kutlama yoksa üç notalık melodi (kutlamanın kendi sesi kutlama ekranında)
    val rounds = model.roundsCompleted
    val seen = androidx.compose.runtime.remember { intArrayOf(rounds) }
    LaunchedEffect(rounds) {
        if (rounds != seen[0]) {
            seen[0] = rounds
            if (model.celebrate == null) Sound.play(Sounds.sessionDone)
        }
    }

    // Güncellemeyle gelen kullanıcıya kullanım verisi bildirimi: Ana sayfada, ipuçları bittikten sonra, bir kez
    val analytics = LocalAnalytics.current
    val account = LocalAccount.current
    val announcer = rememberAnnouncer()
    // Yenilikler penceresi (yenilikler.md): hesap taşıma penceresiyle üst üste gelmez; kullanım verisi bildirimi kapanınca
    val whatsNewOpen = model.whatsNewVisible && account?.askMove != true
    val noticeReady = analytics?.needsNotice == true && v == AppView.home && !model.overlayOpen && !whatsNewOpen && model.settings.coachDone
    LaunchedEffect(noticeReady) { if (noticeReady) analytics?.showNotice(announcer::post) }

    // Widget: istatistik, günlük hedef ya da tanıtım değişince (tur bitti, sıfırlama, eşitleme) yenilenir
    val widgetContext = LocalContext.current
    val widgetSnapshot = WidgetBridge.snapshot(model)
    LaunchedEffect(widgetSnapshot) { WidgetBridge.update(widgetContext, model) }

    // Sistem geri: Ana sayfada (kutlama yokken) dinleyici kapalı, sistem uygulamadan çıkar
    val handlesBack = !(v == AppView.home && model.celebrate == null) && !model.showSplash
    BackHandler(enabled = handlesBack) {
        if (!model.systemBack()) activity?.finish()
    }

    CompositionLocalProvider(LocalCoach provides coach) {
        Box(Modifier.fillMaxSize().background(ThemeColor.bg.color), contentAlignment = Alignment.TopCenter) {
            // Açılış ya da tanıtım açıkken alttaki ekranlar TalkBack'te okunmaz
            val covered = model.showSplash || model.showOnboarding
            Box(
                Modifier.fillMaxSize().widthIn(max = Metrics.appMaxWidth.dp)
                    .then(if (covered) Modifier.clearAndSetSemantics { } else Modifier),
            ) {
                if (!v.isFullScreen) {
                    Pages(model, tablet)
                } else {
                    // Tur ve tur sonucu: sekmelerin üstünde tam ekran
                    Box(Modifier.fillMaxSize().background(ThemeColor.bg.color)) {
                        if (v.confirmsExit) TypeSizeLimit(AppTypeSize.round) { Screen(model, v) } else Screen(model, v)
                    }
                }
            }
            model.celebrate?.let { c -> CelebrationView(c) { model.celebrate = null } }
            if (showCoach) {
                val target = CoachStep.home[coachIndex].target
                CoachmarkView(
                    CoachStep.home, coachIndex, coach.frames[target],
                    onNext = { coachIndex += 1 },
                    onBack = { coachIndex = maxOf(0, coachIndex - 1) },
                    onDone = {
                        model.editSettings { it.coachDone = true }
                        coachIndex = 0
                    },
                )
            }
            if (model.showOnboarding && !model.showSplash) {
                OnboardingScreen(model) { model.finishOnboarding(it) }
            }
            if (model.showSplash) SplashScreen { model.showSplash = false }
            // Güncellemeden sonra bir kez "Solfado'da yenilikler"
            if (whatsNewOpen) WhatsNewDialog(onClose = model::closeWhatsNew, onTry = model::tryWhatsNew)
            // Eski sürümden gelen hesap: ilerleme kullanıcının Drive'ına taşınır, izin istenir
            if (account?.askMove == true && !model.showSplash) {
                ConfirmDialog(
                    AccountText.moveTitle, AccountText.moveBody, pane = AccountText.moveTitle,
                    primary = AccountText.moveContinue, onPrimary = { account.allowMove(widgetContext) },
                    secondary = AccountText.moveLater, onSecondary = account::postponeMove, onBack = account::postponeMove,
                    primaryLast = true,
                )
            }
            analytics?.let { ToastView(it.toast, multiline = true) }
        }
    }
}

/** Sekme kökü ve sekme çubuğu */
@Composable
private fun TabsLayer(model: AppModel, v: AppView, tablet: Boolean) {
    observedModel() // değişince yeniden çizilsin (aynı model nesnesi parametre olarak atlanır)
    val active = NavTab.from(v.rawValue) ?: NavTab.home
    val select: (NavTab) -> Unit = { t -> model.selectTab(AppView.from(t.rawValue) ?: AppView.home) }
    if (tablet) {
        Box(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().statusBarsPadding().padding(top = TabMetrics.capsuleSpace.dp)) { TabRoot(model, v) }
            TopTabs(active, select)
        }
    } else {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).statusBarsPadding()) { TabRoot(model, v) }
            BottomTabs(active, select)
        }
    }
}

/** Sekmenin kök ekranı: İlerleme, Öğren, Profil büyük başlıklı; Ana sayfa başlıksız (kendi üst satırı var) */
@Composable
private fun TabRoot(model: AppModel, v: AppView) {
    observedModel() // değişince yeniden çizilsin (aynı model nesnesi parametre olarak atlanır)
    Column(Modifier.fillMaxSize()) {
        // Profil: Ayarlar yalnız başlığın sağındaki dişliden (gezinme.md R20)
        val context = androidx.compose.ui.platform.LocalContext.current
        if (v == AppView.dashboard) {
            // İlerleme: haftalık rapor sağdaki paylaş simgesinden (çözülmüş soru varken)
            val c = com.solvato.core.ProgressContent(model.stats, model.settings, model.now)
            LargeTitle(v.title) {
                if (c.hasAnswers) {
                    com.solvato.app.ui.ShareBarButton(com.solvato.core.AccessibilityText.shareWeeklyReport) {
                        com.solvato.app.ui.shareText(context, c.report.text)
                    }
                }
            }
        } else if (v == AppView.profile) {
            LargeTitle(v.title) { SettingsGear { model.go(AppView.settings) } }
        } else if (v != AppView.home) {
            LargeTitle(v.title)
        }
        Box(Modifier.weight(1f)) { Screen(model, v) }
    }
}

/**
 * Sekme kökleri ve alt ekranlar: alt ekran üst çubuk + ekran; ileri giderken sağdan gelir, geri dönerken sağa gider.
 * Sekmeler arası geçiş canlandırılmaz.
 */
@Composable
private fun Pages(model: AppModel, tablet: Boolean) {
    observedModel() // değişince yeniden çizilsin (aynı model nesnesi parametre olarak atlanır)
    val target = Page(model.nav.current, model.nav.stack.size)
    AnimatedContent(
        target,
        transitionSpec = {
            val forward = targetState.depth > initialState.depth
            val back = targetState.depth < initialState.depth
            val d = tween<androidx.compose.ui.unit.IntOffset>(PUSH_MS)
            when {
                forward -> slideInHorizontally(d) { it } togetherWith slideOutHorizontally(d) { -it / 3 }
                back -> slideInHorizontally(d) { -it / 3 } togetherWith slideOutHorizontally(d) { it }
                else -> EnterTransition.None togetherWith ExitTransition.None
            }
        },
        label = "alt ekran",
    ) { page ->
        if (page.view.isTab) {
            TabsLayer(model, page.view, tablet)
            return@AnimatedContent
        }
        Column(Modifier.fillMaxSize().background(ThemeColor.bg.color)) {
            val backLabel = model.nav.backTarget.title.takeIf { it.isNotEmpty() }
            if (!(page.view == AppView.duel && com.solvato.app.ui.NavBarState.hidden)) {
                NavBar(title(model, page.view), if (page.view == model.nav.current) backLabel else null) { model.systemBack() }
            }
            Box(Modifier.weight(1f)) { Screen(model, page.view) }
        }
    }
}

private data class Page(val view: AppView, val depth: Int)

/** iOS gezinme yığınının itme süresi (yaklaşık 0,35 sn) */
private const val PUSH_MS = 350

/** Üst çubuktaki başlık: ders ve öğretmen kodu içeriğe göre */
private fun title(model: AppModel, v: AppView): String = when (v) {
    AppView.lesson -> Lessons.byId(model.lessonId)?.title ?: v.title
    AppView.teacher -> TeacherSection.of(model.settings.teacherRole).title
    else -> v.title
}

/** Ekranlar (A3–A5'te gerçekleri gelir; şimdilik geçici ekran) */
@Composable
private fun Screen(model: AppModel, v: AppView) {
    observedModel() // değişince yeniden çizilsin (aynı model nesnesi parametre olarak atlanır)
    when (v) {
        AppView.study -> TabletColumn(width = Metrics.studyColumn) { StudyScreen(model) }
        AppView.lesson -> TabletColumn(width = Metrics.studyColumn) { LessonScreen(model) }
        // Her yeni tur (quizToken) ekranı sıfırdan kurar
        AppView.quiz -> key(model.quizToken) {
            QuizScreen(
                model, model.sessionQuestions, noHints = model.game != null,
                timerSeconds = if (model.settings.timer && model.game == null) AppModel.timerSeconds else null,
            )
        }
        AppView.result -> TabletColumn { ResultScreen(model) }
        AppView.home -> TabletColumn { HomeScreen(model) }
        AppView.privacy -> TabletColumn { LegalScreen(model, LegalPage.privacy) }
        AppView.profile -> TabletColumn { ProfileScreen(model) }
        AppView.dashboard -> com.solvato.app.screens.ProgressScreen(model)
        AppView.settings -> TabletColumn { SettingsScreen(model) }
        AppView.notes -> TabletColumn { NotesSettingsScreen(model) }
        AppView.help -> TabletColumn { HelpScreen(model) }
        AppView.teacher -> TabletColumn { TeacherScreen(model) }
        AppView.licenses -> TabletColumn { LegalScreen(model, LegalPage.licenses) }
        AppView.chordquiz -> key(model.quizToken) { ChordQuizScreen(model) }
        AppView.duel -> ChordDuelScreen(model)
        AppView.rhythmtap -> TabletColumn { key(model.quizToken) { RhythmTapScreen(model) } }
        AppView.games -> TabletColumn { GamesListScreen(model) }
        AppView.gameDaily -> TabletColumn { DailyGameScreen(model) }
        AppView.gameChallenge -> TabletColumn { ChallengeGameScreen(model) }
        AppView.gameresult -> TabletColumn { GameResultScreen(model) }
        AppView.contact -> TabletColumn { ContactScreen() }
    }
}
