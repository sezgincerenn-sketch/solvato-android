// SVG yol metnini ("M12 2l3.09 6.26…") mutlak koordinatlı çizim komutlarına çevirir. İkonlar, yıldız, logo ve Bravura
// sembolleri SVG yolu olarak yazılmış; Compose katmanı komutları Path'e çevirir. iOS karşılığı SVGPath.swift.
// Desteklenen komutlar: M L H V C S Q T A Z (büyük harf mutlak, küçük harf göreli). Yaylar kübik eğriye çevrilir.
package com.solvato.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class Point(val x: Double, val y: Double)

sealed class PathCommand {
    data class Move(val p: Point) : PathCommand()
    data class Line(val p: Point) : PathCommand()
    /** kontrol 1, kontrol 2, bitiş */
    data class Cubic(val c1: Point, val c2: Point, val end: Point) : PathCommand()
    /** kontrol, bitiş */
    data class Quad(val c: Point, val end: Point) : PathCommand()
    data object Close : PathCommand()
}

class SVGPathError(message: String) : Exception(message)

object SVGPath {
    /** Yol metnini komutlara çevirir. Bozuk metinde hata verir (sessizce yanlış çizmez). */
    fun parse(d: String): List<PathCommand> {
        val sc = Tokens(d.toByteArray(Charsets.UTF_8))
        val out = mutableListOf<PathCommand>()
        var current = Point(0.0, 0.0)
        var start = Point(0.0, 0.0)
        var lastCubic: Point? = null
        var lastQuad: Point? = null
        var command = 0

        while (true) {
            sc.skipSeparators()
            val c = sc.peek() ?: break
            if (Tokens.isCommand(c)) {
                command = c
                sc.advance()
            } else if (command == 0) {
                throw SVGPathError(c.toChar().toString())
            } else if (command == 'M'.code) {
                command = 'L'.code
            } else if (command == 'm'.code) {
                command = 'l'.code
            }

            val relative = command >= 'a'.code
            val base = if (relative) current else Point(0.0, 0.0)
            fun point(): Point {
                val x = sc.number()
                val y = sc.number()
                return Point(base.x + x, base.y + y)
            }

            when ((command or 0x20).toChar()) {
                'm' -> {
                    current = point(); start = current; out += PathCommand.Move(current)
                }
                'l' -> {
                    current = point(); out += PathCommand.Line(current)
                }
                'h' -> {
                    val n = sc.number()
                    current = Point((if (relative) current.x else 0.0) + n, current.y)
                    out += PathCommand.Line(current)
                }
                'v' -> {
                    val n = sc.number()
                    current = Point(current.x, (if (relative) current.y else 0.0) + n)
                    out += PathCommand.Line(current)
                }
                'c' -> {
                    val c1 = point(); val c2 = point(); current = point()
                    out += PathCommand.Cubic(c1, c2, current); lastCubic = c2
                }
                's' -> {
                    val c1 = reflect(lastCubic, current); val c2 = point(); current = point()
                    out += PathCommand.Cubic(c1, c2, current); lastCubic = c2
                }
                'q' -> {
                    val cc = point(); current = point()
                    out += PathCommand.Quad(cc, current); lastQuad = cc
                }
                't' -> {
                    val cc = reflect(lastQuad, current); current = point()
                    out += PathCommand.Quad(cc, current); lastQuad = cc
                }
                'a' -> {
                    val rx = sc.number(); val ry = sc.number(); val rot = sc.number()
                    val large = sc.flag(); val sweep = sc.flag()
                    val end = point()
                    out += arc(current, end, rx, ry, rot, large, sweep)
                    current = end
                }
                'z' -> {
                    out += PathCommand.Close; current = start
                }
                else -> throw SVGPathError(command.toChar().toString())
            }
            val lower = (command or 0x20).toChar()
            if (lower != 'c' && lower != 's') lastCubic = null
            if (lower != 'q' && lower != 't') lastQuad = null
            if (lower == 'z') command = 0
        }
        return out
    }

    private fun reflect(p: Point?, c: Point): Point = if (p == null) c else Point(2 * c.x - p.x, 2 * c.y - p.y)

    /** SVG yayı (uç nokta biçimi) → kübik eğriler. SVG 1.1 ek F.6'daki dönüşüm. */
    internal fun arc(p0: Point, p1: Point, rxIn: Double, ryIn: Double, rotation: Double, large: Boolean, sweep: Boolean): List<PathCommand> {
        if (p0 == p1) return emptyList()
        var rx = abs(rxIn)
        var ry = abs(ryIn)
        if (rx == 0.0 || ry == 0.0) return listOf(PathCommand.Line(p1))
        val phi = rotation * Math.PI / 180
        val cosPhi = cos(phi)
        val sinPhi = sin(phi)
        val dx = (p0.x - p1.x) / 2
        val dy = (p0.y - p1.y) / 2
        val x1p = cosPhi * dx + sinPhi * dy
        val y1p = -sinPhi * dx + cosPhi * dy
        val lambda = (x1p * x1p) / (rx * rx) + (y1p * y1p) / (ry * ry)
        if (lambda > 1) {
            rx *= sqrt(lambda)
            ry *= sqrt(lambda)
        }
        val num = rx * rx * ry * ry - rx * rx * y1p * y1p - ry * ry * x1p * x1p
        val den = rx * rx * y1p * y1p + ry * ry * x1p * x1p
        var coef = sqrt(max(0.0, num) / den)
        if (large == sweep) coef = -coef
        val cxp = coef * rx * y1p / ry
        val cyp = -coef * ry * x1p / rx
        val cx = cosPhi * cxp - sinPhi * cyp + (p0.x + p1.x) / 2
        val cy = sinPhi * cxp + cosPhi * cyp + (p0.y + p1.y) / 2

        fun angle(ux: Double, uy: Double, vx: Double, vy: Double) = atan2(ux * vy - uy * vx, ux * vx + uy * vy)
        val theta1 = angle(1.0, 0.0, (x1p - cxp) / rx, (y1p - cyp) / ry)
        var delta = angle((x1p - cxp) / rx, (y1p - cyp) / ry, (-x1p - cxp) / rx, (-y1p - cyp) / ry)
        if (!sweep && delta > 0) delta -= 2 * Math.PI
        if (sweep && delta < 0) delta += 2 * Math.PI

        val segments = max(1, ceil(abs(delta) / (Math.PI / 2) - 1e-9).toInt())
        val step = delta / segments
        val k = 4.0 / 3.0 * tan(step / 4)
        val result = mutableListOf<PathCommand>()
        var t = theta1
        fun onEllipse(a: Double): Pair<Point, Point> {
            val x = rx * cos(a)
            val y = ry * sin(a)
            val dxa = -rx * sin(a)
            val dya = ry * cos(a)
            return Point(cx + cosPhi * x - sinPhi * y, cy + sinPhi * x + cosPhi * y) to
                Point(cosPhi * dxa - sinPhi * dya, sinPhi * dxa + cosPhi * dya)
        }
        for (i in 0 until segments) {
            val (a, da) = onEllipse(t)
            val (b, db) = onEllipse(t + step)
            val end = if (i == segments - 1) p1 else b
            result += PathCommand.Cubic(Point(a.x + k * da.x, a.y + k * da.y), Point(b.x - k * db.x, b.y - k * db.y), end)
            t += step
        }
        return result
    }

    /** Sayı ve komut harflerini sırayla okur */
    private class Tokens(val bytes: ByteArray) {
        var i = 0

        fun peek(): Int? = if (i < bytes.size) bytes[i].toInt() and 0xFF else null
        fun advance() { i += 1 }

        fun skipSeparators() {
            while (true) {
                val c = peek() ?: return
                if (c == ' '.code || c == ','.code || c == 0x0A || c == 0x0D || c == 0x09) i += 1 else return
            }
        }

        /** Yay bayrağı: tek rakam (0/1), boşluksuz yazılabilir ("a2 2 0 011 1") */
        fun flag(): Boolean {
            skipSeparators()
            val c = peek()
            if (c != '0'.code && c != '1'.code) throw SVGPathError("yay bayrağı")
            i += 1
            return c == '1'.code
        }

        private fun isDigit(c: Int?) = c != null && c >= '0'.code && c <= '9'.code

        /** "-1.5", ".33", "1e-3"; "1.65.33" iki ayrı sayıdır */
        fun number(): Double {
            skipSeparators()
            val begin = i
            peek()?.let { if (it == '-'.code || it == '+'.code) i += 1 }
            var sawDot = false
            var sawDigit = false
            while (true) {
                val c = peek() ?: break
                if (isDigit(c)) {
                    sawDigit = true; i += 1
                } else if (c == '.'.code && !sawDot) {
                    sawDot = true; i += 1
                } else break
            }
            if (sawDigit && (peek() == 'e'.code || peek() == 'E'.code)) {
                i += 1
                if (peek() == '-'.code || peek() == '+'.code) i += 1
                while (isDigit(peek())) i += 1
            }
            val text = String(bytes, begin, i - begin, Charsets.UTF_8)
            val v = if (sawDigit) text.toDoubleOrNull() else null
            return v ?: throw SVGPathError("sayı ($begin. karakter)")
        }

        companion object {
            fun isCommand(c: Int) = "MmLlHhVvCcSsQqTtAaZz".any { it.code == c }
        }
    }
}
