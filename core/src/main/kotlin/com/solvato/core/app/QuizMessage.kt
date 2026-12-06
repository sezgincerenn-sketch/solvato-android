// Soru ekranlarında kartın hemen altındaki sabit "mesaj alanı"nın içeriği (kullanici-testi-revize-2.md §2): cevaptan
// önce ipucu (açıksa), doğruda yeşil satır, yanlışta kırmızı kutu, süre dolunca "Süre doldu · Doğru cevap". iOS
// karşılığı App/QuizMessage.swift.
package com.solvato.core

sealed class QuizMessage {
    /** Alan boş (yüksekliği yine ayrılır) */
    data object None : QuizMessage()
    /** İpucu metni (amber) */
    data class Hint(val text: String) : QuizMessage()
    /** "Doğru! Bu nota Sol" */
    data class Correct(val text: String) : QuizMessage()
    /** Kırmızı kutu. `yourAnswer` yoksa yalnız "Doğru cevap: …"; `octave` amber satır; `detail` kısa açıklama. */
    data class Wrong(val yourAnswer: String?, val correctAnswer: String, val octave: String?, val detail: String) : QuizMessage()
    /** Süre doldu: "Süre doldu · Doğru cevap: Sol" */
    data class Timeout(val correctAnswer: String, val detail: String) : QuizMessage()

    /** Kırmızı kutunun ilk satırı düz yazı olarak (test ve TalkBack) */
    val headline: String?
        get() = when (this) {
            is Wrong -> (yourAnswer?.let { "$yourAnswerPrefix$it · " } ?: "") + correctPrefix + correctAnswer
            is Timeout -> "$timeoutPrefix · $correctPrefix$correctAnswer"
            is Correct -> text
            is Hint -> text
            None -> null
        }

    /** Sonuç mu (ipucu ya da boş değil) */
    val isResult: Boolean get() = this is Correct || this is Wrong || this is Timeout

    /** Sonuç değişince TalkBack'in duyurduğu metin */
    val announcement: String? get() = if (isResult) headline else null

    companion object {
        const val yourAnswerPrefix = "Senin cevabın: "
        const val timeoutPrefix = "Süre doldu"
        const val correctPrefix = "Doğru cevap: "
    }
}

/** Doğru satırı: nota sorusunda "Doğru! Bu nota Sol", yazımda yalnız "Doğru!", diğerlerinde "Doğru! Hafif/sessiz" */
val QuizRound.correctLine: String
    get() {
        val q = question
        return when (q.category) {
            QuestionCategory.noteIdentification -> "Doğru! Bu nota ${q.correctAnswer.replace("#", "♯")}"
            QuestionCategory.writing -> "Doğru!"
            else -> "Doğru! ${q.correctAnswer}"
        }
    }

/** Doğru cevabın gösterilen adı: çok oktavlı klavyede oktavıyla ("Sol4") */
val QuizRound.correctAnswerShown: String
    get() {
        val t = target
        if (usesPiano && window.octaveMode && t != null) return t.key.replace("#", "♯")
        return question.correctAnswer
    }

/** Mesaj alanının içeriği */
val QuizRound.message: QuizMessage
    get() = when (answerState) {
        AnswerState.pending -> if (showHint && hintAvailable) QuizMessage.Hint(hintText) else QuizMessage.None
        AnswerState.correct -> QuizMessage.Correct(correctLine)
        AnswerState.wrong ->
            if (selected == "__timeout__") QuizMessage.Timeout(correctAnswerShown, question.explanation)
            else QuizMessage.Wrong(yourAnswer, correctAnswerShown, wrongOctaveText, question.explanation)
    }

/** İpucu: akorun formülü (soru beklerken; cevaptan sonra mesaj alanında sonuç) */
val ChordRound.hintAvailable: Boolean get() = pending
val ChordRound.hintText: String get() = question.chord.formula

/** Seçilen şıkkın akor adı ("Akoru bas" sorusunda yok) */
val ChordRound.chosenLabel: String?
    get() {
        val id = choice ?: return null
        return question.options.firstOrNull { it.id == id }?.label
    }

/** Mesaj alanının içeriği: doğruda "Doğru! Do majör · +10 XP", yanlışta seçilen ve doğru akor, notalar ve formül */
val ChordRound.message: QuizMessage
    get() {
        val c = question.chord
        val detail = "$notesLine · ${c.formula}"
        return when (state) {
            ChordRound.State.pending -> if (showFormula) QuizMessage.Hint(hintText) else QuizMessage.None
            ChordRound.State.correct -> QuizMessage.Correct("Doğru! ${c.label} · +${ChordRound.pointsPerCorrect} XP")
            ChordRound.State.wrong -> QuizMessage.Wrong(if (usesPiano) null else chosenLabel, c.label, null, detail)
            ChordRound.State.timeout -> QuizMessage.Timeout(c.label, detail)
        }
    }
