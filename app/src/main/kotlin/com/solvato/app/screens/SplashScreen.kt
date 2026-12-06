// Açılış animasyonu (~2 sn, dokununca geçer). iOS Screens/SplashScreen.swift, web src/screens/Splash.tsx: aynı sıra,
// süreler ve CSS eğrileri.
//  1. Mor zemin parlar, logo karesi yaylanarak belirir
//  2. Beyaz tuşlar sırayla aşağıdan yükselir, siyah tuşlar üstten iner
//  3. Üçüncü tuş "çalınır": basılır, sarıya döner, anahtar deliği belirir, halka yayılır
//  4. Çalınan tuştan üç sekizlik nota yükselip söner
//  5. "Solfado" harf harf gelir, ekran söner
// "Animasyonları kaldır" açıksa son kare görünür ve ekran solmadan kalkar. TalkBack açıkken beklemeden geçer.
package com.solvato.app.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.app.design.opacity
import com.solvato.app.design.tracking
import com.solvato.app.notation.GlyphPaths
import com.solvato.app.ui.bezier
import com.solvato.app.ui.keyhole
import com.solvato.app.ui.reduceMotion
import com.solvato.app.ui.screenReaderOn
import com.solvato.core.Curve
import com.solvato.core.FontWeight
import com.solvato.core.Motion
import com.solvato.core.PaletteColor
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

object SplashTiming {
    /** Açılışın süresi (sn); sonra kendiliğinden kalkar */
    const val duration = 2.0
    /** Sönme süresi (sn) */
    const val fade = 0.38
}

@Composable
fun SplashScreen(onDone: () -> Unit) {
    val reduce = reduceMotion()
    val screenReader = screenReaderOn()
    var t by remember { mutableDoubleStateOf(0.0) }
    var out by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // CSS `ease` = cubic-bezier(0.25, 0.1, 0.25, 1); hareketi azaltınca solma yok
    val alpha by animateFloatAsState(
        if (out) 0f else 1f, tween(if (reduce) 0 else (SplashTiming.fade * 1000).toInt(), easing = bezier(0.25, 0.1, 0.25, 1.0)),
        label = "açılış",
    )
    fun finish() {
        if (out) return
        out = true
        scope.launch {
            if (!reduce) delay((SplashTiming.fade * 1000).toLong())
            onDone()
        }
    }
    // Zaman: ilk kareden bu yana (hareketi azaltınca son kare); sönerken durur
    LaunchedEffect(reduce) {
        if (reduce) {
            t = 10.0
            return@LaunchedEffect
        }
        val start = withFrameNanos { it }
        while (!out) withFrameNanos { t = (it - start) / 1e9 }
    }
    LaunchedEffect(Unit) {
        if (!screenReader) delay((SplashTiming.duration * 1000).toLong())
        finish()
    }
    val glowColor = PaletteColor.violet600.opacity(0x55 / 255.0)
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { this.alpha = alpha }
            .background(ThemeColor.bg.color)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { finish() }
            .clearAndSetSemantics { }
            .drawBehind {
                // Arkadaki mor parıltı (420, merkezden 40 yukarı); ekrandan geniş olabilir, taşarak çizilir
                val g = Curve.easeOut.progress(t, 0.0, 1.4)
                if (g <= 0) return@drawBehind
                // ölçekten değil: parıltı 420 (web)
                val r = 210.dp.toPx() * (0.6f + 0.4f * g.toFloat())
                // ölçekten değil: merkezden 40 yukarı (web)
                val c = Offset(size.width / 2, size.height / 2 - 40.dp.toPx())
                val end = (210 * sqrt(2.0) * 0.65).dp.toPx() * (0.6f + 0.4f * g.toFloat())
                drawCircle(
                    Brush.radialGradient(listOf(glowColor, Color.Transparent), c, end), r, c, alpha = g.toFloat().coerceIn(0f, 1f),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Space.s4.dp)) {
            // ölçekten değil: sahne 180×250 (web svg)
            Canvas(Modifier.size(width = 180.dp, height = 250.dp)) { SplashDrawing.draw(this, t) }
            Word(t)
        }
    }
}

/** "Solf" beyaz, "ado" mor (Logo ile aynı); her harf 50 ms arayla aşağıdan gelir */
@Composable
private fun Word(t: Double) {
    Row {
        "Solfado".forEachIndexed { i, ch ->
            val p = Motion.ease.progress(t, 1.15 + i * 0.05, 0.4)
            val tail = i >= 4
            Text(
                ch.toString(),
                Modifier.graphicsLayer {
                    this.alpha = p.toFloat().coerceIn(0f, 1f)
                    // ölçekten değil: harf 14 aşağıdan gelir (web)
                    translationY = 14.dp.toPx() * (1 - p.toFloat())
                },
                style = AppText.uiFixed(40.0, if (tail) FontWeight.semibold else FontWeight.heavy).tracking(if (tail) 0.03 else -0.02),
                color = (if (tail) ThemeColor.violetText else ThemeColor.text).color,
            )
        }
    }
}

/** Logo sahnesi (web svg viewBox 0 -420 1024 1444, 180×250) */
private object SplashDrawing {
    val whiteX = listOf(166f, 348f, 530f, 712f)
    val blackX = listOf(296f, 478f, 660f)

    data class Note(val x: Float, val dx: Float, val delay: Double, val sp: Float)

    val notes = listOf(Note(560f, -260f, 1.05, 130f), Note(640f, 120f, 1.2, 100f), Note(590f, 330f, 1.35, 115f))

    fun clamp(x: Double): Float = min(1.0, max(0.0, x)).toFloat()

    /** Bravura sekizlik (web EighthNote): baş + sap + bayrak; y = 160'taki notanın parçaları ve kapladığı alan */
    class Eighth(val head: Path?, val stem: Rect, val flag: Path?) {
        val bounds: Rect = listOfNotNull(head?.getBounds(), flag?.getBounds()).fold(stem) { a, b ->
            Rect(min(a.left, b.left), min(a.top, b.top), max(a.right, b.right), max(a.bottom, b.bottom))
        }
    }

    private fun glyph(name: String, s: Float, x: Float, y: Float): Path? = GlyphPaths.get(name)?.let { base ->
        Path().apply {
            addPath(base)
            transform(Matrix().apply { scale(s, -s) })
            translate(Offset(x, y))
        }
    }

    val eighths: List<Eighth> by lazy {
        notes.map { n ->
            val x = n.x
            val y = 160f
            val sp = n.sp
            val s = sp / 250
            val stemX = x + 11.8f * (sp / 10) - 0.65f * (sp / 10)
            val top = y - 3.4f * sp
            Eighth(
                glyph("noteheadBlack", s, x, y),
                Rect(stemX - 0.6f, top, stemX - 0.6f + 1.3f * (sp / 10), y - 1),
                glyph("flag8thUp", s, stemX - 0.6f, top),
            )
        }
    }

    /** Merkez etrafında döndürüp ölçekler (SVG transform-origin) */
    inline fun DrawScope.around(cx: Float, cy: Float, scale: Float, rotate: Float, block: DrawScope.() -> Unit) =
        withTransform({
            rotate(rotate, Offset(cx, cy))
            scale(scale, scale, Offset(cx, cy))
        }, block)

    fun draw(d: DrawScope, t: Double) = with(d) {
        val s = min(size.width / 1024f, size.height / 1444f)
        translate((size.width - 1024 * s) / 2, (size.height - 1444 * s) / 2) {
            withTransform({ scale(s, s, Offset.Zero); translate(0f, 420f) }) { scene(t) }
        }
    }

    private fun DrawScope.scene(t: Double) {
        // Kare: yaylanarak (scale .55 → 1, −8° → 0)
        val m = Motion.spring.progress(t, 0.0, 0.55)
        around(512f, 512f, (0.55 + 0.45 * m).toFloat(), (-8 * (1 - m)).toFloat()) {
            drawRoundRect(
                Brush.linearGradient(listOf(PaletteColor.violet600.color, PaletteColor.purple950.color), Offset.Zero, Offset(1024f, 1024f)),
                Offset.Zero, Size(1024f, 1024f), CornerRadius(230f), alpha = clamp(m),
            )
        }
        // Beyaz tuşlar: aşağıdan yükselir; üçüncüsü basılır ve sarıya döner
        whiteX.forEachIndexed { i, x ->
            var sy = 1.0
            if (i == 2) {
                // spPress: 0 → %45'te scaleY .93 → 1 (ease-in-out), üstten
                val p = Curve.easeInOut.progress(t, 1.0, 0.34)
                sy = if (p <= 0 || p >= 1) 1.0 else if (p < 0.45) 1 - 0.07 * (p / 0.45) else 0.93 + 0.07 * ((p - 0.45) / 0.55)
            }
            val r = Motion.ease.progress(t, 0.25 + i * 0.08, 0.42)
            withTransform({ scale(1f, sy.toFloat(), Offset(0f, 250f)) }) {
                withTransform({ scale(1f, (0.15 + 0.85 * r).toFloat(), Offset(0f, 774f)) }) {
                    drawRoundRect(PaletteColor.white.color, Offset(x, 250f), Size(166f, 524f), CornerRadius(30f), alpha = clamp(r))
                }
                if (i == 2) {
                    drawRoundRect(
                        PaletteColor.amber400.color, Offset(x, 250f), Size(166f, 524f), CornerRadius(30f),
                        alpha = clamp(Curve.easeOut.progress(t, 1.02, 0.3)),
                    )
                }
            }
        }
        // Siyah tuşlar: üstten iner
        blackX.forEachIndexed { i, x ->
            val r = Motion.ease.progress(t, 0.6 + i * 0.07, 0.32)
            withTransform({ scale(1f, max(0.0001, r).toFloat(), Offset(0f, 250f)) }) {
                drawRoundRect(PaletteColor.violet950.color, Offset(x, 250f), Size(92f, 300f), CornerRadius(22f), alpha = clamp(r))
            }
        }
        // Anahtar deliği: yaylanarak (web fill-box ortası: daire üstü 604, ayak altı 716 → 660)
        val k = Motion.spring.progress(t, 1.12, 0.4)
        around(613f, 660f, (0.55 + 0.45 * k).toFloat(), (-8 * (1 - k)).toFloat()) {
            drawPath(keyhole, PaletteColor.violet950.color, alpha = clamp(k))
        }
        // Çalınan tuşun halkası: yayılıp söner
        val hp = Curve.easeOut.progress(t, 1.02, 0.7)
        if (hp > 0 && hp < 1) {
            around(613f, 512f, (0.4 + 1.8 * hp).toFloat(), 0f) {
                drawCircle(PaletteColor.amber400.color, 140f, Offset(613f, 512f), alpha = (0.8 * (1 - hp)).toFloat(), style = Stroke(22f))
            }
        }
        // Tuştan yükselen notalar
        notes.forEachIndexed { i, n ->
            val p = Curve.easeOut.progress(t, n.delay, 1.0)
            if (p <= 0 || p >= 1) return@forEachIndexed
            // CSS keyframe'leri (0% → 20% → 100%) her aralıkta ayrı ease-out uygular; saydamlık zamana göre bölünür
            val u = min(1.0, max(0.0, t - n.delay))
            val op = if (u < 0.2) Curve.easeOut.value(u / 0.2) else 1 - Curve.easeOut.value((u - 0.2) / 0.8)
            val e = eighths[i]
            val scale = (0.6 + 0.4 * p).toFloat()
            // Web: transform-box fill-box, SVG'de varsayılan köken 0 0 → notanın kapladığı alanın sol üst köşesi
            withTransform({
                translate((n.dx * p).toFloat(), (60 + (-380 - 60) * p).toFloat())
                scale(scale, scale, e.bounds.topLeft)
            }) {
                val color = if (i == 1) PaletteColor.violet300.color else PaletteColor.amber400.color
                val a = op.toFloat().coerceIn(0f, 1f)
                e.head?.let { drawPath(it, color, alpha = a) }
                drawRect(color, e.stem.topLeft, e.stem.size, alpha = a)
                e.flag?.let { drawPath(it, color, alpha = a) }
            }
        }
    }
}
