// "Kelimelerle ritim" dersi: yedi şehir tablodaki sırayla, kalıpların süreleri, dinleme ve "Birlikte vur" akışı,
// Ritmi Tut kuralıyla puanlama ve dersin cevap (XP, istatistik) üretmemesi. iOS: CityRhythmTests.
package com.solvato.core

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CityRhythmTest {
    @Test fun patternsInOrder() {
        val p = CityRhythm.patterns
        assertEquals(listOf("Van", "Tatvan", "Ankara", "Karaman", "Gelibolu", "Bursa", "Sinop", "Terazi"), p.map { it.city })
        assertEquals("Tatvan", p[1].city)
        assertEquals(listOf("Van", "Tat·van", "An·ka·ra", "Ka·ra·man", "Ge·li·bo·lu", "Bur·sa", "Si·nop", "Te·ra·zi"), p.map { it.hyphenated })
        assertEquals(listOf(0.5, 0.25, 0.25), p[2].durations)
        assertEquals(listOf(0.25, 0.25, 0.5), p[3].durations)
        assertEquals(listOf(0.75, 0.25), p[5].durations)
        assertEquals(listOf(0.25, 0.75), p[6].durations)
        assertEquals(listOf(0.0, 0.25), p[6].starts)
        assertEquals(listOf(0.25, 0.5, 0.25), p[7].durations)
        assertEquals(listOf(0.0, 0.25, 0.75), p[7].starts)
        for (c in p) {
            assertEquals(c.syllables.size, c.durations.size, c.city)
            assertEquals(1.0, c.durations.sum(), 1e-9, c.city)
            assertEquals(c.syllables.size * 4, RhythmTap.onsets(CityRhythm.score(c)).size, c.city)
        }
        assertEquals("ess ess ess ess", CityRhythm.score(p[2]))
        assertEquals("Her kelime bir vuruşa sığar. Heceleri söyleyerek çal.", CityRhythm.intro)
    }

    @Test fun accessibility() {
        assertEquals("Ankara, An ka ra, sekizlik ve iki onaltılık", AccessibilityText.cityRhythm(CityRhythm.patterns[2]))
        assertEquals("Van, Van, dörtlük", AccessibilityText.cityRhythm(CityRhythm.patterns[0]))
    }

    @Test fun figureDrawsWithoutStaff() {
        for (c in CityRhythm.patterns) {
            val d = NotationLayout.rhythmFigure(c.beat)
            assertTrue(d.items.isNotEmpty(), c.city)
            for (item in d.items) {
                if (item is DrawItem.Line) assertFalse(item.y1 == item.y2 && abs(item.x2 - item.x1) > 30, c.city)
            }
            assertEquals(52.0, d.viewBox.h)
        }
    }

    @Test fun listenFlow() {
        val s = CityRhythmSession()
        val plan = s.start(CityRhythmSession.Mode.listen, 2, 10.0)
        assertEquals(2, s.selected)
        assertEquals(CityRhythmSession.Phase.countin, s.phase)
        assertEquals(8, plan.clicks.size)
        assertEquals(10.15, plan.clicks[0].at, 1e-9)
        assertTrue(plan.clicks[0].accent)
        assertEquals(14.15, plan.clicks[4].at, 1e-9)
        assertEquals(12, plan.beats.size)
        assertEquals(14.15, plan.beats[0], 1e-9)
        assertEquals(14.65, plan.beats[1], 1e-9)
        assertEquals(14.90, plan.beats[2], 1e-9)
        s.tick(11.2)
        assertEquals(2, s.count)
        assertNull(s.activeNote)
        s.tick(14.2)
        assertEquals(CityRhythmSession.Phase.playing, s.phase)
        assertEquals(0, s.activeNote)
        s.tick(15.7)
        assertEquals(2, s.count)
        assertEquals(1, s.activeNote)
        s.tick(15.95)
        assertEquals(2, s.activeNote)
        s.tap(15.0)
        assertEquals(0, s.pulse)
        assertFalse(s.tick(18.3))
        assertTrue(s.tick(18.6))
        assertEquals(CityRhythmSession.Phase.idle, s.phase)
        assertNull(s.result)
        assertFalse(s.tapping)
    }

    @Test fun tapTogetherGradesWithRhythmTapRule() {
        val s = CityRhythmSession()
        val plan = s.start(CityRhythmSession.Mode.tap, 1, 0.0)
        assertTrue(plan.beats.isEmpty(), "Birlikte vurda kalıp çalınmaz, yalnız tık")
        assertTrue(s.tapping)
        assertEquals("Hazır…", s.tapLabel)
        val m0 = 4.15
        val onsets = RhythmTap.onsets(s.score)
        for (b in onsets.take(6)) s.tap(m0 + b + 0.02)
        s.tick(m0 + 0.1)
        assertEquals("Buraya dokun", s.tapLabel)
        s.tick(m0 + 4.4)
        assertEquals(CityRhythmSession.Phase.result, s.phase)
        // Kayan nokta: dokunuşlar ölçü başından çıkarılarak saklanır (iOS'la aynı sıra)
        val expected = RhythmTap.grade(s.score, onsets.take(6).map { (m0 + it + 0.02) - m0 }, 60, 1)
        assertEquals(expected, s.result)
        assertEquals("6/8 vuruş yerinde", s.summary)
        assertTrue(s.tapping)
        s.start(CityRhythmSession.Mode.tap, now = 20.0)
        assertNull(s.result)
        assertEquals(1, s.selected)
        s.stop()
        assertFalse(s.tapping)
        assertEquals(CityRhythmSession.Phase.idle, s.phase)
    }

    @Test fun lessonGivesNoXPOrStats() {
        val m = AppModel(Persistence(MemoryStore()), seededRandom(7u))
        val before = m.stats.json.toString()
        val s = CityRhythmSession()
        s.start(CityRhythmSession.Mode.tap, 0, 0.0)
        for (i in 0 until 4) s.tap(4.15 + i)
        s.tick(9.0)
        assertEquals("4/4 vuruş yerinde", s.summary)
        assertEquals(before, m.stats.json.toString())
    }
}
