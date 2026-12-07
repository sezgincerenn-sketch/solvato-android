// Widget'ın resimleri (android.md "Widget"): Android widget'ı serbest çizim ve uygulamanın yazı tipini desteklemediği
// için halka, alev, Solfie, gün daireleri ve yazılar telefonda resim olarak üretilir. Temaya göre renk değiştiren
// parçalar beyaz "maske" olarak çizilir; widget onları açık/koyu moda göre boyar (SolfadoWidget). Renkleri temadan
// bağımsız olanlar (mor/yeşil halka, Solfie, dolu gün) tam renkli çizilir.
package com.solvato.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.res.ResourcesCompat
import com.solvato.app.R
import com.solvato.app.ui.ParsedPaths
import com.solvato.app.ui.SolfiePose
import com.solvato.app.ui.drawSolfie
import com.solvato.core.FontWeight
import com.solvato.core.IconMetrics
import com.solvato.core.IconName
import kotlin.math.ceil
import kotlin.math.min

/** Çizilmiş resim ve dp cinsinden boyu */
internal class Art(val bitmap: Bitmap, val width: Float, val height: Float)

internal class WidgetArt(private val context: Context) {
    private val density = context.resources.displayMetrics.density

    /** dp ölçüsünde boş resme çizer (çizim alanı piksel) */
    fun draw(wDp: Float, hDp: Float, block: DrawScope.() -> Unit): Art {
        val w = ceil(wDp * density).toInt().coerceAtLeast(1)
        val h = ceil(hDp * density).toInt().coerceAtLeast(1)
        val img = ImageBitmap(w, h)
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(img), Size(w.toFloat(), h.toFloat()), block)
        return Art(img.asAndroidBitmap(), wDp, hDp)
    }

    /** Halka: `progress` 0…1 kadarı yay (null: tam daire, maske). Kalınlık dp. */
    fun ring(sizeDp: Float, strokeDp: Float, progress: Double?, color: Color = Color.White): Art = draw(sizeDp, sizeDp) {
        val w = strokeDp * density
        val inset = w / 2
        val arc = Size(size.width - w, size.height - w)
        if (progress == null) {
            drawArc(color, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(w))
        } else if (progress > 0) {
            drawArc(color, -90f, (360 * progress.coerceIn(0.0, 1.0)).toFloat(), false, Offset(inset, inset), arc, style = Stroke(w, cap = StrokeCap.Round))
        }
    }

    /** Çizgi ikon (uygulamadakiyle aynı yol); `glow` verilirse arkasında o renkte yumuşak ışık (akşam alevi) */
    fun icon(name: IconName, sizeDp: Float, fill: Boolean, color: Color = Color.White, strokeWidth: Double = IconMetrics.strokeWidth, glow: Color? = null): Art {
        // Işık taşabilsin diye kenar payı
        val pad = if (glow != null) 4f else 0f
        return draw(sizeDp + pad * 2, sizeDp + pad * 2) {
            val path = ParsedPaths.icon(name)
            val s = sizeDp * density / IconMetrics.viewBox.toFloat()
            if (glow != null) {
                // Önce bulanık ışık, üstüne alev (BlurMaskFilter yazılım çiziminde çalışır)
                fun paint(c: Color, blur: Float?) = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                    this.color = c.toArgb()
                    style = if (fill) android.graphics.Paint.Style.FILL_AND_STROKE else android.graphics.Paint.Style.STROKE
                    this.strokeWidth = strokeWidth.toFloat()
                    strokeCap = android.graphics.Paint.Cap.ROUND
                    strokeJoin = android.graphics.Paint.Join.ROUND
                    if (blur != null) maskFilter = android.graphics.BlurMaskFilter(blur, android.graphics.BlurMaskFilter.Blur.NORMAL)
                }
                val p = path.asAndroidPath()
                drawContext.canvas.nativeCanvas.apply {
                    save()
                    translate(pad * this@WidgetArt.density, pad * this@WidgetArt.density)
                    scale(s, s)
                    // Bulanıklık viewBox biriminde (4 dp)
                    drawPath(p, paint(glow, 4f / sizeDp * IconMetrics.viewBox.toFloat()))
                    drawPath(p, paint(color, null))
                    restore()
                }
                return@draw
            }
            drawContext.canvas.save()
            drawContext.canvas.translate(pad * density, pad * density)
            scale(s, s, pivot = Offset.Zero) {
                if (fill) drawPath(path, color, style = Fill)
                drawPath(path, color, style = Stroke(strokeWidth.toFloat(), cap = StrokeCap.Round, join = androidx.compose.ui.graphics.StrokeJoin.Round))
            }
            drawContext.canvas.restore()
        }
    }

    fun solfie(sizeDp: Float, pose: SolfiePose): Art = draw(sizeDp, sizeDp) { drawSolfie(pose) }

    /** Daire dolgusu (maske ya da renkli) */
    fun disc(sizeDp: Float, color: Color = Color.White): Art = draw(sizeDp, sizeDp) { drawCircle(color) }

    /** Daire kenarı: içe çizilir (iOS strokeBorder); `dash` dp cinsinden kesik */
    fun circleBorder(sizeDp: Float, widthDp: Float, color: Color = Color.White, dash: Float? = null): Art = draw(sizeDp, sizeDp) {
        val w = widthDp * density
        drawCircle(
            color, size.width / 2 - w / 2,
            style = Stroke(w, pathEffect = dash?.let { PathEffect.dashPathEffect(floatArrayOf(it * density, it * density)) }),
        )
    }

    /**
     * Yazı (beyaz maske, uygulamanın yazı tipiyle, sabit boy). Tek satırda sığmazsa `minScale`'e kadar küçülür; çok satırda
     * `maxLines`'tan sonrası "…". Genişlik en çok `maxWidthDp`.
     */
    fun text(
        text: String, sizeSp: Double, weight: FontWeight, maxWidthDp: Float,
        maxLines: Int = 1, minScale: Float = 1f, center: Boolean = false,
    ): Art {
        // TextPaint'in kendi `density` alanı var: ekran yoğunluğu açıkça
        val scale = density
        val paint = TextPaint(TextPaint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            typeface = typeface(weight)
            textSize = (sizeSp * scale).toFloat()
        }
        val maxW = (maxWidthDp * density).toInt().coerceAtLeast(1)
        var desired = ceil(Layout.getDesiredWidth(text, paint)).toInt()
        if (maxLines == 1 && desired > maxW && minScale < 1f) {
            paint.textSize *= maxOf(minScale, maxW.toFloat() / desired)
            desired = ceil(Layout.getDesiredWidth(text, paint)).toInt()
        }
        fun build(): StaticLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, min(desired, maxW).coerceAtLeast(1))
            .setAlignment(if (center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .setIncludePad(false)
            .build()
        var layout = build()
        // Çok satırda sığmazsa (iOS minimumScaleFactor) adım adım küçülür
        val full = paint.textSize
        while (maxLines > 1 && layout.getEllipsisCount(layout.lineCount - 1) > 0 && paint.textSize > full * minScale + 0.5f) {
            paint.textSize = maxOf(full * minScale, paint.textSize * 0.95f)
            desired = ceil(Layout.getDesiredWidth(text, paint)).toInt()
            layout = build()
        }
        val w = layout.width
        val bmp = Bitmap.createBitmap(w, layout.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        layout.draw(android.graphics.Canvas(bmp))
        return Art(bmp, w / density, layout.height / density)
    }

    private fun typeface(weight: FontWeight): Typeface? = ResourcesCompat.getFont(
        context,
        when (weight) {
            FontWeight.regular -> R.font.outfit_400regular
            FontWeight.medium -> R.font.outfit_500medium
            FontWeight.semibold -> R.font.outfit_600semibold
            FontWeight.bold -> R.font.outfit_700bold
            FontWeight.heavy -> R.font.outfit_800extrabold
        },
    )
}
