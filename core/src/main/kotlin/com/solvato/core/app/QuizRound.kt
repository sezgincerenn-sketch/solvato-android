// Soru turu akışı (web QuizSession.tsx): sıradaki soru, cevap kontrolü (eş sesli siyah tuş, çok oktavlı klavyede
// oktav), doğru cevapta 0,7 sn sonra geçiş, yanlışta açıklama ve "Sıradaki", ipucu, süre, üç doğruda alev. iOS karşılığı
// App/QuizRound.swift. Ekranda gösterilecek her yazı ve durum buradan; Compose ekranı çizer, ses ve titreşimi çalar.
package com.solvato.core

import kotlin.math.ceil
import kotlin.math.max

enum class AnswerState { pending, correct, wrong;
    val rawValue: String get() = name
}

class QuizRound(
    val questions: List<Question>,
    /** Klavye oktav sayısı: telefonda dikey 1, tablet 2, yan ekran 3 */
    var octaves: Int = 1,
    /** Ayarlardaki giriş: piyano ya da şıklar (yalnız nota sorularında) */
    val prefersPiano: Boolean = true,
    val keyLabels: Boolean = false,
    /** Oyunlarda ipucu yok */
    val noHints: Boolean = false,
) {
    var index = 0
        private set
    var answerState = AnswerState.pending
        private set
    var selected: String? = null
        private set
    var results: List<SessionResult> = emptyList()
        private set
    var correctStreak = 0
        private set
    var showHint = false

    /** Sistem kapattıktan sonra kalınan sorudan sürer (AppRestore): cevaplanmamış sorunun başında */
    fun resume(r: QuizResume) {
        if (r.index !in questions.indices || r.results.size != r.index) return
        index = r.index
        results = r.results
        correctStreak = r.correctStreak
        answerState = AnswerState.pending
        selected = null
        showHint = false
    }

    /** Kalınan yer (QuizScreen her soru geçişinde modele yazar) */
    fun resumePoint(token: Int): QuizResume = QuizResume(token, index, results, correctStreak)

    /** Değer kopyası (Swift struct gibi): ekran durumunu geri almak ve süreç ölümünden sonra yeniden kurmak için */
    fun copy(): QuizRound = QuizRound(questions, octaves, prefersPiano, keyLabels, noHints).also {
        it.index = index
        it.answerState = answerState
        it.selected = selected
        it.results = results
        it.correctStreak = correctStreak
        it.showHint = showHint
    }

    private fun fields() = listOf(questions, octaves, prefersPiano, keyLabels, noHints, index, answerState, selected, results, correctStreak, showHint)
    override fun equals(other: Any?) = other is QuizRound && fields() == other.fields()
    override fun hashCode() = fields().hashCode()

    val question: Question get() = questions[index]
    /** En az bir soru cevaplandı mı (yoksa çıkış sormadan olur; tur-ekranlari.md) */
    val hasAnswers: Boolean get() = results.isNotEmpty()
    /** Cevaplanan soru (yarıda çıkış olayı) */
    val answeredCount: Int get() = results.size
    val isNote: Boolean get() = question.category == QuestionCategory.noteIdentification
    val isLast: Boolean get() = index + 1 >= questions.size
    val score: Int get() = results.count { it.correct }
    /** Klavye mi şıklar mı */
    val usesPiano: Boolean get() = isNote && prefersPiano
    val showExplanation: Boolean get() = answerState == AnswerState.wrong

    // Klavye
    val window: KeyWindow get() = Piano.window(question, octaves)
    /** Çok oktavlı klavyede doğru tuş ("Do#4") */
    val target: NoteKeyPos? get() = if (isNote) Piano.noteKey(question) else null

    val pianoKeys: List<PianoKey>
        get() {
            val w = window
            val octaveMode = w.octaveMode && target != null
            return Piano.quizKeys(
                octaves = octaves, startOctave = w.start, octaveMode = octaveMode, answerState = answerState.rawValue,
                selectedNote = selected, correctAnswer = if (octaveMode) target?.key else (question.keyName ?: question.correctAnswer),
                showLabels = keyLabels,
            )
        }

    // Cevap
    sealed class Outcome {
        /** Doğru: 0,7 sn sonra `advance()`; `flare` üç doğruda bir alev */
        data class Correct(val flare: Boolean) : Outcome()
        data object Wrong : Outcome()
        data object Ignored : Outcome()
    }

    /**
     * Klavye tuşu ya da şık. Çok oktavlı klavyede oktav da doğru olmalı; tek oktavda siyah tuşun diyez adı bemol yazımını
     * da doğru sayar.
     */
    fun answer(answer: String, timeMs: Int): Outcome {
        if (answerState != AnswerState.pending) return Outcome.Ignored
        val q = question
        val correct = isCorrectAnswer(answer)
        selected = answer
        answerState = if (correct) AnswerState.correct else AnswerState.wrong
        results = results + SessionResult(q, correct, timeMs)
        if (correct) {
            correctStreak += 1
            return Outcome.Correct(correctStreak % 3 == 0)
        }
        correctStreak = 0
        return Outcome.Wrong
    }

    /** Bu tuş ya da şık doğru mu (cevap vermeden) */
    fun isCorrectAnswer(answer: String): Boolean {
        val q = question
        val t = target
        if (usesPiano && window.octaveMode && t != null) return answer == t.key
        return answer == q.correctAnswer || (q.keyName != null && answer == q.keyName)
    }

    /** Süre doldu: yanlış sayılır */
    fun timeout(timeMs: Int): Outcome = answer("__timeout__", timeMs)

    /** Sonraki soru; tur bittiyse sonuçlar */
    fun advance(): List<SessionResult>? {
        if (isLast) return results
        index += 1
        answerState = AnswerState.pending
        selected = null
        showHint = false
        return null
    }

    // Yazılar
    /** Konu etiketi ve rengi */
    val categoryLabel: String
        get() = when (question.category) {
            QuestionCategory.noteIdentification -> if (question.clef == Clef.treble) "SOL ANAHTARI" else "FA ANAHTARI"
            QuestionCategory.rhythm -> "RİTİM & ÖLÇÜ"
            QuestionCategory.writing -> "NOTA YAZIMI"
            QuestionCategory.ear -> "KULAK"
            QuestionCategory.musicalTerms -> "MÜZİK TERİMİ"
        }

    val categoryColor: CategoryColor
        get() = when (question.category) {
            QuestionCategory.noteIdentification ->
                if (question.accidental != null) CategoryColor.accidentals else if (question.clef == Clef.bass) CategoryColor.bass else CategoryColor.treble
            QuestionCategory.rhythm -> CategoryColor.rhythm
            QuestionCategory.writing -> CategoryColor.writing
            QuestionCategory.ear -> CategoryColor.ear
            QuestionCategory.musicalTerms -> CategoryColor.terms
        }

    /** Soru türüne göre süre: ritim 1,6 kat, terim 2 kat (en az 10 sn) */
    fun seconds(base: Int): Int = when (question.category) {
        QuestionCategory.musicalTerms -> max(base * 2, 10)
        QuestionCategory.rhythm -> ceil(base * 1.6).toInt()
        else -> base
    }

    private fun stripDigits(x: String) = x.trimEnd { it.isDigit() }

    /** Nota doğru, oktav yanlış (çok oktavlı klavye) */
    val wrongOctave: Boolean
        get() {
            val t = target
            val s = selected
            if (!window.octaveMode || answerState != AnswerState.wrong || t == null || s == null) return false
            return stripDigits(s) == stripDigits(t.key)
        }

    /** "Nota doğru, oktav yanlış: bu nota Do (4. oktav)." */
    val wrongOctaveText: String?
        get() {
            val t = target
            if (!wrongOctave || t == null) return null
            return "Nota doğru, oktav yanlış: bu nota ${stripDigits(t.key)} (${t.octave}. oktav)."
        }

    /**
     * Yanlış cevapta "Senin cevabın: Fa": süre dolduysa ve oktav yanlışsa (ayrı yazısı var) yok. Nota sorusunda oktav
     * rakamı atılır, "#" → "♯".
     */
    val yourAnswer: String?
        get() {
            val s = selected
            if (answerState != AnswerState.wrong || wrongOctave || s == null || s == "__timeout__") return null
            if (!isNote) return s
            return stripDigits(s).replace("#", "♯")
        }

    /** İpucu (yalnız nota sorularında, oyunlarda yok) */
    val hintAvailable: Boolean get() = isNote && !noHints && answerState == AnswerState.pending
    val hintText: String
        get() {
            if (question.accidental != null) {
                return "♯ (diyez) notayı yarım ses yükseltir, ♭ (bemol) yarım ses alçaltır. İkisi de piyanoda siyah tuşa denk gelir; Do♯ ile Re♭ aynı tuştur."
            }
            return if (question.clef == Clef.treble) "Sol anahtarında çizgiler aşağıdan yukarı: Mi–Sol–Si–Re–Fa. Aralıklar: Fa–La–Do–Mi."
            else "Fa anahtarında çizgiler aşağıdan yukarı: Sol–Si–Re–Fa–La. Aralıklar: La–Do–Mi–Sol."
        }

    val nextTitle: String get() = if (isLast) "Turu bitir" else "Sıradaki"

    enum class OptionState { idle, correct, wrong, reveal }

    /** Şıkkın rengi: seçilen doğru yeşil, seçilen yanlış kırmızı, yanlıştan sonra doğru şık yeşil ve ✓ */
    fun optionState(opt: String): OptionState {
        if (answerState == AnswerState.pending) return OptionState.idle
        if (selected == opt) return if (answerState == AnswerState.correct) OptionState.correct else OptionState.wrong
        if (answerState == AnswerState.wrong && opt == question.correctAnswer) return OptionState.reveal
        return OptionState.idle
    }

    /** Terim sorusu partisyonda çizilebiliyorsa nota metni ("Hangi terim …" sorularında çizim yok) */
    val termScore: String?
        get() {
            val q = question
            if (q.category != QuestionCategory.musicalTerms || q.questionText.startsWith("Hangi")) return null
            val d = q.displayText ?: return null
            return NotationLayout.termScore(d)
        }

    /** Çizim yoksa büyük yazıyla gösterilen terim (web TermDisplay: `questionText.slice(1, indexOf("'", 1))`) */
    val termText: String
        get() {
            val q = question
            q.displayText?.let { return it }
            val u = q.questionText
            if (u.length <= 1) return ""
            val i = u.indexOf('\'', 1)
            val end = if (i >= 0) i else u.length - 1
            return if (end > 1) u.substring(1, end) else ""
        }
}
