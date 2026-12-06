// Öğretmen kodu (6 karakter, K7M-2QX) ve meydan okuma kodu (8 karakter, ABCD-EFGH). Sunucu yok: ayarlar ve oyun
// bilgisi kodun içinde. iOS karşılığı Logic/Codes.swift; iOS, React ve Android birbirinin kodunu okur. Dışarıdan gelen
// her kod doğrulanır (uzunluk, harf, kontrol, işaret, alan sınırları).
package com.solvato.core

import kotlin.math.min

/** 0/O ve 1/I karışmasın diye 32 harflik alfabe */
internal val codeAlphabet = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ".toList()

private fun Char.isAsciiLetterOrDigit() = this in '0'..'9' || this in 'A'..'Z' || this in 'a'..'z'

/** Girişi düzeltir: büyük harf, harf/rakam dışını at, O→0, I→1 */
internal fun normalizeCode(code: String): List<Char> =
    code.uppercase().filter { it in '0'..'9' || it in 'A'..'Z' }.map { if (it == 'O') '0' else if (it == 'I') '1' else it }

/**
 * Kod kutusunda yazılırken (R31): büyük harf, harf/rakam dışı atılır, en çok `length` karakter; `split` karakterden sonra
 * tire kendiliğinden eklenir ("k7m2" → "K7M-2"). Sondaki tire eklenmez, silerken takılmasın.
 */
fun formatCodeInput(input: String, length: Int, split: Int): String {
    val chars = input.uppercase().filter { it.isAsciiLetterOrDigit() }.take(length)
    if (chars.length <= split) return chars
    return chars.substring(0, split) + "-" + chars.substring(split)
}

/**
 * Yapıştırılan metinden kod (R30): mesajın tamamı yapıştırılsa da kod uzunluğundaki ilk sözcük bulunur; yoksa metnin
 * başı kullanılır
 */
fun codeFromPaste(text: String, length: Int, split: Int): String {
    val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val hit = words.firstOrNull { w -> w.all { it == '-' || it.isAsciiLetterOrDigit() } && w.count { it != '-' } == length }
    return formatCodeInput(hit ?: text, length, split)
}

internal fun readCode(s: List<Char>, length: Int): Long? {
    if (s.size != length) return null
    var n = 0L
    for (ch in s) {
        val v = codeAlphabet.indexOf(ch)
        if (v < 0) return null
        n = n * 32 + v
    }
    return n
}

internal fun writeCode(value: Long, length: Int, split: Int): String {
    var n = value
    val out = ArrayDeque<Char>()
    repeat(length) {
        out.addFirst(codeAlphabet[(n % 32).toInt()])
        n /= 32
    }
    val s = out.joinToString("")
    return s.substring(0, split) + "-" + s.substring(split)
}

// Öğretmen kodu
data class TeacherSetup(
    val notes: List<String>,
    val clef: ClefChoice,
    val level: Int,
    val dailyGoal: Int,
    val keyLabels: Boolean,
    /** Boş = tüm konular */
    val topics: List<String>,
)

object TeacherCode {
    internal const val mark = 0b1011
    internal val clefs = listOf(ClefChoice.treble, ClefChoice.bass, ClefChoice.both)
    val goals = listOf(10, 20, 30, 50)
    const val minNotes = 3
    /** Öğretmenin seçebildiği konular, koddaki bit sırasıyla (sıra değişmez!) */
    val topics: List<Pair<String, String>> = listOf(
        "treble" to "Sol anahtarı", "bass" to "Fa anahtarı", "rhythm" to "Ritim", "terms" to "Müzik terimleri",
        "writing" to "Nota yazımı", "ear" to "Kulak", "chords" to "Akorlar",
    )
    fun allTopics(t: List<String>): Boolean = t.isEmpty() || t.size >= topics.size

    // 25 bitlik gövde karıştırılır: tek sayıyla çarpım + xorshift (ikisi de geri alınabilir)
    internal const val mod = 1L shl 25
    internal const val mul = 30_647_735L
    internal const val mulInv = 4_016_135L
    internal const val add = 0x0ABCDEL
    internal fun scramble(v: Long): Long {
        val x = (v * mul + add) % mod
        return x xor (x shr 12)
    }
    internal fun unscramble(y: Long): Long {
        val x = y xor (y shr 12) xor (y shr 24)
        return (((x - add + mod) % mod) * mulInv) % mod
    }
    internal fun checksum(v: Long): Long {
        var s = 13L
        var x = v
        while (x > 0) {
            s = (s * 29 + x % 32) % 32
            x /= 32
        }
        return s
    }

    fun encode(t: TeacherSetup): String {
        val notesMask = allNotes.withIndex().fold(0L) { m, e -> if (e.value in t.notes) m or (1L shl e.index) else m }
        var n = mark.toLong()
        n = n * 128 + notesMask
        n = n * 4 + clefs.indexOf(t.clef).coerceAtLeast(0)
        n = n * 4 + (t.level - 1)
        n = n * 4 + goals.indexOf(t.dailyGoal).coerceAtLeast(0)
        n = n * 2 + (if (t.keyLabels) 1 else 0)
        val topicsMask = if (allTopics(t.topics)) 0L
        else topics.withIndex().fold(0L) { m, e -> if (e.value.first in t.topics) m or (1L shl e.index) else m }
        n = n * 128 + topicsMask
        n = scramble(n)
        n = n * 32 + checksum(n)
        return writeCode(n, 6, 3)
    }

    fun decode(code: String): TeacherSetup? {
        var n = readCode(normalizeCode(code), 6) ?: return null
        val ck = n % 32
        n /= 32
        if (checksum(n) != ck) return null
        n = unscramble(n)
        val topicsMask = n % 128
        n /= 128
        val keyLabels = n % 2 == 1L
        n /= 2
        val goal = (n % 4).toInt()
        n /= 4
        val level = (n % 4 + 1).toInt()
        n /= 4
        val clef = (n % 4).toInt()
        n /= 4
        val notesMask = n % 128
        val m = n / 128
        val notes = allNotes.filterIndexed { i, _ -> notesMask and (1L shl i) != 0L }
        if (m != mark.toLong() || level > 3 || clef > 2 || notes.size < minNotes) return null
        val t = if (topicsMask == 0L) emptyList() else topics.filterIndexed { i, _ -> topicsMask and (1L shl i) != 0L }.map { it.first }
        return TeacherSetup(notes, clefs[clef], level, goals[goal], keyLabels, t)
    }

    /** Kodun içeriği okunur satırlar (öğrenciye gösterilir, paylaşım metnine girer) */
    fun describe(t: TeacherSetup): List<String> {
        val clefLabel = mapOf(ClefChoice.treble to "Sol anahtarı", ClefChoice.bass to "Fa anahtarı", ClefChoice.both to "Sol ve fa anahtarı")
        return listOf(
            if (allTopics(t.topics)) "Tüm konular"
            else "Konular: " + topics.filter { it.first in t.topics }.joinToString(", ") { it.second },
            clefLabel[t.clef]!!,
            "${QuestionLevel.label(t.level)} seviye",
            if (t.notes.size >= allNotes.size) "Tüm notalar" else "Notalar: " + t.notes.joinToString(" "),
            "Günde ${t.dailyGoal} soru",
            if (t.keyLabels) "Tuşlarda nota adları görünür" else "Tuşlarda nota adları gizli",
        )
    }

    /** Paylaşım mesajı: kod en üstte, tek başına (R30); öğretmen kodu Profil'de (gezinme.md) */
    fun shareText(code: String, t: TeacherSetup): String =
        (listOf(code, "", "🎹 Solfado · Öğretmen kodu", "") + describe(t).map { "• $it" } +
            listOf("", "Solfado'da Profil › Öğretmen kodu bölümüne bu kodu yapıştır.")).joinToString("\n")
}

// Meydan okuma kodu
data class Challenge(val category: GameCategory, val level: Int, val seed: Int, val correct: Int, val sec: Int)

object ChallengeCode {
    internal fun checksum(v: Long): Long {
        var s = 7L
        var x = v
        while (x > 0) {
            s = (s * 31 + x % 32) % 32
            x /= 32
        }
        return s
    }

    /** 40 bit: kategori 3 · seviye 2 · tohum 16 · doğru 4 · süre(sn) 10 · kontrol 5 */
    fun encode(c: Challenge): String {
        var n = GameCategory.entries.indexOf(c.category).toLong()
        n = n * 4 + (c.level - 1)
        n = n * 65536 + (c.seed and 0xFFFF)
        n = n * 16 + min(15, c.correct)
        n = n * 1024 + min(1023, c.sec)
        n = n * 32 + checksum(n)
        return writeCode(n, 8, 4)
    }

    fun decode(code: String): Challenge? {
        var n = readCode(normalizeCode(code), 8) ?: return null
        val ck = n % 32
        n /= 32
        if (checksum(n) != ck) return null
        val sec = (n % 1024).toInt()
        n /= 1024
        val correct = (n % 16).toInt()
        n /= 16
        val seed = (n % 65536).toInt()
        n /= 65536
        val level = (n % 4 + 1).toInt()
        val ci = (n / 4).toInt()
        if (ci >= GameCategory.entries.size || level > 3 || correct > Games.length) return null
        return Challenge(GameCategory.entries[ci], level, seed, correct, sec)
    }
}
