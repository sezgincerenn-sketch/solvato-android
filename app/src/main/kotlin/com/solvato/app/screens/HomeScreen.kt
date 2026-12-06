// Ana sayfa (iOS Screens/HomeScreen.swift, web src/screens/HomeScreen.tsx + profile/LevelCard.tsx): üst satır (logo,
// seri, XP), seviye kartı, Bugün kartı (hedef çubuğu, Bugünün çalışması), Oyunlar kartı, konu kartları (yüzde halkası).
// Hangi kartın görüneceği ve bütün yazılar çekirdekteki HomeContent'ten (web'le aynı olduğu testli); burada yalnız çizim.
// Tanıtım açıkken aydınlatılan kart ortaya kaydırılır; tanıtım bitince sayfa başa döner.
package com.solvato.app.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.notation.ClefIconView
import com.solvato.app.observedModel
import com.solvato.app.ui.EaseOut
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Icon
import com.solvato.app.ui.Logo
import com.solvato.app.ui.LocalCoach
import com.solvato.app.ui.GoalBar
import com.solvato.app.ui.PercentRing
import com.solvato.app.ui.PillTone
import com.solvato.app.ui.PlayPath
import com.solvato.app.ui.StatPill
import com.solvato.app.ui.SvgShape
import com.solvato.app.ui.TopicLink
import com.solvato.app.ui.coachTarget
import com.solvato.app.ui.flameFlicker
import com.solvato.app.ui.isTablet
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.reduceMotion
import com.solvato.app.ui.rememberAnnouncer
import com.solvato.app.ui.rememberMemoryScroll
import com.solvato.app.ui.rounded
import com.solvato.core.AccessibilityText
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.BoxShadow
import com.solvato.core.BrandGradient
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.HomeContent
import com.solvato.core.IconName
import com.solvato.core.PaletteColor
import com.solvato.core.QuestionLevel
import com.solvato.core.Radius
import com.solvato.core.SpecialRound
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Tracking
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import java.util.Locale

/** Ekranın web'den gelen ölçüleri */
private object HomeMetrics {
    const val logo = 30.0
    const val streakIcon = 17.0
    const val rankBadge = 24.0
    /** Seri balonu hapların bu kadar altında, bu genişlikte */
    const val tipOffset = 44.0
    const val tipWidth = 240.0
    const val playBox = 40.0
    const val gameIcon = 36.0
    const val categoryIcon = 44.0
    const val levelBar = 6.0
    /** Soldaki ortam rengi: 220'lik daire, sol üstten (−60, 180) */
    const val glowSize = 220.0
    const val glowX = -60.0
    const val glowY = 180.0
}

@Composable
fun HomeScreen(model: AppModel) {
    observedModel()
    val c = HomeContent(model.stats, model.settings, model.todayDaily, model.now)
    val tablet = isTablet()
    // "Diğer konular" grubu; Profil'de "Diğer konuları da göster" açıksa açık gelir (sekmeye her gelişte)
    var showRest by remember { mutableStateOf(model.settings.showRestTopics) }
    var streakTip by remember { mutableStateOf(false) }
    var tipOpened by remember { mutableLongStateOf(0L) }
    val reduce = reduceMotion()
    val announcer = rememberAnnouncer()
    val scroll = rememberMemoryScroll(model, AppView.home)
    val coach = LocalCoach.current
    val coachTarget = coach?.target
    var viewport by remember { mutableStateOf(Rect.Zero) }

    fun setStreakTip(on: Boolean) {
        streakTip = on
        if (on) {
            tipOpened = System.nanoTime()
            announcer.post(c.streakTip)
        }
    }

    // Balon 3 sn sonra kapanır
    LaunchedEffect(streakTip) {
        if (!streakTip) return@LaunchedEffect
        delay((HomeContent.streakTipSeconds * 1000).toLong())
        streakTip = false
    }
    // Tanıtım: aydınlatılan öğe ortaya kaydırılır; bitince sayfa başa döner (web Coachmark)
    var hadCoach by remember { mutableStateOf(false) }
    LaunchedEffect(coachTarget) {
        if (coachTarget == null) {
            if (hadCoach) scroll.animateScrollTo(0, tween(200, easing = EaseOut))
            return@LaunchedEffect
        }
        hadCoach = true
        if (coachTarget == "nav" || coach == null) return@LaunchedEffect
        val r = snapshotFlow { coach.frames[coachTarget] }.filterNotNull().first()
        scroll.animateScrollBy(r.center.y - viewport.center.y, tween(200, easing = EaseOut))
    }

    val glow = PaletteColor.indigo500.opacity(0.12)
    Box(
        Modifier.fillMaxSize()
            .background(ThemeColor.bg.color)
            // Solda hafif ortam rengi (web radial-gradient rgba(99,102,241,0.12)): yarıçap en uzak köşe (110·√2), %70'te saydam
            .drawBehind {
                val s = HomeMetrics.glowSize.dp.toPx()
                val center = Offset(HomeMetrics.glowX.dp.toPx() + s / 2, HomeMetrics.glowY.dp.toPx() + s / 2)
                val r = (s / 2 * kotlin.math.sqrt(2f) * 0.7f)
                drawRect(
                    Brush.radialGradient(listOf(glow, Color.Transparent), center, r),
                    Offset(center.x - s / 2, center.y - s / 2), androidx.compose.ui.geometry.Size(s, s),
                )
            }
            .onGloballyPositioned { viewport = Rect(it.positionInRoot(), it.size.toSize()) }
            // Başka yere dokununca seri balonu kapanır (dokunuş alttaki öğeye de gider)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(pass = PointerEventPass.Initial)
                    if (streakTip && System.nanoTime() - tipOpened > 300_000_000L) streakTip = false
                }
            },
    ) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(scroll)
                .padding(top = Space.s6.dp, start = Space.s4.dp, end = Space.s4.dp),
        ) {
            Box(Modifier.zIndex(1f).padding(bottom = Space.s5.dp)) {
                TopBar(model, c, streakTip, reduce) { setStreakTip(!streakTip) }
            }
            c.greeting?.let { g ->
                Text(
                    g,
                    Modifier.offset(y = (-Space.s1).dp).padding(horizontal = Space.s0_5.dp).padding(bottom = Space.s2.dp),
                    style = AppText.ui(FontSize.lg, FontWeight.heavy).tracking(-0.02),
                    color = ThemeColor.text.color,
                )
            }
            Box(Modifier.padding(bottom = Space.s3.dp).coachTarget("level")) {
                LevelCardView(c) { model.openLevelSettings() }
            }
            Box(Modifier.padding(bottom = Space.s4.dp)) { TodayCard(model, c) }
            Box(Modifier.padding(bottom = Space.s5.dp).coachTarget("games")) { GamesCard(model, c) }
            Text(
                c.sectionTitle.uppercase(Locale.forLanguageTag("tr")),
                Modifier.padding(bottom = Space.s3.dp),
                style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(0.08),
                color = ThemeColor.textSubtle.color,
            )
            for (g in c.groups) {
                val title = g.restTitle
                if (title != null) {
                    RestHeader(title, showRest) { showRest = !showRest }
                    if (showRest) TopicList(model, g.rows, tablet)
                } else {
                    TopicList(model, g.rows, tablet)
                }
            }
        }
    }
}

// MARK: Üst satır

@Composable
private fun TopBar(model: AppModel, c: HomeContent, streakTip: Boolean, reduce: Boolean, onStreak: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        // Yer darsa önce logo küçülür (iOS layoutPriority −1)
        Box(Modifier.weight(1f)) { Logo(HomeMetrics.logo) }
        Box(Modifier.padding(start = Space.s2.dp), contentAlignment = Alignment.TopEnd) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                // Seri hapı altında kısa bilgi balonu açar; XP hapı Profil sekmesini açar
                val on = c.streak > 0
                StatPill(if (on) PillTone.orange else PillTone.muted, "${c.streak}", c.streakLabel, onClick = onStreak, hint = AccessibilityText.streakHint) {
                    Box(Modifier.alpha(if (on) 1f else 0.6f).flameFlicker(on)) {
                        Icon(IconName.flame, (if (on) ThemeColor.orangeText else ThemeColor.textMuted).color, size = HomeMetrics.streakIcon, fill = on)
                    }
                }
                StatPill(PillTone.amber, c.xpValue, c.xpLabel, onClick = { model.selectTab(AppView.profile) }) {
                    Box(Modifier.size(HomeMetrics.rankBadge.dp).background(PaletteColor.amber400.color, CircleShape), contentAlignment = Alignment.Center) {
                        Text("${c.rank.rank}", style = AppText.uiFixed(FontSize.sm, FontWeight.heavy), color = PaletteColor.black.color)
                    }
                }
            }
            // Seri balonu hapların altında, sağa hizalı; içerik üstünde durur, yer kaplamaz
            StreakTipLayer(streakTip, reduce, c.streakTip)
        }
    }
}

@Composable
private fun StreakTipLayer(shown: Boolean, reduce: Boolean, text: String) {
    AnimatedVisibility(
        shown,
        Modifier.layout { m, _ ->
            val p = m.measure(Constraints())
            layout(0, 0) { p.place(-p.width, HomeMetrics.tipOffset.dp.roundToPx()) }
        },
        enter = fadeIn(tween(if (reduce) 0 else 150)),
        exit = fadeOut(tween(if (reduce) 0 else 150)),
    ) {
        StreakTipBubble(text)
    }
}

/** Seri hapının altındaki kısa bilgi balonu (kullanici-testi-revize.md madde 3); büyük yazıda aşağı uzar */
@Composable
private fun StreakTipBubble(text: String) {
    val shape = rounded(Radius.md)
    Text(
        text,
        Modifier.width(HomeMetrics.tipWidth.dp)
            .boxShadow(BoxShadow(4.0, 20.0, PaletteColor.black.rgba.opacity(0.25)), shape)
            .background(ThemeColor.surface.color, shape)
            .border(Hairline, ThemeColor.borderStrong.color, shape)
            .padding(vertical = Space.s2_5.dp, horizontal = Space.s3.dp),
        style = AppText.ui(FontSize.sm).lineHeight(1.4),
        color = ThemeColor.text.color,
    )
}

// MARK: Bugün

@Composable
private fun TodayCard(model: AppModel, c: HomeContent) {
    val shape = rounded(Radius.xl)
    Column(
        Modifier.fillMaxWidth()
            .background(ThemeColor.fill.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .padding(Space.s5.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(bottom = Space.s2.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "BUGÜN", Modifier.weight(1f),
                style = AppText.ui(FontSize.xs, FontWeight.semibold).tracking(0.06), color = ThemeColor.textMuted.color,
            )
            Text(c.dailyText, style = AppText.mono(FontSize.sm, FontWeight.bold), color = ThemeColor.violetTextSoft.color)
        }
        GoalBar(c.goalSegments, c.goalBoxes, c.goalDone, c.goalLabel)
        Row(
            Modifier.padding(top = Space.s2.dp, bottom = Space.s4.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s1.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // ölçekten değil: alev 13 (web)
            if (c.goalDone) Icon(IconName.flame, ThemeColor.orangeText.color, size = 13.0, fill = true)
            Text(c.goalFooter, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
        }
        val btn = rounded(Radius.mdPlus)
        Row(
            Modifier.fillMaxWidth()
                .coachTarget("today")
                .plainClick { model.startQuiz(com.solvato.core.FilterCategory.all) }
                .boxShadow(BoxShadow(8.0, 28.0, PaletteColor.violet600.rgba.opacity(0.38)), btn)
                .cssGradient(BrandGradient.primary, btn)
                .border(Hairline, PaletteColor.violet300.opacity(0.35), btn)
                .padding(vertical = Space.s3_5.dp, horizontal = Space.s4.dp),
            horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
                Text(c.todayTitle, style = AppText.ui(FontSize.md, FontWeight.heavy), color = PaletteColor.white.color)
                Text(c.todaySub, style = AppText.ui(FontSize.sm), color = PaletteColor.violet100.opacity(0.85))
            }
            Box(
                Modifier.size(HomeMetrics.playBox.dp).background(ThemeColor.fillStronger.color, rounded(Radius.md)).clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                SvgShape(PlayPath, Modifier.size(Space.s4.dp), fill = PaletteColor.white.color)
            }
        }
    }
}

// MARK: Oyunlar

@Composable
private fun GamesCard(model: AppModel, c: HomeContent) {
    val shape = rounded(Radius.mdPlus)
    Row(
        Modifier.fillMaxWidth()
            .plainClick { model.go(AppView.games) }
            .background(PaletteColor.green500.opacity(0.06), shape)
            .border(Hairline, PaletteColor.green500.opacity(0.3), shape)
            .padding(vertical = Space.s2_5.dp, horizontal = Space.s3_5.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(HomeMetrics.gameIcon.dp).background(PaletteColor.green500.opacity(0.14), rounded(Radius.md)),
            contentAlignment = Alignment.Center,
        ) {
            // ölçekten değil: ikon 19 (web)
            Icon(IconName.trophy, ThemeColor.greenText.color, size = 19.0)
        }
        Column(Modifier.weight(1f)) {
            Text("Oyunlar", style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
            Text(
                "Meydan okuma ve düello", style = AppText.ui(FontSize.xs), color = ThemeColor.textMuted.color,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            c.gamesBadge,
            Modifier.background(if (c.gamesDone) ThemeColor.fillStrong.color else PaletteColor.green500.opacity(0.14), rounded(Radius.pill))
                .padding(vertical = Space.s1.dp, horizontal = Space.s2_5.dp),
            style = AppText.ui(FontSize.xs, FontWeight.bold),
            color = (if (c.gamesDone) ThemeColor.textMuted else ThemeColor.greenText).color,
            maxLines = 1,
        )
    }
}

// MARK: Konular

@Composable
private fun RestHeader(title: String, open: Boolean, onClick: () -> Unit) {
    val line = ThemeColor.border.color
    Row(
        Modifier.fillMaxWidth()
            .padding(bottom = Space.s2_5.dp)
            .heightIn(min = com.solvato.core.Touch.min.dp)
            .plainClick(onClick = onClick)
            .drawBehind { drawRect(line, size = androidx.compose.ui.geometry.Size(size.width, Hairline.toPx())) }
            .padding(top = Space.s2.dp)
            .clearAndSetSemantics {
                contentDescription = title
                stateDescription = if (open) "Açık" else "Kapalı"
                role = Role.Button
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val style = AppText.ui(FontSize.sm, FontWeight.semibold)
        Text(title, Modifier.weight(1f), style = style, color = ThemeColor.textMuted.color)
        Text(if (open) "▴" else "▾", style = style, color = ThemeColor.textMuted.color)
    }
}

@Composable
private fun TopicList(model: AppModel, rows: List<HomeContent.Row>, tablet: Boolean) {
    val gap = if (tablet) Space.s3 else Space.s2_5
    Column(Modifier.padding(bottom = Space.s6.dp), verticalArrangement = Arrangement.spacedBy(gap.dp)) {
        for (pair in rows.chunked(if (tablet) 2 else 1)) {
            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
                for (row in pair) Box(Modifier.weight(1f).fillMaxHeight()) { TopicRow(model, row) }
                if (pair.size == 1 && tablet) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun TopicRow(model: AppModel, row: HomeContent.Row) {
    when (row) {
        is HomeContent.Row.CategoryRow -> {
            val cat = row.category
            // Tanıtım hedefi yalnız Sol anahtarı kartında (web data-coach)
            val m = if (cat.key == com.solvato.core.FilterCategory.treble) Modifier.coachTarget("categories") else Modifier
            Box(m) { CategoryCard(cat) { model.startQuiz(cat.key) } }
        }
        is HomeContent.Row.LinkRow -> {
            val l = row.link
            TopicLink(l.color, l.icon, l.title, l.sub, acc = l.acc) {
                model.go(if (l.round == SpecialRound.chords) AppView.chordquiz else AppView.rhythmtap)
            }
        }
    }
}

/** Konu kartı: renkli ikon kutusu, ad ve alt yazı, konudaki doğruluk (yüzde halkası), küçük ▶; kartın tamamı turu başlatır */
@Composable
private fun CategoryCard(cat: HomeContent.Category, onClick: () -> Unit) {
    val base = cat.color.base
    val shape = rounded(Radius.mdPlus)
    val iconShape = rounded(Radius.md)
    Row(
        Modifier.fillMaxSize()
            .plainClick(onClick = onClick)
            .background(ThemeColor.fill.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .padding(vertical = Space.s2_5.dp, horizontal = Space.s4.dp)
            .semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(Space.s3_5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(HomeMetrics.categoryIcon.dp)
                .cssGradient(listOf(base.opacity(0x28 / 255.0), base.opacity(0x14 / 255.0)), iconShape)
                .border(Hairline, base.opacity(0x33 / 255.0), iconShape)
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            when (val i = cat.icon) {
                // ölçekten değil: ikon 24 / 22 (web)
                is HomeContent.Category.IconKind.ClefIcon -> ClefIconView(i.clef, 24.0, color = base.color)
                HomeContent.Category.IconKind.Speaker -> Icon(IconName.speaker, base.color, size = 22.0)
                is HomeContent.Category.IconKind.Symbol -> Text(i.text, style = AppText.uiFixed(FontSize.lg), color = base.color)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
            Text(cat.label, style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color)
            Text(cat.sub, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
        }
        PercentRing(cat.acc, base)
        // Basılınca tur başladığı belli olsun (R17); ölçekten değil: üçgen 10
        SvgShape(PlayPath, Modifier.size(10.dp).clearAndSetSemantics { }, fill = ThemeColor.textFaint.color)
    }
}

/**
 * Seviye kartı (web LevelCard): Başlangıç / Orta / İleri ve bir sonraki seviyeye ilerleme. Basılabiliyorsa sağda "›"
 * (R17): Ana sayfada Ayarlar'ı seviye penceresi açık olarak açar (kullanici-testi-revize-2.md §3).
 */
@Composable
fun LevelCardView(content: HomeContent, onClick: (() -> Unit)? = null) {
    val shape = rounded(Radius.lg)
    Column(
        Modifier.fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.plainClick(onClick = onClick).clearAndSetSemantics {
                        contentDescription = "Seviye: ${content.levelLabel}. Ayarları aç"
                        role = Role.Button
                    }
                } else {
                    Modifier
                },
            )
            .background(ThemeColor.fill.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .padding(Space.s4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "SEVİYE", style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(Tracking.label),
                    color = ThemeColor.textSubtle.color,
                )
                Text(content.levelLabel, style = AppText.ui(FontSize.lg, FontWeight.heavy).tracking(-0.02), color = ThemeColor.text.color)
            }
            Row(
                Modifier.clearAndSetSemantics { contentDescription = "3 seviyeden ${content.level}." },
                horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
            ) {
                for (k in 1..3) {
                    val lv = content.level
                    Text(
                        QuestionLevel.label(k),
                        Modifier.background(
                            when {
                                k == lv -> PaletteColor.violet600.color
                                k < lv -> PaletteColor.violet500.opacity(0.25)
                                else -> ThemeColor.fillStrong.color
                            },
                            rounded(Radius.pill),
                        ).padding(vertical = Space.s1.dp, horizontal = Space.s2_5.dp),
                        style = AppText.ui(FontSize.xs, FontWeight.bold),
                        color = when {
                            k == lv -> PaletteColor.white.color
                            k < lv -> ThemeColor.violetTextSoft.color
                            else -> ThemeColor.textMuted.color
                        },
                        maxLines = 1,
                    )
                }
            }
            if (onClick != null) Text("›", style = AppText.ui(FontSize.lg), color = ThemeColor.textFaint.color)
        }
        content.levelPct?.let { pct ->
            val pill = rounded(Radius.pill)
            val a = PaletteColor.violet600.color
            val b = PaletteColor.violet400.color
            Box(Modifier.padding(top = Space.s3.dp).fillMaxWidth().height(HomeMetrics.levelBar.dp).background(ThemeColor.fillStrong.color, pill)) {
                Box(Modifier.fillMaxWidth((pct / 100).toFloat()).fillMaxHeight().background(Brush.horizontalGradient(listOf(a, b)), pill))
            }
        }
        Text(content.levelNote, Modifier.padding(top = Space.s2.dp), style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
    }
}
