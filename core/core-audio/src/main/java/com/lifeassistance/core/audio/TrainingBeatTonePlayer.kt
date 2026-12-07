package com.lifeassistance.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

enum class BeatTone {
    /** Crisp upward bell tone on exact contract/squeeze transition (880Hz, 110ms). */
    CONTRACT,

    /** Soft warm downward bell tone on exact relax transition (523Hz, 130ms). */
    RELAX,

    /** Subtle percussive woodblock tick for 3-2-1 countdown (659Hz, 75ms). */
    COUNTDOWN,

    /** Gentle two-note chime for inter-set rest & session completion (587Hz -> 880Hz, 180ms). */
    REST_OR_COMPLETE,
}

/**
 * Ultra-low-latency synthesized musical beat tones using pre-baked PCM buffers in AudioTrack
 * (MODE_STATIC). Replaces phone vibration with crisp, non-jarring phase transition cues that
 * fire on the exact millisecond without competing with MediaPlayer voice playback.
 */
@Singleton
class TrainingBeatTonePlayer @Inject constructor() {

    private val sampleRate = 44100
    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    private val pcmBuffers: Map<BeatTone, ShortArray> by lazy {
        mapOf(
            BeatTone.CONTRACT to synthesizeSingleBell(freqHz = 880.0, durationMs = 80, amplitude = 0.28),
            BeatTone.RELAX to synthesizeSingleBell(freqHz = 523.25, durationMs = 95, amplitude = 0.26),
            BeatTone.COUNTDOWN to synthesizeSingleBell(freqHz = 659.25, durationMs = 60, amplitude = 0.24),
            BeatTone.REST_OR_COMPLETE to synthesizeChime(freq1Hz = 587.33, freq2Hz = 880.0, durationMs = 140, amplitude = 0.25),
        )
    }

    private val tracks = mutableMapOf<BeatTone, AudioTrack>()

    @Synchronized
    fun play(tone: BeatTone) {
        runCatching {
            val track = tracks.getOrPut(tone) { createStaticTrack(pcmBuffers.getValue(tone)) }
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.play()
        }
    }

    @Synchronized
    fun release() {
        tracks.values.forEach { track ->
            runCatching {
                track.stop()
                track.release()
            }
        }
        tracks.clear()
    }

    private fun createStaticTrack(samples: ShortArray): AudioTrack {
        val byteSize = samples.size * 2
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        return AudioTrack.Builder()
            .setAudioAttributes(audioAttributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(byteSize)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
            .apply {
                write(samples, 0, samples.size)
            }
    }

    private fun synthesizeSingleBell(
        freqHz: Double,
        durationMs: Int,
        amplitude: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val attackSamples = (sampleRate * 8) / 1000 // 8ms smooth fade-in (zero click)
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val progress = i.toDouble() / count
            val attack = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
            val decay = exp(-4.8 * progress)
            // Soft fundamental + gentle 2nd harmonic for warm musical bell timbre
            val wave = 0.82 * sin(2.0 * PI * freqHz * t) + 0.18 * sin(2.0 * PI * freqHz * 2.0 * t)
            val sample = (wave * attack * decay * amplitude * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }

    private fun synthesizeChime(
        freq1Hz: Double,
        freq2Hz: Double,
        durationMs: Int,
        amplitude: Double,
    ): ShortArray {
        val count = (sampleRate * durationMs) / 1000
        val split = (count * 0.42).toInt()
        val attackSamples = (sampleRate * 8) / 1000
        val out = ShortArray(count)
        for (i in 0 until count) {
            val t = i.toDouble() / sampleRate
            val note1Env = if (i < count) {
                val a = if (i < attackSamples) i.toDouble() / attackSamples else 1.0
                a * exp(-5.2 * (i.toDouble() / count))
            } else 0.0
            val note2Env = if (i >= split) {
                val local = i - split
                val a = if (local < attackSamples) local.toDouble() / attackSamples else 1.0
                val p = local.toDouble() / (count - split).coerceAtLeast(1)
                a * exp(-4.5 * p)
            } else 0.0
            val w1 = sin(2.0 * PI * freq1Hz * t) * note1Env
            val w2 = sin(2.0 * PI * freq2Hz * t) * note2Env
            val sample = ((w1 * 0.6 + w2 * 0.7) * amplitude * Short.MAX_VALUE)
                .toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            out[i] = sample.toShort()
        }
        return out
    }
}
