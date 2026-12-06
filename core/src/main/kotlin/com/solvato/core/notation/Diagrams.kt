// Çalışma kartlarındaki küçük şema klavye (web MemoVisuals KeyIntervals): akorun notaları renkli, tuş adları yazılı,
// üstte iki nota arasındaki yarım ses sayısı kemerle. Majör/minör dersi ve akor kartları kullanır. iOS: Diagrams.swift.
package com.solvato.core

import kotlin.math.max

object Diagrams {
    private val whiteOfPc = mapOf(0 to 0, 2 to 1, 4 to 2, 5 to 3, 7 to 4, 9 to 5, 11 to 6)
    private val blackPcs = listOf(1, 3, 6, 8, 10)
    private val blackAfter = mapOf(1 to 0, 3 to 1, 6 to 3, 8 to 4, 10 to 5)
    val trPc = listOf("Do", "Do#", "Re", "Mi♭", "Mi", "Fa", "Fa#", "Sol", "La♭", "La", "Si♭", "Si")

    /** semis: Do'dan uzaklık (0–23). gaps: aradaki yarım ses sayılarını göster. skip: "atla" yazılan tuşlar. */
    fun keyIntervals(
        semis: List<Int>, color: RGBA, names: List<String>? = null, gaps: Boolean = true, skip: List<Int> = emptyList(),
        octaves: Int? = null,
    ): Drawing {
        val oct = octaves ?: if ((semis.maxOrNull() ?: 0) >= 12) 2 else 1
        val nW = 7 * oct
        val W = 320.0
        val kw = W / nW
        val top = if (gaps) 30.0 else 6.0
        val H = 74.0
        fun xOf(semi: Int): Double {
            val o = (semi / 12).toDouble()
            val pc = semi % 12
            whiteOfPc[pc]?.let { return (o * 7 + it + 0.5) * kw }
            return (o * 7 + blackAfter.getValue(pc) + 1) * kw
        }
        val lit = semis.toSet()
        val c = Paint.color(color)
        val items = mutableListOf<DrawItem>()
        val slate400 = Paint.color(PaletteColor.slate400.rgba)
        for (i in 0 until nW) {
            val pc = listOf(0, 2, 4, 5, 7, 9, 11)[i % 7]
            val semi = (i / 7) * 12 + pc
            val on = semi in lit
            val idx = semis.indexOf(semi)
            items += DrawItem.Rect(i * kw + 0.5, top, kw - 1, H, 3.0, if (on) c else Paint.color(Piano.diagramWhite), slate400, 0.8)
            if (on) {
                items += DrawItem.Text(
                    names?.get(idx) ?: trPc[pc], (i + 0.5) * kw, top + H - 7, if (oct == 1) 13.0 else 11.0, 800,
                    anchor = TextAnchor.middle, fill = Paint.color(PaletteColor.slate900.rgba),
                )
            }
            if (semi in skip) {
                items += DrawItem.Text("atla", (i + 0.5) * kw, top + H - 7, 11.0, 700, anchor = TextAnchor.middle, fill = slate400)
            }
        }
        for (o in 0 until oct) {
            for (pc in blackPcs) {
                val semi = o * 12 + pc
                val on = semi in lit
                val x = (o * 7 + blackAfter.getValue(pc) + 1) * kw
                items += DrawItem.Rect(
                    x - kw * 0.3, top, kw * 0.6, H * 0.6, 2.0, if (on) c else Paint.color(Piano.diagramBlack),
                    if (on) Paint.color(PaletteColor.white.rgba) else null, 1.0,
                )
                val idx = semis.indexOf(semi)
                if (on && idx >= 0) {
                    items += DrawItem.Text(
                        names?.get(idx) ?: trPc[pc], x, top + H * 0.6 - 5, if (oct == 1) 11.0 else 9.0, 800,
                        anchor = TextAnchor.middle, fill = Paint.color(PaletteColor.white.rgba),
                    )
                }
            }
        }
        if (gaps) {
            for (i in 0 until max(0, semis.size - 1)) {
                val x1 = xOf(semis[i])
                val x2 = xOf(semis[i + 1])
                val mid = (x1 + x2) / 2
                items += DrawItem.Path(
                    listOf(PathCommand.Move(Point(x1, top - 2)), PathCommand.Quad(Point(mid, top - 26), Point(x2, top - 2))),
                    null, c, 1.8,
                )
                items += DrawItem.Rect(mid - 9, top - 25, 18.0, 15.0, 7.0, Paint.color(PaletteColor.slate900.rgba), c, 1.0)
                items += DrawItem.Text("${semis[i + 1] - semis[i]}", mid, top - 13.5, 11.0, 800, anchor = TextAnchor.middle, fill = c)
            }
        }
        return Drawing(ViewBox(0.0, 0.0, W, top + H + 2), items, Drawing.Sizing())
    }
}
