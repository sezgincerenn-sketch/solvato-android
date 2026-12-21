// Porte çizimleri: tek nota portesi (soru ekranı), akor portesi, günlük hedef portesi, küçük anahtar ikonu.
// Web karşılıkları MusicalStaff.tsx, ChordStaffSvg.tsx, GoalStaff.tsx, Glyph.tsx (ClefIcon); iOS Staves.swift.
// Koordinatlar: porte çizgileri y = 40, 50, 60, 70, 80 (5. çizgiden 1.'ye); Sol anahtarında Do4 = 90.
package com.solvato.core

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

object Staves {
    private val ink = Paint.theme(ThemeColor.notation)
    private val line = Paint.theme(ThemeColor.staffLine)
    private val staffLines = listOf(40.0, 50.0, 60.0, 70.0, 80.0)

    /** Cevaptan sonra notanın rengi (doğru yeşil, yanlış kırmızı); hareketi Compose tarafında */
    enum class Feedback { correct, wrong }

    /** Tek nota portesi (web MusicalStaff): anahtar, ek çizgiler, diyez/bemol, nota başı ve sap */
    fun note(
        clef: Clef, noteY: Int, ledgerLines: List<Int>, accidental: Accidental? = null, showLabel: Boolean = false,
        feedback: Feedback? = null, maxHeight: Double? = null,
    ): Drawing {
        val noteX = 145.0
        val y = noteY.toDouble()
        val top = min(0.0, y - 42)
        val bottom = max(130.0, y + 44)
        val noteColor = when (feedback) {
            Feedback.correct -> Paint.palette(PaletteColor.green400)
            Feedback.wrong -> Paint.palette(PaletteColor.red400)
            null -> ink
        }
        val items = staffLines.map<Double, DrawItem> { DrawItem.Line(14.0, it, 196.0, it, line, 1.5, true) }.toMutableList()
        items += if (clef == Clef.treble) DrawItem.Glyph("gClef", 20.0, 70.0, fill = ink) else DrawItem.Glyph("fClef", 20.0, 50.0, fill = ink)
        for (ly in ledgerLines) {
            items += DrawItem.Line(noteX - 11, ly.toDouble(), noteX + 11, ly.toDouble(), line, 1.5, true)
        }
        val groupStart = items.size
        if (accidental != null) {
            val name = if (accidental == Accidental.sharp) "accidentalSharp" else "accidentalFlat"
            items += DrawItem.Glyph(name, noteX - 5.9 - 4 - Smufl.width(name), y, fill = noteColor)
        }
        items += DrawItem.Glyph("noteheadBlack", noteX - 5.9, y, fill = noteColor)
        // Orta çizginin altında sap yukarı ve sağda; orta çizgi ve üstünde aşağı ve solda. Ek çizgide orta çizgiye uzar.
        items += if (y > 60) DrawItem.Line(noteX + 5.3, y - 1.5, noteX + 5.3, min(y - 35, 60.0), noteColor, 1.3)
        else DrawItem.Line(noteX - 5.3, y + 1.5, noteX - 5.3, max(y + 35, 60.0), noteColor, 1.3)
        // Nota grubu (işaret + baş + sap): cevaptan sonra zıplar ya da titrer (web note-bounce / note-wobble)
        val group = groupStart until items.size
        val box = Smufl.box(items.subList(group.first, group.last + 1))!!
        if (showLabel) {
            items += DrawItem.Text(
                if (clef == Clef.treble) "Sol Anahtarı" else "Fa Anahtarı", 13.0, 118.0, 9.0, fill = Paint.theme(ThemeColor.staffLabel),
            )
        }
        return Drawing(
            ViewBox(0.0, top, 210.0, bottom - top), items,
            maxHeight?.let { Drawing.Sizing(height = it, notationShadow = true) } ?: Drawing.Sizing(maxWidth = 384.0, notationShadow = true),
            DrawGroup(group, Point((box.minX + box.maxX) / 2, (box.minY + box.maxY) / 2)),
        )
    }

    /** Akor portesi (web ChordStaffSvg): notalar üst üste, ikili aralıkta üstteki sağa kayar, işaretler sütunlara dizilir */
    fun chord(chord: Chord, color: Paint = Paint.theme(ThemeColor.violetText), maxWidth: Double = 310.0): Drawing {
        val dy = 18.0
        val hw = Smufl.width("noteheadBlack")
        val nx = 140.0
        val ys = chord.notes.map { it.staffY.toDouble() }
        val xs = ys.indices.map { i ->
            if (i > 0 && ys[i - 1] - ys[i] == 5.0 && !(i > 1 && ys[i - 2] - ys[i - 1] == 5.0)) nx + hw - 1 else nx
        }
        val ledgers = mutableListOf<Double>()
        fun addLedger(l: Double) { if (l !in ledgers) ledgers += l }
        for (y in ys) {
            var l = 90.0
            while (l <= y) { addLedger(l); l += 10 }
            l = 30.0
            while (l >= y) { addLedger(l); l -= 10 }
        }
        val items = staffLines.map<Double, DrawItem> { DrawItem.Line(14.0, it + dy, 196.0, it + dy, line, 1.3) }.toMutableList()
        items += DrawItem.Glyph("gClef", 20.0, 70 + dy, fill = ink, opacity = 0.85)
        val maxX = xs.max()
        for (y in ledgers) {
            items += DrawItem.Line(nx - hw / 2 - 4, y + dy, maxX + hw / 2 + 4, y + dy, line, 1.3)
        }
        val glow: Paint? = (color as? Paint.Color)?.let { Paint.color(it.rgba.opacity(0x88 / 255.0)) }
        val colLast = mutableListOf<Double?>()
        val accNames = mapOf(-2 to "accidentalDoubleFlat", -1 to "accidentalFlat", 1 to "accidentalSharp", 2 to "accidentalDoubleSharp")
        for (i in chord.notes.indices.reversed()) {
            val n = chord.notes[i]
            val y = ys[i]
            val acc = accNames[n.acc]
            var ac = 0
            if (acc != null) {
                while (ac < colLast.size) {
                    val last = colLast[ac] ?: break
                    if (abs(last - y) < 22) ac += 1 else break
                }
                while (colLast.size <= ac) colLast += null
                colLast[ac] = y
            }
            val ax = nx - hw / 2 - 3 - (acc?.let { Smufl.width(it) + ac * 11.0 } ?: 0.0)
            if (acc != null) items += DrawItem.Glyph(acc, ax, y + dy, fill = color)
            items += DrawItem.Glyph("noteheadBlack", xs[i] - hw / 2, y + dy, fill = color, opacity = 0.95, glow = glow)
        }
        return Drawing(ViewBox(0.0, 0.0, 210.0, 140.0), items, Drawing.Sizing(maxWidth = maxWidth))
    }

    /**
     * Günlük hedef portesi (web GoalStaff): hedefin her parçası bir nota; çözülen kadar dolu, kalanlar soluk.
     * Hedef 10'dan büyükse 10 nota, her nota hedef/10 soru.
     */
    fun goal(done: Int, goal: Int): Drawing {
        val w = 330.0
        val firstX = 54.0
        val headW = 11.8
        val n = max(1, min(goal, 10))
        val filled = if (goal > 0) min(n, floor(done.toDouble() / goal * n).toInt()) else 0
        val gap = (w - firstX - 22) / n
        val items = staffLines.map<Double, DrawItem> { DrawItem.Line(2.0, it, w - 2, it, line, 1.2) }.toMutableList()
        items += DrawItem.Glyph("gClef", 6.0, 70.0, fill = ink)
        val violet = Paint.theme(ThemeColor.violetText)
        for (i in 0 until n) {
            val y = (85 - 5 * i).toDouble()
            val x = firstX + i * gap
            if (i >= filled) {
                items += DrawItem.Glyph("noteheadHalf", x, y, fill = Paint.theme(ThemeColor.textDisabled))
                continue
            }
            val up = y > 60
            items += DrawItem.Glyph("noteheadBlack", x, y, fill = violet)
            val sx = if (up) x + headW - 0.7 else x + 0.7
            items += DrawItem.Line(sx, if (up) y - 1.5 else y + 1.5, sx, if (up) y - 35 else y + 35, violet, 1.3)
        }
        val full = filled >= n
        items += DrawItem.Line(w - 4, 40.0, w - 4, 80.0, if (full) violet else line, if (full) 3.0 else 1.2)
        return Drawing(ViewBox(0.0, 24.0, w, 72.0), items, Drawing.Sizing())
    }

    /**
     * Beşliler çemberi kartı: sol anahtarı, donanım ve dizinin 8 notası (birlik nota başı); çalan nota mor.
     * Donanım yerleri: diyezler Fa5 Do5 Sol5 Re5 La4 Mi5 Si4, bemoller Si4 Mi5 La4 Re5 Sol4 Do5 Fa4.
     */
    fun keyScale(key: KeySpelling, notes: List<SpelledNote>, highlight: Int? = null): Drawing {
        val sharpPos = listOf(3 to 5, 0 to 5, 4 to 5, 1 to 5, 5 to 4, 2 to 5, 6 to 4)
        val flatPos = listOf(6 to 4, 2 to 5, 5 to 4, 1 to 5, 4 to 4, 0 to 5, 3 to 4)
        val sharp = key.signature > 0
        val accName = if (sharp) "accidentalSharp" else "accidentalFlat"
        val n = abs(key.signature)
        val accStep = Smufl.width(accName) + 2
        val firstAcc = 50.0
        val firstNote = firstAcc + n * accStep + 20
        val gap = 27.0
        val headW = Smufl.width("noteheadWhole")
        val w = firstNote + (max(notes.size, 1) - 1) * gap + headW + 16
        val items = staffLines.map<Double, DrawItem> { DrawItem.Line(6.0, it, w - 6, it, line, 1.2, true) }.toMutableList()
        items += DrawItem.Glyph("gClef", 12.0, 70.0, fill = ink)
        for (i in 0 until n) {
            val (letter, oct) = if (sharp) sharpPos[i] else flatPos[i]
            val y = SpelledNote(letter, 0, oct).trebleY
            items += DrawItem.Glyph(accName, firstAcc + i * accStep, y, fill = ink)
        }
        val accent = Paint.theme(ThemeColor.violetText)
        notes.forEachIndexed { i, note ->
            val x = firstNote + i * gap
            val y = note.trebleY
            // Ek çizgiler: Do4 (90) ve üstte La5 (30), Do6 (20)
            val ledgers = mutableListOf<Double>()
            if (y >= 90) ledgers += 90.0
            if (y <= 30) ledgers += 30.0
            if (y <= 20) ledgers += 20.0
            for (l in ledgers) items += DrawItem.Line(x - 4, l, x + headW + 4, l, line, 1.2, true)
            items += DrawItem.Glyph("noteheadWhole", x, y, fill = if (highlight == i) accent else ink)
        }
        return Drawing(ViewBox(0.0, 10.0, w, 92.0), items, Drawing.Sizing(maxWidth = 384.0, notationShadow = true))
    }

    /** Metin içindeki küçük anahtar ikonu (web ClefIcon); renk çevredeki yazının rengi */
    fun clefIcon(clef: Clef, size: Double = 20.0): Drawing {
        val name = if (clef == Clef.treble) "gClef" else "fClef"
        val g = Smufl.glyphs.getValue(name)
        val hSp = g.northEast.y - g.southWest.y
        val wSp = g.northEast.x - g.southWest.x
        // Sol anahtarı daha uzun; ikisi aynı kutuya sığsın
        val sp = if (clef == Clef.treble) size / hSp else (size * 0.62) / hSp
        val w = wSp * sp
        val yOrigin = if (clef == Clef.treble) g.northEast.y * sp else (size - hSp * sp) / 2 + g.northEast.y * sp
        return Drawing(
            ViewBox(g.southWest.x * sp - 1, 0.0, w + 2, size), listOf(DrawItem.Glyph(name, 0.0, yOrigin, sp, fill = Paint.Current)),
            Drawing.Sizing(height = size, width = w + 2),
        )
    }
}
