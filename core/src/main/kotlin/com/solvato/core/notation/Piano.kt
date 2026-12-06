// Piyano klavyeleri: tuş listesi, konumlar, tuş durumu, renkler, yazılar. iOS karşılığı Notation/Piano.swift (web
// src/design/piano.ts, QuizPiano.tsx, MultiPiano.tsx). Tuşlar iki temada da gerçek piyano gibi (fildişi / abanoz);
// tema rengi kullanılmaz. Compose tarafı yalnızca çizer ve dokunmayı iletir.
package com.solvato.core

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

enum class KeyState { idle, hint, selected, correct, wrong, reveal;
    val rawValue: String get() = name
}

data class KeyShadow(val inset: Boolean, val x: Double, val y: Double, val blur: Double, val color: RGBA)

/** Bir tuşun görünüşü: dikey gradyan (üst → alt), kenarlık (null = saydam), gölgeler (dış parıltı ve iç basma) */
data class KeyLook(val top: RGBA, val bottom: RGBA, val border: RGBA?, val shadows: List<KeyShadow>)

data class KeyLabel(
    /** Satırlar "\n" ile ("Orta\nDo") */
    val text: String,
    val size: Double,
    val weight: Int,
    val color: RGBA,
)

data class PianoKey(
    val note: String,
    val octave: Int,
    val isBlack: Boolean,
    val state: KeyState,
    val look: KeyLook,
    val labels: List<KeyLabel>,
    /** Erişilebilirlik adı ("Do tuşu", "Orta Do tuşu") */
    val accessibilityLabel: String? = null,
    /** Dokununca verilen cevap ("Do", oktavlı klavyede "Do4") */
    val answer: String,
    /** Siyah tuş: soldan uzaklık ve genişlik, klavye genişliğinin yüzdesi */
    val leftPct: Double? = null,
    val widthPct: Double? = null,
    /** Akor klavyesi: seçili tuşta mor nokta */
    val dot: Boolean = false,
)

/** Notanın klavyedeki yeri: "Do#4" ve oktav */
data class NoteKeyPos(val key: String, val octave: Int)

/** Klavye penceresi: ilk oktav ve oktavlı cevap kipi */
data class KeyWindow(val start: Int, val octaveMode: Boolean)

object Piano {
    /** Fildişi / abanoz tonları: gerçek piyano hissi için palet dışı, yalnızca klavyede (web pianoColors) */
    val ivoryTop = RGBA(0xE8E4DCFFu)
    val ivoryBottom = RGBA(0xCEC8BAFFu)
    val ivoryEdge = RGBA(0x9A9080FFu)
    val ivoryLabel = RGBA(0x5A5040FFu)
    val ebonyTop = RGBA(0x1C1814FFu)
    val ebonyBottom = RGBA(0x0E0C0AFFu)
    val ebonyEdge = RGBA(0x0A0808FFu)
    val ebonyLabel = RGBA(0x9A9080FFu)
    /** Çalışma kartlarındaki küçük şema klavyeler */
    val diagramWhite = PaletteColor.slate50.rgba
    val diagramBlack = RGBA(0x0B0B0FFFu)

    private fun p(c: PaletteColor) = c.rgba
    private fun glow(blur: Double, c: RGBA) = KeyShadow(false, 0.0, 0.0, blur, c)
    private val press = KeyShadow(true, 0.0, -4.0, 0.0, RGBA(0x00000026u))

    /** Beyaz tuş (web whiteKeyStyle) */
    fun whiteLook(st: KeyState): KeyLook = when (st) {
        KeyState.hint -> KeyLook(RGBA(0xFEF3C7FFu), p(PaletteColor.amber300), p(PaletteColor.amber500), listOf(glow(18.0, p(PaletteColor.amber500).opacity(0.7)), press))
        KeyState.selected -> KeyLook(p(PaletteColor.violet300), p(PaletteColor.violet400), p(PaletteColor.violet500), listOf(glow(14.0, p(PaletteColor.violet500).opacity(0.65)), press))
        KeyState.correct -> KeyLook(RGBA(0xD1FAE5FFu), p(PaletteColor.green300), p(PaletteColor.green500), listOf(glow(16.0, p(PaletteColor.green500).opacity(0.7)), press))
        KeyState.wrong -> KeyLook(RGBA(0xFEE2E2FFu), p(PaletteColor.red300), p(PaletteColor.red500), listOf(glow(16.0, p(PaletteColor.red500).opacity(0.65)), press))
        KeyState.reveal -> KeyLook(RGBA(0xD1FAE5FFu), p(PaletteColor.green300), p(PaletteColor.green500), listOf(glow(20.0, p(PaletteColor.green500).opacity(0.8))))
        KeyState.idle -> KeyLook(ivoryTop, ivoryBottom, ivoryEdge, listOf(KeyShadow(true, 0.0, -5.0, 0.0, RGBA(0x00000038u))))
    }

    /** Siyah tuş (web blackKeyStyle) */
    fun blackLook(st: KeyState): KeyLook = when (st) {
        KeyState.hint -> KeyLook(RGBA(0xB45309FFu), p(PaletteColor.amber500), p(PaletteColor.amber500), listOf(glow(16.0, p(PaletteColor.amber500).opacity(0.8))))
        KeyState.selected -> KeyLook(p(PaletteColor.violet600), p(PaletteColor.violet700), null, listOf(glow(14.0, p(PaletteColor.violet600).opacity(0.75))))
        KeyState.correct, KeyState.reveal -> KeyLook(
            RGBA(0x065F46FFu), p(PaletteColor.green600), p(PaletteColor.green500),
            listOf(glow(if (st == KeyState.reveal) 18.0 else 14.0, p(PaletteColor.green500).opacity(0.8))),
        )
        KeyState.wrong -> KeyLook(RGBA(0x7F1D1DFFu), p(PaletteColor.red600), p(PaletteColor.red500), listOf(glow(14.0, p(PaletteColor.red500).opacity(0.8))))
        KeyState.idle -> KeyLook(
            ebonyTop, ebonyBottom, ebonyEdge,
            listOf(KeyShadow(true, -2.0, -5.0, 0.0, RGBA(0x00000080u)), KeyShadow(true, 2.0, 0.0, 0.0, RGBA(0xFFFFFF0Fu))),
        )
    }

    /** Tuş yazısının rengi (web keyLabelColor) */
    fun labelColor(st: KeyState, black: Boolean): RGBA = when (st) {
        KeyState.correct, KeyState.reveal -> if (black) p(PaletteColor.white) else RGBA(0x065F46FFu)
        KeyState.wrong -> if (black) p(PaletteColor.white) else RGBA(0x7F1D1DFFu)
        KeyState.selected -> if (black) p(PaletteColor.white) else p(PaletteColor.violet900)
        else -> if (black) ebonyLabel else ivoryLabel
    }

    internal val whiteNotes = listOf("Do", "Re", "Mi", "Fa", "Sol", "La", "Si")
    internal val blackNotes: List<Pair<String, Int>> = listOf("Do#" to 0, "Re#" to 1, "Fa#" to 3, "Sol#" to 4, "La#" to 5)
    internal val kbNames = listOf("Do", "Do#", "Re", "Re#", "Mi", "Fa", "Fa#", "Sol", "Sol#", "La", "La#", "Si")
    internal val letterPc = listOf(0, 2, 4, 5, 7, 9, 11)

    // Soru turu klavyesi

    /** Notanın klavyedeki tam yeri: "Do#4" ve oktav (web noteKeyOf). Sol anahtarında y=90, Fa'da y=30 orta Do. */
    fun noteKey(q: Question): NoteKeyPos? {
        val noteY = q.noteY ?: return null
        val clef = q.clef ?: return null
        val idx = 28 + ((if (clef == Clef.treble) 90 else 30) - noteY) / 5
        val letter = ((idx % 7) + 7) % 7
        val oct = floor(idx.toDouble() / 7).toInt()
        val midi = oct * 12 + letterPc[letter] + (if (q.accidental == Accidental.sharp) 1 else if (q.accidental == Accidental.flat) -1 else 0)
        val o = floor(midi.toDouble() / 12).toInt()
        return NoteKeyPos("${kbNames[((midi % 12) + 12) % 12]}$o", o)
    }

    /**
     * Klavye penceresi: telefonda dikey 1 oktav, tablet 2, yan ekran 3. İki ve üç oktavda cevap oktavıyla alınır; Sol
     * anahtarında Do4'ten, Fa'da Do2'den başlar, nota dışarıda kalırsa kayar.
     */
    fun window(q: Question, octaves: Int): KeyWindow {
        val octaveMode = octaves >= 2 && q.category == QuestionCategory.noteIdentification
        var start = if (q.clef == Clef.bass) 2 else if (octaves >= 3) 3 else 4
        noteKey(q)?.let { t ->
            if (t.octave < start) start = t.octave else if (t.octave > start + octaves - 1) start = t.octave - octaves + 1
        }
        if (!octaveMode) start = 4
        return KeyWindow(start, octaveMode)
    }

    /** Klavyenin yüksekliği: CSS clamp(120px, 21vh / yan ekranda 38vh, 190px) */
    fun quizHeight(screenHeight: Double, tall: Boolean): Double = min(190.0, max(120.0, screenHeight * (if (tall) 0.38 else 0.21)))

    /** Soru turu klavyesi (web QuizPiano). answerState: "pending" | "correct" | "wrong" */
    fun quizKeys(
        octaves: Int = 1, startOctave: Int? = null, octaveMode: Boolean = false, answerState: String,
        selectedNote: String? = null, correctAnswer: String? = null, hintNote: String? = null, showLabels: Boolean,
    ): List<PianoKey> {
        val startOct = startOctave ?: (if (octaves >= 2) 3 else 4)
        val whites = (0 until octaves).flatMap { o -> whiteNotes.map { it to startOct + o } }
        val wk = 100.0 / whites.size
        fun state(note: String, oct: Int): KeyState {
            val name = if (octaveMode) "$note$oct" else note
            if (answerState == "pending") return if (hintNote != null && name == hintNote) KeyState.hint else KeyState.idle
            if (name == selectedNote) return if (answerState == "correct") KeyState.correct else KeyState.wrong
            if (answerState == "wrong" && name == correctAnswer) return KeyState.reveal
            return KeyState.idle
        }
        val keys = whites.map { (note, oct) ->
            val st = state(note, oct)
            val labels = mutableListOf<KeyLabel>()
            if (octaveMode && note == "Do" && !showLabels) {
                labels.add(KeyLabel(if (oct == 4) "Orta\nDo" else "Do$oct", if (oct == 4) 11.0 else 12.0, 800, ivoryLabel))
            }
            if (showLabels) {
                val text = if (octaveMode && note == "Do") (if (oct == 4) "Orta Do" else "Do$oct") else note
                labels.add(KeyLabel(text, 14.0, 700, labelColor(st, false)))
            }
            PianoKey(
                note = note, octave = oct, isBlack = false, state = st, look = whiteLook(st), labels = labels,
                accessibilityLabel = if (octaveMode && note == "Do" && oct == 4) "Orta Do tuşu" else "$note tuşu",
                answer = if (octaveMode) "$note$oct" else note,
            )
        }.toMutableList()
        for (o in 0 until octaves) {
            for ((bn, bwi) in blackNotes) {
                val wi = bwi + 7 * o
                val oct = whites[wi].second
                val st = state(bn, oct)
                keys.add(
                    PianoKey(
                        note = bn, octave = oct, isBlack = true, state = st, look = blackLook(st),
                        labels = if (showLabels) listOf(KeyLabel(bn.replace("#", "♯"), 14.0, 600, labelColor(st, true))) else emptyList(),
                        accessibilityLabel = "$bn tuşu", answer = if (octaveMode) "$bn$oct" else bn,
                        leftPct = (wi + 1) * wk - wk * 0.32, widthPct = wk * 0.62,
                    ),
                )
            }
        }
        return keys
    }

    // Akor klavyesi (Do3–Si4)

    const val multiHeight = 148.0
    val octaveMarkers = listOf("3. Oktav", "4. Oktav")

    /** Akor klavyesi (web MultiPiano). lit: yalnız gösterim, oktavlı ("Do3"); yoksa seçim oktavsız ("Do") */
    fun multiKeys(selected: Set<String>, correctKeys: List<String>, showResult: Boolean, lit: Set<String>? = null): List<PianoKey> {
        fun state(note: String, oct: Int): KeyState {
            val sel = lit?.contains("$note$oct") ?: (note in selected)
            if (showResult) {
                if (note in correctKeys) return KeyState.correct
                if (sel) return KeyState.wrong
            }
            return if (sel) KeyState.selected else KeyState.idle
        }
        val whites = listOf(3, 4).flatMap { o -> whiteNotes.map { it to o } }
        val wk = 100.0 / whites.size
        val keys = whites.map { (note, oct) ->
            val st = state(note, oct)
            var look = whiteLook(st)
            if (st == KeyState.idle) look = look.copy(border = p(PaletteColor.slate800))
            PianoKey(
                note = note, octave = oct, isBlack = false, state = st, look = look,
                labels = if (note == "Do") listOf(KeyLabel("Do$oct", 12.0, 700, labelColor(st, false))) else emptyList(),
                answer = note, dot = st == KeyState.selected,
            )
        }.toMutableList()
        for ((i, b) in (blackNotes + blackNotes.map { it.first to it.second + 7 }).withIndex()) {
            val oct = if (i < 5) 3 else 4
            val st = state(b.first, oct)
            keys.add(
                PianoKey(
                    note = b.first, octave = oct, isBlack = true, state = st, look = blackLook(st), labels = emptyList(), answer = b.first,
                    leftPct = (b.second + 1) * wk - wk * 0.32, widthPct = wk * 0.62,
                ),
            )
        }
        return keys
    }
}
