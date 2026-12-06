// Puan halkası (iOS UI/ScoreRing.swift, web src/ui/ScoreRing.tsx): oran kadar dolu. Rengi marka moru; başarıya göre
// kırmızı/yeşil yapılmaz (tasarım sistemi kuralı). Halka kalınlığı, yarıçap ve yazıların taban çizgisi konumları web'le
// aynı. Tur sonucu ve İlerleme'de kullanılır.
package com.solvato.app.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.layout
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.solvato.app.design.AppText
import com.solvato.app.design.color
import com.solvato.core.FontSize
import com.solvato.core.FontWeight
import com.solvato.core.PaletteColor
import com.solvato.core.ThemeColor
import kotlin.math.roundToInt

@Composable
fun ScoreRing(
    value: Int,
    max: Int,
    modifier: Modifier = Modifier,
    size: Double = 140.0,
    /** Ortadaki büyük yazı (varsayılan: "value/max") */
    label: String? = null,
    /** Altındaki küçük yazı */
    caption: String? = null,
    /** En altta, halka renginde ek satır (ör. "7/10 doğru") */
    detail: String? = null,
    color: PaletteColor = PaletteColor.violet500,
) {
    val ratio = if (max > 0) value.toFloat() / max else 0f
    val shown by animateFloatAsState(ratio.coerceIn(0f, 1f), tween(800, easing = bezier(0.25, 0.1, 0.25, 1.0)), label = "halka")
    val big = size > 120
    val lineWidth = if (big) 11.0 else 9.0
    val r = size / 2 - 10
    val c = size / 2
    // Üç satır varsa yazılar biraz yukarı kayar
    val lift = if (detail != null) 8.0 else 0.0
    val track = ThemeColor.fillStrong.color
    val ring = color.color
    Box(modifier.size(size.dp).clearAndSetSemantics { contentDescription = "$value / $max" }) {
        Canvas(Modifier.fillMaxSize()) {
            val sw = lineWidth.dp.toPx()
            val rr = r.dp.toPx()
            val cc = Offset(c.dp.toPx(), c.dp.toPx())
            drawCircle(track, rr, cc, style = Stroke(sw))
            if (shown > 0f) {
                // web: drop-shadow(0 0 8px)
                drawIntoCanvas { cv ->
                    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        style = android.graphics.Paint.Style.STROKE
                        strokeWidth = sw
                        strokeCap = android.graphics.Paint.Cap.ROUND
                        this.color = ring.toArgb()
                        // ölçekten değil: drop-shadow 8 → yarıçap 4 (web)
                        setShadowLayer(4.dp.toPx(), 0f, 0f, ring.toArgb())
                    }
                    cv.nativeCanvas.drawArc(cc.x - rr, cc.y - rr, cc.x + rr, cc.y + rr, -90f, 360f * shown, false, paint)
                }
                drawArc(ring, -90f, 360f * shown, false, Offset(cc.x - rr, cc.y - rr), Size(rr * 2, rr * 2), style = Stroke(sw, cap = StrokeCap.Round))
            }
        }
        Text(
            label ?: "$value/$max",
            Modifier.baselineAt(c + (if (big) 4 else 2) - lift),
            style = AppText.monoFixed(if (big) FontSize.xxl else FontSize.xl, FontWeight.heavy),
            color = ThemeColor.text.color,
            maxLines = 1,
            softWrap = false,
        )
        if (caption != null) {
            Text(
                caption,
                Modifier.baselineAt(c + (if (big) 24 else 20) - lift),
                // ölçekten değil: küçük halkada 11
                style = AppText.uiFixed(if (big) FontSize.xs else 11.0),
                color = ThemeColor.textSubtle.color,
                maxLines = 1,
                softWrap = false,
            )
        }
        if (detail != null) {
            Text(
                detail,
                Modifier.baselineAt(c + (if (big) 39 else 33) - lift),
                // ölçekten değil: web 10
                style = AppText.monoFixed(10.0, FontWeight.bold),
                color = ring,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

/** Yazının taban çizgisini y'ye koyar, yatayda ortalar (SVG <text y=… text-anchor="middle"> gibi) */
private fun Modifier.baselineAt(y: Double): Modifier = layout { m, constraints ->
    val p = m.measure(constraints.copy(minWidth = 0, minHeight = 0, maxWidth = androidx.compose.ui.unit.Constraints.Infinity))
    val b = p[FirstBaseline]
    layout(constraints.maxWidth, constraints.maxHeight) {
        p.place((constraints.maxWidth - p.width) / 2, y.dp.toPx().roundToInt() - b)
    }
}
