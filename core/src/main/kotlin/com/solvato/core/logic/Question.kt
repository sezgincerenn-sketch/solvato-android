// Soru modeli ve soru bankası. iOS karşılığı Logic/Question.swift (web src/types.ts `Question`, src/data/questions.ts).
// Banka core/src/main/resources/soru-bankasi.json'da (iOS'tan kopya, scripts/ortak-dosyalar.py).
package com.solvato.core

enum class QuestionCategory(val rawValue: String) {
    noteIdentification("note_identification"),
    rhythm("rhythm"),
    musicalTerms("musical_terms"),
    writing("writing"),
    ear("ear");

    companion object {
        fun from(raw: String?): QuestionCategory? = entries.firstOrNull { it.rawValue == raw }
    }
}

enum class Clef {
    treble, bass;

    val rawValue: String get() = name

    companion object {
        fun from(raw: String?): Clef? = entries.firstOrNull { it.name == raw }
    }
}

enum class Accidental {
    sharp, flat;

    val rawValue: String get() = name

    companion object {
        fun from(raw: String?): Accidental? = entries.firstOrNull { it.name == raw }
    }
}

/** Kulak sorusunda çalınacak ses */
data class Pitch(val name: String, val octave: Int) {
    val json: JSON get() = JSON.obj("name" to JSON.of(name), "octave" to JSON.of(octave))

    companion object {
        fun from(j: JSON?): Pitch? {
            val name = j?.get("name")?.string ?: return null
            val octave = j["octave"]?.int ?: return null
            return Pitch(name, octave)
        }
    }
}

/** Kulak sorusu: tek nota (önce referans Do) ya da akor */
sealed class EarPrompt {
    data class Note(val ref: Pitch, val target: Pitch) : EarPrompt()
    data class Chord(val notes: List<Pitch>) : EarPrompt()

    companion object {
        fun from(j: JSON?): EarPrompt? {
            if (j == null || j.obj == null) return null
            return if (j["kind"]?.string == "note") {
                Note(Pitch.from(j["ref"]) ?: return null, Pitch.from(j["target"]) ?: return null)
            } else {
                Chord(j["notes"]?.array?.map { Pitch.from(it) ?: return null } ?: return null)
            }
        }
    }
}

data class Question(
    val id: Int,
    val category: QuestionCategory,
    val questionText: String,
    val options: List<String>,
    val correctAnswer: String,
    val explanation: String,
    val ear: EarPrompt? = null,
    val clef: Clef? = null,
    val noteName: String? = null,
    val noteY: Int? = null,
    val ledgerLines: List<Int>? = null,
    val displayText: String? = null,
    val rhythmType: String? = null,
    /** Notation bileşeninin çizeceği nota dizisi */
    val score: String? = null,
    /** Şıklar yazı yerine çizimse: şık → nota dizisi */
    val optionScores: Map<String, String>? = null,
    val accidental: Accidental? = null,
    /** Piyanodaki karşılığı, ör. "Do#" */
    val keyName: String? = null,
) {
    /** Nota konumu anahtarı (`treble:70`, `bass:45:sharp`): noteStats ve zayıf notalar bununla tutulur */
    val noteKey: String?
        get() {
            if (category != QuestionCategory.noteIdentification || clef == null || noteY == null) return null
            return NoteKey.make(clef.rawValue, noteY, accidental)
        }

    companion object {
        /** soru-bankasi.json'daki bir kayıt (Swift Codable ile aynı alanlar) */
        fun from(j: JSON): Question? {
            fun strs(x: JSON?) = x?.array?.map { it.string ?: return null }
            return Question(
                id = j["id"]?.int ?: return null,
                category = QuestionCategory.from(j["category"]?.string) ?: return null,
                questionText = j["questionText"]?.string ?: return null,
                options = strs(j["options"]) ?: return null,
                correctAnswer = j["correctAnswer"]?.string ?: return null,
                explanation = j["explanation"]?.string ?: return null,
                ear = EarPrompt.from(j["ear"]),
                clef = Clef.from(j["clef"]?.string),
                noteName = j["noteName"]?.string,
                noteY = j["noteY"]?.int,
                ledgerLines = j["ledgerLines"]?.array?.mapNotNull { it.int },
                displayText = j["displayText"]?.string,
                rhythmType = j["rhythmType"]?.string,
                score = j["score"]?.string,
                optionScores = j["optionScores"]?.obj?.let { o -> o.entries.associate { it.first to (it.second.string ?: "") } },
                accidental = Accidental.from(j["accidental"]?.string),
                keyName = j["keyName"]?.string,
            )
        }
    }
}

internal object NoteKey {
    fun make(clef: String, noteY: Int, accidental: Accidental?): String =
        "$clef:$noteY" + (accidental?.let { ":${it.rawValue}" } ?: "")
}

/** Soru seviyesi: 1 Başlangıç, 2 Orta, 3 İleri */
object QuestionLevel {
    val labels: Map<Int, String> = mapOf(1 to "Başlangıç", 2 to "Orta", 3 to "İleri")
    fun label(level: Int): String = labels[level] ?: ""
}

/** Paket içindeki kaynak dosyayı (core/src/main/resources) metin olarak okur */
internal fun resourceText(name: String): String =
    (QuestionBank::class.java.getResourceAsStream("/$name") ?: error("$name okunamadı")).use {
        String(it.readBytes(), Charsets.UTF_8)
    }

object QuestionBank {
    /** 701 soru, web'deki ALL_QUESTIONS sırasıyla */
    val all: List<Question> by lazy {
        JSON.parse(resourceText("soru-bankasi.json")).array!!.map { Question.from(it) ?: error("soru-bankasi.json okunamadı") }
    }

    val byId: Map<Int, Question> by lazy { all.associateBy { it.id } }

    private val rhythmL1 = ids("313 314 315 318 319 320 323 324 331 332 333 334 335 337 338 339 343 344 347 348 357 358 360 361 370 375 386 387")
    // İleri: bileşik ölçüler (6/8, 9/8, 12/8), alla breve, onaltılık hesapları, triole, ön vuruş, bağlı birlikler
    private val rhythmL3 = ids("327 329 330 349 352 362 363 365 372 374 377 385 388 399")
    private val termsL1 = ids("413 414 415 416 417 418 419 420 425 426 427 428 429 431 432 436 437 443 456 457 465")
    // İleri: sfz, fff/ppp, tenuto, espressivo, coda, poco/molto, rallentando
    private val termsL3 = ids("421 423 424 438 444 458 476 477 486")
    private fun ids(s: String): Set<Int> = s.split(" ").mapNotNull { it.toIntOrNull() }.toSet()

    /** Web `questionLevel` */
    fun level(q: Question): Int = when (q.category) {
        QuestionCategory.noteIdentification -> {
            val y = q.noteY ?: 60
            // 2–3 ek çizgideki notalar (diyezli/bemollüler dahil) ileri
            if ((q.ledgerLines?.size ?: 0) >= 2 || y > 95 || y < 25) 3
            else if (q.accidental != null) 2
            else {
                // Porte içi ve hemen üstü/altı + orta Do başlangıç; diğer ek çizgiler orta
                val middleC = (q.clef == Clef.treble && y == 90) || (q.clef == Clef.bass && y == 30)
                if ((y in 35..85) || middleC) 1 else 2
            }
        }
        QuestionCategory.rhythm -> if (q.id in rhythmL1) 1 else if (q.id in rhythmL3) 3 else 2
        QuestionCategory.musicalTerms -> if (q.id in termsL1) 1 else if (q.id in termsL3) 3 else 2
        QuestionCategory.writing -> if (q.id >= 1801) 2 else 1
        QuestionCategory.ear -> 1
    }
}
