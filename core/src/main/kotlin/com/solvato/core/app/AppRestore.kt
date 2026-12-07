// Uygulama arka planda sistem tarafından kapatılınca kaldığı yerden sürme (android.md "Uygulama kapatılıp açılınca";
// yalnız Android: iOS uygulamayı nadiren kapatır). MainActivity kapanmadan önce `save` ile durumu Android'in sakladığı
// pakete yazar; uygulama yeniden açılınca `restore` aynı ekrana döner. Saklananlar: gezinme yığını, açık ders, turun
// soruları ve konusu, oyun bilgisi ve soru turunda kaçıncı soruda olunduğu ile verilen cevaplar (QuizResume).
// Akor turu, Ritmi Tut ve düello aynı ekranda yeni turla açılır; tur sonucu yerine sekmesine dönülür.
// Ayarlar ve ilerleme zaten diskte; bu paket yalnız ekran durumu. Kişisel veri yoktur ve cihazdan çıkmaz.
package com.solvato.core

/** Okunan kayıt (AppModel.applyRestore uygular) */
data class Restored(
    val views: List<AppView>,
    val lessonId: String?,
    val category: FilterCategory,
    val label: String?,
    val game: GameContext?,
    val questions: List<Question>?,
    val resume: QuizResume?,
)

/** Soru turunda kalınan yer: sıradaki sorunun numarası, verilen cevaplar ve doğru serisi */
data class QuizResume(val token: Int, val index: Int, val results: List<SessionResult>, val correctStreak: Int)

object AppRestore {
    private const val VERSION = 1

    fun save(m: AppModel): String {
        val views = m.nav.stack + m.nav.current
        val quiz = m.nav.current == AppView.quiz
        return JSON.obj(
            "v" to JSON.of(VERSION),
            "views" to JSON.Arr(views.map { JSON.of(it.rawValue) }),
            "lesson" to JSON.of(m.lessonId),
            "category" to JSON.of(m.currentCategory.rawValue),
            "label" to (m.sessionLabel?.let { JSON.of(it) } ?: JSON.Null),
            "game" to (m.game?.let { game(it) } ?: JSON.Null),
            "questions" to (if (quiz) JSON.Arr(m.sessionQuestions.map { question(it) }) else JSON.Null),
            // Yalnız bu turun kalınan yeri (önceki turdan kalan kayıt yazılmaz)
            "resume" to (m.quizResume?.takeIf { quiz && it.token == m.quizToken }?.let { resume(it) } ?: JSON.Null),
        ).serialized
    }

    /** Kaydı modele uygular; okunamazsa hiçbir şey değiştirmez ve false döner */
    fun restore(m: AppModel, text: String?): Boolean {
        val j = JSON.parseOrNull(text) ?: return false
        if (j["v"]?.int != VERSION) return false
        var views = j["views"]?.array?.map { AppView.from(it.string) ?: return false } ?: return false
        // Tur sonucu saklanmaz: sonucun altındaki ekrana dönülür
        views = views.filter { it != AppView.result && it != AppView.gameresult }
        if (views.isEmpty()) return false
        val questions = j["questions"]?.array?.map { Question.from(it) ?: return false }
        // Soruları kaybolmuş soru turu açılmaz
        if (views.last() == AppView.quiz && questions.isNullOrEmpty()) views = views.dropLast(1)
        if (views.isEmpty()) return false
        m.applyRestore(
            Restored(
                views, j["lesson"]?.string, FilterCategory.entries.firstOrNull { it.rawValue == j["category"]?.string } ?: FilterCategory.all,
                j["label"]?.string, j["game"]?.let { game(it) }, questions, j["resume"]?.let { resume(it) },
            ),
        )
        return true
    }

    private fun game(g: GameContext): JSON = when (g) {
        is GameContext.Daily -> JSON.obj(
            "kind" to JSON.of("daily"), "date" to JSON.of(g.date), "category" to JSON.of(g.category.rawValue),
            "seed" to JSON.of(g.seed), "number" to JSON.of(g.number),
        )
        is GameContext.ChallengeGame -> JSON.obj(
            "kind" to JSON.of("challenge"), "category" to JSON.of(g.category.rawValue), "level" to JSON.of(g.level),
            "seed" to JSON.of(g.seed),
            "opponent" to (g.opponent?.let {
                JSON.obj(
                    "category" to JSON.of(it.category.rawValue), "level" to JSON.of(it.level), "seed" to JSON.of(it.seed),
                    "correct" to JSON.of(it.correct), "sec" to JSON.of(it.sec),
                )
            } ?: JSON.Null),
        )
    }

    private fun gameCategory(j: JSON?): GameCategory? = GameCategory.entries.firstOrNull { it.rawValue == j?.string }

    private fun game(j: JSON): GameContext? {
        if (j.isNull) return null
        val cat = gameCategory(j["category"]) ?: return null
        val seed = j["seed"]?.int ?: return null
        return when (j["kind"]?.string) {
            "daily" -> GameContext.Daily(j["date"]?.string ?: return null, cat, seed, j["number"]?.int ?: return null)
            "challenge" -> {
                val o = j["opponent"]?.takeIf { !it.isNull }?.let { o ->
                    Challenge(
                        gameCategory(o["category"]) ?: return null, o["level"]?.int ?: return null, o["seed"]?.int ?: return null,
                        o["correct"]?.int ?: return null, o["sec"]?.int ?: return null,
                    )
                }
                GameContext.ChallengeGame(cat, j["level"]?.int ?: return null, seed, o)
            }
            else -> null
        }
    }

    /** Soru, soru-bankasi.json'daki alanlarla (Question.from okur) */
    internal fun question(q: Question): JSON {
        val pairs = mutableListOf(
            "id" to JSON.of(q.id), "category" to JSON.of(q.category.rawValue), "questionText" to JSON.of(q.questionText),
            "options" to JSON.Arr(q.options.map { JSON.of(it) }), "correctAnswer" to JSON.of(q.correctAnswer),
            "explanation" to JSON.of(q.explanation),
        )
        q.ear?.let { pairs += "ear" to ear(it) }
        q.clef?.let { pairs += "clef" to JSON.of(it.rawValue) }
        q.noteName?.let { pairs += "noteName" to JSON.of(it) }
        q.noteY?.let { pairs += "noteY" to JSON.of(it) }
        q.ledgerLines?.let { l -> pairs += "ledgerLines" to JSON.Arr(l.map { JSON.of(it) }) }
        q.displayText?.let { pairs += "displayText" to JSON.of(it) }
        q.rhythmType?.let { pairs += "rhythmType" to JSON.of(it) }
        q.score?.let { pairs += "score" to JSON.of(it) }
        q.optionScores?.let { o -> pairs += "optionScores" to JSON.obj(*o.map { it.key to JSON.of(it.value) }.toTypedArray()) }
        q.accidental?.let { pairs += "accidental" to JSON.of(it.rawValue) }
        q.keyName?.let { pairs += "keyName" to JSON.of(it) }
        return JSON.obj(*pairs.toTypedArray())
    }

    private fun ear(e: EarPrompt): JSON = when (e) {
        is EarPrompt.Note -> JSON.obj("kind" to JSON.of("note"), "ref" to e.ref.json, "target" to e.target.json)
        is EarPrompt.Chord -> JSON.obj("kind" to JSON.of("chord"), "notes" to JSON.Arr(e.notes.map { it.json }))
    }

    private fun resume(r: QuizResume): JSON = JSON.obj(
        "index" to JSON.of(r.index), "streak" to JSON.of(r.correctStreak),
        "results" to JSON.Arr(
            r.results.map { s ->
                JSON.obj(
                    "id" to JSON.of(s.questionId), "category" to JSON.of(s.category.rawValue),
                    "clef" to (s.clef?.let { JSON.of(it.rawValue) } ?: JSON.Null), "correct" to JSON.of(s.correct),
                    "time" to JSON.of(s.timeMs), "ledger" to (s.hasLedger?.let { JSON.of(it) } ?: JSON.Null),
                    "noteY" to (s.noteY?.let { JSON.of(it) } ?: JSON.Null),
                    "accidental" to (s.accidental?.let { JSON.of(it.rawValue) } ?: JSON.Null),
                )
            },
        ),
    )

    private fun resume(j: JSON): QuizResume? {
        if (j.isNull) return null
        val results = j["results"]?.array?.map { s ->
            SessionResult(
                s["id"]?.int ?: return null, QuestionCategory.from(s["category"]?.string) ?: return null,
                Clef.from(s["clef"]?.string), s["correct"]?.bool ?: return null, s["time"]?.int ?: return null,
                s["ledger"]?.bool, s["noteY"]?.int, Accidental.from(s["accidental"]?.string),
            )
        } ?: return null
        return QuizResume(0, j["index"]?.int ?: return null, results, j["streak"]?.int ?: 0)
    }
}
