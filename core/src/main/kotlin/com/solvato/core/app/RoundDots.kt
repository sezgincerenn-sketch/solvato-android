// Tur ekranlarının üstündeki adım noktaları (R2): cevaplanan soru yeşil (doğru) ya da kırmızı (yanlış); şimdiki soru
// uzun mor, kalanlar gri. Soru turu, oyun turları ve akor turu. iOS karşılığı App/RoundDots.swift.
package com.solvato.core

enum class RoundDot {
    correct, wrong, current, upcoming;

    /** Kısa yazı (testlerde): ✓ ✗ ● · */
    val mark: Char
        get() = when (this) {
            correct -> '✓'
            wrong -> '✗'
            current -> '●'
            upcoming -> '·'
        }
}

object RoundDots {
    /** `answered(i)`: i. soru cevaplandıysa doğru mu, cevaplanmadıysa null */
    fun states(count: Int, index: Int, answered: (Int) -> Boolean?): List<RoundDot> = (0 until count).map { i ->
        val ok = answered(i)
        if (ok != null) (if (ok) RoundDot.correct else RoundDot.wrong)
        else if (i == index) RoundDot.current else if (i < index) RoundDot.wrong else RoundDot.upcoming
    }
}

val QuizRound.dots: List<RoundDot>
    get() = RoundDots.states(questions.size, index) { i -> if (i < results.size) results[i].correct else null }

val ChordRound.dots: List<RoundDot>
    get() = RoundDots.states(questions.size, index) { answers[it]?.correct }
