// Küçük nota yazım dili ("ts:4/4 q q h ||") → çizim listesi. Web karşılığı src/components/Notation.tsx, iOS
// Notation/Notation.swift; hesaplar aynı sırayla yapılır ki koordinatlar bit bit tutsun. Dil:
//   w h q e s  nota · wr hr qr er sr  sus · ee ssss 3eee ess sse e.s ses  bağlı grup / triole
//   sonekler: . noktalı  ! staccato  > aksan  - tenuto  ^ fermata  @n n adım yukarı  d sap aşağı  x sap yanlış tarafta
//   önek/sonek # b diyez/bemol (sonek: yanlış yazım örneği) · ts:4/4 ts:C ts:¢ · | || · ~ süre bağı · ( … ) legato
//   = + ? · t:÷2 porte içi yazı · tx: tempo yazısı · end: sağ üst yazı · dyn:p dinamik · hair:< hair:> çatal
package com.solvato.core

import kotlin.math.max
import kotlin.math.min

object NotationLayout {
    private val ink = Paint.theme(ThemeColor.notation)
    private val line = Paint.theme(ThemeColor.staffLine)
    private val accent = Paint.palette(PaletteColor.violet400)
    private const val baseY = 65.0
    private val headW: Double get() = Smufl.width("noteheadBlack")
    private val wholeW: Double get() = Smufl.width("noteheadWhole")

    private val singleRx = Regex("""^([#b]?)(w|h|q|e|s)(\.?)([!>\-^]*)([dx]*)([#b]?)(?:@(-?[0-9]+))?$""")
    private val groupRx = Regex("""^(3?)((?:[es]\.?){2,4})$""")
    private val restKinds = mapOf(
        "wr" to ("restWhole" to 50.0), "hr" to ("restHalf" to 60.0), "qr" to ("restQuarter" to 60.0), "er" to ("rest8th" to 60.0),
        "sr" to ("rest16th" to 60.0),
    )
    private val dynGlyph = mapOf(
        'p' to "dynamicPiano", 'm' to "dynamicMezzo", 'f' to "dynamicForte", 's' to "dynamicSforzando", 'z' to "dynamicZ",
    )

    private fun head(x: Double, y: Double, filled: Boolean, whole: Boolean = false): DrawItem {
        val name = if (whole) "noteheadWhole" else if (filled) "noteheadBlack" else "noteheadHalf"
        return DrawItem.Glyph(name, x - (if (whole) wholeW else headW) / 2, y, fill = ink)
    }

    /** Sap: yukarıda sağda, aşağıda solda; wrongSide yazım kuralı sorularında ters taraf */
    private fun stemX(nx: Double, down: Boolean, wrongSide: Boolean = false): Double {
        val right = nx + headW / 2 - 0.65
        val left = nx - headW / 2 + 0.65
        return if (down != wrongSide) left else right
    }

    private fun isDigits(s: String) = s.isNotEmpty() && s.all { it in '0'..'9' }

    private class Pt(val x: Double, val y: Double)

    /** Web <Notation score maxW /> */
    fun notation(score: String, maxW: Double? = null): Drawing {
        val items = mutableListOf<DrawItem>()
        val above = mutableListOf<DrawItem>()
        val below = mutableListOf<DrawItem>()
        var x = 18.0
        var lastNote: Pt? = null
        var tiePending = false
        var slurStart: Pt? = null
        var slurOpen = false
        var firstNoteX: Double? = null
        var lastNoteX = 0.0
        var tx: String? = null
        var endText: String? = null
        var dyn: String? = null
        var hair: String? = null

        fun noteAt(nx: Double, ny: Double) {
            val ln = lastNote
            if (tiePending && ln != null) {
                val x1 = ln.x + 4
                val x2 = nx - 4
                val yy = max(ln.y, ny) + 8
                items += DrawItem.Path(
                    listOf(PathCommand.Move(Point(x1, yy)), PathCommand.Quad(Point((x1 + x2) / 2, yy + 9), Point(x2, yy))),
                    stroke = ink, width = 1.8,
                )
                tiePending = false
            }
            if (slurOpen && slurStart == null) slurStart = Pt(nx, ny)
            lastNote = Pt(nx, ny)
            if (firstNoteX == null) firstNoteX = nx
            lastNoteX = nx
        }

        fun accG(c: String) = if (c == "#") "accidentalSharp" else "accidentalFlat"

        fun single(tok: String): Boolean {
            val m = singleRx.matchEntire(tok) ?: return false
            val g = m.groupValues
            val pre = g[1]; val v = g[2]; val dot = g[3]; val arts = g[4]; val flags = g[5]; val post = g[6]
            val off = (g[7].toIntOrNull() ?: 0).toDouble()
            val y = baseY - off * 5
            val down = flags.contains("d")
            val preW = if (pre.isEmpty()) 0.0 else Smufl.width(accG(pre)) + 4
            val nx = x + 9 + preW
            val sx = stemX(nx, down, flags.contains("x"))
            val end = if (down) y + 35 else y - 35
            val parts = mutableListOf(head(nx, y, filled = v != "w" && v != "h", whole = v == "w"))
            if (pre.isNotEmpty()) parts += DrawItem.Glyph(accG(pre), nx - headW / 2 - 3 - Smufl.width(accG(pre)), y, fill = ink)
            if (post.isNotEmpty()) parts += DrawItem.Glyph(accG(post), nx + headW / 2 + (if (down) 3 else 6), y, fill = ink)
            if (v != "w") parts += DrawItem.Line(sx, if (down) y + 1.5 else y - 1.5, sx, end, ink, 1.3)
            if (v == "e") parts += DrawItem.Glyph(if (down) "flag8thDown" else "flag8thUp", sx - 0.65, end, fill = ink)
            if (v == "s") parts += DrawItem.Glyph(if (down) "flag16thDown" else "flag16thUp", sx - 0.65, end, fill = ink)
            val onLine = y % 10 == 0.0
            if (dot.isNotEmpty()) parts += DrawItem.Circle(nx + (if (v == "w") 14 else 11), if (onLine) y - 5 else y, 2.0, ink)
            // İşaret, sapın karşı tarafında nota başının yanındaki ilk aralığa
            var by = if (down) (if (onLine) y - 15 else y - 10) else if (onLine) y + 15 else y + 10
            for (a in arts) {
                val art = when (a) {
                    '!' -> if (down) "articStaccatoAbove" else "articStaccatoBelow"
                    '>' -> if (down) "articAccentAbove" else "articAccentBelow"
                    '-' -> if (down) "articTenutoAbove" else "articTenutoBelow"
                    else -> null
                }
                if (art != null) parts += DrawItem.Glyph(art, nx - Smufl.width(art) / 2, by, fill = ink)
                if (a == '^') parts += DrawItem.Glyph("fermataAbove", nx - Smufl.width("fermataAbove") / 2, 30.0, fill = ink)
                by += if (down) -10 else 10
            }
            noteAt(nx, y)
            items += parts
            val base = if (v == "w") 32.0 else 28.0
            val dotAdd = if (dot.isEmpty()) 0.0 else 8.0
            val postAdd = if (post.isEmpty()) 0.0 else Smufl.width(accG(post)) + 8
            x += base + dotAdd + preW + postAdd
            return true
        }

        fun group(tok: String): Boolean {
            val m = groupRx.matchEntire(tok) ?: return false
            val trip = m.groupValues[1] == "3"
            val vs = mutableListOf<Char>()
            val dots = mutableListOf<Boolean>()
            for (c in m.groupValues[2]) {
                if (c == '.') dots[dots.size - 1] = true else {
                    vs += c; dots += false
                }
            }
            val n = vs.size
            val gap = 20.0
            val top = baseY - 33
            val xs = mutableListOf<Double>()
            var gx = x + 8
            for (i in 0 until n) {
                xs += gx
                gx += gap + (if (dots[i]) 7 else 0)
            }
            fun sx(i: Int) = stemX(xs[i], false)
            val parts = mutableListOf<DrawItem>()
            for ((i, nx) in xs.withIndex()) {
                parts += head(nx, baseY, true)
                parts += DrawItem.Line(sx(i), baseY - 1.5, sx(i), top, ink, 1.3)
                if (dots[i]) parts += DrawItem.Circle(nx + 11, baseY, 2.0, ink)
                noteAt(nx, baseY)
            }
            fun beam(x1: Double, x2: Double, row: Double): DrawItem = DrawItem.Rect(x1 - 0.65, top + row * 7.5, x2 - x1 + 1.3, 5.0, fill = ink)
            parts += beam(sx(0), sx(n - 1), 0.0)
            val stub = 9.0
            for (i in 0 until n) {
                if (vs[i] != 's') continue
                val prevS = i > 0 && vs[i - 1] == 's'
                val nextS = i < n - 1 && vs[i + 1] == 's'
                if (nextS) {
                    parts += beam(sx(i), sx(i + 1), 1.0)
                } else if (!prevS) {
                    parts += if (i == 0) beam(sx(i), sx(i) + stub, 1.0) else beam(sx(i) - stub, sx(i), 1.0)
                }
            }
            if (trip) {
                parts += DrawItem.Text(
                    "3", (xs[0] + xs[n - 1]) / 2 + 6, top - 6, 13.0, 700, italic = true, anchor = TextAnchor.middle, font = FontRole.serif, fill = ink,
                )
            }
            items += parts
            x = gx + 4
            return true
        }

        for (raw in score.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            var tok = raw
            if (tok.startsWith("(")) {
                slurOpen = true
                slurStart = null
                tok = tok.substring(1)
            }
            var closeSlur = false
            if (tok.endsWith(")") && tok.length > 1) {
                closeSlur = true
                tok = tok.dropLast(1)
            }
            if (tok.isEmpty()) continue

            val rest = restKinds[tok]
            if (tok.startsWith("ts:")) {
                val v = tok.substring(3)
                if (v == "C" || v == "¢") {
                    val g = if (v == "C") "timeSigCommon" else "timeSigCutCommon"
                    items += DrawItem.Glyph(g, x + 2, 60.0, fill = ink)
                    x += Smufl.width(g) + 14
                } else {
                    val parts = v.split("/")
                    val t = parts[0]
                    val b = if (parts.size > 1) parts[1] else ""
                    fun wOf(s: String): Double = if (isDigits(s)) s.fold(0.0) { acc, c -> acc + Smufl.width("timeSig$c") } else 20.0
                    val W = max(wOf(t), wOf(b))
                    fun digits(s: String, y: Double) {
                        if (!isDigits(s)) {
                            items += DrawItem.Text(s, x + 10, y + 8, 24.0, 800, anchor = TextAnchor.middle, fill = accent)
                            return
                        }
                        val ws = s.map { Smufl.width("timeSig$it") }
                        val total = ws.sum()
                        var cx = x + (W - total) / 2
                        for ((i, d) in s.withIndex()) {
                            items += DrawItem.Glyph("timeSig$d", cx, y, fill = ink)
                            cx += ws[i]
                        }
                    }
                    digits(t, 50.0)
                    digits(b, 70.0)
                    x += W + 14
                }
            } else if (tok == "|" || tok == "||") {
                if (tok == "|") {
                    items += DrawItem.Line(x + 4, 40.0, x + 4, 80.0, ink, 1.5)
                } else {
                    items += DrawItem.Line(x + 2, 40.0, x + 2, 80.0, ink, 1.5)
                    items += DrawItem.Rect(x + 6, 40.0, 4.5, 40.0, fill = ink)
                }
                x += if (tok == "|") 14 else 16
            } else if (tok == "~") {
                tiePending = true
            } else if (tok == "=" || tok == "+") {
                items += DrawItem.Text(tok, x + 9, baseY + 7, 22.0, 700, anchor = TextAnchor.middle, fill = accent)
                x += 22
            } else if (tok == "?") {
                items += DrawItem.Rect(x + 1, 47.0, 24.0, 26.0, 7.0, Paint.color(PaletteColor.violet500.rgba.opacity(0.18)), accent, 1.5)
                items += DrawItem.Text("?", x + 13, 66.0, 18.0, 800, anchor = TextAnchor.middle, fill = accent)
                x += 32
            } else if (tok.startsWith("t:")) {
                val s = tok.substring(2).replace("_", " ")
                items += DrawItem.Text(s, x + 2, baseY + 6, 17.0, 700, fill = accent)
                x += (s.length * 10 + 8).toDouble()
            } else if (tok.startsWith("tx:")) {
                tx = tok.substring(3).replace("_", " ")
            } else if (tok.startsWith("end:")) {
                endText = tok.substring(4).replace("_", " ")
            } else if (tok.startsWith("dyn:")) {
                dyn = tok.substring(4)
            } else if (tok.startsWith("hair:")) {
                hair = tok.substring(5)
            } else if (rest != null) {
                val (name, ry) = rest
                items += DrawItem.Glyph(name, x + 10 - Smufl.width(name) / 2, ry, fill = ink)
                x += 26
            } else if (!group(tok)) {
                single(tok)
            }

            val s0 = slurStart
            val s1 = lastNote
            if (closeSlur && s0 != null && s1 != null) {
                val y0 = min(s0.y, s1.y) - 42
                items += DrawItem.Path(
                    listOf(
                        PathCommand.Move(Point(s0.x + 4, s0.y - 38)),
                        PathCommand.Quad(Point((s0.x + s1.x) / 2 + 4, y0 - 12), Point(s1.x + 6, s1.y - 38)),
                    ),
                    stroke = ink, width = 1.8,
                )
                slurOpen = false
                slurStart = null
            }
        }

        val width = max(x + 10, 120.0)
        tx?.let { above += DrawItem.Text(it, 16.0, 22.0, 17.0, 800, font = FontRole.serif, fill = ink) }
        endText?.let {
            above += DrawItem.Text(it, width - 12, 28.0, 16.0, 800, italic = true, anchor = TextAnchor.end, font = FontRole.serif, fill = ink)
        }
        val fx = firstNoteX ?: 20.0
        val d = dyn
        if (d != null) {
            if (d.all { dynGlyph[it] != null }) {
                var cx = fx - 4
                for (c in d) {
                    val gname = dynGlyph.getValue(c)
                    below += DrawItem.Glyph(gname, cx, 102.0, 11.0, fill = ink)
                    cx += Smufl.width(gname, 11.0) * 0.92
                }
            } else {
                below += DrawItem.Text(d, fx - 4, 104.0, 20.0, 800, italic = true, font = FontRole.serif, fill = ink)
            }
        }
        val h = hair
        if (h != null) {
            val x1 = if (d?.isNotEmpty() == true) fx + 6 + (d.length * 12).toDouble() else fx - 4
            val x2 = max(lastNoteX + 10, x1 + 40)
            val (open, close) = if (h == "<") x1 to x2 else x2 to x1
            below += DrawItem.Path(
                listOf(PathCommand.Move(Point(close, 90.0)), PathCommand.Line(Point(open, 97.0)), PathCommand.Line(Point(close, 104.0))),
                stroke = ink, width = 1.8, round = true,
            )
        }

        val staff = listOf(40.0, 50.0, 60.0, 70.0, 80.0).map { DrawItem.Line(8.0, it, width - 8, it, line, 1.2, true) }
        return Drawing(
            ViewBox(0.0, 0.0, width, 112.0), staff + items + above + below,
            Drawing.Sizing(maxWidth = maxW ?: min(360.0, width * 2.4), maxHeight = 220.0),
        )
    }

    /**
     * Porte çizgisi olmadan tek vuruşluk nota grubu ("Kelimelerle ritim" satırları): aynı çizim, yalnız notalar; her
     * satırda aynı yükseklik (y 24–76), genişlik notalar kadar
     */
    fun rhythmFigure(score: String): Drawing {
        val items = notation(score).items.drop(5)
        val box = Smufl.box(items) ?: Box(0.0, 0.0, 40.0, 0.0)
        return Drawing(ViewBox(box.minX - 3, 24.0, box.maxX - box.minX + 6, 52.0), items, Drawing.Sizing(height = 40.0))
    }

    /** Terim soruları partisyonda nasıl görünüyorsa (web termScore); çizilemeyecekse null */
    fun termScore(display: String): String? {
        val d = display.trim()
        val dynamics = setOf("p", "pp", "ppp", "mp", "mf", "f", "ff", "fff", "sfz", "fp")
        if (d in dynamics) return "q q q q dyn:$d"
        if (d == "cresc.") return "q q q q q hair:<"
        if (d == "dim.") return "q q q q q hair:>"
        if (d == "Fermata") return "q q h^ ||"
        if (d == "Staccato") return "q! q! q! q!"
        if (d == "Legato") return "(q q@1 q@2 q@3)"
        if (d == "Tenuto") return "q- q- q- q-"
        if (d.startsWith("Da Capo")) return "q q q q || end:D.C."
        if (d == "Fine") return "q q h || end:Fine"
        if (d == "Coda") return "q q q q || end:Coda"
        if (d.length > 18 || d.contains("/")) return null
        return "tx:${d.replace(" ", "_")} q q q q"
    }

    /** Ritim sorusunda tek nota / sus gösterimi (web RhythmDisplay); çizilemeyecekse null */
    fun rhythmScore(rhythmType: String, displayText: String?): String? {
        val map = mapOf(
            "whole" to "w", "half" to "h", "quarter" to "q", "eighth" to "e", "sixteenth" to "s", "whole_rest" to "wr",
            "half_rest" to "hr", "quarter_rest" to "qr", "eighth_rest" to "er", "sixteenth_rest" to "sr",
        )
        map[rhythmType]?.let { return it }
        if (displayText != null && Regex("^[0-9]+/[0-9]+$").matches(displayText)) return "ts:$displayText"
        return null
    }
}
