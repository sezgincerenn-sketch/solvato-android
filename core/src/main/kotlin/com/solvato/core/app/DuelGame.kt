// Akor düellosu (web ChordDuel.tsx): aynı telefonda iki kişi. 10 akor sorusu (çift sıradakiler sığarsa tuşlarla,
// diğerleri portede); doğru şıkka ilk basan puanı alır, yanlış basan o soruda kilitlenir, ikisi de yanlışsa doğru
// gösterilir. Gösterimden 1,6 sn sonra sıradaki soru. iOS karşılığı App/DuelGame.swift.
package com.solvato.core

data class DuelQuestion(val chord: Chord, val type: Kind, val options: List<Chord>) {
    enum class Kind { staff, keys;
        val rawValue: String get() = name
    }
}

class DuelGame(val questions: List<DuelQuestion>) {
    var index = 0
        private set
    var scores = listOf(0, 0)
        private set
    var locked = listOf(false, false)
        private set
    var picked: List<String?> = listOf(null, null)
        private set
    var reveal = false
        private set

    fun copy(): DuelGame = DuelGame(questions).also {
        it.index = index; it.scores = scores; it.locked = locked; it.picked = picked; it.reveal = reveal
    }

    private fun fields() = listOf(questions, index, scores, locked, picked, reveal)
    override fun equals(other: Any?) = other is DuelGame && fields() == other.fields()
    override fun hashCode() = fields().hashCode()

    val finished: Boolean get() = index >= questions.size
    /** Düello sürüyor ve bir oyuncu şıkka bastı mı (yoksa çıkış sormadan olur; sonuçta sorulmaz) */
    val hasAnswers: Boolean get() = !finished && (index > 0 || picked.any { it != null })
    val current: DuelQuestion? get() = if (finished) null else questions[index]

    enum class PickResult {
        /** Kabul edilmedi (gösterim sırasında ya da oyuncu kilitli) */
        ignored,
        correct,
        wrong,
        /** İkisi de yanlış: doğru gösterilir */
        bothWrong,
    }

    /** Oyuncu (0: alt, 1: üst) bir şıkka bastı. correct / bothWrong sonrası `revealDelay` sonra `advance()`. */
    fun pick(p: Int, id: String): PickResult {
        val q = current ?: return PickResult.ignored
        if (reveal || locked[p]) return PickResult.ignored
        picked = picked.toMutableList().also { it[p] = id }
        if (id == q.chord.id) {
            scores = scores.toMutableList().also { it[p] += 1 }
            reveal = true
            return PickResult.correct
        }
        locked = locked.toMutableList().also { it[p] = true }
        if (locked[0] && locked[1]) {
            reveal = true
            return PickResult.bothWrong
        }
        return PickResult.wrong
    }

    /** Sıradaki soru */
    fun advance() {
        reveal = false
        locked = listOf(false, false)
        picked = listOf(null, null)
        index += 1
    }

    /** Alttaki sayaç: "3/10 · portedeki akor" */
    val counter: String
        get() {
            val q = current ?: return ""
            return "${index + 1}/${questions.size} · ${if (q.type == DuelQuestion.Kind.staff) "portedeki akor" else "basılı tuşlar"}"
        }

    /** Kazanan: 0 / 1, berabere null */
    val winner: Int? get() = if (scores[0] == scores[1]) null else if (scores[0] > scores[1]) 0 else 1

    fun resultTitle(names: List<String>): String = winner?.let { "${names[it]} kazandı!" } ?: "Berabere!"
    val scoreText: String get() = "${scores[0]} – ${scores[1]}"
    val exitText: String get() = "Skor $scoreText. Çıkarsan düello yarıda kalır."

    companion object {
        const val rounds = 10
        /** Doğru gösterildikten sonra sıradaki soruya geçiş (sn) */
        const val revealDelay = 1.6
        /** Oyuncu renkleri: 1. oyuncu (alt yarı) mor, 2. oyuncu (üst yarı, ters) amber */
        val colors = listOf(PaletteColor.violet500, PaletteColor.amber500)
        val defaultNames = listOf("1. oyuncu", "2. oyuncu")
        const val nameLimit = 14

        /** Kurulumda ad kutuları boş gelir; boş bırakılan ad oyunda ve sonuçta "1. oyuncu" / "2. oyuncu" */
        fun playerNames(typed: List<String>): List<String> = defaultNames.indices.map { i ->
            val t = if (i < typed.size) typed[i].trim() else ""
            if (t.isEmpty()) defaultNames[i] else t
        }

        val intro =
            "Telefonu ikinizin arasına, masaya koyun. Ekranın iki yarısı var, her biri bir oyuncunun. Doğru akora ilk basan puanı alır. Yanlış basan o soruda bir daha basamaz. $rounds soru."

        /** Web buildDuel: havuz karıştırılır, ilk 10; çift sıradakiler klavyeye sığarsa tuşlarla */
        fun build(level: Int, random: RandomSource): List<DuelQuestion> {
            val pool = Chords.upTo(level)
            return shuffled(pool, random).take(rounds).mapIndexed { i, chord ->
                DuelQuestion(
                    chord, if (i % 2 == 0 && Chords.fitsKeyboard(chord)) DuelQuestion.Kind.keys else DuelQuestion.Kind.staff,
                    shuffled(listOf(chord) + Chords.distractors(chord, pool, random), random),
                )
            }
        }
    }
}
