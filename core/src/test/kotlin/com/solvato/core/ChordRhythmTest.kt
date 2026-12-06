// Akor motoru ve akor turu (K-17), Ritmi Tut puanlaması (K-18) React'la aynı mı; akor turu akışı (web
// ChordQuizSession). iOS: ChordTests.swift, RhythmTapTests.swift, ChordRoundTests.swift.
package com.solvato.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ChordTest {
    @Test fun chordTable() {
        val g = Golden.load("akorlar")
        val web = g["chords"]!!.array!!
        assertEquals(94, Chords.all.size)
        assertEquals(web.map { it["id"]!!.string!! }, Chords.all.map { it.id })
        assertEquals(listOf(14, 10, 23, 47), listOf(1, 2, 3, 4).map { lv -> Chords.all.count { it.level == lv } })
        for ((c, w) in Chords.all.zip(web)) {
            val id = c.id
            assertEquals(w["level"]?.int, c.level, id)
            assertEquals(w["root"]?.string, c.root, id)
            assertEquals(w["quality"]?.string, c.quality, id)
            assertEquals(w["name"]?.string, c.name, id)
            assertEquals(w["symbol"]?.string, c.symbol, id)
            assertEquals(w["label"]?.string, c.label, id)
            assertEquals(w["noteNames"]?.strings, c.noteNames, id)
            assertEquals(w["pcs"]?.ints, c.pcs, id)
            assertEquals(w["semis"]?.ints, c.semis, id)
            assertEquals(w["rootPc"]?.int, c.rootPc, id)
            assertEquals(w["keys"]?.strings, c.keys, id)
            assertEquals(w["formula"]?.string, c.formula, id)
            assertEquals(w["staffY"]?.ints, c.notes.map { it.staffY }, id)
            val notes = w["notes"]!!.array!!
            assertEquals(notes.map { it["letter"]!!.int!! }, c.notes.map { it.letter }, id)
            assertEquals(notes.map { it["acc"]!!.int!! }, c.notes.map { it.acc }, id)
            assertEquals(notes.map { it["octave"]!!.int!! }, c.notes.map { it.octave }, id)
            assertEquals(w["lit"]!!.strings.toSet(), Chords.litKeys(c), id)
            assertEquals(w["fits"]?.bool, Chords.fitsKeyboard(c), id)
            assertEquals(w["progressions"]?.strings, Chords.progressions(c), id)
            assertEquals(g["colors"]?.get(c.quality)?.string, Chords.qualityColor[c.quality], id)
            assertTrue(Chords.isCorrectBuild(c.keys.reversed().toSet(), c), id)
            assertFalse(Chords.isCorrectBuild(c.keys.dropLast(1).toSet(), c), id)
        }
        val same = mutableListOf<List<String>>()
        for (a in Chords.all) for (b in Chords.all) if (compareStrings(a.id, b.id) < 0 && Chords.samePcs(a, b)) same += listOf(a.id, b.id)
        assertEquals(g["same"]!!.array!!.map { it.strings }, same)
        for ((lv, ids) in g["upTo"]!!.array!!.withIndex()) assertEquals(ids.strings, Chords.upTo(lv + 1).map { it.id })
    }

    @Test fun chordRounds() {
        val g = Golden.load("akor-turu")
        for ((i, row) in g["rounds"]!!.array!!.withIndex()) {
            val qs = Chords.roundQuestions(row["level"]!!.int!!, seededRandom(row["seed"]!!.long!!.toUInt()))
            val web = row["questions"]!!.array!!
            val label = "tur $i"
            assertEquals(web.map { it["id"]!!.string!! }, qs.map { it.chord.id }, label)
            assertEquals(web.map { it["type"]!!.string!! }, qs.map { it.type.name }, label)
            assertEquals(web.map { it["options"]!!.strings }, qs.map { q -> q.options.map { it.id } }, label)
        }
        for (row in g["distractors"]!!.array!!) {
            val c = Chords.all.first { it.id == row["chord"]!!.string!! }
            val ids = Chords.distractors(c, Chords.upTo(row["level"]!!.int!!), seededRandom(row["seed"]!!.long!!.toUInt())).map { it.id }
            assertEquals(row["ids"]?.strings, ids, c.id)
        }
    }
}

class RhythmTapTest {
    private val g = Golden.load("ritmi-tut")

    @Test fun tablesAndParsing() {
        for (lv in 1..3) assertEquals(g["tempo"]?.get(lv.toString())?.int, RhythmTap.tempo[lv])
        assertEquals(g["pass"]?.double, RhythmTap.pass)
        val pats = g["patterns"]!!.array!!
        assertEquals((1..3).flatMap { RhythmTap.patterns.getValue(it) }, pats.take(30).map { it["score"]!!.string!! })
        for (p in pats) {
            val score = p["score"]!!.string!!
            val parsed = RhythmTap.parse(score)
            val web = p["parsed"]!!.array!!
            assertEquals(web.map { it["at"]!!.double!! }, parsed.map { it.at }, score)
            assertEquals(web.map { it["rest"]!!.bool!! }, parsed.map { it.rest }, score)
            assertEquals(web.map { it["dur"]!!.double!! }, parsed.map { it.dur }, score)
            assertEquals(p["onsets"]!!.array!!.map { it.double!! }, RhythmTap.onsets(score), score)
        }
    }

    @Test fun grading() {
        for ((i, c) in g["cases"]!!.array!!.withIndex()) {
            val score = c["score"]!!.string!!
            val r = RhythmTap.grade(score, c["taps"]!!.array!!.map { it.double!! }, c["bpm"]!!.int!!, c["level"]!!.int!!)
            val w = c["result"]!!
            val label = "durum $i $score"
            val notes = w["notes"]!!.array!!
            assertEquals(notes.map { it["beat"]!!.double!! }, r.notes.map { it.beat }, label)
            assertEquals(notes.map { it["deltaMs"]!!.int }, r.notes.map { it.deltaMs }, label)
            assertEquals(notes.map { it["grade"]!!.string!! }, r.notes.map { it.grade.name }, label)
            assertEquals(w["extra"]!!.array!!.map { it.double!! }, r.extra, label)
            assertEquals(w["score"]?.double, r.score, label)
            assertEquals(w["meanAbsMs"]?.int, r.meanAbsMs, label)
            assertEquals(w["biasMs"]?.int, r.biasMs, label)
            assertEquals(c["passed"]?.bool, r.passed, label)
            assertEquals(c["bias"]?.string, r.biasHint, label)
        }
    }

    @Test fun pickPatterns() {
        for (row in g["picks"]!!.array!!) {
            assertEquals(row["patterns"]?.strings, RhythmTap.pickPatterns(row["level"]!!.int!!, seededRandom(row["seed"]!!.long!!.toUInt())))
        }
    }

    /** Metronomla tam zamanında çalınan her ritim %100 alır */
    @Test fun perfectTapsScoreFull() {
        for (lv in 1..3) for (p in RhythmTap.patterns.getValue(lv)) {
            val bpm = RhythmTap.tempo.getValue(lv)
            val taps = RhythmTap.onsets(p).map { it * 60 / bpm }
            assertEquals(1.0, RhythmTap.grade(p, taps, bpm, lv).score, p)
        }
    }
}

class ChordRoundTest {
    @Test fun flow() {
        val r = ChordRound(2, seededRandom(3u))
        assertEquals(10, r.questions.size)
        assertEquals("Orta", r.levelLabel)
        assertFalse(r.canCheck)
        for (i in 0 until 10) {
            val q = r.question
            if (q.type == ChordQuestionType.build) {
                assertEquals("Tuşlara Bas...", r.buttonTitle)
                assertEquals("${q.chord.keys.size} tuşa bas…", r.emptyKeysText)
                for (k in q.chord.keys.reversed()) r.toggleKey(k)
                if (i % 2 == 1) {
                    r.toggleKey("Si"); r.toggleKey("Si")
                }
            } else {
                assertEquals("Seçenek Seç...", r.buttonTitle)
                r.choose(if (i < 6) q.chord.id else q.options.first { it.id != q.chord.id }.id)
            }
            assertEquals("Kontrol Et ✓", r.buttonTitle)
            if (i == 9) {
                r.timeout(15000)
                assertEquals("Süre doldu · Doğru cevap: ${q.chord.label}", r.message.headline)
            } else {
                r.check(1000)
            }
            assertFalse(r.pending)
            // R2: noktalar cevap sırasıyla birebir
            assertEquals(if (i < 6 || (i < 9 && q.type == ChordQuestionType.build)) RoundDot.correct else RoundDot.wrong, r.dots[i], "$i")
            assertTrue(r.dots.drop(i + 1).all { it == RoundDot.upcoming })
            assertEquals(if (i == 9) "Turu bitir" else "Sıradaki", r.buttonTitle)
            r.advance()?.let { answers ->
                assertEquals(10, answers.size)
                assertEquals((0 until 10).toList(), answers.map { it.questionId })
                assertFalse(answers[9].correct)
                assertEquals(answers.count { it.correct } * 10, r.score)
            }
        }
    }

    @Test fun optionStatesAndTexts() {
        val r = ChordRound(1, seededRandom(9u))
        while (r.question.type == ChordQuestionType.build) r.advance()
        val c = r.question.chord
        val wrong = r.question.options.first { it.id != c.id }.id
        r.choose(wrong)
        assertEquals(ChordRound.OptionState.chosen, r.optionState(wrong))
        assertEquals(QuizMessage.None, r.message)
        r.showFormula = true
        assertEquals(QuizMessage.Hint(c.formula), r.message, "ipucu: formül")
        r.check(1)
        assertEquals(ChordRound.OptionState.wrong, r.optionState(wrong))
        assertEquals(ChordRound.OptionState.reveal, r.optionState(c.id))
        val wrongLabel = r.question.options.first { it.id == wrong }.label
        assertEquals("Senin cevabın: $wrongLabel · Doğru cevap: ${c.label}", r.message.headline)
        assertEquals(r.message.headline, r.answerAnnouncement)
        assertEquals("Notalar: " + c.noteNames.joinToString(" – "), r.notesLine)
        assertFalse(r.hintAvailable, "cevaptan sonra ipucu yok")
        r.toggleKey("Do")
        assertTrue(r.selectedKeys.isEmpty(), "cevaptan sonra tuş seçilmez")
    }

    @Test fun buildCorrectAnyOrder() {
        val c = Chords.all.first { it.id == "Ebmaj7" }
        val r = ChordRound(listOf(ChordQuestion(c, ChordQuestionType.build, listOf(c))), 3)
        for (k in c.keys.shuffled()) r.toggleKey(k)
        assertTrue(r.check(1))
        assertEquals(QuizMessage.Correct("Doğru! ${c.label} · +10 XP"), r.message)
        assertEquals("Doğru! ${c.label} · +10 XP", r.message.headline)
        assertEquals(c.keys.size * 2, r.pianoKeys.filter { it.state == KeyState.correct }.map { it.note }.size, "iki oktavda yeşil")
    }
}
