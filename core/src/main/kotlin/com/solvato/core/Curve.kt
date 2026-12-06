// Kübik Bezier eğrisi (CSS cubic-bezier) ve değeri: zamanın oranı (0–1) → ilerleme. Animasyonları web'deki eğriyle
// birebir oynatmak için (açılış, kutlama, tanıtım). iOS karşılığı Tokens.swift `Curve` ve Curve+Value.swift.
package com.solvato.core

import kotlin.math.abs

data class Curve(val x1: Double, val y1: Double, val x2: Double, val y2: Double) {
    /** t (0–1) anındaki ilerleme; aşan eğrilerde (yay) 1'i geçebilir */
    fun value(at: Double): Double {
        val t = at
        if (t <= 0) return 0.0
        if (t >= 1) return 1.0
        fun bez(a: Double, b: Double, s: Double): Double {
            val u = 1 - s
            return 3 * u * u * s * a + 3 * u * s * s * b + s * s * s
        }
        fun dbez(a: Double, b: Double, s: Double): Double {
            val u = 1 - s
            return 3 * u * u * a + 6 * u * s * (b - a) + 3 * s * s * (1 - b)
        }
        // x(s) = t çözümü: Newton, gerekirse ikiye bölme
        var s = t
        for (i in 0 until 8) {
            val d = dbez(x1, x2, s)
            if (abs(d) < 1e-6) break
            s -= (bez(x1, x2, s) - t) / d
        }
        if (s < 0 || s > 1 || abs(bez(x1, x2, s) - t) > 1e-5) {
            var lo = 0.0
            var hi = 1.0
            s = t
            for (i in 0 until 40) {
                if (bez(x1, x2, s) < t) lo = s else hi = s
                s = (lo + hi) / 2
            }
        }
        return bez(y1, y2, s)
    }

    /** Gecikmeli, belli sürede oynayan bir animasyonun o anki ilerlemesi (CSS animation-delay / duration, both) */
    fun progress(time: Double, delay: Double, duration: Double): Double = value((time - delay) / duration)

    /** İlerlemenin ilk kez p'ye ulaştığı zaman oranı (0–1); ör. çevrilen kartta 90°'nin geçildiği an */
    fun time(reaching: Double): Double {
        var lo = 0.0
        var hi = 1.0
        for (i in 0 until 50) {
            val mid = (lo + hi) / 2
            if (value(mid) < reaching) lo = mid else hi = mid
        }
        return hi
    }

    companion object {
        val cssEase = Curve(0.25, 0.1, 0.25, 1.0)
        val easeIn = Curve(0.42, 0.0, 1.0, 1.0)
        val easeOut = Curve(0.0, 0.0, 0.58, 1.0)
        val easeInOut = Curve(0.42, 0.0, 0.58, 1.0)
        val linear = Curve(0.0, 0.0, 1.0, 1.0)
    }
}
