// Çizgi ikon ve SVG yolu çizimi (iOS UI/Icon.swift, UI/Vector.swift). Yol bir kez okunur; şekil verilen alana viewBox
// oranında ölçeklenir. Renk çağıranın verdiği (iOS'ta çevredeki yazı rengi). Yıldız ve ileride Solfie de bu yolla çizilir.
package com.solvato.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.dp
import com.solvato.core.IconMetrics
import com.solvato.core.IconName
import com.solvato.core.PathCommand
import com.solvato.core.SVGPath
import com.solvato.core.starPath

/** Okunmuş yollar: her yol uygulama boyunca bir kez okunur (viewBox biriminde) */
object ParsedPaths {
    private val icons = HashMap<IconName, Path>()
    val star: Path by lazy { path(SVGPath.parse(starPath)) }

    fun icon(name: IconName): Path = synchronized(icons) { icons.getOrPut(name) { path(runCatching { SVGPath.parse(name.path) }.getOrDefault(emptyList())) } }

    fun path(commands: List<PathCommand>): Path {
        val p = Path()
        for (c in commands) {
            when (c) {
                is PathCommand.Move -> p.moveTo(c.p.x.toFloat(), c.p.y.toFloat())
                is PathCommand.Line -> p.lineTo(c.p.x.toFloat(), c.p.y.toFloat())
                is PathCommand.Cubic -> p.cubicTo(
                    c.c1.x.toFloat(), c.c1.y.toFloat(), c.c2.x.toFloat(), c.c2.y.toFloat(), c.end.x.toFloat(), c.end.y.toFloat(),
                )
                is PathCommand.Quad -> p.quadraticTo(c.c.x.toFloat(), c.c.y.toFloat(), c.end.x.toFloat(), c.end.y.toFloat())
                PathCommand.Close -> p.close()
            }
        }
        return p
    }
}

/**
 * viewBox biriminde verilen yolu kutuya ölçekleyerek çizer. `strokeWidth` viewBox biriminde (SVG'deki gibi kutuyla
 * büyür); null ise çizgi yok.
 */
@Composable
fun SvgShape(
    path: Path,
    modifier: Modifier,
    fill: Color? = null,
    stroke: Color? = null,
    strokeWidth: Double = IconMetrics.strokeWidth,
    viewBox: Size = Size(IconMetrics.viewBox.toFloat(), IconMetrics.viewBox.toFloat()),
    round: Boolean = true,
) {
    Canvas(modifier) {
        val sx = size.width / viewBox.width
        val sy = size.height / viewBox.height
        scale(sx, sy, pivot = androidx.compose.ui.geometry.Offset.Zero) {
            if (fill != null) drawPath(path, fill, style = Fill)
            if (stroke != null) {
                drawPath(
                    path, stroke,
                    style = Stroke(
                        width = strokeWidth.toFloat(),
                        cap = if (round) StrokeCap.Round else StrokeCap.Butt,
                        join = StrokeJoin.Round,
                    ),
                )
            }
        }
    }
}

/** Çizgi ikon (emoji yerine). Erişilebilirlikte gizli; anlamı yanındaki yazı ya da düğmenin etiketi taşır. */
@Composable
fun Icon(
    name: IconName,
    color: Color,
    size: Double = IconMetrics.defaultSize,
    fill: Boolean = false,
    strokeWidth: Double = IconMetrics.strokeWidth,
    modifier: Modifier = Modifier,
) {
    SvgShape(
        ParsedPaths.icon(name),
        modifier.size(size.dp),
        fill = if (fill) color else null,
        stroke = color,
        strokeWidth = strokeWidth,
    )
}
