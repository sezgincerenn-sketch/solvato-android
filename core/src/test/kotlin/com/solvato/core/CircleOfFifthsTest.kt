// Beşliler çemberi: 12 dilimin sırası, adlar, donanımlar, 12 tonun majör ve doğal minör dizileri, çalınan sesler ve
// porte çizimi. iOS: CircleOfFifthsTests.
package com.solvato.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class CircleOfFifthsTest {
    private val slots = CircleOfFifths.slots

    @Test fun orderAndNames() {
        assertEquals(12, slots.size)
        assertEquals(listOf("Do", "Sol", "Re", "La", "Mi", "Si", "Fa♯/Sol♭", "Re♭", "La♭", "Mi♭", "Si♭", "Fa"), slots.map { it.outer })
        assertEquals(
            listOf("La m", "Mi m", "Si m", "Fa♯ m", "Do♯ m", "Sol♯ m", "Re♯/Mi♭ m", "Si♭ m", "Fa m", "Do m", "Sol m", "Re m"),
            slots.map { it.inner },
        )
        assertEquals((0 until 12).map { it * 30.0 }, slots.map { it.angle })
        assertEquals(0, CircleOfFifths.initialSlot)
        assertEquals("Do majör · La minör", slots[0].keys[0].title)
        assertEquals("Diyez ya da bemol yok", slots[0].keys[0].signatureText)
        assertEquals("Sol majör · Mi minör", slots[1].keys[0].title)
        assertEquals("1 diyez: Fa♯", slots[1].keys[0].signatureText)
        assertEquals("Mi♭ majör · Do minör", slots[9].keys[0].title)
        assertEquals("3 bemol: Si♭ Mi♭ La♭", slots[9].keys[0].signatureText)
        assertEquals(listOf("Fa♯ majör · Re♯ minör", "Sol♭ majör · Mi♭ minör"), slots[6].keys.map { it.title })
        assertEquals(listOf("6 diyez: Fa♯ Do♯ Sol♯ Re♯ La♯ Mi♯", "6 bemol: Si♭ Mi♭ La♭ Re♭ Sol♭ Do♭"), slots[6].keys.map { it.signatureText })
    }

    @Test fun colors() {
        assertEquals(PaletteColor.slate400, slots[0].color)
        assertTrue(slots.subList(1, 6).all { it.color == PaletteColor.blue500 })
        assertTrue(slots.subList(7, 12).all { it.color == PaletteColor.pink500 })
        assertTrue(slots[1].fillOpacity < slots[5].fillOpacity)
    }

    @Test fun signatureCountsAroundCircle() {
        assertEquals(listOf(0, 1, 2, 3, 4, 5, 6, -6, -5, -4, -3, -2, -1), slots.flatMap { s -> s.keys.map { it.signature } })
        val tonics = slots.map { it.keys[0].major.midi % 12 }
        for (i in 1 until 12) assertEquals(7, (tonics[i] - tonics[i - 1] + 12) % 12, slots[i].outer)
    }

    @Test fun scales() {
        fun names(s: List<SpelledNote>) = s.joinToString(" ") { it.name }
        val mib = slots[9].keys[0]
        assertEquals("Mi♭ Fa Sol La♭ Si♭ Do Re Mi♭", names(mib.majorScale))
        assertEquals("Do Re Mi♭ Fa Sol La♭ Si♭ Do", names(mib.minorScale))
        assertEquals("Do Re Mi Fa Sol La Si Do", names(slots[0].keys[0].majorScale))
        assertEquals("La Si Do Re Mi Fa Sol La", names(slots[0].keys[0].minorScale))
        assertEquals("Fa♯ Sol♯ La♯ Si Do♯ Re♯ Mi♯ Fa♯", names(slots[6].keys[0].majorScale))
        assertEquals("Sol♭ La♭ Si♭ Do♭ Re♭ Mi♭ Fa Sol♭", names(slots[6].keys[1].majorScale))
        assertEquals("Mi♭ Fa Sol♭ La♭ Si♭ Do♭ Re♭ Mi♭", names(slots[6].keys[1].minorScale))
        assertEquals("Sol♯ La♯ Si Do♯ Re♯ Mi Fa♯ Sol♯", names(slots[5].keys[0].minorScale))

        val major = listOf(0, 2, 4, 5, 7, 9, 11, 12)
        val minor = listOf(0, 2, 3, 5, 7, 8, 10, 12)
        for (slot in slots) for (k in slot.keys) {
            for ((scale, steps) in listOf(k.majorScale to major, k.minorScale to minor)) {
                assertEquals(8, scale.size)
                assertEquals(steps, scale.map { it.midi - scale[0].midi }, k.title)
                assertEquals((0 until 8).map { (scale[0].letter + it) % 7 }, scale.map { it.letter }, k.title)
                for (n in scale) {
                    val inSig = n.letter in k.accidentalLetters
                    assertEquals(if (inSig) (if (k.signature > 0) 1 else -1) else 0, n.alter, "${k.title} ${n.name}")
                }
            }
            assertEquals(9, (k.minorScale[0].midi - k.majorScale[0].midi + 12) % 12, k.title)
        }
    }

    @Test fun playbackPitches() {
        val mib = slots[9].keys[0].majorScale.map { it.pitch }
        assertEquals(Pitch("Re#", 4), mib.first())
        assertEquals(Pitch("Re#", 5), mib.last())
        assertEquals(Pitch("Si", 4), slots[6].keys[1].majorScale[3].pitch)
        assertEquals(Pitch("Fa", 5), slots[6].keys[0].majorScale[6].pitch)
        for (slot in slots) for (k in slot.keys) for (n in k.majorScale + k.minorScale) assertNotNull(Sounds.noteFreqC4[n.pitch.name], n.name)
    }

    @Test fun accessibility() {
        assertEquals("Sol majör, Mi minör, 1 diyez", AccessibilityText.fifthsSlot(slots[1]))
        assertEquals("Do majör, La minör, diyez ya da bemol yok", AccessibilityText.fifthsSlot(slots[0]))
        assertEquals(
            "Fa diyez majör, Re diyez minör, 6 diyez; Sol bemol majör, Mi bemol minör, 6 bemol", AccessibilityText.fifthsSlot(slots[6]),
        )
        assertEquals("Porte: Sol anahtarı, 3 bemol", AccessibilityText.keyStaff(slots[9].keys[0]))
    }

    @Test fun keyScaleDrawing() {
        val k = slots[9].keys[0]
        val d = Staves.keyScale(k, k.majorScale, 2)
        val glyphs = d.items.filterIsInstance<DrawItem.Glyph>()
        assertEquals(listOf(60.0, 45.0, 65.0), glyphs.filter { it.name == "accidentalFlat" }.map { it.y })
        val heads = glyphs.filter { it.name == "noteheadWhole" }
        assertEquals(listOf(80.0, 75.0, 70.0, 65.0, 60.0, 55.0, 50.0, 45.0), heads.map { it.y })
        assertEquals(Paint.theme(ThemeColor.violetText), heads[2].fill)
        assertEquals(Paint.theme(ThemeColor.notation), heads[0].fill)
        val c = slots[0].keys[0]
        val dc = Staves.keyScale(c, c.majorScale)
        assertTrue(dc.items.any { it is DrawItem.Line && it.y1 == 90.0 && it.y2 == 90.0 })
    }
}
