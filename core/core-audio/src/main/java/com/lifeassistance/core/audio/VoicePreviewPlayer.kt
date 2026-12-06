package com.lifeassistance.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Plays short 3-second voice style previews and training voice cues using system speech/audio
 * without requiring third-party cloud TTS SDKs.
 */
@Singleton
class VoicePreviewPlayer @Inject constructor(
    @ApplicationContext context: Context,
) {
    private var tts: TextToSpeech? = null
    private var ready = false

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.CHINA
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                ready = true
            }
        }
    }

    fun speakCue(text: String, voicePackId: String = "yujie_v1") {
        val engine = tts ?: return
        if (!ready) return
        val (pitch, rate) = when (voicePackId) {
            "yujie_v1" -> 0.88f to 0.94f
            "chunyu_v1" -> 1.15f to 0.88f
            "energetic_v1" -> 1.06f to 1.08f
            "midnight_v1" -> 0.84f to 0.82f
            else -> 1.0f to 1.0f
        }
        engine.setPitch(pitch)
        engine.setSpeechRate(rate)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "cue_${System.currentTimeMillis()}")
    }

    fun stop() {
        tts?.stop()
    }
}
