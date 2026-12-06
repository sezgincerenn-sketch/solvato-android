// Rastgelelik: web'deki Math.random yerine dışarıdan verilen kaynak, oyunlar için tohumlu üreteç (games.ts `rng`).
// Aynı tohum React'ta, iOS'ta ve burada aynı sayı dizisini verir; meydan okuma kodları sürümler arasında bu sayede çalışır.
// iOS karşılığı Logic/Random.swift.
package com.solvato.core

import kotlin.math.floor

/** 0 ≤ x < 1 arası sayı veren kaynak (web'de Math.random) */
typealias RandomSource = () -> Double

/** mulberry32: web `rng(seed)` ile bit bit aynı */
fun seededRandom(seed: UInt): RandomSource {
    var a = seed
    return {
        a += 0x6D2B79F5u
        var t = a
        t = (t xor (t shr 15)) * (t or 1u)
        t = t xor (t + ((t xor (t shr 7)) * (t or 61u)))
        (t xor (t shr 14)).toDouble() / 4294967296.0
    }
}

/** Sistem rastgeleliği (uygulamada normal turlar için) */
fun systemRandom(): Double = kotlin.random.Random.nextDouble()

/** Fisher–Yates; web `shuffleArray` / `shuffleWith` ile aynı sırada aynı sayıları tüketir */
fun <T> shuffled(arr: List<T>, r: RandomSource): List<T> {
    val a = arr.toMutableList()
    var i = a.size - 1
    while (i > 0) {
        val j = floor(r() * (i + 1)).toInt()
        val tmp = a[i]; a[i] = a[j]; a[j] = tmp
        i -= 1
    }
    return a
}

/** Kararlı sıralama (JS Array.prototype.sort gibi): eşit öğeler yerini korur */
fun <T> stableSorted(arr: List<T>, less: (T, T) -> Boolean): List<T> =
    arr.sortedWith { a, b -> if (less(a, b)) -1 else if (less(b, a)) 1 else 0 } // Kotlin sıralaması kararlı
