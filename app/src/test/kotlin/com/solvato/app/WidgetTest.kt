// Ana ekran widget'ının görüntüleri (iOS widget.md durumları): küçük ve orta boy; gün içi, akşam uyarısı, son çağrı ve
// hedef tamam; telefonun açık ve koyu modunda. Widget Glance ile çizilir (GlanceRemoteViews), sistemdeki gibi
// RemoteViews'a çevrilip bir duvar kâğıdı zeminine yerleştirilir. Görüntüler build/outputs/roborazzi/telefon/widget-*.png.
// Galeri adının core metniyle aynı olduğu da burada denetlenir.
package com.solvato.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import com.solvato.app.widget.WidgetBody
import com.solvato.core.DayClock
import com.solvato.core.Now
import com.solvato.core.WidgetContent
import com.solvato.core.WidgetSnapshot
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w393dp-h852dp-xxhdpi")
class WidgetTest {
    private val zone = ZoneId.of("Europe/Istanbul")
    private val clock = DayClock(zone)

    /** 7 Aralık 2026 Pazartesi, verilen saatte; seri 5, bugün `today` soru, hedef 20 */
    private fun content(hour: Int, minute: Int, today: Int, streak: Int = 5): WidgetContent {
        val date = ZonedDateTime.of(2026, 12, 7, hour, minute, 0, 0, zone).toInstant()
        val now = Now(date, clock)
        val days = mutableMapOf<String, Int>()
        for (i in 1..6) days[clock.dayKey(date.minusSeconds(86_400L * i))] = if (i % 3 == 0) 8 else 20
        days[clock.dayKey(date)] = today
        val last = if (today > 0) date else date.minusSeconds(86_400)
        return WidgetContent(WidgetSnapshot(20, streak, clock.dateString(last), days, true), now)
    }

    @OptIn(ExperimentalGlanceRemoteViewsApi::class)
    private fun shot(name: String, content: WidgetContent, medium: Boolean, night: Boolean) {
        RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")
        val context = RuntimeEnvironment.getApplication()
        // ölçekten değil: widget hücresi (telefon ana ekranında 2×2 ve 4×2; iOS küçük 170, orta 364 × 170)
        val size = if (medium) DpSize(350.dp, 170.dp) else DpSize(170.dp, 170.dp)
        val views = runBlocking { GlanceRemoteViews().compose(context, size) { WidgetBody(content) }.remoteViews }
        val d = context.resources.displayMetrics.density
        val w = (size.width.value * d).toInt()
        val h = (size.height.value * d).toInt()
        val pad = (16 * d).toInt()
        val frame = FrameLayout(context)
        // Duvar kâğıdı yerine düz zemin (açıkta açık gri, koyuda koyu gri)
        frame.setBackgroundColor(if (night) 0xFF2A2A2E.toInt() else 0xFFDADCE2.toInt())
        frame.setPadding(pad, pad, pad, pad)
        val view = views.apply(context, frame)
        frame.addView(view, FrameLayout.LayoutParams(w, h))
        val spec = { px: Int -> View.MeasureSpec.makeMeasureSpec(px, View.MeasureSpec.EXACTLY) }
        frame.measure(spec(w + pad * 2), spec(h + pad * 2))
        frame.layout(0, 0, w + pad * 2, h + pad * 2)
        val bmp = Bitmap.createBitmap(w + pad * 2, h + pad * 2, Bitmap.Config.ARGB_8888)
        frame.draw(Canvas(bmp))
        val file = File("build/outputs/roborazzi/telefon/$name-${if (night) "dark" else "light"}.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun both(name: String, content: WidgetContent) {
        for (medium in listOf(false, true)) {
            for (night in listOf(true, false)) shot("$name-${if (medium) "orta" else "kucuk"}", content, medium, night)
        }
    }

    @Test fun gunIci() = both("widget-gun-ici", content(14, 0, 12))
    @Test fun aksam() = both("widget-aksam", content(20, 0, 0))
    @Test fun sonCagri() = both("widget-son-cagri", content(22, 30, 0))
    @Test fun hedefTamam() = both("widget-tamam", content(16, 0, 24))
    @Test fun ilkKullanim() = both(
        "widget-ilk",
        WidgetContent(WidgetSnapshot(10, 0, "", emptyMap(), false), Now(ZonedDateTime.of(2026, 12, 7, 10, 0, 0, 0, zone).toInstant(), clock)),
    )

    @Test fun galeriMetinleri() {
        val c = RuntimeEnvironment.getApplication()
        assertEquals(WidgetContent.title, c.getString(R.string.widget_title))
        assertEquals(WidgetContent.galleryText, c.getString(R.string.widget_description))
    }
}
