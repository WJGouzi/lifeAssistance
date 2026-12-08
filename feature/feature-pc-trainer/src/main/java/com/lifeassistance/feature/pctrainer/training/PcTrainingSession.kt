package com.lifeassistance.feature.pctrainer.training

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.ContextCompat
import com.lifeassistance.core.audio.HeadsetMonitor
import com.lifeassistance.core.audio.HeadsetState
import com.lifeassistance.core.audio.TrainingBeatTonePlayer
import com.lifeassistance.core.audio.VoicePreviewPlayer
import com.lifeassistance.core.toolapi.ToolVisibility
import com.lifeassistance.feature.pctrainer.PcTrainerRoutes
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.data.PlanStage
import com.lifeassistance.feature.pctrainer.data.TrainingPlan
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.io.Closeable
import java.io.IOException
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

internal data class RunningTraining(
    val id: Long,
    val plan: TrainingPlan,
    val stage: PlanStage,
    val voicePackId: String,
    val progress: TrainingProgress = TrainingProgress(),
    val isPaused: Boolean = false,
    val isHeadsetDisconnected: Boolean = false,
    val isStopConfirmationOpen: Boolean = false,
    val isSavingFeedback: Boolean = false,
    val feedbackError: Boolean = false,
) {
    val isBlocked: Boolean get() = isPaused || isHeadsetDisconnected || isStopConfirmationOpen
}

@Singleton
class PcTrainingSession @Inject constructor(
    @ApplicationContext private val context: Context,
    private val headset: HeadsetMonitor,
    private val repository: PcTrainerRepository,
    private val voice: VoicePreviewPlayer,
    private val tones: TrainingBeatTonePlayer,
    private val visibility: ToolVisibility,
) {
    private enum class Mode { PLAY, PAUSE, END }

    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val current = MutableStateFlow<RunningTraining?>(null)
    internal val state = current.asStateFlow()
    val hasSession = state.map { it != null }.distinctUntilChanged()
    val isActive: Boolean get() = current.value != null
    private var lastId = 0L
    private var audioSessionId: Long? = null
    private val taskHandles = mutableMapOf<Long, Closeable>()

    internal fun start(plan: TrainingPlan, stage: PlanStage, voicePackId: String): Boolean {
        if (current.value != null) return true
        if (stage.exercises.isEmpty() || headset.state.value !is HeadsetState.Connected) return false
        val task = visibility.tryStartTask(PcTrainerRoutes.TOOL_ID) ?: return false
        val pending = RunningTraining(++lastId, plan, stage, voicePackId)
        taskHandles[pending.id] = task
        audioSessionId = pending.id
        voice.setTrainingAudioReserved(true)
        current.value = pending
        return try {
            ContextCompat.startForegroundService(context, Intent(context, PcTrainingService::class.java))
            true
        } catch (error: RuntimeException) {
            Log.w(TAG, "Unable to start training service", error)
            discardUnfinished(pending.id)
            false
        }
    }

    internal fun togglePause() = update {
        if (it.progress.phase == TrainingPhase.COMPLETED || it.isHeadsetDisconnected || it.isStopConfirmationOpen) it
        else it.copy(isPaused = !it.isPaused)
    }

    internal fun setStopConfirmation(open: Boolean) = update { it.copy(isStopConfirmationOpen = open) }

    internal fun stop() {
        val session = current.value ?: return
        if (!session.isSavingFeedback) clearSession(session.id)
    }

    internal fun submitFeedback(rpeLevel: Int) {
        val session = current.value ?: return
        if (session.progress.phase != TrainingPhase.COMPLETED || session.isSavingFeedback) return
        update(session.id) { it.copy(isSavingFeedback = true, feedbackError = false) }
        persistenceScope.launch {
            try {
                repository.recordSessionCompleted(session.plan.id, rpeLevel)
                clearSession(session.id)
            } catch (error: IOException) {
                Log.w(TAG, "Unable to save training feedback", error)
                update(session.id) { it.copy(isSavingFeedback = false, feedbackError = true) }
            }
        }
    }

    internal fun discardUnfinished(id: Long?) {
        val session = current.value
        if (session != null && session.id == id && session.progress.phase != TrainingPhase.COMPLETED) clearSession(session.id)
        releaseAudio(id)
    }

    internal fun releaseAudio(id: Long?) {
        if (id != null && audioSessionId == id) {
            audioSessionId = null
            voice.setTrainingAudioReserved(false)
        }
        if (id != null) releaseFinishedTask(id)
    }

    internal fun releaseAudioIfIdle() {
        if (!isActive) releaseAudio(audioSessionId)
    }

    internal suspend fun runSession(session: RunningTraining, setAwake: (Boolean) -> Unit) = coroutineScope {
        val player = PcTrainingPlayback(
            context = context,
            exercises = session.stage.exercises,
            voicePackId = session.voicePackId,
            voice = voice,
            tones = tones,
            onFocusLost = { update(session.id) { it.copy(isPaused = true) } },
            onProgress = { progress -> update(session.id) { it.copy(progress = progress) } },
        )
        val finished = CompletableDeferred<Unit>()
        val routeChanges = launch {
            headset.state.collect { route ->
                update(session.id) { it.copy(isHeadsetDisconnected = route !is HeadsetState.Connected) }
            }
        }
        val playback = launch {
            var hasStarted = false
            state.map {
                when {
                    it == null || it.id != session.id -> Mode.END
                    it.isBlocked && it.progress.phase == TrainingPhase.COMPLETED -> Mode.END
                    it.isBlocked -> Mode.PAUSE
                    else -> Mode.PLAY
                }
            }.distinctUntilChanged().collectLatest { mode ->
                when (mode) {
                    Mode.PAUSE -> Unit
                    Mode.END -> finished.complete(Unit)
                    Mode.PLAY -> {
                        setAwake(true)
                        try {
                            if (!hasStarted) {
                                hasStarted = true
                                recordStart()
                            }
                            player.play()
                            finished.complete(Unit)
                        } finally {
                            setAwake(false)
                        }
                    }
                }
            }
        }
        try {
            finished.await()
        } finally {
            playback.cancel()
            routeChanges.cancel()
        }
    }

    private fun recordStart() {
        val startedOn = LocalDate.now()
        val task = visibility.tryStartTask(PcTrainerRoutes.TOOL_ID) ?: return
        persistenceScope.launch {
            try {
                task.use { repository.recordSessionStarted(startedOn) }
            } catch (error: IOException) {
                Log.w(TAG, "Unable to save training start date", error)
            }
        }
    }

    private fun clearSession(id: Long) {
        if (current.value?.id == id) current.value = null
        releaseFinishedTask(id)
    }

    private fun releaseFinishedTask(id: Long) {
        if (current.value?.id != id && audioSessionId != id) taskHandles.remove(id)?.close()
    }

    private inline fun update(id: Long? = current.value?.id, transform: (RunningTraining) -> RunningTraining) {
        val session = current.value ?: return
        if (session.id == id) current.value = transform(session)
    }

    private companion object {
        const val TAG = "PcTrainingSession"
    }
}
