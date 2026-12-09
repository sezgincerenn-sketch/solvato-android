// Uygulama simgesinin görüntüsü (uyarlanabilir simge): daire ve yuvarlak kare maskesiyle çizilir, ekranlar dalına
// gider; tuşların güvenli alandan taşmadığı gözle bakılır. Görüntü: build/outputs/roborazzi/simge.png
package com.solvato.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.drawable.AdaptiveIconDrawable
import androidx.core.content.ContextCompat
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SimgeTest {
    @Test fun simge() {
        val ctx = RuntimeEnvironment.getApplication()
        val icon = ContextCompat.getDrawable(ctx, R.mipmap.ic_launcher)
        assertTrue(icon is AdaptiveIconDrawable)
        val size = 432
        val out = Bitmap.createBitmap(size * 3 + 40, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.WHITE)
        // Maskesiz (108 dp'nin tamamı), daire, yuvarlak kare
        val shapes: List<Path?> = listOf(
            null,
            Path().apply { addCircle(size / 2f, size / 2f, size / 3f, Path.Direction.CW) },
            Path().apply { addRoundRect(size / 6f, size / 6f, size * 5 / 6f, size * 5 / 6f, size / 12f, size / 12f, Path.Direction.CW) },
        )
        shapes.forEachIndexed { i, shape ->
            val layer = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            val c = Canvas(layer)
            icon!!.setBounds(0, 0, size, size)
            (icon as AdaptiveIconDrawable).background.apply { setBounds(0, 0, size, size); draw(c) }
            icon.foreground.apply { setBounds(0, 0, size, size); draw(c) }
            if (shape != null) {
                val mask = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                Canvas(mask).drawPath(shape, Paint(Paint.ANTI_ALIAS_FLAG))
                c.drawBitmap(mask, 0f, 0f, Paint().apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN) })
            }
            canvas.drawBitmap(layer, i * (size + 20f), 0f, null)
        }
        val file = File("build/outputs/roborazzi/simge.png")
        file.parentFile.mkdirs()
        file.outputStream().use { out.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
