// "Kelimelerle ritim" dersinin akışı: satıra dokununca dinleme (kalıp hemen, tıklarla dört kez; sayma yok, Ceren 27 Aralık);
// "Birlikte vur" ile aynı sayma ve dokunma, sonuçta "8/12 vuruş yerinde" (Ritmi Tut kuralı, RhythmTap.grade).
// Ders ekranıdır: XP, yıldız, günlük hedef ve istatistik vermez (cevap üretmez). iOS karşılığı App/CityRhythmSession.swift.
package com.solvato.core

import kotlin.math.floor
import kotlin.math.min

class CityRhythmSession {
    enum class Phase { idle, countin, playing, result }
    enum class Mode { listen, tap }

    val bpm = CityRhythm.bpm
    /** Seçili satır (dinlenen ya da birlikte vurulan şehir) */
    var selected = 0
        private set
    var phase = Phase.idle
        private set
    var mode = Mode.listen
        private set
    var result: TapResult? = null
        private set
    /** Sayma ve çalarken yanan vuruş (1–4) */
    var count: Int? = null
        private set
    /** Çalan hece (seçili kalıpta); dairenin aynı dilimi yanar */
    var activeNote: Int? = null
        private set
    /** Her dokunuşta artar (dokunma alanının yanıp sönmesi) */
    var pulse = 0
        private set
    private var t0 = 0.0
    private var m0 = 0.0
    private var taps: List<Double> = emptyList()

    /** Compose durumu için kopya (iOS'ta değer türü) */
    fun copy(): CityRhythmSession = CityRhythmSession().also {
        it.selected = selected; it.phase = phase; it.mode = mode; it.result = result; it.count = count
        it.activeNote = activeNote; it.pulse = pulse; it.t0 = t0; it.m0 = m0; it.taps = taps
    }

    val beat: Double get() = 60.0 / bpm
    val pattern: CityPattern get() = CityRhythm.patterns[selected]
    val score: String get() = CityRhythm.score(pattern)
    val busy: Boolean get() = phase == Phase.countin || phase == Phase.playing
    /** "Birlikte vur" açık mı (dokunma alanı ya da sonucu görünür) */
    val tapping: Boolean get() = mode == Mode.tap && phase != Phase.idle

    /**
     * Satıra dokunma (dinle) ya da "Birlikte vur"/"Tekrar". `now` ses saati (sn); ses `now + 0.15`te başlar; önce sayma
     * yalnız "Birlikte vur"da (dinlerken kalıp hemen çalar; Ceren, 27 Aralık).
     * Dönen değer: tıkların ve (dinlerken) kalıbın notalarının çalınacağı anlar
     */
    fun start(m: Mode, index: Int? = null, now: Double): RhythmTapRound.Schedule {
        if (index != null && index in CityRhythm.patterns.indices) selected = index
        mode = m
        result = null
        taps = emptyList()
        activeNote = null
        count = null
        t0 = now + 0.15
        // Dinlerken sayma ölçüsü yok: kalıp dokunur dokunmaz başlar. "Birlikte vur"da bir ölçü sayılır
        m0 = if (m == Mode.listen) t0 else t0 + 4 * beat
        phase = if (m == Mode.listen) Phase.playing else Phase.countin
        val clicks = mutableListOf<RhythmTapRound.Click>()
        for (start in if (m == Mode.listen) listOf(m0) else listOf(t0, m0)) {
            for (i in 0 until 4) clicks += RhythmTapRound.Click(start + i * beat, i == 0)
        }
        val beats = if (m == Mode.listen) RhythmTap.onsets(score).map { m0 + it * beat } else emptyList()
        return RhythmTapRound.Schedule(clicks, beats)
    }

    /** Ekran karesi: `now` duyulan an (ses saati − gecikme). Bitti mi döner */
    fun tick(now: Double): Boolean {
        if (!busy) return true
        val end = m0 + 4 * beat
        if (now < m0) {
            count = if (now < t0) null else min(4, floor((now - t0) / beat).toInt() + 1)
            activeNote = null
        } else if (now < end) {
            if (phase == Phase.countin) phase = Phase.playing
            val b = (now - m0) / beat
            count = floor(b).toInt() + 1
            val inBeat = b - floor(b)
            activeNote = pattern.starts.indexOfLast { it <= inBeat + 1e-9 }.takeIf { it >= 0 }
        } else {
            count = null
            activeNote = null
        }
        if (now < end + 0.35) return false
        if (mode == Mode.listen) {
            phase = Phase.idle
        } else {
            result = RhythmTap.grade(score, taps, bpm, 1)
            phase = Phase.result
        }
        return true
    }

    /** Dokunuş (`now`: duyulan an); yalnız "Birlikte vur" sayma ve çalma sırasında */
    fun tap(now: Double) {
        if (mode != Mode.tap || !busy) return
        pulse += 1
        val t = now - m0
        if (t > -0.3) taps = taps + t
    }

    /** Dersten çıkınca ya da "Bitti": çalma durur, dokunma alanı kapanır */
    fun stop() {
        phase = Phase.idle
        mode = Mode.listen
        result = null
        count = null
        activeNote = null
    }

    // Yazılar
    val tapLabel: String
        get() = when (phase) {
            Phase.countin -> "Hazır…"
            Phase.playing -> "Buraya dokun"
            else -> ""
        }

    /** "8/12 vuruş yerinde" */
    val summary: String?
        get() {
            val r = result ?: return null
            val hits = r.notes.count { it.grade != TapGrade.miss }
            return "$hits/${r.notes.size} vuruş yerinde"
        }

    companion object {
        /** Ses kapalıyken düğmelerin üstündeki uyarı (Ritmi Tut'taki gibi) */
        const val soundOff = "Bu ders metronomla çalışır; ses kapalı."
        const val tapButton = "Birlikte vur"
        const val again = "Tekrar"
        const val done = "Bitti"
    }
}
