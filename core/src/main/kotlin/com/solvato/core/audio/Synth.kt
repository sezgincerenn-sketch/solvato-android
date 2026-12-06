// Ses sentezi (G-07, web utils/audio.ts): bütün sesler kodla üretilir, dosya yok. Her ses birkaç "ses kaynağı"ndan
// (osilatör + kazanç zarfı) oluşur; değerler web'deki Web Audio düğümleriyle birebir. SynthMixer bunları örnek
// doğruluğunda zamanlar ve toplar; uygulamada AudioTrack bu karıştırıcıdan okur. iOS karşılığı Audio/Synth.swift.
package com.solvato.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/** Osilatör dalga biçimi (Web Audio OscillatorType) */
enum class Wave { sine, triangle, square }

/** Tek ses kaynağı: Web Audio'daki osilatör → kazanç düğümü. Zamanlar sesin başlangıcına göre (sn). */
data class Voice(
    val wave: Wave,
    val freq: Double,
    /** Frekansın üstel olarak indiği değer ve süresi (exponentialRampToValueAtTime); yoksa sabit */
    val freqTo: Double? = null,
    val freqRamp: Double = 0.0,
    /** Başlangıç (sesin çalma anına göre) */
    val start: Double,
    /** Zarf: 0'dan `peak`'e `attack` sürede doğrusal, sonra `end` anında `floor`'a üstel; `stop`'ta susar */
    val peak: Double,
    val attack: Double,
    val floor: Double,
    val end: Double,
    val stop: Double,
) {
    /** Kazanç, sesin başlangıcından `t` sn sonra (Web Audio linearRamp + exponentialRamp formülleri) */
    fun gain(t: Double): Double {
        if (t < 0 || t >= stop) return 0.0
        if (t < attack) return peak * t / attack
        if (t < end) return peak * (floor / peak).pow((t - attack) / (end - attack))
        return floor
    }

    /** Frekans, başlangıçtan `t` sn sonra */
    fun frequency(t: Double): Double {
        val f1 = freqTo
        if (f1 == null || freqRamp <= 0) return freq
        if (t >= freqRamp) return f1
        return freq * (f1 / freq).pow(max(0.0, t) / freqRamp)
    }
}

/** Uygulamanın sesleri (web utils/audio.ts'deki fonksiyonlar, aynı adlarla) */
object Sounds {
    /** Do4 oktavındaki frekanslar (web NOTE_FREQ_C4) */
    val noteFreqC4 = mapOf(
        "Do" to 261.63, "Re" to 293.66, "Mi" to 329.63, "Fa" to 349.23, "Sol" to 392.0, "La" to 440.0, "Si" to 493.88,
        "Do#" to 277.18, "Re#" to 311.13, "Fa#" to 369.99, "Sol#" to 415.3, "La#" to 466.16,
    )

    /** Piyano notası: temel + 4 harmonik, 8 ms atak, 1,8 sn üstel sönüm. Akorda `volume` düşürülür. */
    fun pianoNote(name: String, octave: Int, delay: Double = 0.0, volume: Double = 0.45): List<Voice> {
        val base = noteFreqC4[name] ?: return emptyList()
        val f = base * 2.0.pow(octave - 4)
        val decay = 1.8
        val partials = listOf(1.0 to 1.0, 2.0 to 0.35, 3.0 to 0.12, 4.0 to 0.06, 5.0 to 0.03)
        return partials.map { (ratio, level) ->
            Voice(Wave.sine, f * ratio, start = delay, peak = volume * level, attack = 0.008, floor = 0.001 * level, end = decay, stop = decay + 0.05)
        }
    }

    /** Notalar birlikte ya da `gap` sn arayla (akor dinle / arpej; web setTimeout i * gap) */
    fun notes(pitches: List<Pitch>, gap: Double = 0.0): List<Voice> =
        pitches.withIndex().flatMap { (i, p) -> pianoNote(p.name, p.octave, i * gap) }

    data class Played(val voices: List<Voice>, val duration: Double)

    /**
     * Kulak sorusu (web EarPrompt playEar): nota → referans Do, 0,9 sn ara, soru notası; akor → notalar 0,38 sn arayla
     * tek tek, sonra birlikte. Çalma süresi (sn) "çalıyor" görünümü için.
     */
    fun ear(prompt: EarPrompt): Played {
        val noteGap = 0.9
        val arpGap = 0.38
        return when (prompt) {
            is EarPrompt.Note -> Played(
                pianoNote(prompt.ref.name, prompt.ref.octave) + pianoNote(prompt.target.name, prompt.target.octave, noteGap), noteGap + 1,
            )
            is EarPrompt.Chord -> {
                val ns = prompt.notes
                val together = ns.size * arpGap + 0.25
                val v = ns.withIndex().flatMap { (i, n) -> pianoNote(n.name, n.octave, i * arpGap, 0.32) } +
                    ns.flatMap { pianoNote(it.name, it.octave, together, 0.24) }
                Played(v, together + 1.2)
            }
        }
    }

    /** Çan benzeri tek ses: temel ton + ince üst sesler, yumuşak sönüm (web bell) */
    fun bell(freq: Double, start: Double, dur: Double = 0.5, vol: Double = 0.16): List<Voice> =
        listOf(Triple(freq, vol, Wave.sine), Triple(freq * 2, vol * 0.28, Wave.sine), Triple(freq * 3.01, vol * 0.08, Wave.triangle)).map { (f, v, w) ->
            Voice(w, f, start = start, peak = v, attack = 0.012, floor = 0.0008, end = dur, stop = dur + 0.02)
        }

    /** Doğru cevap: kısa, parlak "ting-ting" (Sol5 → Do6) */
    val correctChime: List<Voice> get() = bell(783.99, 0.0, 0.35, 0.15) + bell(1046.5, 0.09, 0.55, 0.16)

    /** Yanlış cevap: yumuşak, alçalan iki "dum" */
    val wrongBuzz: List<Voice>
        get() = listOf(261.63 to 0.0, 220.0 to 0.13).map { (f, s) ->
            Voice(Wave.triangle, f, f * 0.94, 0.25, s, 0.14, 0.02, 0.001, 0.28, 0.3)
        }

    /** Tur bitti: üç notalık küçük melodi */
    val sessionDone: List<Voice> get() = listOf(523.25, 659.25, 783.99).withIndex().flatMap { (i, f) -> bell(f, i * 0.12, 0.5, 0.14) }

    /** Günlük hedef tamam: yükselen arpej ve son akor */
    val goalDone: List<Voice>
        get() = listOf(392.0, 523.25, 659.25, 783.99).withIndex().flatMap { (i, f) -> bell(f, i * 0.1, 0.45, 0.14) } +
            listOf(523.25, 659.25, 783.99, 1046.5).flatMap { bell(it, 0.5, 0.9, 0.09) }

    /** Seviye / ünvan: iki oktavlık parlak arpej */
    val levelUp: List<Voice>
        get() = listOf(523.25, 659.25, 783.99, 1046.5, 1318.5).withIndex().flatMap { (i, f) -> bell(f, i * 0.09, 0.6, 0.13) } +
            listOf(1046.5, 1318.5, 1568.0).flatMap { bell(it, 0.55, 1.1, 0.08) }

    /** Seri artışı: sıcak iki nota ve parıltı */
    val streakUp: List<Voice> get() = bell(587.33, 0.0, 0.4, 0.14) + bell(880.0, 0.11, 0.5, 0.14) + bell(1760.0, 0.26, 0.4, 0.06)

    /** Metronom tıkı; ölçü başı (strong) daha tiz ve güçlü */
    fun click(strong: Boolean): List<Voice> = listOf(
        Voice(Wave.square, if (strong) 1760.0 else 1320.0, start = 0.0, peak = if (strong) 0.09 else 0.06, attack = 0.002, floor = 0.0005, end = 0.05, stop = 0.06),
    )

    /** Ritmi Tut dinleme modunda ritim notası: kısa, tok vuruş */
    val beat: List<Voice> get() = bell(523.25, 0.0, 0.22, 0.2)
}

/** Kutlamanın sesi (web Celebration): ünvan ya da seviye → seviye arpeji; değilse hedef → hedef arpeji; değilse seri */
val Celebration.sound: List<Voice>
    get() = when {
        rankUp != null || unlocked != null -> Sounds.levelUp
        goalDone -> Sounds.goalDone
        streak != null -> Sounds.streakUp
        else -> emptyList()
    }

/**
 * Seslerin örnek doğruluğunda zamanlandığı ve toplandığı karıştırıcı. `time` ses saatidir (sn): o ana kadar üretilen
 * örnek sayısı / örnekleme hızı. Ritmi Tut tıkları bu saate göre önceden zamanlanır, dokunuşlar aynı saatle ölçülür.
 * `render` ses iş parçacığından çağrılır; zamanlama ana iş parçacığından. İkisi kilitle ayrılır.
 */
class SynthMixer(val sampleRate: Double) {
    private val lock = Any()
    private var frame = 0L
    private val active = mutableListOf<Playing>()
    /** Son üretilen parçanın ilk örneği ve o örneğin çıkışa verileceği an (cihaz saati, sn) */
    private var anchorFrame: Long? = null
    private var anchorHost = 0.0

    private class Playing(
        val voice: Voice,
        /** Kaynağın başladığı örnek (mutlak) */
        val startFrame: Long,
        val stopFrame: Long,
        var phase: Double,
        val table: WaveTable?,
    )

    /** Ses saati (sn) */
    val time: Double get() = synchronized(lock) { frame / sampleRate }

    /**
     * Cihaz saatinde `host` anında çıkışa verilen örneğin ses saati (sn). Parça sınırlarına bağlı kalmadan sürekli; Ritmi
     * Tut dokunuşları bununla ölçülür. Ses henüz üretilmediyse `time`.
     */
    fun clock(host: Double): Double = synchronized(lock) {
        val a = anchorFrame ?: return frame / sampleRate
        a / sampleRate + (host - anchorHost)
    }

    /** Çıkış yeniden başlarken: eski cihaz saati bağı unutulur (ses saati kaldığı yerden devam eder) */
    fun resetAnchor() = synchronized(lock) { anchorFrame = null }

    /** Sesi ses saatinde `at` anında (verilmezse hemen) çalar */
    fun schedule(voices: List<Voice>, at: Double? = null) = synchronized(lock) {
        val base = at?.let { it * sampleRate } ?: frame.toDouble()
        for (v in voices) {
            val s = swiftRound(base + v.start * sampleRate).toLong()
            active += Playing(
                v, s, s + swiftRound(v.stop * sampleRate).toLong(), 0.0,
                if (v.wave == Wave.sine) null else WaveTable.make(v.wave, max(v.freq, v.freqTo ?: 0.0), sampleRate),
            )
        }
    }

    /** Zamanlanmış bütün sesleri susturur */
    fun stopAll() = synchronized(lock) { active.clear() }

    /** Çalan ya da sırada bekleyen ses var mı */
    val isBusy: Boolean get() = synchronized(lock) { active.isNotEmpty() }

    /** `frames` örnek üretir (üzerine yazar) ve saati ilerletir. `host`: bu parçanın çıkışa verileceği cihaz saati (sn) */
    fun render(out: FloatArray, frames: Int, host: Double? = null) = synchronized(lock) {
        if (host != null) {
            anchorFrame = frame
            anchorHost = host
        }
        for (i in 0 until frames) out[i] = 0f
        val f0 = frame
        val f1 = frame + frames
        val dt = 1 / sampleRate
        for (p in active) {
            val from = max(p.startFrame, f0)
            val to = min(p.stopFrame, f1)
            if (from >= to) continue
            var phase = p.phase
            for (f in from until to) {
                val t = (f - p.startFrame) * dt
                val g = p.voice.gain(t)
                val s = p.table?.sample(phase) ?: sin(2 * PI * phase)
                out[(f - f0).toInt()] += (g * s).toFloat()
                phase += p.voice.frequency(t) * dt
                if (phase >= 1) phase -= kotlin.math.floor(phase)
            }
            p.phase = phase
        }
        active.removeAll { it.stopFrame <= f1 }
        frame = f1
    }
}

/** Bant sınırlı dalga tablosu (Web Audio periyodik dalgaları gibi: Fourier serisi, Nyquist altı harmonikler, tepe 1) */
internal class WaveTable(val values: DoubleArray) {
    fun sample(phase: Double): Double {
        val x = phase * size
        val i = x.toInt() % size
        val frac = x - x.toInt()
        return values[i] + (values[(i + 1) % size] - values[i]) * frac
    }

    companion object {
        const val size = 2048
        private val cache = HashMap<String, WaveTable>()

        @Synchronized
        fun make(wave: Wave, freq: Double, sampleRate: Double): WaveTable {
            val harmonics = max(1, min(64, (sampleRate / 2 / max(freq, 1.0)).toInt()))
            val key = "$wave-$harmonics"
            cache[key]?.let { return it }
            val v = DoubleArray(size)
            for (n in 1..harmonics) {
                val b = when (wave) {
                    Wave.square -> if (n % 2 == 1) 4 / (n * PI) else 0.0
                    Wave.triangle -> if (n % 2 == 1) 8 * sin(n * PI / 2) / (n * PI).pow(2) else 0.0
                    Wave.sine -> if (n == 1) 1.0 else 0.0
                }
                if (b == 0.0) continue
                for (i in 0 until size) v[i] += b * sin(2 * PI * n * i / size)
            }
            val peak = v.maxOf { abs(it) }
            val t = WaveTable(DoubleArray(size) { v[it] / peak })
            cache[key] = t
            return t
        }
    }
}
