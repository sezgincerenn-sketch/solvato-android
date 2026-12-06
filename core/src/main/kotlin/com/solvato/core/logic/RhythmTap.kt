// Ritmi Tut: 4/4'lük tek ölçülük ritimler, ritim metninin ayrıştırılması ve dokunuşların puanlanması.
// iOS karşılığı Logic/RhythmTap.swift. Puan kuralı: tam 1, yakın 0,6, ıska 0, fazla dokunuş −0,2; %70 ve üstü geçti.
package com.solvato.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class TapGrade { perfect, good, miss;
    val rawValue: String get() = name
}

data class TapResult(
    val notes: List<Note>,
    /** Hiçbir notaya denk gelmeyen dokunuşlar (vuruş cinsinden) */
    val extra: List<Double>,
    /** 0–1 */
    val score: Double,
    /** Ortalama mutlak sapma (ms) */
    val meanAbsMs: Int,
    /** Ortalama işaretli sapma (ms): + geride kalıyor, − acele ediyor */
    val biasMs: Int,
) {
    data class Note(
        /** Notanın vuruşu */
        val beat: Double,
        /** Zamanlama farkı (ms, + geç); ıskada null */
        val deltaMs: Int?,
        val grade: TapGrade,
    )

    val passed: Boolean get() = score >= RhythmTap.pass

    /** Sapma belirginse yön söylenir (geçtiyse de: "Güzel; biraz erken…") */
    val biasHint: String?
        get() {
            val hits = notes.count { it.grade != TapGrade.miss }
            if (hits < 2 || abs(biasMs) <= 45) return null
            val text = if (biasMs < 0) "biraz erken dokunuyorsun, metronomu dinle." else "biraz geç dokunuyorsun, vuruşla birlikte dokun."
            return if (passed) "Güzel; $text" else "B" + text.drop(1)
        }
}

data class RhythmEvent(
    /** Başlangıç (vuruş) */
    val at: Double,
    val rest: Boolean,
    val dur: Double,
)

object RhythmTap {
    /** Seviyeye göre ritimler (Notation dilinde); toplam süre her zaman 4 vuruş */
    val patterns: Map<Int, List<String>> = mapOf(
        1 to listOf(
            "q q ee q", "h ee q", "q ee q q", "ee ee q q", "q qr ee q", "q q h", "q h q", "ee q h", "qr q ee q",
            "ee ee ee q",
        ),
        2 to listOf(
            "ssss q q q", "q ess q q", "sse q h", "ess sse q q", "q. e q q", "h. ee", "ssss ee q q", "q sse ess q",
            "ee ssss q q", "q. e ess q",
        ),
        3 to listOf(
            "e.s e.s q q", "q e.s ssss q", "e.s ess sse q", "ses q ses q", "e q e e.s q", "er e ess e.s q",
            "q. e e.s ssss", "ssss e.s sse ess", "e.s q. e q", "sse er e e.s q",
        ),
    )
    /** Tempo (dörtlük / dakika); onaltılıklı seviyeler biraz daha yavaş */
    val tempo = mapOf(1 to 76, 2 to 66, 3 to 72)
    /** Turdaki ritim sayısı */
    const val roundLength = 6
    const val pass = 0.7

    internal val base: Map<Char, Double> = mapOf('w' to 4.0, 'h' to 2.0, 'q' to 1.0, 'e' to 0.5, 's' to 0.25)

    /** Bağlı grup (ee, ssss, ess, sse, e.s, ses): 2–4 parça, her biri e/s ve isteğe bağlı nokta */
    internal fun group(tok: String): List<Double>? {
        val out = mutableListOf<Double>()
        var i = 0
        while (i < tok.length) {
            val c = tok[i]
            if (c != 'e' && c != 's') return null
            i += 1
            var dur = base[c]!!
            if (i < tok.length && tok[i] == '.') {
                dur *= 1.5
                i += 1
            }
            out.add(dur)
        }
        return if (out.size in 2..4) out else null
    }

    /** Ritim metni → her nota/sus için başlangıç, sus mu, süre (bilinmeyen parça atlanır) */
    fun parse(score: String): List<RhythmEvent> {
        val out = mutableListOf<RhythmEvent>()
        var t = 0.0
        for (tok in score.split(' ', '\t', '\n').filter { it.isNotEmpty() }) {
            val durs = group(tok)
            if (durs != null) {
                for (d in durs) {
                    out.add(RhythmEvent(t, false, d))
                    t += d
                }
                continue
            }
            val b = base[tok[0]] ?: continue
            var i = 1
            val rest = i < tok.length && tok[i] == 'r'
            if (rest) i += 1
            val dotted = i < tok.length && tok[i] == '.'
            if (dotted) i += 1
            if (i != tok.length) continue
            val dur = b * (if (dotted) 1.5 else 1.0)
            out.add(RhythmEvent(t, rest, dur))
            t += dur
        }
        return out
    }

    /** Dokunulması gereken anlar (vuruş) */
    fun onsets(score: String): List<Double> = parse(score).filter { !it.rest }.map { it.at }

    /**
     * Dokunuşları notalarla eşleştirir; taps ölçü başından saniye. Pencereler: tam ±110/±90 ms, yakın ±200/±180 ms
     * (Başlangıç / diğer), en kısa nota aralığının yarısını geçmez.
     */
    fun grade(score: String, taps: List<Double>, bpm: Int, level: Int): TapResult {
        val beatSec = 60.0 / bpm
        val beats = onsets(score)
        var minGap = Double.POSITIVE_INFINITY
        for (i in 1 until beats.size) minGap = min(minGap, (beats[i] - beats[i - 1]) * beatSec)
        val good = min(if (level == 1) 0.2 else 0.18, minGap * 0.5)
        val perfect = min(if (level == 1) 0.11 else 0.09, good * 0.6)
        val free = taps.sorted()
        val used = mutableSetOf<Int>()
        val notes = beats.map { beat ->
            val target = beat * beatSec
            var best = -1
            var bestD = Double.POSITIVE_INFINITY
            for ((i, t) in free.withIndex()) {
                if (i in used) continue
                val d = abs(t - target)
                if (d < bestD) {
                    bestD = d
                    best = i
                }
            }
            if (best < 0 || bestD > good) return@map TapResult.Note(beat, null, TapGrade.miss)
            used.add(best)
            TapResult.Note(beat, jsRound((free[best] - target) * 1000), if (bestD <= perfect) TapGrade.perfect else TapGrade.good)
        }
        val extra = free.withIndex().filter { it.index !in used }.map { it.value / beatSec }
        val sum = notes.sumOf { if (it.grade == TapGrade.perfect) 1.0 else if (it.grade == TapGrade.good) 0.6 else 0.0 }
        val raw = sum / notes.size - 0.2 * extra.size
        val deltas = notes.filter { it.grade != TapGrade.miss }.map { it.deltaMs ?: 0 }
        val n = deltas.size.toDouble()
        return TapResult(
            notes, extra, max(0.0, min(1.0, raw)),
            if (deltas.isEmpty()) 0 else jsRound(deltas.sumOf { abs(it) }.toDouble() / n),
            if (deltas.isEmpty()) 0 else jsRound(deltas.sum().toDouble() / n),
        )
    }

    /** Turdaki ritimler: Başlangıç'ta 6'sı kendi seviyesinden; Orta/İleri'de 4 kendi + 2 alt seviyeden */
    fun pickPatterns(level: Int, random: RandomSource = ::systemRandom): List<String> {
        val own = patterns[level] ?: emptyList()
        val lower = if (level > 1) patterns[level - 1] ?: emptyList() else emptyList()
        val nOwn = if (level == 1) roundLength else roundLength - 2
        val a = shuffled(own, random).take(nOwn)
        val b = shuffled(lower, random).take(roundLength - nOwn)
        return shuffled(a + b, random)
    }
}
