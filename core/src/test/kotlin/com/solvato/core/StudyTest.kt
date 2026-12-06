// Toplam çalışma süresi (kullanici-testi-revize.md madde 8), Çalışma › Nota dersleri (nota-dersleri.json) ve Ritmi Tut akışı
// (web RhythmTapSession). iOS: StudyTimeTests, NoteStudyTests, RhythmTapRoundTests.
package com.solvato.core

import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StudyTimeTest {
    @Test fun format() {
        assertEquals("0 dk", ProgressContent.studyTime(0))
        assertEquals("0 dk", ProgressContent.studyTime(59))
        assertEquals("35 dk", ProgressContent.studyTime(35 * 60 + 20))
        assertEquals("59 dk", ProgressContent.studyTime(59 * 60 + 59))
        assertEquals("1 sa", ProgressContent.studyTime(3600))
        assertEquals("2 sa 15 dk", ProgressContent.studyTime(2 * 3600 + 15 * 60))
    }

    @Test fun periodTotalsAndTopics() {
        val clock = DayClock(ZoneId.of("Europe/Istanbul"))
        val now = Now(clock.date(2026, 11, 18).plusSeconds(36000), clock)
        val s = AppStats()
        s.studySeconds = 9000
        s.totalSessions = 11
        s.dailyQuestions = OrderedMap(listOf("2026-10-01" to 50, "2026-11-03" to 30, "2026-11-16" to 20, "2026-11-18" to 12))
        s.dailyLog = OrderedMap(listOf("2026-10-01" to 5, "2026-11-03" to 3, "2026-11-16" to 2, "2026-11-18" to 1))
        s.dailyStudy = OrderedMap(listOf("2026-11-03" to 1200, "2026-11-16" to 600, "2026-11-18" to 300))
        s.dailyTopics = OrderedMap(
            listOf(
                "2026-11-03" to OrderedMap(listOf("treble" to Tally(1, 10), "rhythm" to Tally(3, 4))),
                "2026-11-16" to OrderedMap(listOf("treble" to Tally(8, 10))),
            ),
        )
        s.categoryAccuracy.treble = Tally(30, 40)
        s.categoryAccuracy.trebleLedger = Tally(4, 5)
        val c = ProgressContent(s, Settings(), now)
        assertEquals(listOf("Süre", "Tur", "Soru"), c.totals(AccuracyPeriod.week).map { it.label })
        assertEquals(listOf("15 dk", "3", "32"), c.totals(AccuracyPeriod.week).map { it.value })
        assertEquals(listOf("35 dk", "6", "62"), c.totals(AccuracyPeriod.month).map { it.value })
        assertEquals(listOf("2 sa 30 dk", "11", "112"), c.totals(AccuracyPeriod.all).map { it.value })
        val lines = c.report.text.split("\n")
        val i = lines.indexOfFirst { it.startsWith("Çözülen soru: 32") }
        assertEquals("Çalışma süresi: 15 dk", lines[i + 1])
        s.dailyStudy = OrderedMap(listOf("2026-11-18" to 59))
        assertFalse(ProgressContent(s, Settings(), now).report.text.contains("Çalışma süresi"))
        s.dailyStudy = OrderedMap(listOf("2026-11-16" to 3600, "2026-11-18" to 1800))
        assertTrue(ProgressContent(s, Settings(), now).report.text.contains("Çalışma süresi: 1 sa 30 dk"))
    }

    @Test fun dailyStudyStorageAndSync() {
        val s = AppStats()
        assertNull(s.json["dailyStudy"], "boşken yazılmaz")
        s.dailyStudy = OrderedMap(listOf("2026-11-18" to 300))
        assertEquals(s.dailyStudy, AppStats.from(JSON.parse(s.json.serialized)).dailyStudy)
        val base = AppStats()
        base.dailyStudy = OrderedMap(listOf("2026-11-18" to 100))
        assertEquals(OrderedMap(listOf("2026-11-18" to 200)), Sync.subtract(s, base).dailyStudy)
        val other = AppStats()
        other.dailyStudy = OrderedMap(listOf("2026-11-18" to 50, "2026-11-19" to 70))
        assertEquals(OrderedMap(listOf("2026-11-18" to 350, "2026-11-19" to 70)), Sync.combine(listOf(s, other)).dailyStudy)
    }

    @Test fun countedScreens() {
        assertEquals(
            setOf(AppView.quiz, AppView.chordquiz, AppView.rhythmtap, AppView.duel, AppView.lesson),
            AppView.entries.filter { it.countsStudyTime }.toSet(),
        )
    }

    @Test fun seedAndStorage() {
        val old = AppStats.from(
            JSON.parse("""{"history":[{"label":"A","correct":5,"total":10,"sec":40,"at":1},{"label":"Akorlar","correct":3,"total":5,"at":2},{"label":"B","correct":9,"total":10,"sec":65,"at":3}]}"""),
        )
        assertEquals(105, old.studySeconds)
        old.studySeconds = 500
        assertEquals(500, AppStats.from(JSON.parse(old.json.serialized)).studySeconds)
        assertEquals(0, AppStats().studySeconds)
    }

    @Test fun clock() {
        val m = AppModel(Persistence(MemoryStore()), seededRandom(7u))
        m.updateStudyClock(true, 0.0)
        m.updateStudyClock(true, 100.0)
        assertEquals(0, m.stats.studySeconds)
        m.go(AppView.study)
        m.go(AppView.lesson)
        m.updateStudyClock(true, 100.0)
        m.updateStudyClock(true, 190.0)
        assertEquals(90, m.stats.studySeconds)
        assertEquals(90, m.stats.dailyStudy?.get(m.now.todayKey), "bugünün süresine de yazılır")
        m.updateStudyClock(false, 200.0)
        assertEquals(100, m.stats.studySeconds)
        m.updateStudyClock(true, 5000.0)
        assertEquals(100, m.stats.studySeconds)
        m.back()
        m.updateStudyClock(true, 5030.0)
        assertEquals(130, m.stats.studySeconds)
        m.updateStudyClock(true, 9000.0)
        assertEquals(130, m.stats.studySeconds)
        m.go(AppView.lesson)
        m.updateStudyClock(true, 10000.0)
        m.updateStudyClock(true, 20000.0)
        assertEquals(130 + 1800, m.stats.studySeconds)
        m.resetProgress()
        assertEquals(0, m.stats.studySeconds)
    }
}

class NoteStudyTest {
    @Test fun refsMatchWeb() {
        val g = Golden.load("nota-dersleri")
        for ((clef, key) in listOf(Clef.treble to "treble", Clef.bass to "bass")) {
            val web = g[key]!!.array!!
            val mine = NoteStudy.notes(clef)
            assertEquals(web.size, mine.size)
            for ((w, n) in web.zip(mine)) {
                assertEquals(w["name"]?.string, n.name)
                assertEquals(w["y"]?.int, n.y)
                assertEquals(w["ledger"]?.ints, n.ledger)
                assertEquals(w["label"]?.string, n.label)
                assertEquals(w["desc"]?.string, n.desc)
            }
            for ((kind, card) in listOf("lines", "spaces").zip(Mnemonics.cards(clef))) {
                val w = g["mnemonics"]!![key]!![kind]!!
                assertEquals(w["title"]?.string, card.title)
                assertEquals(w["notes"]?.string, card.notes)
                assertEquals(w["letterColors"]?.strings, card.letterColors.map { it.rawValue })
                assertEquals(w["mnemonic"]?.string, card.mnemonic)
                assertEquals(w["words"]?.array?.map { it.strings }, card.words.map { listOf(it.first, it.second) })
                assertEquals(w["backNoteType"]?.string, if (card.lines) "lines" else "spaces")
                assertEquals(w["backDotColor"]?.string, card.backDotColor.rawValue)
                assertEquals(w["noteNames"]?.strings, card.noteNames)
            }
        }
    }

    @Test fun openingTextsMatchWeb() {
        val screens = Golden.load("nota-dersleri")["screens"]!!.array!!
        fun screen(id: String) = screens.firstOrNull { it["id"]?.string == id }
        val cases = listOf(
            Triple("notes-treble", StaffStudyState(Clef.treble, false), emptyList()),
            Triple("notes-bass", StaffStudyState(Clef.bass, false), emptyList()),
            Triple("accidentals", StaffStudyState(Clef.treble, true), AccidentalMemoContent.texts),
        )
        for ((id, st, extra) in cases) {
            assertEquals(screen(id)?.get("texts")?.strings, st.texts + extra, id)
            assertEquals(screen(id)?.get("labels")?.strings, listOf("Önceki nota", "Sonraki nota") + st.keyLabels, id)
        }
        for ((id, clef) in listOf("mnemonic-treble" to Clef.treble, "mnemonic-bass" to Clef.bass)) {
            assertEquals(screen(id)?.get("texts")?.strings, Mnemonics.texts(clef), id)
            val keys = NoteStudy.pianoOrder.map { "$it tuşu" }
            assertEquals(screen(id)?.get("labels")?.strings, listOf("Notaları sırayla çal") + keys + listOf("Notaları sırayla çal") + keys, id)
        }
    }

    @Test fun navigation() {
        val s = StaffStudyState(Clef.treble, false)
        assertEquals("1/13", s.counter)
        s.go(-1)
        assertEquals("La (A5)", s.note.label)
        s.go(1)
        assertEquals("Do (C4)", s.note.label)
        s.pick("Re", 4, true)
        assertEquals(0, s.selected)
        s.pick("Sol", 5, false)
        assertEquals("Sol (G5)", s.title)
        assertFalse(s.available("Si", 5, false))
        val a = StaffStudyState(Clef.treble, true)
        assertEquals("1/10", a.counter)
        assertEquals("Do♯ / Re♭", a.keyName)
        a.setAcc(Accidental.flat)
        assertEquals("Re♭ (D♭4)", a.title)
        assertEquals("Re notasının yarım ses altı (alçaltır). Piyanoda siyah tuştur: Do♯ / Re♭.", a.desc)
        assertEquals("Do", a.highlighted.name)
        assertTrue(a.highlighted.black)
        a.pick("Fa", 4, true)
        assertEquals(Accidental.flat, a.acc)
        assertEquals("Sol♭", a.badge)
        assertEquals("Fa", a.highlighted.name)
        assertTrue(a.highlighted.black)
        a.pick("La", 4, true)
        assertEquals("Si♭", a.badge)
        assertFalse(a.available("Fa", 4, false))
        a.setAcc(Accidental.sharp)
        a.pick("Fa", 4, true)
        assertEquals("Fa♯", a.badge)
        assertEquals("3/10", a.counter)
        a.setAcc(Accidental.flat)
        assertFalse(a.available("La", 5, true))
        assertTrue(a.available("Sol", 5, true))
    }

    @Test fun lessonPitches() {
        val st = StaffStudyState(Clef.treble, false)
        assertEquals(Pitch(st.note.name, 4), st.playPitch)
        val acc = StaffStudyState(Clef.bass, true)
        acc.setAcc(Accidental.flat)
        assertEquals(Accidentals.key(acc.note.name, Accidental.flat), acc.playPitch.name)
        st.go(-1)
        assertEquals(5, st.playPitch.octave)
        val cards = Mnemonics.cards(Clef.treble)
        assertEquals(listOf(4, 4, 4, 5, 5), cards[0].pitches(Clef.treble).map { it.octave })
        assertEquals(listOf("Mi", "Sol", "Si", "Re", "Fa"), cards[0].pitches(Clef.treble).map { it.name })
        assertEquals(listOf(2, 3, 3, 3), Mnemonics.cards(Clef.bass)[1].pitches(Clef.bass).map { it.octave })
    }

    @Test fun mnemonicTap() {
        val lines = Mnemonics.cards(Clef.treble)[0]
        assertEquals(0, Mnemonics.noteIndex(lines, 96.0))
        assertEquals(4, Mnemonics.noteIndex(lines, 96.0 + 44 * 4 + 10))
        assertNull(Mnemonics.noteIndex(lines, 96.0 + 22))
        assertNull(Mnemonics.noteIndex(lines, 40.0))
        assertNull(Mnemonics.noteIndex(Mnemonics.cards(Clef.treble)[1], 96.0 + 52 * 4))
    }
}

class RhythmTapRoundTest {
    @Test fun perfectAttempt() {
        val r = RhythmTapRound(1, seededRandom(5u))
        assertEquals(76, r.bpm)
        assertEquals(RhythmTap.roundLength, r.patterns.size)
        assertEquals("Ritmi Tut · 1/6", r.header)
        assertEquals("Başlamak için buraya dokun", r.tapLabel)
        assertTrue(r.tapStarts)
        val plan = r.start(RhythmTapRound.Mode.play, 10.0)
        assertFalse(r.tapStarts)
        assertEquals(8, plan.clicks.size)
        assertTrue(plan.beats.isEmpty())
        assertEquals(RhythmTapRound.Phase.countin, r.phase)
        assertEquals("Hazır…", r.tapLabel)
        val m0 = 10.15 + 4 * r.beat
        r.tick(10.15 + r.beat * 1.5)
        assertEquals(2, r.count)
        for (b in RhythmTap.onsets(r.score)) {
            r.tick(m0 + b * r.beat)
            assertEquals(RhythmTapRound.Phase.play, r.phase)
            r.tap(m0 + b * r.beat)
        }
        assertFalse(r.tick(m0 + 4 * r.beat))
        assertTrue(r.tick(m0 + 4 * r.beat + 0.36))
        assertEquals(RhythmTapRound.Phase.result, r.phase)
        assertEquals("Ritim yerinde!", r.title)
        assertEquals(" · %100", r.summary?.pct)
        assertEquals("Güzel zamanlama.", r.hint)
        assertNull(r.finishPattern())
        assertEquals(1, r.index)
        assertEquals(RhythmTapRound.Segment.passed, r.segments.first())
    }

    @Test fun listenAndInterrupt() {
        val r = RhythmTapRound(2, seededRandom(9u))
        val plan = r.start(RhythmTapRound.Mode.listen, 0.0)
        assertEquals(RhythmTap.onsets(r.score).size, plan.beats.size)
        r.tick(0.15 + 4 * r.beat + 0.1)
        assertEquals(RhythmTapRound.Phase.listen, r.phase)
        r.tap(3.0)
        assertEquals(0, r.pulse)
        r.interrupt()
        assertEquals(RhythmTapRound.Phase.ready, r.phase)
        assertNull(r.progress)
    }

    @Test fun noTapsFailsAndLastFinishes() {
        val r = RhythmTapRound(3, seededRandom(1u))
        for (i in 0 until 6) {
            r.start(RhythmTapRound.Mode.play, 0.0)
            r.tick(100.0)
            assertEquals("Bir daha deneyelim", r.title)
            assertTrue(r.summary!!.main.startsWith("0/"))
            val out = r.finishPattern()
            assertEquals(i < 5, out == null)
            if (out != null) assertEquals((3000 until 3006).toList(), out.map { it.questionId })
        }
    }

    @Test fun retryKeepsHasAnswers() {
        val r = RhythmTapRound(1, seededRandom(5u))
        assertFalse(r.hasAnswers)
        r.start(RhythmTapRound.Mode.play, 0.0)
        r.tick(0.15 + 8 * r.beat + 0.4)
        assertNotNull(r.result)
        r.start(RhythmTapRound.Mode.play, 20.0)
        assertNull(r.result)
        assertTrue(r.hasAnswers)
    }
}
