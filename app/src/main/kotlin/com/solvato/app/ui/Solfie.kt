// Solfie: Solvato'nun maskotu (sekizlik nota; amber bayrağı saçı gibi, kolları ve ayakları var). iOS UI/Solfie.swift,
// web src/components/Solfie.tsx'teki SVG'nin birebir çizimi (viewBox 20 20 380 380). Pozlar: idle (sakin), wave (el
// sallar), cheer (kollar havada, parıltılar). Az görünür: tanıtım, tur sonucu, kutlama. Hareket "animasyonları kaldır"da durur.
package com.solvato.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.Radius
import com.solvato.core.Space
import com.solvato.core.ThemeColor
import kotlin.math.round
import kotlin.math.sqrt

enum class SolfiePose { idle, wave, cheer }

@Composable
fun Solfie(size: Double = 72.0, pose: SolfiePose = SolfiePose.idle, animate: Boolean = true, modifier: Modifier = Modifier) {
    val moving = animate && !reduceMotion()
    val lift = if (!moving) 0f else {
        val tr = rememberInfiniteTransition(label = "solfie")
        val t by tr.animateFloat(
            0f, 1f,
            infiniteRepeatable(tween(if (pose == SolfiePose.cheer) 450 else 1600, easing = EaseInOut), RepeatMode.Reverse),
            label = "solfie",
        )
        t
    }
    val amp = if (pose == SolfiePose.cheer) 0.08 else 0.03
    Canvas(
        modifier.size(size.dp)
            .graphicsLayer { translationY = -(size * amp).toFloat() * lift * density }
            .clearAndSetSemantics { },
    ) {
        drawSolfie(pose)
    }
}

/** Solfie'yi çizim alanına sığdırarak çizer (widget resmi de bunu kullanır) */
internal fun DrawScope.drawSolfie(pose: SolfiePose) {
    val s = size.width / 380f
    scale(s, pivot = Offset.Zero) {
        translate(-20f, -20f) { SolfieDrawing.draw(this, pose) }
    }
}

private object SolfieDrawing {
    val ink = Color(0xFF1E1B2E)
    val line get() = PaletteColor.violet300.color
    val blush = Color(0xFFF9A8D4)
    val tongue = Color(0xFFF472B6)

    fun p(x: Float, y: Float) = Offset(x, y)

    /** Gövde dolgusu: radialGradient cx .35 cy .3 r .8 (şeklin kutusuna göre) */
    fun body(r: Rect): Brush = Brush.radialGradient(
        0f to PaletteColor.white.color, 0.55f to PaletteColor.violet50.color, 1f to PaletteColor.violet200.color,
        center = Offset(r.left + r.width * 0.35f, r.top + r.height * 0.3f),
        radius = 0.8f * sqrt(r.width * r.width / 2 + r.height * r.height / 2),
    )

    fun DrawScope.oval(cx: Float, cy: Float, rx: Float, ry: Float, color: Color) =
        drawOval(color, Offset(cx - rx, cy - ry), Size(rx * 2, ry * 2))

    fun DrawScope.arm(start: Offset, ctrl: Offset, end: Offset, hand: Offset) {
        val path = Path().apply {
            moveTo(start.x, start.y)
            quadraticTo(ctrl.x, ctrl.y, end.x, end.y)
        }
        drawPath(path, line, style = Stroke(24f, cap = StrokeCap.Round))
        drawPath(path, PaletteColor.violet50.color, style = Stroke(15f, cap = StrokeCap.Round))
        drawCircle(PaletteColor.violet50.color, 14f, hand)
        drawCircle(line, 14f, hand, style = Stroke(4.5f))
    }

    /** Dört köşeli parıltı (web yolu) */
    fun star(x: Float, y: Float, a: Float, b: Float) = Path().apply {
        moveTo(x, y)
        lineTo(x + a, y - b)
        lineTo(x + 2 * a, y)
        lineTo(x + 2 * a + b, y + a)
        lineTo(x + 2 * a, y + 2 * a)
        lineTo(x + a, y + 2 * a + b)
        lineTo(x, y + 2 * a)
        lineTo(x - b, y + a)
        close()
    }

    fun draw(d: DrawScope, pose: SolfiePose) = with(d) {
        if (pose == SolfiePose.cheer) {
            val amber = PaletteColor.amber400.color
            drawPath(star(44f, 150f, 8f, 22f), amber)
            drawPath(star(372f, 300f, 6f, 16f), amber)
            drawCircle(amber, 7f, p(96f, 88f))
            drawCircle(amber, 5f, p(372f, 232f))
        }
        // Ayaklar
        for ((cx, cy) in listOf(128f to 356f, 214f to 350f)) {
            oval(cx, cy, 30f, 15f, PaletteColor.violet100.color)
            drawOval(line, Offset(cx - 30, cy - 15), Size(60f, 30f), style = Stroke(4.5f))
        }
        // Sol kol
        if (pose == SolfiePose.cheer) arm(p(72f, 268f), p(40f, 228f), p(52f, 190f), p(52f, 186f))
        else arm(p(70f, 290f), p(44f, 312f), p(52f, 338f), p(52f, 340f))
        // Sap ve bayrak (saç)
        val stemRect = Rect(250f, 56f, 282f, 288f)
        val stem = Path().apply { addRoundRect(androidx.compose.ui.geometry.RoundRect(stemRect, 14f, 14f)) }
        drawPath(stem, body(stemRect))
        drawPath(stem, line, style = Stroke(5f))
        val flag = Path().apply {
            moveTo(270f, 56f)
            cubicTo(340f, 86f, 382f, 146f, 346f, 232f)
            cubicTo(336f, 176f, 304f, 156f, 270f, 150f)
            close()
        }
        val fb = flag.getBounds()
        drawPath(flag, Brush.linearGradient(listOf(PaletteColor.amber300.color, PaletteColor.amber500.color), fb.topLeft, fb.bottomRight))
        drawPath(flag, PaletteColor.amber500.color, style = Stroke(5f, join = StrokeJoin.Round))
        val shine = Path().apply {
            moveTo(284f, 80f)
            cubicTo(318f, 98f, 340f, 124f, 344f, 156f)
        }
        drawPath(shine, PaletteColor.white.color.copy(alpha = 0.55f), style = Stroke(7f, cap = StrokeCap.Round))
        // Baş: elips, −18° döndürülmüş
        val headRect = Rect(175f - 118f, 268f - 90f, 175f + 118f, 268f + 90f)
        rotate(-18f, pivot = p(175f, 268f)) {
            drawOval(body(headRect), headRect.topLeft, headRect.size)
            drawOval(line, headRect.topLeft, headRect.size, style = Stroke(5f))
        }
        // Sağ kol
        when (pose) {
            SolfiePose.wave -> {
                arm(p(284f, 262f), p(322f, 232f), p(320f, 192f), p(320f, 188f))
                val w = Path().apply {
                    moveTo(346f, 170f)
                    quadraticTo(358f, 182f, 352f, 200f)
                }
                drawPath(w, line, style = Stroke(5f, cap = StrokeCap.Round))
            }
            SolfiePose.cheer -> arm(p(284f, 256f), p(322f, 220f), p(322f, 182f), p(322f, 178f))
            SolfiePose.idle -> arm(p(282f, 270f), p(312f, 292f), p(306f, 320f), p(306f, 322f))
        }
        // Yanaklar
        for ((cx, cy) in listOf(108f to 300f, 240f to 282f)) drawCircle(blush.copy(alpha = 0.75f), 16f, p(cx, cy))
        // Gözler
        if (pose == SolfiePose.cheer) {
            for ((x, y) in listOf(124f to 272f, 190f to 258f)) {
                val e = Path().apply {
                    moveTo(x, y)
                    quadraticTo(x + 16, y - 20, x + 32, y)
                }
                drawPath(e, ink, style = Stroke(8f, cap = StrokeCap.Round))
            }
        } else {
            for ((cx, cy) in listOf(140f to 268f, 206f to 254f)) {
                oval(cx, cy, 15f, 21f, ink)
                drawCircle(Color.White, 6f, p(cx + 6, cy - 8))
                drawCircle(Color.White, 2.5f, p(cx - 5, cy + 8))
            }
        }
        // Ağız
        if (pose != SolfiePose.idle) {
            val m = Path().apply {
                moveTo(150f, 298f)
                quadraticTo(180f, 338f, 214f, 290f)
                quadraticTo(182f, 306f, 150f, 298f)
                close()
            }
            drawPath(m, ink)
            drawPath(m, ink, style = Stroke(4f, join = StrokeJoin.Round))
            rotate(-14f, pivot = p(186f, 314f)) { drawOval(tongue, Offset(175f, 308f), Size(22f, 12f)) }
        } else {
            val m = Path().apply {
                moveTo(154f, 302f)
                quadraticTo(180f, 322f, 208f, 298f)
            }
            drawPath(m, ink, style = Stroke(8f, cap = StrokeCap.Round))
        }
    }
}

/** Solfie + konuşma balonu (tek cümle). "amber" tonu: rekor, kutlama */
@Composable
fun SolfieSays(text: String, size: Double = 56.0, amber: Boolean = false, pose: SolfiePose = SolfiePose.idle) {
    val lg = Radius.lg.dp
    // ölçekten değil: balonun Solfie'ye bakan köşesi 4
    val bubble = RoundedCornerShape(topStart = lg, topEnd = lg, bottomEnd = lg, bottomStart = 4.dp)
    Row(
        Modifier.semantics(mergeDescendants = true) { },
        horizontalArrangement = Arrangement.spacedBy(Space.s2.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Solfie(size, pose)
        Text(
            text,
            Modifier.padding(bottom = round(size * 0.35).dp)
                .background(ThemeColor.fillStrong.color, bubble)
                .border(Hairline, if (amber) PaletteColor.amber500.color else ThemeColor.border.color, bubble)
                .padding(vertical = Space.s2.dp, horizontal = Space.s3_5.dp),
            style = AppText.ui(FontSize.sm, FontWeight.semibold),
            color = (if (amber) ThemeColor.amberText else ThemeColor.text).color,
        )
    }
}
