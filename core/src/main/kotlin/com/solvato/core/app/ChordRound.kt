// Akor turu akışı (web ChordQuizSession.tsx): 10 soru, üç tür (porteden tanı, tuşlardan bul, akoru bas). Şık seç ya da
// tuşlara bas → "Kontrol Et ✓"; doğruda +10 XP ve 1,5 sn sonra geçiş; yanlışta ya da süre dolunca doğru cevap ve
// "Sıradaki". iOS karşılığı App/ChordRound.swift; bütün yazılar burada, Compose ekranı yalnız çizer.
package com.solvato.core

class ChordRound(val questions: List<ChordQuestion>, val level: Int) {
    enum class State { pending, correct, wrong, timeout;
        val rawValue: String get() = name
    }

    constructor(level: Int, random: RandomSource = ::systemRandom) : this(Chords.roundQuestions(level, random), level)

    var index = 0
        private set
    var state = State.pending
        private set
    /** Basılan tuşlar, basılma sırasıyla (oktavsız ad) */
    var selectedKeys: List<String> = emptyList()
        private set
    /** Seçilen şıkkın akor kimliği */
    var choice: String? = null
        private set
    var score = 0
        private set
    internal var answers: MutableMap<Int, RoundAnswer> = mutableMapOf()
        private set
    /** İpucu açık mı (akorun formülü mesaj alanında) */
    var showFormula = false

    fun copy(): ChordRound = ChordRound(questions, level).also {
        it.index = index
        it.state = state
        it.selectedKeys = selectedKeys
        it.choice = choice
        it.score = score
        it.answers = answers.toMutableMap()
        it.showFormula = showFormula
    }

    private fun fields() = listOf(questions, level, index, state, selectedKeys, choice, score, answers, showFormula)
    override fun equals(other: Any?) = other is ChordRound && fields() == other.fields()
    override fun hashCode() = fields().hashCode()

    val question: ChordQuestion get() = questions[index]
    /** En az bir soru cevaplandı ya da süresi doldu mu (yoksa çıkış sormadan olur) */
    val hasAnswers: Boolean get() = answers.isNotEmpty()
    /** Cevaplanan soru (yarıda çıkış olayı) */
    val answeredCount: Int get() = answers.size
    val pending: Boolean get() = state == State.pending
    val usesPiano: Boolean get() = question.type == ChordQuestionType.build
    val canCheck: Boolean get() = if (usesPiano) selectedKeys.isNotEmpty() else choice != null
    val isLast: Boolean get() = index + 1 >= questions.size

    fun toggleKey(name: String) {
        if (!pending) return
        selectedKeys = if (name in selectedKeys) selectedKeys - name else selectedKeys + name
    }

    fun clearKeys() {
        selectedKeys = emptyList()
    }

    fun choose(id: String) {
        if (!pending) return
        choice = id
    }

    /** "Kontrol Et": doğru mu (yalnız ilk sonuç kaydedilir) */
    fun check(timeMs: Int): Boolean {
        if (!pending || !canCheck) return false
        val c = question.chord
        val correct = if (usesPiano) Chords.isCorrectBuild(selectedKeys.toSet(), c) else choice == c.id
        state = if (correct) State.correct else State.wrong
        record(correct, timeMs)
        if (correct) score += pointsPerCorrect
        return correct
    }

    fun timeout(timeMs: Int) {
        if (!pending) return
        state = State.timeout
        record(false, timeMs)
    }

    private fun record(correct: Boolean, timeMs: Int) {
        if (answers[index] == null) answers[index] = RoundAnswer(index, correct, timeMs)
    }

    /** Sonraki soru; tur bittiyse cevaplar (cevapsız soru yanlış sayılır) */
    fun advance(): List<RoundAnswer>? {
        if (isLast) return questions.indices.map { answers[it] ?: RoundAnswer(it, false, 0) }
        index += 1
        state = State.pending
        selectedKeys = emptyList()
        choice = null
        showFormula = false
        return null
    }

    // Yazılar
    val typeTag: String
        get() = when (question.type) {
            ChordQuestionType.staff -> "AKOR TANIMA"
            ChordQuestionType.keys -> "TUŞLARDAN BUL"
            ChordQuestionType.build -> "AKORU BAS"
        }

    val levelLabel: String get() = Chords.levelLabels[level] ?: ""

    val prompt: String
        get() = when (question.type) {
            ChordQuestionType.staff -> "Portedeki akor hangisi?"
            ChordQuestionType.keys -> "Klavyede basılı akor hangisi?"
            ChordQuestionType.build -> "Bu akorun tuşlarına bas"
        }

    val buttonTitle: String
        get() {
            if (!pending) return if (isLast) "Turu bitir" else "Sıradaki"
            if (canCheck) return "Kontrol Et ✓"
            return if (usesPiano) "Tuşlara Bas..." else "Seçenek Seç..."
        }

    val notesLine: String get() = "Notalar: " + question.chord.noteNames.joinToString(" – ")
    val emptyKeysText: String get() = "${question.chord.keys.size} tuşa bas…"

    enum class OptionState { idle, chosen, correct, wrong, reveal }

    fun optionState(id: String): OptionState {
        val isSel = choice == id
        if (pending) return if (isSel) OptionState.chosen else OptionState.idle
        if (isSel) return if (state == State.correct) OptionState.correct else OptionState.wrong
        return if (id == question.chord.id) OptionState.reveal else OptionState.idle
    }

    /** Akor klavyesi: "Akoru bas" sorusunda seçim ve sonuç; "Tuşlardan bul" sorusunda yalnız gösterim */
    val pianoKeys: List<PianoKey>
        get() {
            val c = question.chord
            if (question.type == ChordQuestionType.keys) {
                return Piano.multiKeys(emptySet(), emptyList(), false, Chords.litKeys(c))
            }
            return Piano.multiKeys(selectedKeys.toSet(), if (pending) emptyList() else c.keys, !pending)
        }

    companion object {
        const val length = 10
        const val pointsPerCorrect = 10
        /** Süre açıksa soru başına (sn) */
        const val timerSeconds = 15
    }
}
