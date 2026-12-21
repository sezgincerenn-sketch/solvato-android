// Oyunlar (iOS Screens/GamesScreen.swift): liste (günün meydan okuması, arkadaşına meydan oku, akor düellosu), günün meydan
// okuması, arkadaşına meydan oku (konu + Başla; gelen kod) ve oyun sonucu (günlük / yeni kod / karşılaştırma). Yazılar core
// GameScreens / GameResultContent'ten.
package com.solvato.app.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.observedModel
import com.solvato.app.ui.AppButton
import com.solvato.app.ui.AppCard
import com.solvato.app.ui.AppShareButton
import com.solvato.app.ui.BadgeSize
import com.solvato.app.ui.ButtonVariant
import com.solvato.app.ui.Chip
import com.solvato.app.ui.CodeField
import com.solvato.app.ui.Hairline
import com.solvato.app.ui.Icon
import com.solvato.app.ui.IconBadge
import com.solvato.app.ui.ScoreRing
import com.solvato.app.ui.StatTile
import com.solvato.app.ui.panel
import com.solvato.app.ui.plainClick
import com.solvato.app.ui.rememberMemoryScroll
import com.solvato.app.ui.rounded
import com.solvato.core.AppModel
import com.solvato.core.AppView
import com.solvato.core.Brand
import com.solvato.core.CategoryColor
import com.solvato.core.ChallengeCode
import com.solvato.core.ChallengeLink
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.GameCategory
import com.solvato.core.GameContext
import com.solvato.core.GameResultContent
import com.solvato.core.GameScreens
import com.solvato.core.Games
import com.solvato.core.IconName
import com.solvato.core.PaletteColor
import com.solvato.core.QuestionLevel
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.Tracking
import kotlinx.coroutines.delay

/** Oyun sayfalarının ortak iskeleti: kaydırılan gövde; başlık üst çubukta (AppView.title) */
@Composable
private fun GamePage(model: AppModel, view: AppView, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .verticalScroll(rememberMemoryScroll(model, view))
            .padding(start = Space.s4.dp, end = Space.s4.dp, top = Space.s2.dp, bottom = Space.s6.dp),
        verticalArrangement = Arrangement.spacedBy(Space.s3.dp),
        content = content,
    )
}

@Composable
private fun Muted(t: String, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(t, modifier, style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color, textAlign = align)

// MARK: Liste
@Composable
fun GamesListScreen(model: AppModel) {
    observedModel()
    val today = model.todayGame
    GamePage(model, AppView.games) {
        Muted("Bir oyun seç.")
        GameRow(IconName.calendar, CategoryColor.games.base, "Günün meydan okuması", GameScreens.dailySub(today), GameScreens.dailyStatus(model.todayDaily)) {
            model.go(AppView.gameDaily)
        }
        GameRow(IconName.users, PaletteColor.violet500, "Arkadaşına meydan oku", "Oyna, kodu gönder; o da aynı soruları çözsün. Sana kod geldiyse buradan gir.", null) {
            model.go(AppView.gameChallenge)
        }
        GameRow(IconName.flame, PaletteColor.amber500, "Akor düellosu", "İki kişi, tek telefon: akoru ilk bilen kazanır", null) { model.go(AppView.duel) }
    }
}

@Composable
private fun GameRow(icon: IconName, color: PaletteColor, title: String, sub: String, status: String?, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .panel(color.opacity(0x0F / 255.0), color.opacity(0x4D / 255.0), Radius.lg)
            .plainClick(onClick = onClick)
            .padding(Space.s4.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconBadge(icon, color)
        Column(Modifier.weight(1f)) {
            Text(title, style = AppText.ui(FontSize.md, FontWeight.bold).lineHeight(1.5), color = ThemeColor.text.color)
            Text(sub, style = AppText.ui(FontSize.sm).lineHeight(1.5), color = ThemeColor.textMuted.color)
            if (status != null) {
                Text(
                    status, Modifier.padding(top = Space.s1.dp),
                    style = AppText.mono(FontSize.xs, FontWeight.bold), color = ThemeColor.textSubtle.color,
                )
            }
        }
        Text("›", Modifier.clearAndSetSemantics {}, style = AppText.ui(FontSize.lg), color = ThemeColor.textMuted.color)
    }
}

// MARK: Günün meydan okuması
@Composable
fun DailyGameScreen(model: AppModel) {
    observedModel()
    // Dakikada bir yeniden çizilir: sayfa açıkken gece yarısı geçerse yeni meydan okuma görünür
    var minute by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000)
            minute += 1
        }
    }
    val today = remember(minute, model.now.todayKey) { model.todayGame }
    val played = model.todayDaily
    GamePage(model, AppView.gameDaily) {
        AppCard(tone = CategoryColor.games.base) {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
                Text(
                    "BUGÜN · #${today.number}",
                    style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(Tracking.label), color = ThemeColor.textSubtle.color,
                )
                Text(today.category.label, style = AppText.ui(FontSize.lg, FontWeight.heavy), color = ThemeColor.text.color)
                if (played != null) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            "${played.correct}/${Games.length}", Modifier.weight(1f).alignByBaseline(),
                            style = AppText.mono(FontSize.xl, FontWeight.heavy), color = ThemeColor.text.color,
                        )
                        Muted(Games.formatSeconds(played.sec), Modifier.alignByBaseline())
                    }
                    // iOS: harf aralığı 1 pt
                    Text(played.marks, style = AppText.ui(FontSize.md).copy(letterSpacing = 1.sp))
                    GameScreens.dailyStreakNote(model.gameStreak)?.let { Muted(it) }
                    AppShareButton(
                        "Sonucu paylaş",
                        GameScreens.dailyShareText(today.number, today.category, played.correct, played.sec, played.marks),
                        variant = ButtonVariant.success, block = true, link = ChallengeLink.dailyURL,
                    )
                    // Günde bir kez: "Oyna" yok; gece yarısı (telefonun saatiyle) yenisi açılır
                    Text(
                        GameScreens.dailyNext, Modifier.fillMaxWidth(),
                        style = AppText.ui(FontSize.sm, FontWeight.semibold), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
                    )
                } else {
                    Muted(GameScreens.dailyIntro)
                    AppButton("Oyna", variant = ButtonVariant.success, block = true) {
                        model.startGame(GameContext.Daily(today.date, today.category, today.seed, today.number))
                    }
                }
            }
        }
    }
}

// MARK: Arkadaşına meydan oku
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ChallengeGameScreen(model: AppModel) {
    observedModel()
    var category by remember { mutableStateOf(GameCategory.all) }
    var code by remember { mutableStateOf("") }
    var err by remember { mutableStateOf("") }
    // Geçersiz kodlu meydan okuma bağlantısı (meydan-okuma-baglantisi.md): kutuda kod, altında uyarı
    val prefill = model.challengePrefill
    LaunchedEffect(prefill) {
        if (prefill != null) {
            code = prefill.code
            err = prefill.error
            model.challengePrefill = null
        }
    }
    val level = model.settings.level
    GamePage(model, AppView.gameChallenge) {
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
                Text("Yeni meydan okuma", style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
                Muted("Konuyu seç, ${Games.length} soruyu çöz. Sonunda arkadaşına göndereceğin bir kod çıkar.")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s1_5.dp), verticalArrangement = Arrangement.spacedBy(Space.s1_5.dp)) {
                    for (c in GameCategory.entries) Chip(c.label, selected = category == c) { category = c }
                }
                Text(
                    "Sorular senin seviyende gelir (${QuestionLevel.label(level)}).",
                    style = AppText.ui(FontSize.xs), color = ThemeColor.textSubtle.color,
                )
                AppButton("Başla", block = true) { model.startNewChallenge(category) }
            }
        }
        AppCard {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s3.dp)) {
                Text("Sana kod mu geldi?", style = AppText.ui(FontSize.md, FontWeight.bold), color = ThemeColor.text.color)
                Muted("Arkadaşının gönderdiği 8 karakterlik kodu yaz; aynı soruları çöz, sonuçları karşılaştır.")
                CodeField(
                    code, { code = it }, err, { err = it }, "ABCD-EFGH", "Meydan okuma kodu", "Kabul et",
                    GameScreens::sanitizeCode, GameScreens::pastedCode,
                ) {
                    val ch = ChallengeCode.decode(code)
                    if (ch == null) err = GameScreens.invalidCode
                    else {
                        // Tur bitip bu ekrana dönülünce kod kutusu boş olsun; aynı kod yanlışlıkla yeniden oynanmasın
                        code = ""
                        model.startGame(GameContext.ChallengeGame(ch.category, ch.level, ch.seed, ch))
                    }
                }
            }
        }
    }
}

// MARK: Oyun sonucu
@Composable
fun GameResultScreen(model: AppModel) {
    observedModel()
    val c = model.gameResult ?: return
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val minH = maxHeight
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberMemoryScroll(model, AppView.gameresult))
                .heightIn(min = minH)
                .padding(start = Space.s5.dp, end = Space.s5.dp, top = Space.s9.dp, bottom = Space.s6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            // Düğmeler ekranın altına; içerik uzunsa kaydırılır (iOS Spacer)
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s3_5.dp)) {
            IconBadge(
                when (c.badge) {
                    GameResultContent.Badge.calendar -> IconName.calendar
                    GameResultContent.Badge.users -> IconName.users
                    GameResultContent.Badge.trophy -> IconName.trophy
                },
                c.badgeColor, BadgeSize.lg, glow = true,
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s1.dp)) {
                Text(
                    c.title, Modifier.semantics { heading() },
                    style = AppText.ui(FontSize.xl, FontWeight.heavy).tracking(Tracking.tight), color = ThemeColor.text.color,
                    textAlign = TextAlign.Center,
                )
                Text(c.categoryLabel, style = AppText.ui(FontSize.sm, FontWeight.medium), color = ThemeColor.textSubtle.color)
            }
            ResultBody(c)
          }
            Column(
                // ölçekten değil: düğmeler en çok 360 (iOS)
                Modifier.widthIn(max = 360.dp).padding(top = Space.s3_5.dp + Space.s2.dp),
                verticalArrangement = Arrangement.spacedBy(Space.s2.dp),
            ) {
                AppShareButton(c.shareLabel, c.shareText, block = true, link = c.shareLink, icon = { Icon(IconName.share, Brand.onPrimary.color, size = 18.0) })
                if (c.kind is GameResultContent.Kind.Compare) {
                    AppButton("Sen de ona meydan oku", variant = ButtonVariant.secondary, block = true) {
                        model.game?.let { model.startNewChallenge(it.category) }
                    }
                }
                AppButton("Kapat", variant = ButtonVariant.secondary, block = true) { model.back() }
            }
        }
    }
}

@Composable
private fun ResultBody(c: GameResultContent) {
    // ölçekten değil: kutular en çok 360 (iOS)
    val narrow = Modifier.widthIn(max = 360.dp)
    when (val k = c.kind) {
        GameResultContent.Kind.Daily -> {
            ScoreRing(c.correct, Games.length, caption = "doğru")
            Marks(c.marks)
            Row(narrow.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
                StatTile(Games.formatSeconds(c.sec), "Süre", Modifier.weight(1f).fillMaxHeight())
                StatTile("${c.dailyStreak} gün", "Seri", Modifier.weight(1f).fillMaxHeight())
            }
            // ölçekten değil: not en çok 320 (iOS)
            Muted(GameResultContent.dailyNote, Modifier.widthIn(max = 320.dp), TextAlign.Center)
        }
        is GameResultContent.Kind.NewChallenge -> {
            ScoreRing(c.correct, Games.length, caption = "doğru")
            Marks(c.marks)
            val fill = PaletteColor.violet500.opacity(0.1)
            val border = PaletteColor.violet400.opacity(0.55)
            Column(
                narrow.fillMaxWidth()
                    .drawBehind {
                        val r = CornerRadius(Radius.lg.dp.toPx())
                        drawRoundRect(fill, cornerRadius = r)
                        val w = Hairline.toPx()
                        // ölçekten değil: kesik çizgi 3/3 (iOS)
                        val dash = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 3.dp.toPx()))
                        drawRoundRect(border, Offset(w / 2, w / 2), Size(size.width - w, size.height - w), r, Stroke(w, pathEffect = dash))
                    }
                    .padding(vertical = Space.s3_5.dp, horizontal = Space.s4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp),
            ) {
                Text(
                    "MEYDAN OKUMA KODU",
                    style = AppText.ui(FontSize.xs, FontWeight.bold).tracking(Tracking.label), color = ThemeColor.violetText.color,
                )
                SelectionContainer {
                    // iOS: harf aralığı 3 pt
                    Text(k.code, style = AppText.mono(FontSize.xxl, FontWeight.heavy).copy(letterSpacing = 3.sp), color = ThemeColor.text.color)
                }
                Text(
                    "${Games.formatSeconds(c.sec)} · arkadaşın aynı soruları çözecek",
                    style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color, textAlign = TextAlign.Center,
                )
            }
        }
        is GameResultContent.Kind.Compare -> {
            Row(narrow.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
                Player("Sen", c.correct, c.sec, k.win == true, Modifier.weight(1f))
                Player("Arkadaşın", k.opponent.correct, k.opponent.sec, k.win == false, Modifier.weight(1f))
            }
            Marks(c.marks)
            if (c.showsTieBreak) Muted(GameResultContent.tieBreakNote, align = TextAlign.Center)
        }
    }
}

@Composable
private fun Player(label: String, correct: Int, sec: Int, winner: Boolean, modifier: Modifier) {
    Column(
        modifier.fillMaxHeight()
            .panel(
                if (winner) PaletteColor.violet500.opacity(0.14) else ThemeColor.fill.color,
                if (winner) PaletteColor.violet500.color else ThemeColor.border.color, Radius.lg,
            )
            .padding(vertical = Space.s3.dp, horizontal = Space.s2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp, Alignment.CenterVertically),
    ) {
        Text(label, style = AppText.ui(FontSize.sm, FontWeight.bold), color = if (winner) ThemeColor.violetTextSoft.color else ThemeColor.textMuted.color)
        ScoreRing(correct, Games.length, size = 104.0, caption = "doğru")
        Text(Games.formatSeconds(sec), style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
    }
}

/** Soru soru yeşil/kırmızı kutucuklar */
@Composable
private fun Marks(results: List<Boolean>) {
    val ok = results.count { it }
    Row(
        Modifier.clearAndSetSemantics { contentDescription = "Soru soru sonuçlar: $ok doğru, ${results.size - ok} yanlış" },
        horizontalArrangement = Arrangement.spacedBy(Space.s1.dp),
    ) {
        for (r in results) {
            Box(
                // ölçekten değil: kutucuk 18 (iOS)
                Modifier.size(18.dp).alpha(if (r) 0.9f else 0.75f)
                    .panel(if (r) PaletteColor.green500.color else PaletteColor.red500.color, null, Radius.xs),
            )
        }
    }
}
