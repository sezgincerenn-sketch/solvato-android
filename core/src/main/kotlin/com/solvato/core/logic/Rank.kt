// Ünvan (XP basamakları) ve tur yıldızları. iOS karşılığı Logic/Rank.swift (web src/utils/level.ts, stars.ts).
// "Seviye" yalnızca Başlangıç / Orta / İleri; XP basamakları "ünvan".
package com.solvato.core

import kotlin.math.floor

data class RankInfo(
    /** 1'den başlayan sıra */
    var rank: Int,
    var label: String,
    var nextLabel: String?,
    var nextAt: Int?,
    var toNext: Int,
    var pct: Int,
)

object Ranks {
    val all: List<Pair<Int, String>> = listOf(
        0 to "Yeni Başlayan", 100 to "Meraklı", 300 to "Nota Avcısı", 600 to "Çırak", 1000 to "Porte Gezgini",
        1500 to "Ritim Tutan", 2200 to "Kulağı Açık", 3000 to "Kendinden Emin", 4000 to "Hızlı Okuyucu",
        5500 to "Deşifreci", 7500 to "Solist", 10000 to "Maestro Adayı", 13000 to "Maestro", 17000 to "Virtüöz",
        22000 to "Efsane",
    )

    fun from(xp: Int): RankInfo {
        var i = 0
        for (k in all.indices) if (xp >= all[k].first) i = k
        val cur = all[i]
        val next = if (i + 1 < all.size) all[i + 1] else null
        return RankInfo(
            rank = i + 1,
            label = cur.second,
            nextLabel = next?.second,
            nextAt = next?.first,
            toNext = next?.let { it.first - xp } ?: 0,
            pct = next?.let { jsRound((xp - cur.first).toDouble() / (it.first - cur.first) * 100) } ?: 100,
        )
    }
}

object Stars {
    val steps: List<Double> = listOf(0.5, 0.7, 0.9)

    /** %90+ → 3 · %70+ → 2 · %50+ → 1 · altı → 0 */
    fun forRound(correct: Int, total: Int): Int {
        if (total <= 0) return 0
        val r = correct.toDouble() / total
        return steps.count { r >= it - 1e-9 }
    }

    /** Bir sonraki yıldız için gereken doğruluk; 3 yıldızda null */
    fun nextHint(stars: Int): String? =
        if (stars >= 3) null else "${stars + 1}. yıldız için %${jsRound(steps[stars] * 100)} doğru yap"
}

/** JS Math.round: .5 yukarı (negatiflerde de sıfıra değil +∞'a doğru) */
fun jsRound(x: Double): Int = floor(x + 0.5).toInt()
