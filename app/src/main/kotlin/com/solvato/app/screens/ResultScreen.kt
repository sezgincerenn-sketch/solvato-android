// Tur sonucu (iOS Screens/ResultScreen.swift, web src/screens/ResultScreen.tsx): yıldızlar, "Tur bitti · …", Solfie'nin
// ipucu ya da rekor haberi, doğruluk halkası, XP ve ortalama süre, ünvan kartı, zayıf turda (%60 altı) "Öğren'de çalış:
// <ders>", "Hatalarını tekrar et" / "Yeni tur" ve "Bitir". Yazılar çekirdekteki ResultContent'ten (testli). Kutlama
// penceresi (CelebrationView) ve ünvan kartı (RankCardView, Profil'de de) aynı dosyada.
// Tek seferlik "Serini koru" (hatırlatma) ve "Serini ana ekranda gör" (widget önerisi, "Nasıl eklenir?" penceresi) kartları
// Solfie'nin altında. Koşullar tutunca ~1 sn sonra "Solfado'yu beğendin mi?" penceresi (puan-ver.md; iOS'ta Apple'ın
// penceresi, android.md "Bilinçli farklar"); "Puan ver" Google Play'deki Solfado sayfasını açar.
package com.solvato.app.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.AppCard
import com.solvato.app.ui.ButtonVariant
import com.solvato.app.Reminder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import com.solvato.app.Sound
import com.solvato.app.rememberReminderEnabler
import com.solvato.app.widget.WidgetBridge
import com.solvato.core.ReminderOffer
import com.solvato.core.ReminderText
import com.solvato.core.WidgetOffer
import com.solvato.core.ReviewAsk
import com.solvato.core.AppStoreLink
import com.solvato.app.ui.ConfirmDialog
import android.content.Intent
import android.net.Uri
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.observedModel
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Icon
import com.solvato.app.ui.PlayPath
import com.solvato.app.ui.ScoreRing
import com.solvato.app.ui.Solfie
import com.solvato.app.ui.SolfiePose
import com.solvato.app.ui.SolfieSays
import com.solvato.app.ui.Stars
import com.solvato.app.ui.SvgShape
import com.solvato.app.ui.fadeInUpOnAppear
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.reduceMotion
import com.solvato.app.ui.rounded
import com.solvato.core.AccessibilityText
import com.solvato.core.AppModel
import com.solvato.core.BoxShadow
import com.solvato.core.Brand
import com.solvato.core.BrandGradient
import com.solvato.core.Celebration
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.PaletteColor
import com.solvato.core.ProfileText
import com.solvato.core.Radius
import com.solvato.core.RankInfo
import com.solvato.core.Ranks
import com.solvato.core.ResultContent
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Tracking
import com.solvato.core.celebrationAutoClose
import com.solvato.core.rows
import com.solvato.core.sound
import com.solvato.core.trNumber
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.pow
import kotlin.math.sqrt

/** Ekranın web'den gelen ölçüleri */
private object ResultMetrics {
    const val starSize = 52.0
    const val ringGlow = 80.0
    const val topGlowW = 320.0
    const val topGlowH = 220.0
    const val primaryMin = 56.0
    const val studyMin = 52.0
    const val finishMin = 46.0
    const val celebrationWidth = 340.0
}

@Composable
fun ResultScreen(model: AppModel) {
    observedModel()
    val c = remember(model.lastResults, model.lastPoints, model.stats.totalPoints) {
        ResultContent.make(
            answers = model.lastResults, key = model.lastSpecial?.rawValue ?: model.currentCategory.rawValue, points = model.lastPoints,
            stars = model.lastStars.stars, previousBest = model.lastStars.best, totalXp = model.stats.totalPoints,
            questions = model.sessionQuestions,
        )
    }
    val context = LocalContext.current
    val reminders = rememberReminderEnabler()
    /** R8 "Serini koru" kartı ve izin verilmezse karttaki not */
    var offer by remember { mutableStateOf(false) }
    var offerMsg by remember { mutableStateOf("") }
    /** Widget önerisi kartı ve "Nasıl eklenir?" penceresi */
    var widgetOffer by remember { mutableStateOf(false) }
    var widgetHowTo by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // Bir kez: gösterildiği an işaretlenir (kutlama açıksa kart altında bekler)
        if (ReminderOffer.shouldOffer(model.settings, model.stats.streak)) {
            offer = true
            model.editSettings { it.reminderOffered = true }
            return@LaunchedEffect
        }
        // Widget önerisi: ekli widget yoksa, hatırlatma teklifiyle aynı turda değil; bir kez
        if (model.settings.widgetOffered) return@LaunchedEffect
        if (WidgetOffer.shouldOffer(model.settings, model.streak, model.dailySolved, WidgetBridge.installed(context), offer)) {
            widgetOffer = true
            model.editSettings { it.widgetOffered = true }
        }
    }
    if (widgetHowTo) WidgetHowToSheet { widgetHowTo = false }
    /** Puan ver penceresi: sonuç önce görünsün; testlerde ve ekran görüntüsü alımında model kapalı (TestScenario) */
    var reviewAsk by remember { mutableStateOf(false) }
    val version = remember { runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "" }
    LaunchedEffect(Unit) {
        if (!model.reviewAskDue(version)) return@LaunchedEffect
        delay((ReviewAsk.delay * 1000).toLong())
        reviewAsk = true
        model.markReviewAsked(version)
    }
    val violet = PaletteColor.violet500.opacity(0.3)
    Box(
        Modifier.fillMaxSize()
            .background(ThemeColor.bg.color)
            // Üstte mor parıltı: 320 × 220 elips, merkezden %70'te saydam
            .drawBehind {
                val w = ResultMetrics.topGlowW.dp.toPx()
                val h = ResultMetrics.topGlowH.dp.toPx()
                val left = (size.width - w) / 2
                scale(1f, h / w, pivot = Offset(size.width / 2, h / 2)) {
                    drawCircle(
                        Brush.radialGradient(listOf(violet, Color.Transparent), Offset(size.width / 2, h / 2), w / 2 * 0.7f),
                        w / 2, Offset(left + w / 2, h / 2),
                    )
                }
            },
    ) {
        Column(
            Modifier.fillMaxSize()
                .verticalScroll(rememberScrollState())
                .safeDrawingPadding()
                .fadeInUpOnAppear()
                .padding(top = Space.s9.dp, start = Space.s5.dp, end = Space.s5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // TalkBack: başlık, doğruluk, yıldız ve XP başlıkta tek seferde okunur
            Box(Modifier.padding(bottom = Space.s3_5.dp).clearAndSetSemantics { }) { Stars(c.stars, ResultMetrics.starSize, animate = true) }
            Text(
                c.title,
                Modifier.padding(bottom = Space.s1.dp).clearAndSetSemantics {
                    contentDescription = AccessibilityText.join(
                        listOf(c.title, "%${c.pct} doğru", AccessibilityText.stars(c.stars), if (c.points > 0) "+${c.points} XP" else null),
                    )
                    heading()
                },
                style = AppText.ui(FontSize.xl, FontWeight.heavy).tracking(-0.03),
                color = ThemeColor.text.color,
                textAlign = TextAlign.Center,
            )
            Text(
                c.categoryLabel,
                Modifier.padding(bottom = Space.s1_5.dp),
                style = AppText.ui(FontSize.sm, FontWeight.medium),
                color = ThemeColor.textSubtle.color,
            )
            Box(Modifier.padding(top = Space.s1.dp, bottom = Space.s5.dp)) {
                SolfieSays(c.solfieText, amber = c.newBest, pose = if (c.newBest) SolfiePose.cheer else SolfiePose.idle)
            }
            AnimatedVisibility(offer, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.padding(bottom = Space.s5.dp)) {
                    ReminderOfferCard(offerMsg, onDecline = { offer = false }) {
                        // İzin istenir, hatırlatma şimdiki saate kurulur; izin yoksa kapalı kalır ve kartta not
                        val now = java.time.LocalTime.now()
                        reminders.enable(now.hour, now.minute) { ok ->
                            if (ok) {
                                model.editSettings {
                                    it.reminder = true
                                    it.reminderHour = now.hour
                                    it.reminderMinute = now.minute
                                }
                                offer = false
                            } else {
                                offerMsg = ReminderText.permissionOff
                            }
                        }
                    }
                }
            }
            AnimatedVisibility(widgetOffer, enter = fadeIn(), exit = fadeOut()) {
                Box(Modifier.padding(bottom = Space.s5.dp)) {
                    WidgetOfferCard(onDecline = { widgetOffer = false }) { widgetHowTo = true }
                }
            }
            val ringGlow = PaletteColor.violet500.opacity(0.4)
            ScoreRing(
                c.correct, c.total,
                Modifier.padding(bottom = Space.s7.dp).drawBehind {
                    // web: inset −10 daire, radial-gradient(circle, violet .4 0%, saydam 65%); yarıçap en uzak köşe 80·√2
                    // ölçekten değil: parıltı halkadan 10 taşar (web inset −10)
                    val r = size.width / 2 + 10.dp.toPx()
                    drawCircle(
                        Brush.radialGradient(listOf(ringGlow, Color.Transparent), center, (ResultMetrics.ringGlow * sqrt(2.0) * 0.65).dp.toPx()),
                        r,
                    )
                },
                label = "%${c.pct}", caption = "Doğruluk", detail = "${c.correct}/${c.total} doğru",
            )
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(bottom = Space.s4.dp),
                horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
            ) {
                StatBox(Modifier.weight(1f), "+${c.points}", "XP", ThemeColor.amberText, PaletteColor.amber500) {
                    Icon(IconName.sparkles, ThemeColor.amberText.color, size = 20.0)
                }
                StatBox(Modifier.weight(1f), c.timeValue, c.timeLabel, ThemeColor.blueText, PaletteColor.blue400) {
                    ClockIcon(ThemeColor.blueText.color)
                }
            }
            Box(Modifier.padding(bottom = Space.s4.dp)) { RankCardView(c.totalXp, c.points) }
            Column(Modifier.fillMaxWidth().padding(bottom = Space.s7.dp), verticalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
                // kullanici-testi-revize-2.md §1: zayıf turda ilgili ders, ikincil düğme
                val l = c.studyLesson
                val t = c.studyTitle
                if (l != null && t != null) {
                    val shape = rounded(Radius.lg)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = ResultMetrics.studyMin.dp)
                            .plainClick { model.studyFromResult(l.id) }
                            .background(PaletteColor.violet500.opacity(0.12), shape)
                            .border(Hairline, PaletteColor.violet500.opacity(0.35), shape)
                            .padding(horizontal = Space.s4.dp),
                        horizontalArrangement = Arrangement.spacedBy(Space.s2.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(IconName.bookOpen, ThemeColor.violetText.color, size = 18.0)
                        Text(t, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.violetText.color, textAlign = TextAlign.Center)
                    }
                }
                val shape = rounded(Radius.lg)
                Row(
                    Modifier.fillMaxWidth().heightIn(min = ResultMetrics.primaryMin.dp)
                        .plainClick { if (c.hasWrong) model.retryWrong() else model.retry() }
                        .boxShadow(BoxShadow(6.0, 28.0, PaletteColor.violet600.rgba.opacity(0.5)), shape)
                        .cssGradient(BrandGradient.primaryFlat, shape)
                        .border(Hairline, PaletteColor.violet500.opacity(0.3), shape),
                    horizontalArrangement = Arrangement.spacedBy(Space.s2.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SvgShape(PlayPath, Modifier.size(Space.s4.dp), fill = PaletteColor.violet100.color)
                    Text(c.primaryTitle, style = AppText.ui(FontSize.md, FontWeight.bold).tracking(-0.01), color = Brand.onPrimary.color)
                }
                val fin = rounded(Radius.md)
                Box(
                    Modifier.fillMaxWidth().heightIn(min = ResultMetrics.finishMin.dp)
                        .plainClick { model.back() }
                        .background(ThemeColor.fill.color, fin)
                        .border(Hairline, ThemeColor.border.color, fin),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Bitir", style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.textSubtle.color)
                }
            }
        }
        if (reviewAsk) {
            ConfirmDialog(
                ReviewAsk.title, ReviewAsk.text, pane = ReviewAsk.title,
                primary = ReviewAsk.rate,
                onPrimary = {
                    reviewAsk = false
                    model.markReviewAsked(version, rated = true)
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(AppStoreLink.url))) }
                },
                secondary = ReviewAsk.later, onSecondary = { reviewAsk = false },
                onBack = { reviewAsk = false },
            )
        }
    }
}

@Composable
private fun StatBox(modifier: Modifier, value: String, label: String, text: ThemeColor, tint: PaletteColor, icon: @Composable () -> Unit) {
    val shape = rounded(Radius.lg)
    Column(
        modifier.fillMaxHeight()
            .background(tint.opacity(0.08), shape)
            .border(Hairline, tint.opacity(0.2), shape)
            .padding(vertical = Space.s3_5.dp, horizontal = Space.s2_5.dp)
            .semantics(mergeDescendants = true) { },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s1.dp),
    ) {
        icon()
        Text(value, style = AppText.mono(FontSize.md, FontWeight.heavy), color = text.color)
        Text(
            label.uppercase(Locale.forLanguageTag("tr")),
            style = AppText.ui(FontSize.xs, FontWeight.semibold).tracking(0.05),
            color = ThemeColor.textSubtle.color,
        )
    }
}

/** Saat ikonu (web: circle r10 + polyline 12 6 12 12 16 14) */
@Composable
private fun ClockIcon(color: Color) {
    // ölçekten değil: ikon 20 (web)
    Canvas(Modifier.size(20.dp)) {
        val s = size.width / 24f
        scale(s, pivot = Offset.Zero) {
            drawCircle(color, 10f, Offset(12f, 12f), style = Stroke(2f))
            val p = Path().apply {
                moveTo(12f, 6f)
                lineTo(12f, 12f)
                lineTo(16f, 14f)
            }
            drawPath(p, color, style = Stroke(2f, cap = StrokeCap.Round))
        }
    }
}

/** Ünvan kartı (web RankCard): rozet, "Ünvan · 5/15", ad, XP, ilerleme ve kalan XP; profilde ünvan listesiyle (detailed) */
@Composable
fun RankCardView(xp: Int, gained: Int = 0, detailed: Boolean = false) {
    val r = Ranks.from(xp)
    val shape = rounded(Radius.lg)
    Column(
        Modifier.fillMaxWidth()
            .background(PaletteColor.amber500.opacity(0.07), shape)
            .border(Hairline, PaletteColor.amber500.opacity(0.25), shape)
            .padding(Space.s4.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s3.dp), verticalAlignment = Alignment.CenterVertically) {
            // ölçekten değil: rozet 40 (web)
            Box(Modifier.size(40.dp).background(PaletteColor.amber400.color, CircleShape).clearAndSetSemantics { }, contentAlignment = Alignment.Center) {
                Text("${r.rank}", style = AppText.uiFixed(FontSize.lg, FontWeight.heavy), color = PaletteColor.black.color)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "ÜNVAN · ${r.rank}/${Ranks.all.size}",
                    style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(Tracking.label),
                    color = ThemeColor.textSubtle.color,
                )
                Text(r.label, style = AppText.ui(FontSize.lg, FontWeight.heavy), color = ThemeColor.text.color)
            }
            Text("$xp XP", style = AppText.mono(FontSize.sm, FontWeight.bold), color = ThemeColor.amberText.color, maxLines = 1)
        }
        val pill = rounded(Radius.pill)
        val a = PaletteColor.amber500.color
        val b = PaletteColor.amber300.color
        // ölçekten değil: ilerleme çizgisi 6 (web)
        Box(Modifier.padding(top = Space.s3.dp).fillMaxWidth().height(6.dp).background(ThemeColor.fillStrong.color, pill)) {
            Box(Modifier.fillMaxWidth(r.pct / 100f).fillMaxHeight().background(Brush.horizontalGradient(listOf(a, b)), pill))
        }
        Text(
            (if (gained > 0) "Bu turda +$gained XP. " else "") +
                (r.nextLabel?.let { "$it ünvanına ${r.toNext} XP kaldı." } ?: "En üst ünvandasın."),
            Modifier.padding(top = Space.s2.dp),
            style = AppText.ui(FontSize.sm),
            color = ThemeColor.textMuted.color,
        )
        if (detailed) RankList(r)
    }
}

@Composable
private fun RankList(r: RankInfo) {
    val vis = ProfileText.visibleRanks(r.rank)
    Column(
        Modifier.padding(top = Space.s3.dp).semantics { contentDescription = "${Ranks.all.size} ünvandan ${r.rank}." },
        verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp),
    ) {
        vis.forEachIndexed { k, i ->
            if (k > 0 && i - vis[k - 1] > 1) {
                Text("⋮", Modifier.padding(start = Space.s1.dp).clearAndSetSemantics { }, color = ThemeColor.textFaint.color)
            }
            val done = i + 1 < r.rank
            val cur = i + 1 == r.rank
            val fg = (if (cur) ThemeColor.text else if (done) ThemeColor.textMuted else ThemeColor.textSubtle).color
            val style = AppText.ui(FontSize.sm, if (cur) FontWeight.bold else FontWeight.medium)
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    // ölçekten değil: sıra rozeti 18 (web)
                    Modifier.size(18.dp)
                        .background(
                            if (cur) PaletteColor.amber400.color else if (done) PaletteColor.amber500.opacity(0.25) else ThemeColor.fillStrong.color,
                            CircleShape,
                        )
                        .clearAndSetSemantics { },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (done) "✓" else "${i + 1}",
                        // ölçekten değil: web 11
                        style = AppText.uiFixed(11.0, FontWeight.bold),
                        color = if (cur) PaletteColor.black.color else ThemeColor.amberText.color,
                    )
                }
                Text(Ranks.all[i].second, Modifier.weight(1f), style = style, color = fg)
                Text(
                    "${trNumber(Ranks.all[i].first.toDouble())} XP",
                    style = AppText.mono(FontSize.xs),
                    color = ThemeColor.textSubtle.color,
                )
            }
        }
    }
}

// MARK: Kutlama

/** Kutlama penceresi (web Celebration): yeni ünvan, yeni seviye, günlük hedef, seri; konfeti; 6,5 sn sonra kapanır */
@Composable
fun CelebrationView(data: Celebration, onClose: () -> Unit) {
    val reduce = reduceMotion()
    val close by rememberUpdatedState(onClose)
    val scale = remember { Animatable(if (reduce) 1f else 0.8f) }
    val alpha = remember { Animatable(if (reduce) 1f else 0f) }
    LaunchedEffect(Unit) {
        Sound.play(data.sound)
        if (!reduce) {
            // spring(response 0,45, sönüm 0,7)
            val spec = spring<Float>(dampingRatio = 0.7f, stiffness = 195f)
            coroutineScope {
                launch { scale.animateTo(1f, spec) }
                launch { alpha.animateTo(1f, spec) }
            }
        }
    }
    LaunchedEffect(Unit) {
        delay((celebrationAutoClose * 1000).toLong())
        close()
    }
    // Sistem geri tuşu kutlamayı kapatır (AppModel.systemBack)
    Box(
        Modifier.fillMaxSize()
            .background(PaletteColor.slate950.opacity(0.72))
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose)
            .semantics { paneTitle = "Kutlama" },
        contentAlignment = Alignment.Center,
    ) {
        if (!reduce) Confetti()
        val shape = rounded(Radius.lg)
        Column(
            Modifier.padding(Space.s6.dp)
                .widthIn(max = ResultMetrics.celebrationWidth.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                    // ölçekten değil: 14 aşağıdan belirir (web celebratePop)
                    translationY = (1 - alpha.value) * 14.dp.toPx()
                    this.alpha = alpha.value
                }
                .boxShadow(BoxShadow(20.0, 60.0, PaletteColor.black.rgba.opacity(0.5)), shape)
                .background(ThemeColor.surface.color, shape)
                .border(Hairline, PaletteColor.violet500.opacity(0.35), shape)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
                .padding(top = Space.s6.dp, start = Space.s5.dp, end = Space.s5.dp, bottom = Space.s5.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.padding(bottom = Space.s2.dp)) { Solfie(88.0, SolfiePose.cheer) }
            Text(
                "Harika iş!",
                Modifier.padding(bottom = Space.s3_5.dp).semantics { heading() },
                style = AppText.ui(FontSize.lg, FontWeight.heavy),
                color = ThemeColor.text.color,
            )
            Column(Modifier.padding(bottom = Space.s4.dp), verticalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                for (r in data.rows) {
                    val box = rounded(Radius.md)
                    val col = r.color.color
                    Row(
                        Modifier.fillMaxWidth()
                            .background(ThemeColor.fill.color, box)
                            .border(Hairline, col.copy(alpha = col.alpha * 0x44 / 255f), box)
                            .padding(vertical = Space.s2_5.dp, horizontal = Space.s3_5.dp)
                            // TalkBack: kazanılan her şey tek öğe
                            .semantics(mergeDescendants = true) { },
                        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(r.icon, col, size = 28.0, fill = r.filled)
                        Column(Modifier.weight(1f)) {
                            Text(r.title, style = AppText.ui(FontSize.md, FontWeight.bold), color = col)
                            Text(r.sub, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
                        }
                    }
                }
            }
            val btn = rounded(Radius.md)
            Box(
                Modifier.fillMaxWidth().plainClick(onClick = onClose).cssGradient(BrandGradient.primaryFlat, btn).padding(Space.s3.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Devam", style = AppText.ui(FontSize.md, FontWeight.bold), color = Brand.onPrimary.color)
            }
        }
    }
}

/** Konfeti: 46 parça, renkler sırayla, yukarıdan düşer ve döner (web confettiFall) */
@Composable
private fun Confetti() {
    data class Piece(val left: Float, val dx: Float, val rot: Float, val dur: Float, val delay: Float, val size: Float, val color: Color, val round: Boolean)
    val colors = listOf(
        PaletteColor.violet500, PaletteColor.violet400, PaletteColor.amber300, PaletteColor.green400, PaletteColor.pink400, PaletteColor.blue400,
    ).map { it.color }
    val pieces = remember {
        val r = java.util.Random()
        List(46) { i ->
            Piece(
                left = r.nextFloat(), dx = (r.nextFloat() - 0.5f) * 160, rot = 360 + r.nextFloat() * 720,
                dur = 2.2f + r.nextFloat() * 1.6f, delay = r.nextFloat() * 0.5f, size = 6 + r.nextFloat() * 7,
                color = colors[i % colors.size], round = i % 3 == 0,
            )
        }
    }
    var t by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            t = now - start
            if (t > 4_500_000_000L) break
        }
    }
    Canvas(Modifier.fillMaxSize().clearAndSetSemantics { }) {
        val sec = t / 1e9f
        for (p in pieces) {
            val k = ((sec - p.delay) / p.dur).coerceIn(0f, 1f)
            // cubic-bezier(0.25, 0.6, 0.4, 1) yaklaşık: hızlı başlar, yavaşlar
            val e = 1 - (1 - k).toDouble().pow(2.2).toFloat()
            val x = p.left * size.width + p.dx.dp.toPx() * e
            // ölçekten değil: ekranın 20 üstünden düşer (web confettiFall)
            val y = -20.dp.toPx() + (size.height * 1.05f + 20.dp.toPx()) * e
            val w = p.size.dp.toPx()
            val h = if (p.round) w else w * 1.6f
            translate(x, y) {
                rotate(p.rot * e, pivot = Offset.Zero) {
                    if (p.round) drawOval(p.color, Offset(-w / 2, -h / 2), Size(w, h))
                    // ölçekten değil: konfeti köşesi 2 (web)
                    else drawRoundRect(p.color, Offset(-w / 2, -h / 2), Size(w, h), CornerRadius(2.dp.toPx()))
                }
            }
        }
    }
}

/** R8: hatırlatma kapalıyken ilk seri gününde "Serini koru" teklifi */
@Composable
private fun ReminderOfferCard(msg: String, onDecline: () -> Unit, onAccept: () -> Unit) {
    AppCard(tone = PaletteColor.violet500) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(IconName.flame, ThemeColor.orangeText.color, size = 18.0, fill = true)
                Text(ReminderOffer.title, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
            }
            Text(ReminderOffer.text, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
            if (msg.isEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                    AppButton(ReminderOffer.decline, Modifier.weight(1f), variant = ButtonVariant.secondary, block = true, onClick = onDecline)
                    AppButton(ReminderOffer.accept, Modifier.weight(1f), block = true, onClick = onAccept)
                }
            } else {
                // Dokununca uygulamanın sistem bildirim ayarı açılır
                val context = LocalContext.current
                Text(
                    msg, Modifier.plainClick { Reminder.openSystemSettings(context) },
                    style = AppText.ui(FontSize.sm), color = ThemeColor.redText.color,
                )
            }
        }
    }
}

/** "Serini ana ekranda gör": küçük widget resmi, açıklama, "Şimdi değil" ve "Nasıl eklenir?" */
@Composable
private fun WidgetOfferCard(onDecline: () -> Unit, onHowTo: () -> Unit) {
    AppCard(tone = PaletteColor.violet500) {
        Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
                WidgetThumbnail()
                Column(verticalArrangement = Arrangement.spacedBy(Space.s1.dp)) {
                    Text(WidgetOffer.title, style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
                    Text(WidgetOffer.text, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2.dp)) {
                AppButton(WidgetOffer.decline, Modifier.weight(1f), variant = ButtonVariant.secondary, block = true, onClick = onDecline)
                AppButton(WidgetOffer.howTo, Modifier.weight(1f), block = true, onClick = onHowTo)
            }
        }
    }
}

/** Widget önerisindeki küçük widget resmi: yüzey rengi kare, %60 dolu mor halka ve alev (resim, okunmaz) */
@Composable
private fun WidgetThumbnail() {
    val track = ThemeColor.fillStrong.color
    val fill = PaletteColor.violet500.color
    val shape = rounded(Radius.md)
    Column(
        // ölçekten değil: widget resmi 56 (iOS)
        Modifier.size(56.dp).background(ThemeColor.surface.color, shape).border(Hairline, ThemeColor.border.color, shape)
            .clearAndSetSemantics { },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s1.dp, Alignment.CenterVertically),
    ) {
        // ölçekten değil: halka 34 (iOS)
        Box(Modifier.size(34.dp), contentAlignment = Alignment.Center) {
            Canvas(Modifier.fillMaxSize()) {
                // ölçekten değil: halka kalınlığı 4 (iOS)
                val w = 4.dp.toPx()
                val inset = w / 2
                val arc = Size(size.width - w, size.height - w)
                drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
                drawArc(fill, -90f, 360f * 0.6f, false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
            }
            Text("12/20", style = AppText.uiFixed(9.0, FontWeight.heavy), color = ThemeColor.text.color)
        }
        Icon(IconName.flame, ThemeColor.orangeText.color, size = 10.0, fill = true)
    }
}

/** "Nasıl eklenir?": Android adımları ve "Tamam" (uygulama widget'ı kendisi eklemez) */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetHowToSheet(onDone: () -> Unit) {
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDone, sheetState = sheet, containerColor = ThemeColor.bg.color) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start = Space.s5.dp, end = Space.s5.dp, bottom = Space.s5.dp),
            verticalArrangement = Arrangement.spacedBy(Space.s4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s3.dp), verticalAlignment = Alignment.CenterVertically) {
                WidgetThumbnail()
                Text(
                    WidgetOffer.sheetTitle, Modifier.semantics { heading() },
                    style = AppText.ui(FontSize.lg, FontWeight.bold), color = ThemeColor.text.color,
                )
            }
            WidgetOffer.steps.forEachIndexed { i, step ->
                Row(
                    Modifier.clearAndSetSemantics { contentDescription = "${i + 1}. $step" },
                    horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
                ) {
                    Box(
                        // ölçekten değil: adım numarası 26 (iOS)
                        Modifier.size(26.dp).background(PaletteColor.violet600.color, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text("${i + 1}", style = AppText.uiFixed(FontSize.sm, FontWeight.bold), color = Brand.onPrimary.color)
                    }
                    Text(step, style = AppText.ui(FontSize.md), color = ThemeColor.textSecondary.color)
                }
            }
            AppButton(WidgetOffer.done, block = true, onClick = onDone)
        }
    }
}
