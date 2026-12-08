package com.lifeassistance.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Holds transient focus across short gaps so background media does not pump on every beat. */
class TrainingAudioFocus(
    context: Context,
    private val scope: CoroutineScope,
    private val onDuckingChanged: (Boolean) -> Unit,
    private val onFocusInterrupted: () -> Unit,
    private val onFocusLost: () -> Unit,
) {
    private enum class State { RELEASED, HELD, DUCKED, INTERRUPTED }

    private val manager = context.getSystemService(AudioManager::class.java)
    private var state = State.RELEASED
    private var releaseJob: Job? = null
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
        .setAudioAttributes(
            AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build(),
        )
        .setOnAudioFocusChangeListener(::onFocusChange, Handler(Looper.getMainLooper()))
        .build()

    fun holdFor(durationMs: Long): Boolean {
        if (state == State.INTERRUPTED) return false
        if (state == State.RELEASED) {
            if (manager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
            state = State.HELD
        }
        scheduleRelease(durationMs)
        return true
    }

    private fun scheduleRelease(durationMs: Long) {
        releaseJob?.cancel()
        releaseJob = scope.launch {
            delay(durationMs + 650)
            release()
        }
    }

    private fun onFocusChange(change: Int) {
        if (state == State.RELEASED) return
        when (change) {
            AudioManager.AUDIOFOCUS_GAIN -> {
                val wasInterrupted = state == State.INTERRUPTED
                setState(State.HELD)
                if (wasInterrupted) scheduleRelease(0)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (state != State.INTERRUPTED) setState(State.DUCKED)
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                // Keep the request so Android can notify us when new cues may play again.
                releaseJob?.cancel()
                releaseJob = null
                setState(State.INTERRUPTED)
                onFocusInterrupted()
            }
            AudioManager.AUDIOFOCUS_LOSS -> {
                release()
                onFocusLost()
            }
        }
    }

    private fun setState(next: State) {
        val wasDucked = state == State.DUCKED
        state = next
        val isDucked = next == State.DUCKED
        if (wasDucked != isDucked) onDuckingChanged(isDucked)
    }

    fun release() {
        releaseJob?.cancel()
        releaseJob = null
        if (state != State.RELEASED) {
            setState(State.RELEASED)
            manager.abandonAudioFocusRequest(request)
        }
    }
}
