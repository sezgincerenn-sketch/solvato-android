// Ses çıkışı (G-07) ve titreşim (G-08), iOS Audio.swift karşılığı. Sesler çekirdekte (Sounds, SynthMixer; web
// utils/audio.ts ile aynı dalga ve zarf); burada AudioTrack ayrı bir iş parçacığında karıştırıcıdan okur ve çalar.
// Medya sesi: telefon sessiz moddayken de çalar (iOS `playback` kuralı), arkadaki müziği durdurmaz (ses odağı istenmez).
// Ritmi Tut için ses saati: `now` (şu an çıkışa verilen örneğin zamanı) ve `latency` (çıkış gecikmesi).
// Ayarlar › Ses / Titreşim kapalıysa hiçbiri çalmaz; AppRoot ayarı `enabled`'a yansıtır.
package com.solvato.app

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import com.solvato.core.SynthMixer
import com.solvato.core.Sounds
import com.solvato.core.Voice

object Sound {
    /** Ayarlar › Ses (web soundKeys); açılınca çıkış önceden başlatılır */
    @Volatile var enabled = true
        set(value) {
            field = value
            if (value) AudioOutput.warmUp() else stopAll()
        }

    /** Sesi hemen (ya da ses saatinde `at` anında) çalar. Ses kapalıysa hiçbir şey yapmaz. */
    fun play(voices: List<Voice>, at: Double? = null) {
        if (!enabled || voices.isEmpty()) return
        AudioOutput.mixer.schedule(voices, at)
        AudioOutput.warmUp()
    }

    /** Piyano notası (tuşlar, dersler) */
    fun note(name: String, octave: Int, delay: Double = 0.0) = play(Sounds.pianoNote(name, octave, delay))

    /** Çalan ve sırada bekleyen sesleri susturur (turdan çıkınca) */
    fun stopAll() = AudioOutput.mixer.stopAll()

    /** Ses saati (sn): şu an çıkışa verilen örneğin zamanı */
    val now: Double get() = AudioOutput.mixer.clock(AudioOutput.hostNow())

    /** Zamanlanan sesin kulağa ulaşma gecikmesi (sn); dokunuş bununla düzeltilir (web audioLatency) */
    val latency: Double get() = AudioOutput.latency
}

/** AudioTrack ve karıştırıcı: 48 kHz tek kanal float, kendi iş parçacığında sürekli yazar */
object AudioOutput {
    const val sampleRate = 48000
    val mixer = SynthMixer(sampleRate.toDouble())
    /** UI testlerinde (Robolectric) ses çıkışı yok */
    @Volatile var disabled = false
    @Volatile var latency = 0.0
        private set

    private var thread: Thread? = null
    @Volatile private var running = false

    fun hostNow(): Double = System.nanoTime() / 1e9

    @Synchronized fun warmUp() {
        if (disabled) return
        running = true
        if (thread?.isAlive == true) return
        thread = Thread(::run, "solfado-ses").apply {
            priority = Thread.MAX_PRIORITY
            isDaemon = true
            start()
        }
    }

    /** Uygulama arka plana geçince çıkış durur (pil); bir sonraki seste yeniden başlar */
    fun pause() {
        running = false
    }

    private fun run() {
        val min = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_FLOAT)
        if (min <= 0) return
        val track = runCatching {
            AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder().setSampleRate(sampleRate).setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .setEncoding(AudioFormat.ENCODING_PCM_FLOAT).build(),
                )
                .setBufferSizeInBytes(min * 2)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .apply { if (Build.VERSION.SDK_INT >= 26) setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY) }
                .build()
        }.getOrNull() ?: return
        val frames = min / 4 / 2
        val buf = FloatArray(maxOf(frames, 128))
        var written = 0L
        mixer.resetAnchor()
        track.play()
        latency = track.bufferSizeInFrames.toDouble() / sampleRate
        try {
            while (running) {
                // İlk örneğin çıkışa verileceği an: yazılmış ama henüz çalınmamış örnekler kadar sonra
                val played = track.playbackHeadPosition.toLong() and 0xFFFFFFFFL
                val host = hostNow() + (written - played).coerceAtLeast(0) / sampleRate.toDouble()
                mixer.render(buf, buf.size, host)
                val n = track.write(buf, 0, buf.size, AudioTrack.WRITE_BLOCKING)
                if (n < 0) break
                written += n
            }
        } finally {
            runCatching { track.stop() }
            track.release()
        }
    }
}

/**
 * Titreşim (web utils/haptics.ts): dokunuş (hafif), Ritmi Tut vuruşu (güçlü, R22), başarı, hata. Ayarlar › Titreşim
 * kapalıysa hiçbiri.
 */
object Haptics {
    @Volatile var enabled = true
    private var vibrator: Vibrator? = null

    fun attach(context: Context) {
        vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun effect(predefined: Int, fallbackMs: Long, amplitude: Int) {
        val v = vibrator ?: return
        if (!enabled || !v.hasVibrator()) return
        runCatching {
            if (Build.VERSION.SDK_INT >= 29) v.vibrate(VibrationEffect.createPredefined(predefined))
            else v.vibrate(VibrationEffect.createOneShot(fallbackMs, amplitude))
        }
    }

    fun tap() = effect(VibrationEffect.EFFECT_TICK, 10, 80)
    fun beat() = effect(VibrationEffect.EFFECT_HEAVY_CLICK, 20, 255)
    fun success() = effect(VibrationEffect.EFFECT_CLICK, 15, 160)
    fun error() = effect(VibrationEffect.EFFECT_DOUBLE_CLICK, 30, 200)
}
