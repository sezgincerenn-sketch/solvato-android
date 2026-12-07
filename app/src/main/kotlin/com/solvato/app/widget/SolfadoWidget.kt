// Ana ekran widget'ı "Solfado · Bugün" (iOS SolvatoWidget/WidgetViews.swift; widget.md, android.md "Widget"): Küçük
// (hedef halkası, alev ve seri satırı, sağ altta Solfie) ve Orta (yanında "Bu hafta" yedi gün ve "3 gün çalıştın").
// Ne gösterileceğini core WidgetContent hesaplar (testli); veri uygulamanın modelinden (aynı süreç), ağ isteği yok.
// Telefonun açık/koyu moduna uyar: zemin ve yazılar gündüz/gece renkleriyle boyanır. 18:00, 22:00, 23:00 ve gece
// yarısında kendiliğinden yenilenir (WidgetBridge). Dokununca uygulama bugünün turuyla açılır (`solfado://today`).
package com.solvato.app.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.unit.ColorProvider
import com.solvato.app.MainActivity
import com.solvato.app.SolvatoApplication
import com.solvato.app.ui.SolfiePose
import com.solvato.core.AccessibilityText
import com.solvato.core.Appearance
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.IconName
import com.solvato.core.Now
import com.solvato.core.PaletteColor
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import com.solvato.core.WidgetContent
import com.solvato.core.WidgetSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class SolfadoWidget : GlanceAppWidget() {
    /** Gerçek boyla çizilir (resimler ölçüye göre üretildiği için) */
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val content = withContext(Dispatchers.Main) {
            val model = (context.applicationContext as SolvatoApplication).state.model
            WidgetContent(WidgetBridge.snapshot(model), Now())
        }
        WidgetBridge.scheduleRefresh(context)
        provideContent { WidgetBody(content) }
    }
}

/** Sistemin widget alıcısı; yenileme alarmı da buraya gelir */
class SolfadoWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SolfadoWidget()

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == WidgetBridge.ACTION_REFRESH) {
            val done = goAsync()
            WidgetBridge.reloadAll(context) { done.finish() }
            return
        }
        super.onReceive(context, intent)
    }
}

/** Ölçüler (iOS WidgetViews) */
internal object WidgetLayout {
    /** Bu genişlikten itibaren orta boy (4×2) düzeni */
    // ölçekten değil: Android widget hücresi eşiği
    val medium = DpSize(250.dp, 110.dp)
    const val ring = 84f
    const val ringStroke = 8f
    const val flame = 16f
    const val solfie = 38f
    const val dot = 18f
    /** iOS içerik kenar payı 16; Solfie 4 taşar */
    const val margin = 16f
    const val solfieOut = 4f
    const val streakTrailing = 30f
}

/**
 * Widget zemini (gündüz, gece). Maskeler zeminin üstünde durduğu için saydam tema renkleri (fillStrong, border) zeminle
 * karıştırılıp opak verilir: Android'in boyaması rengin saydamlığını maskeye uygulamaz.
 */
private class Tints(val day: Color, val night: Color)

private val LocalTints = staticCompositionLocalOf { Tints(Color.White, Color.Black) }

/** Gündüz (açık) ve gece (koyu) renkleri, zemine göre opak; `fade` ile soluklaştırılır */
@Composable
private fun ThemeColor.provider(fade: Double = 1.0): ColorProvider {
    val t = LocalTints.current
    return ColorProvider(day = over(t.day, Color(rgba(Appearance.light).argb), fade), night = over(t.night, Color(rgba(Appearance.dark).argb), fade))
}

/** `c` rengini (kendi saydamlığı × `fade`) `bg` üstüne koyar; sonuç opak */
private fun over(bg: Color, c: Color, fade: Double = 1.0): Color {
    val k = c.alpha * fade.toFloat()
    return Color(bg.red + (c.red - bg.red) * k, bg.green + (c.green - bg.green) * k, bg.blue + (c.blue - bg.blue) * k, 1f)
}

private fun PaletteColor.c(alpha: Double = 1.0): Color = Color(rgba.argb).let { it.copy(alpha = it.alpha * alpha.toFloat()) }


/** Beyaz maskeyi temaya göre boyayarak ya da tam renkli resmi olduğu gibi gösterir */
@Composable
private fun ArtImage(art: Art, tint: ColorProvider? = null, modifier: GlanceModifier = GlanceModifier) {
    Image(
        ImageProvider(art.bitmap), contentDescription = null,
        modifier = modifier.size(art.width.dp, art.height.dp),
        colorFilter = tint?.let { ColorFilter.tint(it) },
    )
}

@Composable
internal fun WidgetBody(content: WidgetContent) {
    val context = LocalContext.current
    val size = LocalSize.current
    val medium = size.width >= WidgetLayout.medium.width
    val art = remember { WidgetArt(context) }
    val lastCall = content.mode is WidgetContent.Mode.LastCall
    val open = Intent(Intent.ACTION_VIEW, Uri.parse(WidgetContent.tapURL), context, MainActivity::class.java)
    val label = AccessibilityText.join(
        listOf(content.accessibilityLabel, if (medium) content.weekAccessibilityLabel else null, AccessibilityText.widgetTapHint),
    )
    // Zemin: yüzey rengi; son çağrıda üstüne %8 kırmızı
    val red = if (lastCall) 0.08 else 0.0
    val surface = ThemeColor.surface
    val tints = Tints(
        over(over(Color.White, Color(surface.rgba(Appearance.light).argb)), PaletteColor.red500.c(), red),
        over(over(Color.Black, Color(surface.rgba(Appearance.dark).argb)), PaletteColor.red500.c(), red),
    )
    val bg = ColorProvider(day = tints.day, night = tints.night)
    var root = GlanceModifier.fillMaxSize().appWidgetBackground()
        .clickable(actionStartActivity(open))
        .semantics { contentDescription = label }
    if (Build.VERSION.SDK_INT >= 31) root = root.cornerRadius(android.R.dimen.system_app_widget_background_radius)
    CompositionLocalProvider(LocalTints provides tints) { Frame(content, art, root, bg, lastCall, medium) }
}

@Composable
private fun Frame(content: WidgetContent, art: WidgetArt, root: GlanceModifier, bg: ColorProvider, lastCall: Boolean, medium: Boolean) {
    // Son çağrı: 3 dp kırmızı çerçeve (dış kutu kırmızı, iç kutu zemin)
    Box(root.background(if (lastCall) ColorProvider(PaletteColor.red500.c(), PaletteColor.red500.c()) else bg)) {
        // ölçekten değil: son çağrı çerçevesi 3 (iOS)
        val inner = GlanceModifier.fillMaxSize().padding(if (lastCall) 3.dp else 0.dp)
        Box(inner) {
            var fill = GlanceModifier.fillMaxSize().background(bg)
            if (Build.VERSION.SDK_INT >= 31 && lastCall) fill = fill.cornerRadius(android.R.dimen.system_app_widget_inner_radius)
            val pad = WidgetLayout.margin - (if (lastCall) 3f else 0f)
            Row(fill.padding(pad.dp)) {
                Today(content, art, GlanceModifier.defaultWeight().fillMaxHeight())
                if (medium) {
                    Spacer(GlanceModifier.width(Space.s3.dp))
                    // Ayraç: 1 dp çizgi, dikeyde 4 içeride
                    Box(GlanceModifier.fillMaxHeight().padding(vertical = Space.s1.dp)) {
                        // ölçekten değil: ayraç çizgisi 1 (iOS)
                        Box(GlanceModifier.width(1.dp).fillMaxHeight().background(ThemeColor.border.provider())) {}
                    }
                    Spacer(GlanceModifier.width(Space.s3.dp))
                    Week(content, art, GlanceModifier.defaultWeight().fillMaxHeight())
                }
            }
            SolfieCorner(content, art, pad)
        }
    }
}

/** Halka, seri satırı ve sağ altta Solfie */
@Composable
private fun Today(content: WidgetContent, art: WidgetArt, modifier: GlanceModifier) {
    val size = LocalSize.current
    val medium = size.width >= WidgetLayout.medium.width
    // Kullanılabilir genişlik: küçükte tamamı, ortada yarısı (ayraç ve aralıklar düşülür)
    val inner = size.width.value - WidgetLayout.margin * 2
    val width = if (medium) (inner - Space.s3.toFloat() * 2 - 1) / 2 else inner
    Box(modifier) {
        Column(GlanceModifier.fillMaxSize()) {
            GoalRing(content, art)
            Spacer(GlanceModifier.defaultWeight())
            Row(GlanceModifier.padding(end = WidgetLayout.streakTrailing.dp), verticalAlignment = Alignment.CenterVertically) {
                Flame(content, art)
                Spacer(GlanceModifier.width(Space.s1.dp))
                val textW = width - WidgetLayout.streakTrailing - WidgetLayout.flame - Space.s1.toFloat()
                ArtImage(art.text(content.streakLine, FontSize.xs, FontWeight.bold, textW, maxLines = 2, minScale = 0.8f), lineColor(content))
            }
        }
    }
}

/** Solfie: bugün bölümünün sağ alt köşesine 4 taşar (iOS offset 4, 4) */
@Composable
private fun SolfieCorner(content: WidgetContent, art: WidgetArt, pad: Float) {
    val size = LocalSize.current
    val medium = size.width >= WidgetLayout.medium.width
    val inner = size.width.value - WidgetLayout.margin * 2
    val width = if (medium) (inner - Space.s3.toFloat() * 2 - 1) / 2 else inner
    val out = WidgetLayout.solfieOut
    Box(GlanceModifier.fillMaxSize().padding((pad - out).dp)) {
        var m = GlanceModifier.fillMaxHeight()
        m = if (medium) m.width((width + out * 2).dp) else m.fillMaxWidth()
        Box(m, contentAlignment = Alignment.BottomEnd) {
            ArtImage(art.solfie(WidgetLayout.solfie, pose(content.pose)))
        }
    }
}

private fun pose(p: WidgetContent.Pose): SolfiePose = when (p) {
    WidgetContent.Pose.idle -> SolfiePose.idle
    WidgetContent.Pose.wave -> SolfiePose.wave
    WidgetContent.Pose.cheer -> SolfiePose.cheer
}

/** Hedef halkası: içinde "12/20" ve "soru" / "Hedef tamam" */
@Composable
private fun GoalRing(content: WidgetContent, art: WidgetArt) {
    val done = content.mode == WidgetContent.Mode.Done
    Box(GlanceModifier.size(WidgetLayout.ring.dp), contentAlignment = Alignment.Center) {
        ArtImage(art.ring(WidgetLayout.ring, WidgetLayout.ringStroke, null), ThemeColor.fillStrong.provider())
        ArtImage(art.ring(WidgetLayout.ring, WidgetLayout.ringStroke, content.progress, (if (done) PaletteColor.green500 else PaletteColor.violet500).c()))
        // Yazı halkanın içinde, yanlarda 10 boşluk
        val textW = WidgetLayout.ring - WidgetLayout.ringStroke * 2 - 4
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            ArtImage(art.text(content.ringText, FontSize.lg, FontWeight.heavy, textW, minScale = 0.6f, center = true), ThemeColor.text.provider())
            ArtImage(
                art.text(content.ringSub, 10.0, FontWeight.semibold, textW, minScale = 0.7f, center = true),
                (if (done) ThemeColor.greenText else ThemeColor.textMuted).provider(),
            )
        }
    }
}

/** Alev: son çağrıda kırmızı, akşam turuncu (parlayan), yoksa seri varsa turuncu yazı rengi, seri yoksa silik */
@Composable
private fun Flame(content: WidgetContent, art: WidgetArt) {
    val s = WidgetLayout.flame
    when (content.mode) {
        is WidgetContent.Mode.LastCall -> ArtImage(art.icon(IconName.flame, s, fill = true, color = PaletteColor.red500.c()))
        WidgetContent.Mode.Evening -> {
            // Işık taşar: resim 4 dp büyük, yerleşim bozulmasın diye dışa taşırılmaz (kenar payıyla)
            ArtImage(art.icon(IconName.flame, s, fill = true, color = PaletteColor.orange500.c(), glow = PaletteColor.orange500.c(0.7)))
        }
        else -> ArtImage(
            art.icon(IconName.flame, s, fill = true),
            (if (content.streak > 0) ThemeColor.orangeText else ThemeColor.textFaint).provider(),
        )
    }
}

@Composable
private fun lineColor(content: WidgetContent): ColorProvider = when (content.mode) {
    is WidgetContent.Mode.LastCall -> ThemeColor.redText.provider()
    WidgetContent.Mode.Evening -> ThemeColor.orangeText.provider()
    else -> ThemeColor.textMuted.provider()
}

/** Orta boyun sağ yarısı: "Bu hafta", yedi gün, "3 gün çalıştın" */
@Composable
private fun Week(content: WidgetContent, art: WidgetArt, modifier: GlanceModifier) {
    val size = LocalSize.current
    val width = (size.width.value - WidgetLayout.margin * 2 - Space.s3.toFloat() * 2 - 1) / 2
    val colW = (width - 4 * 6) / 7
    // Dar widget'ta daireler sütuna sığacak kadar küçülür
    val dot = minOf(WidgetLayout.dot, colW)
    Column(modifier) {
        ArtImage(art.text(WidgetContent.weekTitle, FontSize.sm, FontWeight.bold, width), ThemeColor.text.provider())
        Spacer(GlanceModifier.defaultWeight())
        Row(GlanceModifier.fillMaxWidth()) {
            // Glance satırı en çok 10 öğe alır: aralık ayrı öğe değil, sütunların iç payı (4 dp = 2 + 2)
            content.week.forEach { d ->
                // ölçekten değil: gün sütunları arası 4 = 2 + 2 (iOS HStack spacing 4)
                Column(GlanceModifier.defaultWeight().padding(horizontal = 2.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    ArtImage(
                        art.text(d.label, 9.0, if (d.isToday) FontWeight.bold else FontWeight.regular, colW, center = true),
                        (if (d.isToday) ThemeColor.text else ThemeColor.textSubtle).provider(),
                    )
                    // ölçekten değil: gün adı ile daire arası 3 (iOS)
                    Spacer(GlanceModifier.height(3.dp))
                    DayDot(d, art, dot)
                }
            }
        }
        Spacer(GlanceModifier.defaultWeight())
        ArtImage(art.text(content.weekText, FontSize.xs, FontWeight.semibold, width), ThemeColor.textMuted.provider())
    }
}

/**
 * İlerleme'deki şeritle aynı: hedef tuttu dolu yeşil ✓, çalışıldı yarım (açık yeşil, yeşil kenar), bugün kesikli yeşil,
 * boş gün gri, gelecek silik (yarı saydam)
 */
@Composable
private fun DayDot(d: WidgetContent.Day, art: WidgetArt, s: Float) {
    val fade = if (d.future) 0.5 else 1.0
    Box(GlanceModifier.size(s.dp), contentAlignment = Alignment.Center) {
        when (d.fill) {
            WidgetContent.DayFill.full -> {
                ArtImage(art.disc(s, PaletteColor.green500.c()))
                ArtImage(art.icon(IconName.check, s * 10 / WidgetLayout.dot, fill = false, color = PaletteColor.white.c(), strokeWidth = 3.0))
            }
            WidgetContent.DayFill.half -> {
                ArtImage(art.disc(s, PaletteColor.green500.c(0.15)))
                ArtImage(art.circleBorder(s, 1.5f, PaletteColor.green500.c()))
            }
            WidgetContent.DayFill.empty -> {
                ArtImage(art.disc(s), ThemeColor.fillStrong.provider(fade))
                if (d.isToday) {
                    ArtImage(art.circleBorder(s, 1.5f, PaletteColor.green500.c(), dash = 2f))
                } else {
                    ArtImage(art.circleBorder(s, 1f, dash = if (d.future) 2f else null), ThemeColor.border.provider(fade))
                }
            }
        }
    }
}
