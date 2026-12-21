// Soru turu akışı web QuizSession ile aynı mı (eş sesli siyah tuş, oktav, açıklama, alev, süre, ipucu, terim), mesaj alanı,
// dışarıdan gelen bozuk girdiler (0.8 güvenlik denetimi) ve TalkBack metinleri. iOS: QuizRoundTests, YourAnswerTests,
// IsCorrectAnswerTests, QuizMessageTests, InputFuzzTests, AccessibilityTextTests.
package com.solvato.core

import java.io.File
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun q(id: Int) = QuestionBank.byId[id]!!
private val c4: Question get() = QuestionBank.all.first { it.clef == Clef.treble && it.noteY == 90 && it.accidental == null }

class QuizRoundTest {
    @Test fun enharmonicBlackKeyAndFlow() {
        val flat = QuestionBank.all.first { it.accidental == Accidental.flat && it.keyName != null }
        val r = QuizRound(listOf(flat, q(1), q(2)))
        assertEquals(QuizRound.Outcome.Correct(false), r.answer(flat.keyName!!, 1200))
        assertTrue(r.results[0].correct)
        assertNull(r.advance())
        assertEquals(QuizRound.Outcome.Wrong, r.answer("yanlış", 900))
        assertTrue(r.showExplanation)
        assertEquals(QuizRound.Outcome.Ignored, r.answer(q(1).correctAnswer, 1), "cevaptan sonra yok sayılır")
        assertEquals("Sıradaki", r.nextTitle)
        assertNull(r.advance())
        assertEquals("Turu bitir", r.nextTitle)
        r.timeout(5000)
        assertEquals(listOf(true, false, false), r.results.map { it.correct })
        assertEquals(3, r.advance()?.size, "son soruda tur biter")
        assertEquals(1, r.score)
    }

    @Test fun dots() {
        val qs = QuestionBank.all.take(4)
        val r = QuizRound(qs, prefersPiano = false)
        fun marks() = r.dots.map { it.mark }.joinToString("")
        assertEquals("●···", marks())
        r.answer(qs[0].correctAnswer, 1)
        assertEquals("✓···", marks(), "cevaplanan şimdiki soru da renk alır")
        r.advance()
        assertEquals("✓●··", marks())
        r.answer("yanlış", 1)
        r.advance()
        r.timeout(1)
        r.advance()
        assertEquals("✓✗✗●", marks())
        assertEquals(r.score, r.dots.count { it == RoundDot.correct }, "tur sonucu sayısıyla tutarlı")
    }

    @Test fun flareEveryThirdCorrect() {
        val qs = QuestionBank.all.take(6)
        val r = QuizRound(qs, prefersPiano = false)
        val flares = mutableListOf<Boolean>()
        for (x in qs) {
            (r.answer(x.correctAnswer, 1) as? QuizRound.Outcome.Correct)?.let { flares += it.flare }
            r.advance()
        }
        assertEquals(listOf(false, false, true, false, false, true), flares)
    }

    @Test fun octaveModeOnTablet() {
        val r = QuizRound(listOf(c4), octaves = 2)
        assertEquals(4, r.window.start)
        assertTrue(r.window.octaveMode)
        assertEquals(QuizRound.Outcome.Wrong, r.answer("Do5", 1))
        assertTrue(r.wrongOctave)
        assertEquals("Nota doğru, oktav yanlış: bu nota Do (4. oktav).", r.wrongOctaveText)
        val keys = r.pianoKeys
        assertEquals(KeyState.wrong, keys.first { it.answer == "Do5" }.state)
        assertEquals(KeyState.reveal, keys.first { it.answer == "Do4" }.state)
        assertEquals(QuizRound.Outcome.Correct(false), QuizRound(listOf(c4), octaves = 2).answer("Do4", 1))
        assertEquals(QuizRound.Outcome.Correct(false), QuizRound(listOf(c4)).answer("Do", 1), "tek oktavda yalnız ad")
    }

    @Test fun textsAndTimer() {
        val rhythm = QuestionBank.all.first { it.category == QuestionCategory.rhythm }
        val term = QuestionBank.all.first { it.category == QuestionCategory.musicalTerms }
        val bass = QuestionBank.all.first { it.clef == Clef.bass && it.accidental == null }
        val sharp = QuestionBank.all.first { it.accidental == Accidental.sharp }
        assertEquals(8, QuizRound(listOf(rhythm)).seconds(5))
        assertEquals(10, QuizRound(listOf(term)).seconds(5))
        assertEquals(5, QuizRound(listOf(bass)).seconds(5))
        assertEquals("RİTİM & ÖLÇÜ", QuizRound(listOf(rhythm)).categoryLabel)
        assertEquals(CategoryColor.accidentals, QuizRound(listOf(sharp)).categoryColor)
        assertTrue(QuizRound(listOf(bass)).hintText.startsWith("Fa anahtarında"))
        assertFalse(QuizRound(listOf(bass), noHints = true).hintAvailable)
        assertFalse(QuizRound(listOf(rhythm)).hintAvailable)
        assertFalse(QuizRound(listOf(rhythm)).usesPiano)
        for (t in QuestionBank.all.filter { it.category == QuestionCategory.musicalTerms }) {
            val r = QuizRound(listOf(t))
            assertFalse(r.termText.isEmpty() && r.termScore == null, "terim ${t.id} gösterilebilir")
        }
    }

    @Test fun optionStates() {
        val x = QuestionBank.all[0]
        val r = QuizRound(listOf(x), prefersPiano = false)
        val wrong = x.options.first { it != x.correctAnswer }
        r.answer(wrong, 1)
        assertEquals(QuizRound.OptionState.wrong, r.optionState(wrong))
        assertEquals(QuizRound.OptionState.reveal, r.optionState(x.correctAnswer))
    }

    /** R1: yanlış cevapta "Senin cevabın" */
    @Test fun yourAnswer() {
        val note = QuestionBank.all.first { it.category == QuestionCategory.noteIdentification && it.accidental == null }
        val r = QuizRound(listOf(note, note))
        assertNull(r.yourAnswer)
        val wrong = allNotes.first { it != note.correctAnswer }
        r.answer(wrong, 300)
        assertEquals(wrong, r.yourAnswer)
        r.advance()
        r.timeout(5000)
        assertNull(r.yourAnswer, "süre dolunca yok")
        val sharp = QuizRound(listOf(note))
        sharp.answer("Fa#", 300)
        assertEquals("Fa♯", sharp.yourAnswer)
        val term = QuestionBank.all.first { it.category == QuestionCategory.musicalTerms }
        val t = QuizRound(listOf(term))
        t.answer("yanlış", 300)
        assertEquals("yanlış", t.yourAnswer, "terim sorusunda da var")
    }

    @Test fun isCorrectAnswer() {
        val one = QuizRound(listOf(c4))
        assertTrue(one.isCorrectAnswer(c4.correctAnswer))
        assertFalse(one.isCorrectAnswer("Re"))
        val two = QuizRound(listOf(c4), octaves = 2)
        assertTrue(two.isCorrectAnswer("Do4"))
        assertFalse(two.isCorrectAnswer("Do5"), "oktav da doğru olmalı")
        assertNull(TestScenario.from(emptyMap()))
        val sc = TestScenario.from(mapOf(TestScenario.storeKey to "{}", TestScenario.answersKey to "1"))
        assertNotNull(sc)
        assertTrue(sc.revealAnswers)
        assertFalse(TestScenario.from(mapOf(TestScenario.storeKey to "{}"))!!.revealAnswers)
    }
}

class QuizMessageTest {
    @Test fun noteMessages() {
        val note = QuestionBank.all.first { it.category == QuestionCategory.noteIdentification && it.accidental == null && it.clef == Clef.treble }
        val r = QuizRound(listOf(note, note, note), prefersPiano = false)
        assertEquals(QuizMessage.None, r.message)
        r.showHint = true
        assertEquals(QuizMessage.Hint(r.hintText), r.message)
        assertNull(r.message.announcement, "ipucu duyurulmaz")
        r.answer(note.correctAnswer, 300)
        assertEquals(QuizMessage.Correct("Doğru! Bu nota ${note.correctAnswer}"), r.message)
        assertEquals("Doğru! Bu nota ${note.correctAnswer}", r.answerAnnouncement)
        r.advance()
        assertEquals(QuizMessage.None, r.message, "sıradaki soruda ipucu kapalı")
        val wrong = note.options.first { it != note.correctAnswer }
        r.answer(wrong, 300)
        assertEquals("Senin cevabın: $wrong · Doğru cevap: ${note.correctAnswer}", r.message.headline)
        val m = r.message as QuizMessage.Wrong
        assertNull(m.octave)
        assertEquals(note.explanation, m.detail)
        r.advance()
        r.timeout(5000)
        assertEquals("Süre doldu · Doğru cevap: ${note.correctAnswer}", r.message.headline)
    }

    @Test fun octaveMessage() {
        val r = QuizRound(listOf(c4), octaves = 2)
        r.answer("Do5", 1)
        assertEquals("Doğru cevap: Do4", r.message.headline, "oktav yanlışta senin cevabın yok")
        assertEquals("Nota doğru, oktav yanlış: bu nota Do (4. oktav).", (r.message as QuizMessage.Wrong).octave)
    }

    @Test fun otherTypes() {
        val term = QuestionBank.all.first { it.category == QuestionCategory.musicalTerms }
        val t = QuizRound(listOf(term))
        assertFalse(t.hintAvailable)
        t.answer(term.correctAnswer, 1)
        assertEquals(QuizMessage.Correct("Doğru! ${term.correctAnswer}"), t.message)
        val writing = QuestionBank.all.first { it.category == QuestionCategory.writing }
        val w = QuizRound(listOf(writing))
        w.answer(writing.correctAnswer, 1)
        assertEquals(QuizMessage.Correct("Doğru!"), w.message)
    }
}

class InputFuzzTest {
    private val odd: List<String> = listOf(
        "", " ", "\n\t", "-", "---", "ABC", "ABC-", "ABC-DE", "ABC-DEFG", "ABCD-EFG", "ABCD-EFGHI", "abc-def", "  K7M-2QX  ",
        "K7M 2QX", "K7M–2QX", "🎹🎹🎹-🎹🎹🎹", "ÇĞİ-ÖŞÜ", "ışık", "0O0-1I1", "١٢٣-٤٥٦", "ＡＢＣ-ＤＥＦ", "\u0000\u0000\u0000", "Kod: ",
        "A".repeat(10_000), "🎵".repeat(5_000), "K7M-2QX ".repeat(2_000),
    )

    /** Tohumlu rastgele metin: alfabe harfleri, küçük harf, tire, boşluk, emoji, Türkçe harf karışık */
    private fun randomStrings(count: Int, seed: UInt): List<String> {
        val r = seededRandom(seed)
        val src = "23456789ABCDEFGHJKLMNPQRSTUVWXYZabcxyz01OI- \n🎹éşğİı"
        val pool = src.codePoints().toArray().map { String(Character.toChars(it)) }
        return (0 until count).map {
            val n = (r() * 14).toInt()
            (0 until n).joinToString("") { pool[(r() * pool.size).toInt()] }
        }
    }

    private fun checkTeacher(input: String) {
        val typed = TeacherFlow.sanitize(input)
        val pasted = TeacherFlow.pasted(input)
        // en çok 8 karakter (7 + tire)
        assertTrue(typed.length <= 8)
        assertTrue(pasted.length <= 8)
        for (code in listOf(input, typed, pasted)) {
            val s = Settings()
            s.level = 2
            val before = s.copy()
            val applied = TeacherFlow.apply(code, s)
            if (applied != null) {
                val t = applied.setup
                assertTrue(t.level in 1..3)
                assertTrue(t.dailyGoal in TeacherCode.goals)
                assertTrue(t.notes.size >= TeacherCode.minNotes)
                assertTrue(t.notes.all { it in allNotes })
                assertTrue(t.topics.all { k -> TeacherCode.topics.any { it.first == k } })
                assertEquals(t, TeacherCode.decode(applied.code))
                assertEquals(applied.code, s.teacherCode)
            } else {
                assertEquals(before, s, "geçersiz kod ayarları değiştirdi: ${code.take(40)}")
            }
        }
    }

    private fun checkChallenge(input: String) {
        val typed = GameScreens.sanitizeCode(input)
        val pasted = GameScreens.pastedCode(input)
        assertTrue(typed.length <= 9)
        assertTrue(pasted.length <= 9)
        for (code in listOf(input, typed, pasted)) {
            val c = ChallengeCode.decode(code) ?: continue
            assertTrue(c.level in 1..3)
            assertTrue(c.correct in 0..Games.length)
            assertTrue(c.sec in 0..1023)
            assertTrue(c.seed in 0 until 65536)
        }
    }

    @Test fun oddInputsDoNotCrashOrApply() {
        for (s in odd) {
            checkTeacher(s)
            checkChallenge(s)
        }
        for (s in odd.filter { !it.contains("K7M") }) assertNull(TeacherCode.decode(s), s.take(30))
    }

    @Test fun randomInputs() {
        var accepted = 0
        for (s in randomStrings(20_000, 20_261_127u)) {
            checkTeacher(s)
            checkChallenge(s)
            if (TeacherCode.decode(s) != null) accepted++
        }
        assertTrue(accepted < 200)
    }

    @Test fun mutatedValidCodes() {
        val setup = TeacherSetup(listOf("Do", "Re", "Mi", "Fa"), ClefChoice.both, 3, 30, true, listOf("treble", "ear"))
        val code = TeacherCode.encode(setup)
        assertEquals(setup, TeacherCode.decode(code))
        val chars = code.toList()
        var rejected = 0
        var total = 0
        for (i in chars.indices) {
            if (chars[i] == '-') continue
            for (ch in codeAlphabet) {
                if (ch == chars[i]) continue
                val m = chars.toMutableList()
                m[i] = ch
                total++
                val s = m.joinToString("")
                checkTeacher(s)
                if (TeacherCode.decode(s) == null) rejected++
            }
        }
        assertTrue(rejected.toDouble() / total > 0.9)
        assertNull(TeacherCode.decode(code.dropLast(1)))
        assertNull(TeacherCode.decode(code + "A"))
        val ch = Challenge(GameCategory.entries[0], 2, 4321, 7, 95)
        val cc = ChallengeCode.encode(ch)
        assertEquals(ch, ChallengeCode.decode(cc))
        assertNull(ChallengeCode.decode(cc.dropLast(1)))
        assertNull(ChallengeCode.decode(cc + "A"))
    }

    @Test fun pasteFromShareMessage() {
        val setup = TeacherSetup(allNotes, ClefChoice.treble, 1, 10, false, emptyList())
        val code = TeacherCode.encode(setup)
        val message = TeacherCode.shareText(code, setup) + "\n" + "🎹 ".repeat(500)
        assertEquals(code, TeacherFlow.pasted(message))
    }

    /** G-09: kayıtlar atomik yazılır (geçici dosya kalmaz, yarım dosya okunmaz). Android'de iOS'taki dosya şifreleme
     *  sınıfı yok; uygulamanın iç deposu zaten yalnız uygulamaya açık ve cihaz şifrelemesiyle korunur. */
    @Test fun atomicWrite() {
        val dir = Files.createTempDirectory("solvato-fs-").toFile()
        try {
            val st = FileStore(dir)
            st.write("a", "1")
            st.write("a", "2")
            assertEquals("2", st.read("a"))
            assertEquals(setOf("a", "NoBackup"), dir.list()!!.toSet())
            st.write("a", null)
            assertNull(st.read("a"))
            assertFalse(File(dir, "a").exists())
        } finally {
            dir.deleteRecursively()
        }
    }
}

class AccessibilityTextTest {
    @Test fun texts() {
        assertEquals("3. soru, 10 sorudan", AccessibilityText.roundPosition(2, 10))
        assertEquals("Porte: Sol anahtarı, bir nota", AccessibilityText.noteStaff(Clef.treble))
        assertEquals("Porte: Fa anahtarı, bir nota", AccessibilityText.noteStaff(Clef.bass))
        assertEquals("Porte: Sol anahtarı, bir akor", AccessibilityText.chordStaff())
        assertEquals("açık", AccessibilityText.hintState(true))
        assertEquals("kapalı", AccessibilityText.hintState(false))
        assertEquals("Kalan süre 5 saniye", AccessibilityText.timeLeft(5))
        assertEquals(listOf(1, 2, 3), (0..6).filter(AccessibilityText::announcesTime))
        assertEquals("3 yıldızdan 2", AccessibilityText.stars(2))
        assertEquals("Sol Anahtarı, %72, 10 soru", AccessibilityText.join(listOf("Sol Anahtarı", null, " ", "%72", "10 soru")))
    }

    /** Soru turunda porte okunurken notanın adı hiçbir zaman söylenmez */
    @Test fun noteNameNeverInPromptLabel() {
        val notes = QuestionBank.all.filter { it.category == QuestionCategory.noteIdentification }
        assertFalse(notes.isEmpty())
        for (q in notes) {
            val round = QuizRound(listOf(q))
            assertEquals(AccessibilityText.noteStaff(q.clef ?: Clef.treble), round.promptAccessibilityLabel, "${q.id}")
            round.answer(q.correctAnswer, 1000)
            assertEquals("Doğru! Bu nota ${q.correctAnswer}", round.answerAnnouncement)
        }
    }

    @Test fun announcements() {
        val q = QuestionBank.all.first { it.category == QuestionCategory.noteIdentification }
        val wrong = q.options.firstOrNull { it != q.correctAnswer } ?: "x"
        val r = QuizRound(listOf(q), prefersPiano = false)
        assertNull(r.answerAnnouncement)
        r.answer(wrong, 500)
        assertEquals("Senin cevabın: $wrong · Doğru cevap: ${q.correctAnswer}", r.answerAnnouncement)
        val t = QuizRound(listOf(q), prefersPiano = false)
        t.timeout(5000)
        assertEquals("Süre doldu · Doğru cevap: ${q.correctAnswer}", t.answerAnnouncement)
        val rhythm = QuestionBank.all.first { it.category == QuestionCategory.rhythm }
        assertEquals("Porte: bir ritim", QuizRound(listOf(rhythm)).promptAccessibilityLabel)
    }
}
