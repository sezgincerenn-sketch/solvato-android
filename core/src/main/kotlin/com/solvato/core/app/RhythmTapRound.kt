// Ritmi Tut turunun akışı (web RhythmTapSession.tsx): her ritimde hazır → [Dinle] → Başla: 4 vuruş sayma → çalma
// (dokunuşlar ölçünün başına göre sn) → değerlendirme. Zaman dışarıdan verilir (uygulamada ses saati), böylece akış
// testlenir. iOS karşılığı App/RhythmTapRound.swift.
package com.solvato.core

import kotlin.math.floor
import kotlin.math.min

class RhythmTapRound private constructor(val level: Int, val bpm: Int, val patterns: List<String>) {
    enum class Phase { ready, listen, countin, play, result }
    enum class Mode { listen, play }

    constructor(level: Int, random: RandomSource) : this(level, RhythmTap.tempo[level] ?: 76, RhythmTap.pickPatterns(level, random))

    var index = 0
        private set
    var phase = Phase.ready
        private set
    var result: TapResult? = null
        private set
    var answers: List<RoundAnswer> = emptyList()
        private set
    /** Sayma ve çalarken yanan vuruş ışığı (1–4) */
    var count: Int? = null
        private set
    /** Çalarken oynatma çizgisi (0–1) */
    var progress: Double? = null
        private set
    /** Her dokunuşta artar (dokunma alanının yanıp sönmesi) */
    var pulse = 0
        private set
    private var mode = Mode.play
    private var t0 = 0.0
    private var m0 = 0.0
    private var taps: List<Double> = emptyList()
    private var tried = false

    fun copy(): RhythmTapRound = RhythmTapRound(level, bpm, patterns).also {
        it.index = index; it.phase = phase; it.result = result; it.answers = answers; it.count = count; it.progress = progress
        it.pulse = pulse; it.mode = mode; it.t0 = t0; it.m0 = m0; it.taps = taps; it.tried = tried
    }

    val beat: Double get() = 60.0 / bpm
    val score: String get() = patterns[index]
    /** Ekrandaki partisyon */
    val notation: String get() = "ts:4/4 $score ||"
    /**
     * En az bir ritim denendi mi (yoksa çıkış sormadan olur). "Tekrar dene" sonucu silse de ritim denenmiş sayılır
     * (tur-ekranlari.md: bir ritim denendiyse onay sorulur)
     */
    val hasAnswers: Boolean get() = answers.isNotEmpty() || result != null || tried
    /** Biten ritim (yarıda çıkış olayı) */
    val answeredCount: Int get() = answers.size
    val busy: Boolean get() = phase == Phase.countin || phase == Phase.play || phase == Phase.listen
    val isLast: Boolean get() = index + 1 >= patterns.size

    data class Click(val at: Double, val accent: Boolean)
    data class Schedule(val clicks: List<Click>, val beats: List<Double>)

    /**
     * Dinle / Başla: `now` ses saati (sn). Sayma `now + 0.15`te başlar; dönen değer: tıkların ve (dinlerken) notaların
     * çalınacağı anlar
     */
    fun start(m: Mode, now: Double): Schedule {
        mode = m
        result = null
        taps = emptyList()
        t0 = now + 0.15
        m0 = t0 + 4 * beat
        phase = Phase.countin
        val clicks = mutableListOf<Click>()
        for (start in listOf(t0, m0)) {
            for (i in 0 until 4) clicks += Click(start + i * beat, i == 0)
        }
        val beats = if (m == Mode.listen) RhythmTap.onsets(score).map { m0 + it * beat } else emptyList()
        return Schedule(clicks, beats)
    }

    /** Ekran karesi: `now` duyulan an (ses saati − gecikme). Bitti mi döner (bitince çizim durur) */
    fun tick(now: Double): Boolean {
        if (!busy) return true
        if (now < m0) {
            count = if (now < t0) null else min(4, floor((now - t0) / beat).toInt() + 1)
            progress = null
        } else {
            count = if (now < m0 + 4 * beat) floor((now - m0) / beat).toInt() + 1 else null
            if (phase == Phase.countin) phase = if (mode == Mode.listen) Phase.listen else Phase.play
            progress = min(1.0, (now - m0) / (4 * beat))
        }
        if (now < m0 + 4 * beat + 0.35) return false
        progress = null
        if (mode == Mode.listen) {
            phase = Phase.ready
        } else {
            result = RhythmTap.grade(score, taps, bpm, level)
            tried = true
            phase = Phase.result
        }
        return true
    }

    /** Dokunuş (`now`: duyulan an). Sayma ve çalma sırasında kaydedilir */
    fun tap(now: Double) {
        if (phase != Phase.play && phase != Phase.countin) return
        pulse += 1
        val t = now - m0
        if (t > -0.3) taps = taps + t
    }

    /** Çıkış onayı açılırken: çalıyorsa deneme durur */
    fun interrupt() {
        if (phase == Phase.result || phase == Phase.ready) return
        count = null
        progress = null
        phase = Phase.ready
    }

    /** Sıradaki / Turu bitir. Tur bittiyse cevaplar döner */
    fun finishPattern(): List<RoundAnswer>? {
        val r = result ?: return null
        val next = answers + RoundAnswer(3000 + index, r.passed, r.meanAbsMs)
        if (isLast) return next
        answers = next
        index += 1
        result = null
        phase = Phase.ready
        return null
    }

    // Yazılar
    val header: String get() = "Ritmi Tut · ${index + 1}/${patterns.size}"
    val title: String
        get() = if (phase == Phase.result) (if (result?.passed == true) "Ritim yerinde!" else "Bir daha deneyelim")
        else "Dört vuruş say, sonra ritmi dokunarak çal"
    val tapLabel: String
        get() = when (phase) {
            // "Buraya": öğrenci notalara basmaya çalışıyordu (Ceren, 2 Aralık)
            Phase.play -> "Buraya dokun"
            Phase.countin -> "Hazır…"
            Phase.listen -> "Dinle…"
            else -> "Başlamak için buraya dokun"
        }

    /** Tur başlamadan alan dokununca turu başlatır (Başla düğmesiyle aynı; kullanici-testi-revize.md madde 7) */
    val tapStarts: Boolean get() = phase == Phase.ready

    data class Summary(val main: String, val pct: String)

    /** "5/6 vuruş yerinde · 1 fazla dokunuş" ve "%72" (renkli kısım) */
    val summary: Summary?
        get() {
            val r = result ?: return null
            val hits = r.notes.count { it.grade != TapGrade.miss }
            return Summary(
                "$hits/${r.notes.size} vuruş yerinde" + (if (r.extra.isEmpty()) "" else " · ${r.extra.size} fazla dokunuş"),
                " · %${jsRound(r.score * 100)}",
            )
        }

    val hint: String?
        get() {
            val r = result ?: return null
            return r.biasHint ?: if (r.passed) "Güzel zamanlama." else "Mor çizgiler dokunman gereken anlar; noktalar senin dokunuşların."
        }

    /** Üstteki bölümler: geçildi (yeşil) / geçilmedi (amber) / şimdiki / sırada */
    enum class Segment { passed, failed, current, upcoming }
    val segments: List<Segment>
        get() = patterns.indices.map { i ->
            if (i < index) (if (answers[i].correct) Segment.passed else Segment.failed) else if (i == index) Segment.current else Segment.upcoming
        }
}
