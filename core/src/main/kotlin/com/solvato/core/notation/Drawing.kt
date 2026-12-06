// Çizim listesi: nota yerleşim motorunun çıktısı. SVG'deki gibi viewBox koordinatlarında çizgi, dikdörtgen, daire,
// yol, Bravura sembolü ve yazı. Compose tarafı (app/…/notation/DrawingView) bunu Canvas'a çizer; yerleşim burada ve
// JVM testlerinde denetlenir. iOS karşılığı Notation/Drawing.swift.
package com.solvato.core

import kotlin.math.max
import kotlin.math.min

/** Renk: temaya göre değişen ad (web `var(--notation)`) ya da sabit renk */
sealed class Paint {
    data class Theme(val color: ThemeColor) : Paint()
    data class Color(val rgba: RGBA) : Paint()
    /** SVG `currentColor`: çevredeki yazı rengi */
    data object Current : Paint()

    /** Testlerde karşılaştırma anahtarı: "var:notation", "#8B5CF6FF", "current" */
    val key: String
        get() = when (this) {
            is Theme -> "var:${color.rawValue}"
            is Color -> rgba.hex
            Current -> "current"
        }

    companion object {
        fun theme(t: ThemeColor): Paint = Theme(t)
        fun palette(p: PaletteColor): Paint = Color(p.rgba)
        fun color(c: RGBA): Paint = Color(c)
    }
}

enum class TextAnchor { start, middle, end;
    val rawValue: String get() = name
}

enum class FontRole {
    /** Outfit */
    ui,
    /** 'Times New Roman' (müzik terimleri, tempo yazısı, triole) */
    serif;

    val rawValue: String get() = name
}

sealed class DrawItem {
    data class Line(
        val x1: Double, val y1: Double, val x2: Double, val y2: Double, val stroke: Paint, val width: Double, val round: Boolean = false,
    ) : DrawItem()

    data class Rect(
        val x: Double, val y: Double, val w: Double, val h: Double, val rx: Double = 0.0, val fill: Paint?, val stroke: Paint? = null,
        val strokeWidth: Double = 0.0,
    ) : DrawItem()

    data class Circle(val cx: Double, val cy: Double, val r: Double, val fill: Paint) : DrawItem()

    /** Serbest yol (bağ, legato, crescendo çatalı) */
    data class Path(
        val commands: List<PathCommand>, val fill: Paint? = null, val stroke: Paint?, val width: Double, val round: Boolean = false,
    ) : DrawItem()

    /** Bravura sembolü: (x, y) çıkış noktası, sp porte aralığı */
    data class Glyph(
        val name: String, val x: Double, val y: Double, val sp: Double = 10.0, val fill: Paint, val opacity: Double = 1.0,
        val glow: Paint? = null,
    ) : DrawItem()

    /** SVG gibi: y yazının taban çizgisi */
    data class Text(
        val text: String, val x: Double, val y: Double, val size: Double, val weight: Int = 400, val italic: Boolean = false,
        val anchor: TextAnchor = TextAnchor.start, val font: FontRole = FontRole.ui, val fill: Paint,
    ) : DrawItem()
}

data class ViewBox(val x: Double, val y: Double, val w: Double, val h: Double)

/**
 * Birlikte hareket eden parça (web'de cevaptan sonra zıplayan / titreyen nota grubu `<g>`): öğe aralığı ve
 * `transform-box: fill-box; transform-origin: center` için kutunun ortası.
 */
data class DrawGroup(val items: IntRange, val center: Point)

class Drawing(
    val viewBox: ViewBox,
    val items: List<DrawItem>,
    /** Ekrandaki boyut kuralları (web'deki svg stili) */
    val sizing: Sizing,
    /** Karşılaştırmaya girmez */
    val group: DrawGroup? = null,
) {
    data class Sizing(
        /** Genişlik kapsayıcıyı doldurur, en çok bu kadar (dp) */
        val maxWidth: Double? = null,
        val maxHeight: Double? = null,
        /** Sabit yükseklik (genişlik orana göre) */
        val height: Double? = null,
        /** Sabit genişlik */
        val width: Double? = null,
        /** Nota gölgesi (koyu temada mor parıltı, `--notation-shadow`) */
        val notationShadow: Boolean = false,
    )

    override fun equals(other: Any?) = other is Drawing && viewBox == other.viewBox && items == other.items && sizing == other.sizing
    override fun hashCode() = listOf(viewBox, items, sizing).hashCode()
}

class SmuflGlyph(
    val path: List<PathCommand>,
    /** Genişlik (porte aralığı cinsinden) */
    val width: Double,
    val southWest: Point,
    val northEast: Point,
)

data class Box(val minX: Double, val minY: Double, val maxX: Double, val maxY: Double)

/** Web src/data/smufl.ts (Bravura'dan çıkarılmış yollar; 1 em = 1000, porte aralığı = 250, y yukarı). */
object Smufl {
    val glyphs: Map<String, SmuflGlyph> by lazy {
        val o = JSON.parse(resourceText("smufl.json")).obj ?: error("smufl.json okunamadı")
        val out = LinkedHashMap<String, SmuflGlyph>()
        for ((k, v) in o.entries) {
            val sw = v["sw"]?.array?.mapNotNull { it.double } ?: listOf(0.0, 0.0)
            val ne = v["ne"]?.array?.mapNotNull { it.double } ?: listOf(0.0, 0.0)
            out[k] = SmuflGlyph(
                runCatching { SVGPath.parse(v["d"]?.string ?: "") }.getOrDefault(emptyList()), v["w"]?.double ?: 0.0,
                Point(sw[0], sw[1]), Point(ne[0], ne[1]),
            )
        }
        out
    }

    /** Öğelerin geometrik kutusu (SVG fill-box: çizgi kalınlığı hariç); sembol ve çizgi dışındakiler yok sayılır */
    fun box(items: Iterable<DrawItem>): Box? {
        var b: Box? = null
        fun add(x0: Double, y0: Double, x1: Double, y1: Double) {
            val n = Box(min(x0, x1), min(y0, y1), max(x0, x1), max(y0, y1))
            b = b?.let { Box(min(it.minX, n.minX), min(it.minY, n.minY), max(it.maxX, n.maxX), max(it.maxY, n.maxY)) } ?: n
        }
        for (it in items) {
            when (it) {
                is DrawItem.Line -> add(it.x1, it.y1, it.x2, it.y2)
                is DrawItem.Glyph -> {
                    val g = glyphs[it.name] ?: continue
                    add(it.x + g.southWest.x * it.sp, it.y - g.northEast.y * it.sp, it.x + g.northEast.x * it.sp, it.y - g.southWest.y * it.sp)
                }
                else -> continue
            }
        }
        return b
    }

    /** Sembolün genişliği (web glyphWidth) */
    fun width(name: String, sp: Double = 10.0): Double = (glyphs[name]?.width ?: 0.0) * sp
}
