// Ekran iskeleti parçaları (iOS UI/Shell.swift; web src/ui/Avatar, BackButton, ScreenHeader, Toast, PlayChip, TopicLink,
// ExitConfirm, TabletColumn). Ölçüler ve metinler iOS'tan birebir. Çıkış onayı açıkken sistem geri tuşu onayı kapatır.
package com.solvato.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.boxShadow
import com.solvato.app.design.color
import com.solvato.app.design.cssGradient
import com.solvato.app.design.lineHeight
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.core.AccessibilityText
import com.solvato.core.BoxShadow
import com.solvato.core.Brand
import com.solvato.core.BrandGradient
import com.solvato.core.CategoryColor
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconMetrics
import com.solvato.core.IconName
import com.solvato.core.Metrics
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.Tally
import com.solvato.core.ThemeColor
import com.solvato.core.Touch
import kotlinx.coroutines.delay
import java.util.Locale

// MARK: Profil resmi

/** Mor gradyan daire, içinde ismin baş harfi (isim yoksa nota ikonu) */
@Composable
fun Avatar(name: String, size: Double = Touch.min) {
    val initial = name.trim().take(1).uppercase(Locale.forLanguageTag("tr"))
    Box(
        Modifier.size(size.dp).clip(CircleShape)
            .cssGradient(listOf(PaletteColor.violet500.color, PaletteColor.violet800.color), CircleShape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (initial.isEmpty()) {
            Icon(IconName.note, PaletteColor.white.color, size = Math.round(size * 0.46).toDouble())
        } else {
            Text(initial, style = AppText.uiFixed(Math.round(size * 0.44).toDouble(), FontWeight.heavy), color = PaletteColor.white.color)
        }
    }
}

// MARK: Geri düğmesi ve ekran başlığı

/** Tanıtımın geri düğmesi (uygulama ekranlarında üst çubuğun geri düğmesi, ui/TopBar.kt) */
@Composable
fun BackButton(label: String = "Geri", onClick: () -> Unit) {
    val shape = rounded(Radius.md)
    val color = ThemeColor.textSecondary.color
    Box(
        Modifier.size(Touch.min.dp)
            .plainClick(label = label, onClick = onClick)
            .background(ThemeColor.fillStrong.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        // ölçekten değil: web ikon kutusu 18
        Canvas(Modifier.size(18.dp)) {
            // Web: <path d="M19 12H5M12 5l-7 7 7 7" /> (24'lük kutuda)
            val s = size.width / 24
            val p = Path().apply {
                moveTo(19 * s, 12 * s); lineTo(5 * s, 12 * s)
                moveTo(12 * s, 5 * s); lineTo(5 * s, 12 * s); lineTo(12 * s, 19 * s)
            }
            drawPath(p, color, style = Stroke(2.5f * s, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}

/** Eski alt ekran başlığı: geri düğmesi + başlık (+ sağda öğe). Yalnız tasarım sistemi önizlemesinde ve tanıtımda. */
@Composable
fun ScreenHeader(title: String, flush: Boolean = false, onBack: (() -> Unit)?, right: @Composable () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(
            top = (if (flush) Space.s0 else Space.s4).dp,
            start = (if (flush) Space.s0 else Space.s4).dp,
            end = (if (flush) Space.s0 else Space.s4).dp,
            bottom = (if (flush) Space.s0 else Space.s2).dp,
        ),
        horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) BackButton(onClick = onBack)
        Text(
            title,
            Modifier.weight(1f).semantics { heading() },
            style = AppText.ui(FontSize.xl, FontWeight.heavy).tracking(com.solvato.core.Tracking.tight),
            color = ThemeColor.text.color,
        )
        right()
    }
}

// MARK: Kısa bildirim

/** Kısa bilgi balonu (web useToast): `toast.show("Kopyalandı")`, 2,2 sn sonra kaybolur */
class ToastModel(val duration: Double = 2.2) {
    var message by mutableStateOf<String?>(null)
        private set
    internal var token by mutableIntStateOf(0)
        private set

    fun show(m: String) {
        message = m
        token += 1
    }

    internal fun hide(t: Int) {
        if (t == token) message = null
    }
}

@Composable
fun ToastView(model: ToastModel, multiline: Boolean = false) {
    val m = model.message
    LaunchedEffect(model.token) {
        val t = model.token
        delay((model.duration * 1000).toLong())
        model.hide(t)
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding(), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(m != null, enter = fadeIn(), exit = fadeOut()) {
            val shape = rounded(Radius.md)
            Text(
                m ?: "",
                Modifier
                    .padding(start = (if (multiline) Space.s5 else Space.s0).dp, end = (if (multiline) Space.s5 else Space.s0).dp, bottom = Space.s6.dp)
                    .boxShadow(BoxShadow.raised, shape)
                    .background(PaletteColor.violet950.color, shape)
                    .padding(vertical = Space.s2_5.dp, horizontal = Space.s4.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                style = AppText.ui(FontSize.sm, FontWeight.semibold),
                color = PaletteColor.violet100.color,
                maxLines = if (multiline) 3 else 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

// MARK: Konu satırları

/** Web: <path d="M5 3l14 9-14 9V3z" /> (24'lük kutu) */
val PlayPath: Path by lazy {
    Path().apply { moveTo(5f, 3f); lineTo(19f, 12f); lineTo(5f, 21f); close() }
}

/** Konu satırlarının sağındaki küçük oynat düğmesi; her satırda aynı mor */
@Composable
fun PlayChip() {
    val shape = rounded(Radius.sm)
    Box(
        // ölçekten değil: web oynat düğmesi 34
        Modifier.size(34.dp)
            .background(PaletteColor.violet500.opacity(0.12), shape)
            .border(Hairline, PaletteColor.violet500.opacity(0.25), shape)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        // ölçekten değil: oynat üçgeni 13
        SvgShape(PlayPath, Modifier.size(13.dp), fill = ThemeColor.violetText.color)
    }
}

/** Konunun hemen altındaki ek alıştırma satırı (Diyez & Bemol › Akor, Ritim & Ölçü › Ritmi Tut) */
@Composable
fun TopicLink(
    color: CategoryColor,
    icon: IconName,
    title: String,
    sub: String,
    stars: Int? = null,
    acc: Tally? = null,
    onClick: () -> Unit,
) {
    val shape = rounded(Radius.mdPlus)
    val iconShape = rounded(Radius.md)
    Row(
        Modifier.fillMaxWidth()
            .plainClick(onClick = onClick)
            .background(ThemeColor.fill.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .padding(vertical = Space.s2_5.dp, horizontal = Space.s4.dp),
        horizontalArrangement = Arrangement.spacedBy(Space.s3_5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(Touch.min.dp)
                .cssGradient(listOf(color.base.opacity(0.16), color.base.opacity(0.08)), iconShape)
                .border(Hairline, color.base.opacity(0.2), iconShape),
            contentAlignment = Alignment.Center,
        ) {
            // ölçekten değil: konu ikonu 22
            Icon(icon, color.text.color, size = 22.0)
            // inset 0 1px 0 rgba(255,255,255,0.06)
            Box(
                Modifier.align(Alignment.TopCenter).padding(horizontal = (Radius.md / 2).dp).fillMaxWidth().height(Hairline)
                    .background(PaletteColor.white.opacity(0.06)),
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.s0_5.dp)) {
            Text(title, style = AppText.ui(FontSize.md, FontWeight.semibold), color = ThemeColor.text.color)
            Text(sub, style = AppText.ui(FontSize.sm), color = ThemeColor.textMuted.color)
        }
        if (acc != null) {
            PercentRing(acc, color.base)
            // Konu kartlarındaki gibi ▶ (R40): Ana sayfadaki bütün satırlar aynı
            // ölçekten değil: küçük üçgen 10
            SvgShape(PlayPath, Modifier.size(10.dp), fill = ThemeColor.textFaint.color)
        } else {
            if (stars != null) Stars(stars, size = 13.0)
            PlayChip()
        }
    }
}

// MARK: Onay penceresi

/** Test, akor ve Ritmi Tut ekranlarının çarpısı ve sistem geri tuşu bunu açar; açıkken geri tuşu onayı kapatır (Devam et) */
@Composable
fun ExitConfirm(
    title: String = "Turdan çıkılsın mı?",
    text: String = "Bu turdaki cevapların kaydedilmeyecek.",
    onStay: () -> Unit,
    onExit: () -> Unit,
) = ConfirmDialog(title, text, pane = "Turdan çık", primary = "Devam et", onPrimary = onStay, secondary = "Çık", onSecondary = onExit)

/**
 * Ortadaki küçük pencere: başlık, metin (boşsa yalnız başlık), solda ana düğme (mor), sağda ikinci düğme
 * (`primaryLast`: ana düğme sağda, iOS uyarı penceresindeki gibi). Sistem geri tuşu `onBack` (verilmezse ana düğme). Turdan çıkış onayı ve tur sonundaki "Puan ver" penceresi (puan-ver.md),
 * hesapta Drive izni (veri-kullanici-hesabinda.md). `content`: metin yerine kendi içeriği (WhatsNewDialog); büyük yazıda
 * sığmazsa kayar, düğmeler ekranda kalır.
 */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    pane: String,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String,
    onSecondary: () -> Unit,
    onBack: () -> Unit = onPrimary,
    primaryLast: Boolean = false,
    content: (@Composable () -> Unit)? = null,
) {
    BackHandler(onBack = onBack)
    Box(
        Modifier.fillMaxSize()
            .background(ThemeColor.scrim.color)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
            .semantics { paneTitle = pane },
        contentAlignment = Alignment.Center,
    ) {
        val shape = rounded(Radius.lg)
        val btn = rounded(Radius.md)
        Column(
            Modifier.padding(Space.s6.dp)
                .widthIn(max = Metrics.dialogWidth.dp)
                .background(ThemeColor.surface.color, shape)
                .border(Hairline, ThemeColor.border.color, shape)
                .padding(Space.s5.dp),
        ) {
            Text(
                title,
                Modifier.padding(bottom = if (content != null) Space.s3.dp else if (text.isEmpty()) Space.s4.dp else Space.s1_5.dp),
                style = AppText.ui(FontSize.md, FontWeight.bold),
                color = ThemeColor.text.color,
            )
            if (text.isNotEmpty()) {
                Text(
                    text,
                    Modifier.padding(bottom = Space.s4.dp),
                    style = AppText.ui(FontSize.sm).lineHeight(1.5),
                    color = ThemeColor.textMuted.color,
                )
            }
            if (content != null) {
                Box(Modifier.weight(1f, fill = false).padding(bottom = Space.s4.dp).verticalScroll(rememberScrollState())) { content() }
            }
            val main = @Composable { m: Modifier ->
                Text(
                    primary,
                    m.plainClick(onClick = onPrimary).cssGradient(BrandGradient.primaryFlat, btn).padding(Space.s3.dp),
                    style = AppText.ui(FontSize.sm, FontWeight.bold),
                    color = Brand.onPrimary.color,
                    textAlign = TextAlign.Center,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(Space.s2_5.dp)) {
                if (!primaryLast) main(Modifier.weight(1f))
                Text(
                    secondary,
                    Modifier.weight(1f).plainClick(onClick = onSecondary)
                        .background(ThemeColor.fillStrong.color, btn)
                        .border(Hairline, ThemeColor.border.color, btn)
                        .padding(Space.s3.dp),
                    style = AppText.ui(FontSize.sm, FontWeight.bold),
                    color = ThemeColor.textSecondary.color,
                    textAlign = TextAlign.Center,
                )
                if (primaryLast) main(Modifier.weight(1f))
            }
        }
    }
}

// MARK: Turdan çıkış düğmesi

/** Soru, akor ve Ritmi Tut turlarının sol üstündeki çarpı (R16): hep aynı görünüm; dokununca çıkış onayı */
@Composable
fun RoundCloseButton(onClick: () -> Unit) {
    val shape = rounded(Radius.md)
    Box(
        Modifier.size(Touch.min.dp)
            .plainClick(onClick = onClick)
            .background(ThemeColor.fillStrong.color, shape)
            .border(Hairline, ThemeColor.border.color, shape)
            .semantics { contentDescription = "Turdan çık" },
        contentAlignment = Alignment.Center,
    ) {
        Icon(IconName.x, ThemeColor.textMuted.color, size = IconMetrics.defaultSize)
    }
}

// MARK: Halka ve yıldızlar

/**
 * Konu kartının sağındaki yüzde halkası: o konudaki doğruluk kadar konu renginde dolu, ortasında "%80". Hiç
 * çözülmemişse boş halka ve soluk "–".
 */
@Composable
fun PercentRing(acc: Tally, color: PaletteColor, size: Double = Touch.min) {
    val pct = acc.percent
    val track = ThemeColor.fillStronger.color
    val fill = color.color
    Box(
        Modifier.size(size.dp).clearAndSetSemantics { contentDescription = AccessibilityText.percentRing(pct) },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(size.dp)) {
            // ölçekten değil: halka kalınlığı 5
            val sw = 5.dp.toPx()
            val r = size.dp.toPx() / 2 - sw
            val c = Offset(this.size.width / 2, this.size.height / 2)
            drawCircle(track, r, c, style = Stroke(sw))
            if (pct != null && pct > 0) {
                drawArc(
                    fill, -90f, 360f * pct / 100, false,
                    topLeft = Offset(c.x - r, c.y - r),
                    size = androidx.compose.ui.geometry.Size(r * 2, r * 2),
                    style = Stroke(sw, cap = StrokeCap.Round),
                )
            }
        }
        Text(
            pct?.let { "%$it" } ?: "–",
            // ölçekten değil: halka içi yazı 13 / 11
            style = AppText.uiFixed(if (pct == null) 13.0 else 11.0, FontWeight.bold),
            color = (if (pct == null) ThemeColor.textFaint else ThemeColor.text).color,
            maxLines = 1,
        )
    }
}

/** Üç yıldız: dolu olanlar sarı. Tur sonucunda `animate`: yıldızlar sırayla büyüyerek belirir (web Stars animate, G-06) */
@Composable
fun Stars(value: Int, size: Double = 14.0, animate: Boolean = false) {
    Row(
        Modifier.clearAndSetSemantics { contentDescription = AccessibilityText.stars(value) },
        horizontalArrangement = Arrangement.spacedBy((size * 0.15).dp),
    ) {
        repeat(3) { i ->
            val on = i < value
            SvgShape(
                ParsedPaths.star,
                (if (animate) Modifier.starPopIn(0.15 + i * 0.18) else Modifier).size(size.dp),
                fill = if (on) PaletteColor.amber400.color else ThemeColor.fillStronger.color,
                stroke = if (on) PaletteColor.amber500.color else ThemeColor.border.color,
                strokeWidth = 1.2,
                round = false,
            )
        }
    }
}

// MARK: Tablet sütunu

/** Tablette okunur genişlik: içerik ortada, en fazla `width` dp. Telefonda tam genişlik. */
@Composable
fun TabletColumn(width: Double = Metrics.tabletColumn, content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = if (isTablet()) width.dp else maxWidth)) { content() }
    }
}
