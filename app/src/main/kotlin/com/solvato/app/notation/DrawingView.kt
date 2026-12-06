// Nota çizimi (iOS Notation/DrawingView.swift): çekirdeğin ürettiği çizim listesini (Drawing) Canvas'a çizer. Yerleşim
// (koordinatlar, semboller, renk adları) çekirdekte ve web'le aynı olduğu testlerle doğrulanır; burada yalnız SVG'deki
// gibi viewBox'a ölçeklenip çizilir. Bravura sembolleri bir kez okunup saklanır. Porte, akor, hedef portesi, anahtar
// ikonu ve nota yazısı parçaları da burada (web bileşen adlarıyla).
package com.solvato.app.notation

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Matrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight as ComposeWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.solvato.app.design.Fonts
import com.solvato.app.design.LocalAppearance
import com.solvato.app.design.color
import com.solvato.app.ui.GroupMotion
import com.solvato.app.ui.ParsedPaths
import com.solvato.app.ui.rememberNoteMotion
import com.solvato.core.AccessibilityText
import com.solvato.core.Accidental
import com.solvato.core.Appearance
import com.solvato.core.Chord
import com.solvato.core.Clef
import com.solvato.core.DrawItem
import com.solvato.core.Drawing
import com.solvato.core.FontRole
import com.solvato.core.NotationLayout
import com.solvato.core.Paint
import com.solvato.core.PaletteColor
import com.solvato.core.Smufl
import com.solvato.core.Staves
import com.solvato.core.TextAnchor
import com.solvato.core.ThemeColor

/** Bravura yolları: uygulama boyunca bir kez */
object GlyphPaths {
    private val cache = HashMap<String, Path>()
    fun get(name: String): Path? = synchronized(cache) {
        cache[name] ?: Smufl.glyphs[name]?.let { ParsedPaths.path(it.path).also { p -> cache[name] = p } }
    }
}

@Composable
fun DrawingView(
    drawing: Drawing,
    modifier: Modifier = Modifier,
    motion: GroupMotion = GroupMotion(),
    /** `Paint.Current` rengi: çevredeki yazı rengi (iOS foregroundStyle) */
    current: Color = ThemeColor.text.color,
) {
    val vb = drawing.viewBox
    val s = drawing.sizing
    val a = LocalAppearance.current
    val measurer = rememberTextMeasurer()
    var m = modifier
    // Sabit boyutlu çizim (anahtar ikonu) genişlemez; diğerleri kapsayıcıyı doldurur, en çok maxWidth/maxHeight
    m = if (s.width != null) m.width(s.width!!.dp) else m.widthIn(max = s.maxWidth?.dp ?: androidx.compose.ui.unit.Dp.Unspecified).fillMaxWidth()
    if (s.height != null) m = m.height(s.height!!.dp)
    s.maxHeight?.let { m = m.heightIn(max = it.dp) }
    m = m.aspectRatio((vb.w / vb.h).toFloat(), matchHeightConstraintsFirst = s.maxHeight != null || s.height != null)
    // Koyu temada notaların hafif mor parıltısı (web --notation-shadow; açık temada yok)
    val glow = s.notationShadow && a == Appearance.dark
    Canvas(m.clearAndSetSemantics {}) {
        val scale = minOf(size.width / vb.w.toFloat(), size.height / vb.h.toFloat())
        translate((size.width - vb.w.toFloat() * scale) / 2, (size.height - vb.h.toFloat() * scale) / 2) {
            scale(scale, scale, pivot = Offset.Zero) {
                translate(-vb.x.toFloat(), -vb.y.toFloat()) {
                    val g = drawing.group
                    drawing.items.forEachIndexed { i, item ->
                        if (g != null && i in g.items) {
                            withTransform({
                                translate(g.center.x.toFloat(), g.center.y.toFloat())
                                scale(motion.scale.toFloat(), motion.scale.toFloat(), pivot = Offset.Zero)
                                translate((motion.x - g.center.x).toFloat(), (motion.y - g.center.y).toFloat())
                            }) { DrawingRenderer.draw(this, item, a, measurer, glow, current) }
                        } else {
                            DrawingRenderer.draw(this, item, a, measurer, glow, current)
                        }
                    }
                }
            }
        }
    }
}

object DrawingRenderer {
    fun color(p: Paint, a: Appearance, current: Color = ThemeColor.text.rgba(a).color): Color = when (p) {
        is Paint.Theme -> p.color.rgba(a).color
        is Paint.Color -> p.rgba.color
        Paint.Current -> current
    }

    private fun style(role: FontRole, size: Double, weight: Int, italic: Boolean, color: Color) = TextStyle(
        color = color,
        fontSize = size.sp,
        fontWeight = ComposeWeight(weight.coerceIn(100, 900)),
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal,
        fontFamily = if (role == FontRole.serif) Fonts.serif else Fonts.outfit,
    )

    fun draw(
        scope: DrawScope, item: DrawItem, a: Appearance, measurer: TextMeasurer, notationGlow: Boolean = false,
        current: Color = ThemeColor.text.rgba(a).color,
    ): Unit = with(scope) {
        fun color(p: Paint) = color(p, a, current)
        when (item) {
            is DrawItem.Line -> drawLine(
                color(item.stroke), Offset(item.x1.toFloat(), item.y1.toFloat()), Offset(item.x2.toFloat(), item.y2.toFloat()),
                strokeWidth = item.width.toFloat(), cap = if (item.round) StrokeCap.Round else StrokeCap.Butt,
            )
            is DrawItem.Rect -> {
                val tl = Offset(item.x.toFloat(), item.y.toFloat())
                val sz = Size(item.w.toFloat(), item.h.toFloat())
                val r = CornerRadius(item.rx.toFloat())
                item.fill?.let { drawRoundRect(color(it), tl, sz, r) }
                item.stroke?.let { drawRoundRect(color(it), tl, sz, r, style = Stroke(item.strokeWidth.toFloat())) }
            }
            is DrawItem.Circle -> drawCircle(color(item.fill), item.r.toFloat(), Offset(item.cx.toFloat(), item.cy.toFloat()))
            is DrawItem.Path -> {
                val p = ParsedPaths.path(item.commands)
                item.fill?.let { drawPath(p, color(it)) }
                item.stroke?.let {
                    drawPath(p, color(it), style = Stroke(item.width.toFloat(), join = if (item.round) StrokeJoin.Round else StrokeJoin.Miter))
                }
            }
            is DrawItem.Glyph -> {
                val base = GlyphPaths.get(item.name) ?: return
                val s = (item.sp / 250).toFloat()
                val p = Path().apply {
                    addPath(base)
                    transform(Matrix().apply { this.scale(s, -s); })
                    translate(Offset(item.x.toFloat(), item.y.toFloat()))
                }
                val fill = color(item.fill).copy(alpha = color(item.fill).alpha * item.opacity.toFloat())
                val glowPaint = item.glow?.let { color(it) } ?: if (notationGlow) PaletteColor.violet500.rgba.opacity(0.15).color else null
                if (glowPaint != null) {
                    // Parıltı: Android gölge katmanı (SwiftUI .shadow karşılığı)
                    drawIntoCanvas { c ->
                        val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            this.color = fill.toArgb()
                            setShadowLayer(if (item.glow != null) 2.5f else 4f, 0f, 0f, glowPaint.toArgb())
                        }
                        c.nativeCanvas.drawPath(p.asAndroidPath(), paint)
                    }
                } else {
                    drawPath(p, fill)
                }
            }
            is DrawItem.Text -> {
                // Çizim birimiyle (sp ölçeği yok): yazı boyu çizimle birlikte ölçeklenir
                val fixed = Density(density = 1f, fontScale = 1f)
                val layout = measurer.measure(
                    item.text, style(item.font, item.size, item.weight, item.italic, color(item.fill)), density = fixed,
                )
                val w = layout.size.width.toFloat()
                val left = when (item.anchor) {
                    TextAnchor.start -> item.x.toFloat()
                    TextAnchor.middle -> item.x.toFloat() - w / 2
                    TextAnchor.end -> item.x.toFloat() - w
                }
                drawText(layout, topLeft = Offset(left, item.y.toFloat() - layout.firstBaseline))
            }
        }
    }
}

// MARK: Kullanım kolaylıkları (web bileşen adlarıyla)

/** Web <Notation score maxW /> */
@Composable
fun NotationView(score: String, maxW: Double? = null, modifier: Modifier = Modifier) =
    DrawingView(NotationLayout.notation(score, maxW), modifier)

/** Web <MusicalStaff />: tek nota portesi; cevaptan sonra nota yeşil/kırmızı olur, zıplar ya da titrer */
@Composable
fun MusicalStaffView(
    clef: Clef,
    noteY: Int,
    modifier: Modifier = Modifier,
    ledgerLines: List<Int> = emptyList(),
    accidental: Accidental? = null,
    showLabel: Boolean = false,
    feedback: Staves.Feedback? = null,
    maxHeight: Double? = null,
    label: String = "Müzik portesi",
) {
    val d = Staves.note(clef, noteY, ledgerLines, accidental, showLabel, feedback, maxHeight)
    val motion = rememberNoteMotion(feedback?.let { it == Staves.Feedback.correct })
    DrawingView(d, modifier.clearAndSetSemantics { contentDescription = label; role = Role.Image }, motion)
}

/** Web <ChordStaffSvg />; ekran okuyucu akorun adını söylemez */
@Composable
fun ChordStaffView(
    chord: Chord,
    modifier: Modifier = Modifier,
    color: Paint = Paint.theme(ThemeColor.violetText),
    maxWidth: Double = 310.0,
    label: String = AccessibilityText.chordStaff(),
) = DrawingView(Staves.chord(chord, color, maxWidth), modifier.clearAndSetSemantics { contentDescription = label; role = Role.Image })

/** Web <GoalStaff /> (Ana sayfa › Bugün) */
@Composable
fun GoalStaffView(done: Int, goal: Int, modifier: Modifier = Modifier) = DrawingView(
    Staves.goal(done, goal),
    modifier.clearAndSetSemantics {
        contentDescription = "Günlük hedef: $goal sorudan ${minOf(done, goal)} tanesi tamam"
        role = Role.Image
    },
)

/** Web <ClefIcon />: yazının içinde küçük anahtar */
@Composable
fun ClefIconView(clef: Clef, size: Double = 20.0, modifier: Modifier = Modifier, color: Color = ThemeColor.text.color) =
    DrawingView(Staves.clefIcon(clef, size), modifier, current = color)
