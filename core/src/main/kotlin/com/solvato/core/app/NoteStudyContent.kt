// Çalışma › Notalar dersleri: Sol/Fa anahtarı notaları (‹ › ile gezinme, porte, mini piyano), diyez ve bemol, ezber
// cümleleri. Web study/NotesStudy.tsx, shared.tsx, data/accidentals.ts; iOS App/NoteStudyContent.swift. Veri ve kurallar
// burada (altın tablo nota-dersleri.json).
package com.solvato.core

import kotlin.math.abs
import kotlin.math.max

data class StaffNoteRef(val name: String, val y: Int, val ledger: List<Int>, val label: String, val desc: String)

object Accidentals {
    val symbol = mapOf(Accidental.sharp to "♯", Accidental.flat to "♭")
    /** Hangi doğal notalara diyez / bemol eklenebilir */
    val sharpNames = listOf("Do", "Re", "Fa", "Sol", "La")
    val flatNames = listOf("Re", "Mi", "Sol", "La", "Si")
    internal val sharpKey = mapOf("Do" to "Do#", "Re" to "Re#", "Fa" to "Fa#", "Sol" to "Sol#", "La" to "La#")
    internal val flatKey = mapOf("Re" to "Do#", "Mi" to "Re#", "Sol" to "Fa#", "La" to "Sol#", "Si" to "La#")
    val letter = mapOf("Do" to "C", "Re" to "D", "Mi" to "E", "Fa" to "F", "Sol" to "G", "La" to "A", "Si" to "B")

    /** Piyanodaki siyah tuş adı */
    fun key(name: String, acc: Accidental): String? = (if (acc == Accidental.sharp) sharpKey else flatKey)[name]

    /** "Do#" → "Do♯ / Re♭" */
    fun blackKeyLabel(key: String): String {
        val sharp = key.replace("#", "♯")
        val flat = listOf("Re", "Mi", "Sol", "La", "Si").firstOrNull { flatKey[it] == key }
        return if (flat != null) "$sharp / $flat♭" else sharp
    }
}

object NoteStudy {
    val pianoOrder = listOf("Do", "Re", "Mi", "Fa", "Sol", "La", "Si")
    val blackAfter = listOf(0, 1, 3, 4, 5)
    internal val trebleOctaves = listOf(4, 4, 4, 4, 4, 4, 4, 5, 5, 5, 5, 5, 5)
    internal val bassOctaves = listOf(2, 2, 2, 2, 2, 3, 3, 3, 3, 3, 3, 3, 4)

    private fun r(n: String, y: Int, ledger: List<Int>, label: String, desc: String) = StaffNoteRef(n, y, ledger, label, desc)
    private fun r(n: String, y: Int, label: String, desc: String) = r(n, y, emptyList(), label, desc)

    val treble: List<StaffNoteRef> = listOf(
        r("Do", 90, listOf(90), "Do (C4)", "Alttaki 1. ek çizgi — Orta Do"),
        r("Re", 85, "Re (D4)", "1. çizgi altı"),
        r("Mi", 80, "Mi (E4)", "1. çizgi"),
        r("Fa", 75, "Fa (F4)", "1.–2. çizgi arası"),
        r("Sol", 70, "Sol (G4)", "2. çizgi — Anahtar çizgisi"),
        r("La", 65, "La (A4)", "2.–3. çizgi arası"),
        r("Si", 60, "Si (B4)", "3. (orta) çizgi"),
        r("Do", 55, "Do (C5)", "3.–4. çizgi arası"),
        r("Re", 50, "Re (D5)", "4. çizgi"),
        r("Mi", 45, "Mi (E5)", "4.–5. çizgi arası"),
        r("Fa", 40, "Fa (F5)", "5. çizgi"),
        r("Sol", 35, "Sol (G5)", "5. çizgi üstü"),
        r("La", 30, listOf(30), "La (A5)", "Üstteki 1. ek çizgi"),
    )

    val bass: List<StaffNoteRef> = listOf(
        r("Mi", 90, listOf(90), "Mi (E2)", "Alttaki 1. ek çizgi"),
        r("Fa", 85, "Fa (F2)", "1. çizgi altı"),
        r("Sol", 80, "Sol (G2)", "1. çizgi"),
        r("La", 75, "La (A2)", "1.–2. çizgi arası"),
        r("Si", 70, "Si (B2)", "2. çizgi"),
        r("Do", 65, "Do (C3)", "2.–3. çizgi arası"),
        r("Re", 60, "Re (D3)", "3. (orta) çizgi"),
        r("Mi", 55, "Mi (E3)", "3.–4. çizgi arası"),
        r("Fa", 50, "Fa (F3)", "4. çizgi"),
        r("Sol", 45, "Sol (G3)", "4.–5. çizgi arası"),
        r("La", 40, "La (A3)", "5. çizgi"),
        r("Si", 35, "Si (B3)", "5. çizgi üstü"),
        r("Do", 30, listOf(30), "Do (C4)", "Üstteki 1. ek çizgi — Orta Do"),
    )

    fun notes(clef: Clef): List<StaffNoteRef> = if (clef == Clef.treble) treble else bass
    fun octaves(clef: Clef): List<Int> = if (clef == Clef.treble) trebleOctaves else bassOctaves
}

/** Notaları keşfet dersinin durumu (web StaffStudy): doğal notalar ya da ♯/♭ seçimiyle diyezli/bemollü notalar */
class StaffStudyState(
    val clef: Clef,
    /** true: Diyez ve bemol dersi */
    val accidentalsMode: Boolean,
) {
    var acc: Accidental? = if (accidentalsMode) Accidental.sharp else null
        private set
    /** Seçili notanın tablodaki sırası */
    var selected: Int = 0
        private set

    init {
        selected = list.firstOrNull() ?: 0
    }

    fun copy(): StaffStudyState = StaffStudyState(clef, accidentalsMode).also { it.acc = acc; it.selected = selected }
    override fun equals(other: Any?) =
        other is StaffStudyState && clef == other.clef && accidentalsMode == other.accidentalsMode && acc == other.acc && selected == other.selected
    override fun hashCode() = listOf(clef, accidentalsMode, acc, selected).hashCode()

    internal val notes: List<StaffNoteRef> get() = NoteStudy.notes(clef)
    internal val octaves: List<Int> get() = NoteStudy.octaves(clef)

    /** Gezilebilen notaların tablodaki sıraları */
    val list: List<Int>
        get() = notes.indices.filter { i ->
            val a = acc ?: return@filter true
            notes[i].name in (if (a == Accidental.sharp) Accidentals.sharpNames else Accidentals.flatNames)
        }

    val pos: Int get() = max(0, list.indexOf(selected))
    val note: StaffNoteRef get() = notes[selected]
    val octave: Int get() = octaves[selected]

    /** "1/13" */
    val counter: String get() = "${pos + 1}/${list.size}"

    /** ‹ › ile geçilen notanın sesi (web go: işaretliyse siyah tuş, "Re♭" → "Do#") */
    val playPitch: Pitch get() = Pitch(acc?.let { Accidentals.key(note.name, it) } ?: note.name, octave)

    /** ‹ › ile bir önceki / sonraki nota (başa sarar) */
    fun go(delta: Int) {
        val l = list
        selected = l[(pos + delta + l.size) % l.size]
    }

    /** ♯ Diyez / ♭ Bemol seçimi: listenin ilk notasına geçer */
    fun setAcc(a: Accidental) {
        acc = a
        selected = list.firstOrNull() ?: 0
    }

    /**
     * Mini piyanoda basılan tuşun dersteki notası (tablodaki sıra). Doğal derste beyaz tuşlar; Diyez-bemol dersinde siyah
     * tuşlar ve sekme korunur (R10): diyezde tuşun solundaki nota (Fa# → Fa♯), bemolde sağındaki (Fa# → Sol♭).
     */
    internal fun target(n: String, o: Int, sharp: Boolean): Int? {
        val name: String? = if (!accidentalsMode) (if (sharp) null else n)
        else if (!sharp) null
        else if (acc == Accidental.flat) Accidentals.flatNames.firstOrNull { Accidentals.flatKey[it] == "$n#" }
        else if (n in Accidentals.sharpNames) n else null
        if (name == null) return null
        return notes.indices.firstOrNull { notes[it].name == name && octaves[it] == o }
    }

    /** Mini piyanoda bu tuşa basınca bir notaya geçilebilir mi */
    fun available(n: String, o: Int, sharp: Boolean): Boolean = target(n, o, sharp) != null

    /** Mini piyanoda bir tuşa basıldı (geçilemeyen tuş yalnız ses çalar) */
    fun pick(n: String, o: Int, sharp: Boolean) {
        val i = target(n, o, sharp) ?: return
        selected = i
    }

    /** Kutudaki kısa ad: "Do" ya da "Do♯" */
    val badge: String get() = note.name + (acc?.let { Accidentals.symbol[it] } ?: "")

    val title: String
        get() {
            val a = acc ?: return note.label
            val s = Accidentals.symbol[a] ?: return note.label
            return "${note.name}$s (${Accidentals.letter.getValue(note.name)}$s$octave)"
        }

    val desc: String
        get() {
            val a = acc ?: return note.desc
            val key = Accidentals.key(note.name, a) ?: ""
            return "${note.name} notasının yarım ses ${if (a == Accidental.sharp) "üstü (yükseltir)" else "altı (alçaltır)"}. Piyanoda siyah tuştur: ${Accidentals.blackKeyLabel(key)}."
        }

    /** Mini piyanonun üstündeki ad ("Do" ya da "Do♯ / Re♭") */
    val keyName: String get() = acc?.let { Accidentals.key(note.name, it) }?.let { Accidentals.blackKeyLabel(it) } ?: note.name

    data class Highlight(val name: String, val octave: Int, val black: Boolean)

    /** Mini piyanoda yanan tuş: (ad, oktav, siyah mı) */
    val highlighted: Highlight
        get() {
            val a = acc
            val key = a?.let { Accidentals.key(note.name, it) } ?: return Highlight(note.name, octave, false)
            return Highlight(key.replace("#", ""), octave, true)
        }

    /** Klavye anahtarın porte aralığını sabit gösterir: Sol Do4–Si5, Fa Do2–Do4 */
    val startOctave: Int get() = if (clef == Clef.treble) 4 else 2
    val whites: Int get() = if (clef == Clef.treble) 14 else 15

    val hint: String
        get() = if (accidentalsMode) "Bir siyah tuşa bas: o nota portede gösterilir."
        else "Bir beyaz tuşa bas: o nota portede gösterilir. Siyah tuşlar Diyez ve bemol dersinde."

    /** Ekrandaki yazılar sırasıyla (altın tablo karşılaştırması için) */
    val texts: List<String>
        get() {
            val t = if (accidentalsMode) mutableListOf("♯ Diyez", "♭ Bemol") else mutableListOf()
            t += listOf("‹", counter, "Oklarla ya da piyanoda bir tuşa basarak gez", "›", badge, title, desc, "Piyanoda:", keyName)
            for (i in 0 until whites) {
                val n = NoteStudy.pianoOrder[i % 7]
                t += if (n == "Do") "$n${startOctave + i / 7}" else n
            }
            return t + hint
        }

    /** Mini piyano tuşlarının erişilebilirlik adları: önce beyazlar, sonra siyahlar ("Do#4") */
    val keyLabels: List<String>
        get() {
            val w = (0 until whites).map { "${NoteStudy.pianoOrder[it % 7]}${startOctave + it / 7}" }
            val b = (0 until whites - 1).filter { (it % 7) in NoteStudy.blackAfter }.map { "${NoteStudy.pianoOrder[it % 7]}#${startOctave + it / 7}" }
            return w + b
        }
}

// Ezber cümleleri
data class MnemonicCard(
    val title: String,
    val notes: String,
    val letterColors: List<PaletteColor>,
    val mnemonic: String,
    /** [vurgulanan hece, kalan] */
    val words: List<Pair<String, String>>,
    val lines: Boolean,
    val backDotColor: PaletteColor,
    val noteNames: List<String>,
) {
    /** Notanın rengi (web colorOf): nota adının rengi, yoksa kartın rengi */
    fun color(i: Int): PaletteColor = NoteColors.byName[noteNames[i]] ?: backDotColor

    val cardTitle: String get() = if (lines) "Çizgilerdeki notalar" else "Aralıklardaki notalar"

    /** "Dinle": kartın notaları porte üzerindeki oktavlarıyla (web MemoCard octs), 260 ms arayla çalınır */
    fun pitches(clef: Clef): List<Pitch> {
        val octs = if (clef == Clef.treble) (if (lines) listOf(4, 4, 4, 5, 5) else listOf(4, 4, 5, 5))
        else if (lines) listOf(2, 2, 3, 3, 3) else listOf(2, 3, 3, 3)
        return noteNames.zip(octs).map { (n, o) -> Pitch(n, o) }
    }
}

object Mnemonics {
    fun cards(clef: Clef): List<MnemonicCard> = if (clef == Clef.treble) treble else bass


    internal val treble = listOf(
        MnemonicCard(
            "Çizgideki Notalar", "Mi · Sol · Si · Re · Fa",
            listOf(PaletteColor.amber400, PaletteColor.green400, PaletteColor.violet400, PaletteColor.orange400, PaletteColor.lime400),
            "Misafir Sola Silgiyi Reçele Fırlattı", listOf("Mi" to "safir", "Sol" to "a", "Si" to "lgiyi", "Re" to "çele", "F" to "ırlattı"),
            true, PaletteColor.violet600, listOf("Mi", "Sol", "Si", "Re", "Fa"),
        ),
        MnemonicCard(
            "Aralıktaki Notalar", "Fa · La · Do · Mi", listOf(PaletteColor.lime400, PaletteColor.blue400, PaletteColor.red400, PaletteColor.amber400),
            "Fare Lahanayı Dolapta Mideledi", listOf("Fa" to "re", "La" to "hanayı", "Do" to "lapta", "Mi" to "deledi"),
            false, PaletteColor.amber500, listOf("Fa", "La", "Do", "Mi"),
        ),
    )

    internal val bass = listOf(
        MnemonicCard(
            "Çizgideki Notalar", "Sol · Si · Re · Fa · La",
            listOf(PaletteColor.green400, PaletteColor.violet400, PaletteColor.orange400, PaletteColor.lime400, PaletteColor.blue400),
            "Solucan Simit, Reçel, Fasulye, Lahana yedi",
            listOf("Sol" to "ucan", "Si" to "mit,", "Re" to "çel,", "Fa" to "sulye,", "La" to "hana", "" to "yedi"),
            true, PaletteColor.violet600, listOf("Sol", "Si", "Re", "Fa", "La"),
        ),
        MnemonicCard(
            "Aralıktaki Notalar", "La · Do · Mi · Sol", listOf(PaletteColor.blue400, PaletteColor.red400, PaletteColor.amber400, PaletteColor.green400),
            "Lacivert Dolapta Minik Solucan", listOf("La" to "civert", "Do" to "lapta", "Mi" to "nik", "Sol" to "ucan"),
            false, PaletteColor.amber500, listOf("La", "Do", "Mi", "Sol"),
        ),
    )

    /**
     * Ezber portesinde dokunulan nota (çizim birimiyle x; web her notanın <g onClick>'i): nota başı, çizgisi ve adı
     * sütununda, notanın ortasından en çok yarım aralık uzakta
     */
    fun noteIndex(card: MnemonicCard, x: Double): Int? {
        val dx = if (card.lines) 44.0 else 52.0
        val i = swiftRound((x - 96) / dx)
        if (i < 0 || i.toInt() >= card.noteNames.size || abs(x - (96 + i * dx)) > 18) return null
        return i.toInt()
    }

    /** Kartın portesi (web MemoCard svg, 300×118): renkli notalar, altında adları; aralık notalarında renkli bant */
    fun staff(card: MnemonicCard, clef: Clef): Drawing {
        val ys = if (card.lines) listOf(80.0, 70.0, 60.0, 50.0, 40.0) else listOf(75.0, 65.0, 55.0, 45.0)
        val x0 = 96.0
        val dx = if (card.lines) 44.0 else 52.0
        val items = mutableListOf<DrawItem>()
        if (!card.lines) {
            for ((i, y) in ys.withIndex()) {
                items += DrawItem.Rect(x0 + i * dx - 18, y - 4.5, 36.0, 9.0, 3.0, Paint.color(card.color(i).rgba.opacity(0.14)))
            }
        }
        for (y in listOf(40.0, 50.0, 60.0, 70.0, 80.0)) items += DrawItem.Line(44.0, y, 294.0, y, Paint.theme(ThemeColor.staffLine), 1.2)
        items += if (clef == Clef.treble) DrawItem.Glyph("gClef", 48.0, 70.0, fill = Paint.theme(ThemeColor.notation), opacity = 0.85)
        else DrawItem.Glyph("fClef", 48.0, 50.0, fill = Paint.theme(ThemeColor.notation), opacity = 0.85)
        for ((i, y) in ys.withIndex()) {
            val x = x0 + i * dx
            val c = Paint.color(card.color(i).rgba)
            if (card.lines) items += DrawItem.Line(x - 16, y, x + 16, y, c, 2.4)
            items += DrawItem.Glyph("noteheadBlack", x - 5.9, y, fill = c)
            items += DrawItem.Text(card.noteNames[i], x, 106.0, 14.0, 800, anchor = TextAnchor.middle, fill = c)
        }
        return Drawing(ViewBox(0.0, 0.0, 300.0, 118.0), items, Drawing.Sizing())
    }

    /** Ekrandaki yazılar sırasıyla (altın tablo karşılaştırması için) */
    fun texts(clef: Clef): List<String> = cards(clef).flatMap { c ->
        listOf(c.cardTitle, "Dinle") + c.words.flatMap { listOf(it.first, it.second).filter { s -> s.isNotEmpty() } } + NoteStudy.pianoOrder
    }
}

/** Diyez ve bemol dersinin alt kısmı (web AccidentalMemo) */
object AccidentalMemoContent {
    val sharpOrder = listOf("Fa", "Do", "Sol", "Re", "La", "Mi", "Si")
    val flatOrder = listOf("Si", "Mi", "La", "Re", "Sol", "Do", "Fa")
    val blackKeys = listOf("Do#", "Re#", "Fa#", "Sol#", "La#")

    val texts: List<String>
        get() = listOf(
            "Diyez ♯ ve Bemol ♭", "Kural", "♯ diyez notayı yarım ses", "yükseltir", "(sağdaki tuşa), ♭ bemol", "alçaltır",
            "(soldaki tuşa). İşaret notanın önüne yazılır. Mi–Fa ve Si–Do arasında siyah tuş yoktur.", "Diyez ve bemol sırası",
        ) + sharpOrder.map { "$it♯" } + flatOrder.map { "$it♭" } +
            listOf("Bemol sırası, diyez sırasının tersidir.", "Siyah tuşlar — dokun ve dinle", "Her siyah tuşun iki adı vardır (aynı ses).") +
            blackKeys.map { Accidentals.blackKeyLabel(it) }
}
