// Öğretmen kodu (7 karakter, K7M-2QXA; eski 6 karakterli K7M-2QX de okunur) ve meydan okuma kodu (8 karakter,
// ABCD-EFGH). Sunucu yok: ayarlar ve oyun bilgisi kodun içinde. iOS karşılığı Logic/Codes.swift; iOS, React ve Android birbirinin kodunu okur. Dışarıdan gelen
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
fun codeFromPaste(text: String, length: Int, split: Int): String = codeFromPaste(text, listOf(length), split)

/** Birden çok kod uzunluğu (öğretmen kodu 7 ve eski 6): uzunluklardan birine uyan ilk sözcük; en çok en uzunu kadar */
fun codeFromPaste(text: String, lengths: List<Int>, split: Int): String {
    val words = text.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val hit = words.firstOrNull { w -> w.all { it == '-' || it.isAsciiLetterOrDigit() } && w.count { it != '-' } in lengths }
    return formatCodeInput(hit ?: text, lengths.maxOrNull() ?: 0, split)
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
    /** Sol anahtarı notaları */
    val notes: List<String>,
    val clef: ClefChoice,
    val level: Int,
    val dailyGoal: Int,
    val keyLabels: Boolean,
    /** Boş = tüm konular */
    val topics: List<String>,
    /** Fa anahtarı notaları (ogretmen-kodu-2.md); verilmezse ve 6 haneli eski kodda sol listesiyle aynı */
    val notesBass: List<String> = notes,
) {
    /** Öğretmen ekranında görünen nota listeleri: anahtar seçimine göre sol, fa ya da ikisi */
    val showsTrebleNotes: Boolean get() = clef != ClefChoice.bass
    val showsBassNotes: Boolean get() = clef != ClefChoice.treble
}

/**
 * Öğretmen kodu. Yeni kod 7 karakter (K7M-2QXA), eski 6 karakterli kodlar (K7M-2QX) da okunur; uzunluk hangisi olduğunu
 * söyler.
 *
 * 7 karakter = 35 bit, yüksek bitten alçağa:
 *   işaret 2 (0b10) · sol notaları 7 · fa notaları 7 · anahtar 2 · seviye 2 · hedef 2 · harf etiketi 1 · konular 7
 *   = 30 bitlik gövde, karıştırılır (`scramble30`) · sağlama 5.
 * 6 karakter = 30 bit (eski biçim): işaret 4 (0b1011) · notalar 7 · anahtar 2 · seviye 2 · hedef 2 · harf etiketi 1 ·
 *   konular 7 = 25 bitlik gövde, karıştırılır (`scramble`) · sağlama 5. Notalar iki anahtara da yazılır.
 * Nota maskesinde bit i = allNotes[i]; konu maskesinde bit i = topics[i], 0 = tüm konular.
 */
object TeacherCode {
    internal const val mark = 0b1011
    internal const val mark7 = 0b10
    internal val clefs = listOf(ClefChoice.treble, ClefChoice.bass, ClefChoice.both)
    val goals = listOf(10, 20, 30, 50)
    const val minNotes = 3
    /** Yeni kodun uzunluğu; eski kod bir eksik */
    const val length = 7
    const val legacyLength = 6
    /** Öğretmenin seçebildiği konular, koddaki bit sırasıyla (sıra değişmez!) */
    val topics: List<Pair<String, String>> = listOf(
        "treble" to "Sol anahtarı", "bass" to "Fa anahtarı", "rhythm" to "Ritim", "terms" to "Müzik terimleri",
        "writing" to "Nota yazımı", "ear" to "Kulak", "chords" to "Akorlar",
    )
    fun allTopics(t: List<String>): Boolean = t.isEmpty() || t.size >= topics.size

    // Eski kod: 25 bitlik gövde karıştırılır: tek sayıyla çarpım + xorshift (ikisi de geri alınabilir)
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

    // Yeni kod: 30 bitlik gövde, aynı yöntem (çarpım mod 2^30 + xorshift 15)
    internal const val mod30 = 1L shl 30
    internal const val mul30 = 748_582_069L
    internal const val mulInv30 = 376_560_029L
    internal const val add30 = 0x1A2B3C4L
    internal fun scramble30(v: Long): Long {
        val x = (v * mul30 + add30) % mod30
        return x xor (x shr 15)
    }
    internal fun unscramble30(y: Long): Long {
        val x = y xor (y shr 15)
        return (((x - add30 + mod30) % mod30) * mulInv30) % mod30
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

    private fun noteMask(notes: List<String>): Long =
        allNotes.withIndex().fold(0L) { m, e -> if (e.value in notes) m or (1L shl e.index) else m }
    private fun notes(mask: Long): List<String> = allNotes.filterIndexed { i, _ -> mask and (1L shl i) != 0L }
    private fun topicMask(t: List<String>): Long =
        if (allTopics(t)) 0L else topics.withIndex().fold(0L) { m, e -> if (e.value.first in t) m or (1L shl e.index) else m }
    private fun topicList(mask: Long): List<String> =
        if (mask == 0L) emptyList() else topics.filterIndexed { i, _ -> mask and (1L shl i) != 0L }.map { it.first }

    /** Her zaman 7 karakterli yeni kod */
    fun encode(t: TeacherSetup): String {
        var n = mark7.toLong()
        n = n * 128 + noteMask(t.notes)
        n = n * 128 + noteMask(t.notesBass)
        n = n * 4 + clefs.indexOf(t.clef).coerceAtLeast(0)
        n = n * 4 + (t.level - 1)
        n = n * 4 + goals.indexOf(t.dailyGoal).coerceAtLeast(0)
        n = n * 2 + (if (t.keyLabels) 1 else 0)
        n = n * 128 + topicMask(t.topics)
        n = scramble30(n)
        n = n * 32 + checksum(n)
        return writeCode(n, length, 3)
    }

    /** 6 haneli eski biçim (yalnız testler ve eski kodları üretmek için) */
    internal fun encodeLegacy(t: TeacherSetup): String {
        var n = mark.toLong()
        n = n * 128 + noteMask(t.notes)
        n = n * 4 + clefs.indexOf(t.clef).coerceAtLeast(0)
        n = n * 4 + (t.level - 1)
        n = n * 4 + goals.indexOf(t.dailyGoal).coerceAtLeast(0)
        n = n * 2 + (if (t.keyLabels) 1 else 0)
        n = n * 128 + topicMask(t.topics)
        n = scramble(n)
        n = n * 32 + checksum(n)
        return writeCode(n, legacyLength, 3)
    }

    /** 6 ya da 7 karakterli kodu çözer; bozuksa null */
    fun decode(code: String): TeacherSetup? {
        val chars = normalizeCode(code)
        val isNew = chars.size == length
        var n = readCode(chars, if (isNew) length else legacyLength) ?: return null
        val ck = n % 32
        n /= 32
        if (checksum(n) != ck) return null
        n = if (isNew) unscramble30(n) else unscramble(n)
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
        var bass: List<String>? = null
        if (isNew) {
            bass = notes(n % 128)
            n /= 128
        }
        val treble = notes(n % 128)
        val m = n / 128
        if (m != (if (isNew) mark7 else mark).toLong() || level > 3 || clef > 2 || treble.size < minNotes ||
            (bass?.size ?: minNotes) < minNotes
        ) return null
        return TeacherSetup(treble, clefs[clef], level, goals[goal], keyLabels, topicList(topicsMask), bass ?: treble)
    }

    private fun notesText(n: List<String>) = if (n.size >= allNotes.size) "Tüm notalar" else n.joinToString(" ")

    /** Nota satırları: iki anahtar seçili ve listeler farklıysa iki satır, yoksa görünen anahtarın listesi tek satır */
    private fun noteLines(t: TeacherSetup): List<String> {
        if (t.clef == ClefChoice.both && t.notes != t.notesBass) {
            return listOf("Sol anahtarı: " + notesText(t.notes), "Fa anahtarı: " + notesText(t.notesBass))
        }
        val n = if (t.clef == ClefChoice.bass) t.notesBass else t.notes
        return listOf(if (n.size >= allNotes.size) "Tüm notalar" else "Notalar: " + n.joinToString(" "))
    }

    /** Kodun içeriği okunur satırlar (öğrenciye gösterilir, paylaşım metnine girer) */
    fun describe(t: TeacherSetup): List<String> {
        val clefLabel = mapOf(ClefChoice.treble to "Sol anahtarı", ClefChoice.bass to "Fa anahtarı", ClefChoice.both to "Sol ve fa anahtarı")
        return listOf(
            if (allTopics(t.topics)) "Tüm konular"
            else "Konular: " + topics.filter { it.first in t.topics }.joinToString(", ") { it.second },
            clefLabel[t.clef]!!,
            "${QuestionLevel.label(t.level)} seviye",
        ) + noteLines(t) + listOf(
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
