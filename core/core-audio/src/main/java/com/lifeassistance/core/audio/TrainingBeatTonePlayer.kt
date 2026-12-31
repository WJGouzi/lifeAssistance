package com.lifeassistance.core.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

internal const val TRAINING_TONE_SAMPLE_RATE = 44_100

enum class BeatTone(val durationMs: Long) {
    CONTRACT(140),
    RELAX(140),
    FAST_CONTRACT(105),
    FAST_RELAX(105),
    INHALE(120),
    COUNTDOWN(80),
    REST_OR_COMPLETE(130),
}

@Singleton
class TrainingBeatTonePlayer @Inject constructor() {
    private val attributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()
    private val tracks = mutableMapOf<BeatTone, AudioTrack>()
    private var volume = 1f

    fun prepare() {
        BeatTone.entries.forEach { tone -> runCatching { tracks.getOrPut(tone) { createTrack(tone) } } }
    }

    fun play(tone: BeatTone) {
        runCatching {
            val track = tracks.getOrPut(tone) { createTrack(tone) }
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
            track.reloadStaticData()
            track.play()
        }
    }

    fun stop() {
        tracks.values.forEach { track ->
            runCatching { if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop() }
        }
    }

    fun release() {
        tracks.values.forEach { track ->
            runCatching {
                if (track.playState == AudioTrack.PLAYSTATE_PLAYING) track.stop()
                track.release()
            }
        }
        tracks.clear()
    }

    fun setVolume(volume: Float) {
        this.volume = volume
        tracks.values.forEach { track -> runCatching { track.setVolume(volume) } }
    }

    private fun createTrack(tone: BeatTone): AudioTrack {
        val samples = synthesizeTrainingTone(tone)
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(TRAINING_TONE_SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()
        return AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(samples.size * Short.SIZE_BYTES)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
            .apply {
                write(samples, 0, samples.size)
                setVolume(volume)
            }
    }
}

internal fun synthesizeTrainingTone(tone: BeatTone): ShortArray {
    val count = (TRAINING_TONE_SAMPLE_RATE * tone.durationMs / 1_000).toInt()
    val seconds = tone.durationMs / 1_000.0
    var glidePhase = 0.0
    return ShortArray(count) { index ->
        val time = index.toDouble() / TRAINING_TONE_SAMPLE_RATE
        val progress = time / seconds
        val endFade = smoothRise((seconds - time) / (seconds * 0.22))
        val sample = when (tone) {
            BeatTone.CONTRACT, BeatTone.FAST_CONTRACT -> {
                val secondNote = time - seconds / 2
                woodenNote(time, 440.0, seconds * 0.20, 0.17) +
                    woodenNote(secondNote, 659.25, seconds * 0.23, 0.395)
            }
            BeatTone.RELAX, BeatTone.FAST_RELAX -> {
                val glide = smoothRise((progress - 0.16) / 0.74)
                glidePhase += 2 * PI * (587.33 - 257.70 * glide) / TRAINING_TONE_SAMPLE_RATE
                val envelope = smoothRise(progress / 0.5) * exp(-3.1 * (progress - 0.5).coerceAtLeast(0.0))
                0.235 * envelope * (sin(glidePhase) + 0.12 * sin(2 * glidePhase))
            }
            BeatTone.INHALE -> {
                val envelope = smoothRise(progress / 0.5) * exp(-2.6 * (progress - 0.5).coerceAtLeast(0.0))
                val phase = 2 * PI * 392.0 * time
                0.205 * envelope * (sin(phase) + 0.10 * sin(2 * phase))
            }
            BeatTone.COUNTDOWN -> woodenNote(time, 540.0, 0.027, 0.14)
            BeatTone.REST_OR_COMPLETE -> woodenNote(time, 392.0, 0.042, 0.22) +
                woodenNote(time - seconds / 2, 523.25, 0.05, 0.27)
        }
        (sample * endFade * Short.MAX_VALUE).toInt().toShort()
    }
}

private fun woodenNote(time: Double, frequency: Double, decay: Double, gain: Double): Double {
    if (time <= 0.0) return 0.0
    val phase = 2 * PI * frequency * time
    return gain * smoothRise(time / 0.010) * exp(-time / decay) *
        (sin(phase) + 0.16 * sin(2 * phase) + 0.04 * sin(3 * phase))
}

private fun smoothRise(progress: Double): Double = (1 - cos(PI * progress.coerceIn(0.0, 1.0))) / 2
