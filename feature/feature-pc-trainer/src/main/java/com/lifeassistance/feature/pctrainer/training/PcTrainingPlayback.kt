package com.lifeassistance.feature.pctrainer.training

import android.content.Context
import android.os.SystemClock
import com.lifeassistance.core.audio.BeatTone
import com.lifeassistance.core.audio.TrainingAudioFocus
import com.lifeassistance.core.audio.TrainingBeatTonePlayer
import com.lifeassistance.core.audio.VoiceCue
import com.lifeassistance.core.audio.VoicePreviewPlayer
import com.lifeassistance.feature.pctrainer.data.ExerciseBlock
import com.lifeassistance.feature.pctrainer.data.ExerciseKind
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val TONE_TO_VOICE_GAP_MS = 12L

internal enum class TrainingPhase {
    INTRO_GREETING,
    INTRO_COUNTDOWN,
    CONTRACT,
    RELAX,
    INTER_SET_REST,
    COMPLETED,
}

internal data class TrainingProgress(
    val phase: TrainingPhase = TrainingPhase.INTRO_GREETING,
    val introStep: Int = 3,
    val exerciseIdx: Int = 0,
    val currentSet: Int = 1,
    val currentRep: Int = 1,
    val phaseTotalMs: Int = 3_600,
    val remainingMs: Int = 3_600,
)

/** The service owns this cursor for the whole session, including when playback is paused. */
internal class PcTrainingPlayback(
    private val context: Context,
    private val exercises: List<ExerciseBlock>,
    private val voicePackId: String,
    private val voice: VoicePreviewPlayer,
    private val tones: TrainingBeatTonePlayer,
    private val onProgress: (TrainingProgress) -> Unit,
) {
    private var phase = TrainingPhase.INTRO_GREETING
    private var introStep = 3
    private var exerciseIdx = 0
    private var currentSet = 1
    private var currentRep = 1
    private var phaseTotalMs = 3_600
    private var remainingMs = 3_600
    private val totalSessionReps = exercises.sumOf { it.sets * it.reps }.coerceAtLeast(1)
    private var completedSessionReps = 0
    private val lastVariant = mutableMapOf<String, Int>()
    private var forceLocationSpoken = false
    private var restChatSpoken = false
    private var restReadySpoken = false
    private var midHoldSpoken = false
    private var isExerciseBreak = false
    private var repsSinceLastMidCue = 2
    private var phaseCueSpoken = false
    // 挑逗长句模式适当提前触发保持/组休提示，避免因句子较长被 deadline 跳过或截断；原版 v5 节奏零变化
    private val isExtendedVoiceMode = voicePackId.contains("_flirt_")

    private fun publish() {
        onProgress(TrainingProgress(phase, introStep, exerciseIdx, currentSet, currentRep, phaseTotalMs, remainingMs))
    }

    suspend fun play() = coroutineScope {
        var speech: Job? = null
        var nextSpeechAt = 0L

        fun stopAudio() {
            speech?.cancel()
            voice.stop()
            tones.stop()
            nextSpeechAt = 0L
        }

        val focus = TrainingAudioFocus(
            context = context,
            scope = this,
            onDuckingChanged = { ducked ->
                val volume = if (ducked) 0.2f else 1f
                voice.setTrainingVolume(volume)
                tones.setVolume(volume)
            },
            onFocusInterrupted = ::stopAudio,
        )

        fun alternate(category: String, first: VoiceCue, second: VoiceCue): VoiceCue {
            val next = (lastVariant[category] ?: 1) xor 1
            lastVariant[category] = next
            return if (next == 0) first else second
        }

        fun cycle(category: String, options: List<VoiceCue>): VoiceCue {
            val next = ((lastVariant[category] ?: -1) + 1) % options.size
            lastVariant[category] = next
            return options[next]
        }

        fun shouldSpeakEdgeCue(exercise: ExerciseBlock, isFast: Boolean): Boolean = when {
            !isExtendedVoiceMode -> true
            currentRep == 1 || currentRep == exercise.reps -> true
            isFast -> currentRep == exercise.reps / 2
            else -> currentRep % 3 == 0
        }

        fun switchPhase(next: TrainingPhase, durationMs: Int) {
            phase = next
            phaseTotalMs = durationMs
            remainingMs = durationMs
            phaseCueSpoken = false
            midHoldSpoken = false
            restChatSpoken = false
            restReadySpoken = false
            publish()
        }

        fun playTone(tone: BeatTone) {
            speech?.cancel()
            voice.stop()
            if (focus.holdFor(tone.durationMs)) {
                tones.play(tone)
                nextSpeechAt = SystemClock.elapsedRealtime() + tone.durationMs + TONE_TO_VOICE_GAP_MS
            } else {
                nextSpeechAt = 0L
            }
        }

        suspend fun speak(cue: VoiceCue, deadline: Long): Boolean =
            voice.playTrainingCue(cue, voicePackId, deadline, focus::holdFor)

        fun queueSpeech(deadline: Long, cue: VoiceCue, companion: VoiceCue? = null, isPhaseCue: Boolean = false) {
            val afterTone = nextSpeechAt
            speech = launch {
                delay((afterTone - SystemClock.elapsedRealtime()).coerceAtLeast(0))
                if (speak(cue, deadline)) {
                    if (isPhaseCue) phaseCueSpoken = true
                    if (companion != null) {
                        delay(90)
                        speak(companion, deadline)
                    }
                }
            }
        }

        suspend fun playStandaloneCue(cue: VoiceCue) {
            queueSpeech(SystemClock.elapsedRealtime() + 9_000, cue)
            speech?.join()
        }

        // Finish the advance tone before the next phase and its spoken cue begin.
        suspend fun runPhase(
            nextTone: BeatTone,
            onEntry: (speechDeadline: Long) -> Unit = {},
            onTick: (speechDeadline: Long) -> Unit = {},
        ) {
            var boundary = SystemClock.elapsedRealtime() + remainingMs
            val toneStart = boundary - nextTone.durationMs - TONE_TO_VOICE_GAP_MS
            val speechDeadline = toneStart - 25
            // A pause can cancel the cue between the tone and the voice. Retry it if the
            // resumed phase still has room, and avoid repeating a cue already heard in full.
            if (!phaseCueSpoken) onEntry(speechDeadline)
            var tonePlayed = false
            while (true) {
                val now = SystemClock.elapsedRealtime()
                if (!tonePlayed && now >= toneStart) {
                    playTone(nextTone)
                    tonePlayed = true
                    boundary = maxOf(boundary, nextSpeechAt)
                }
                remainingMs = (boundary - SystemClock.elapsedRealtime()).coerceIn(0L, remainingMs.toLong()).toInt()
                if (remainingMs == 0) break
                publish()
                if (now < speechDeadline && speech?.isActive != true) onTick(speechDeadline)
                val nextWake = if (tonePlayed) boundary else toneStart
                delay((nextWake - now).coerceIn(1, 40))
            }
        }

        fun contractionTone(exercise: ExerciseBlock) = when (exercise.kind) {
            ExerciseKind.QUICK_PULSE -> BeatTone.FAST_CONTRACT
            ExerciseKind.REVERSE_RELAX -> BeatTone.INHALE
            else -> BeatTone.CONTRACT
        }

        fun relaxCompanion(exercise: ExerciseBlock): VoiceCue? = when {
            exercise.kind == ExerciseKind.QUICK_PULSE -> null
            exercise.kind == ExerciseKind.REVERSE_RELAX ->
                if (currentRep == 1 || currentRep == 3) VoiceCue.ANTI_COMP_2 else null
            currentRep == exercise.reps - 1 && currentSet == exercise.sets -> VoiceCue.LAST_REP
            currentRep == 3 && currentSet == 1 -> alternate("anti_comp", VoiceCue.ANTI_COMP, VoiceCue.ANTI_COMP_2)
            currentRep == exercise.reps / 2 && exercise.reps >= 8 && currentSet == (exercise.sets + 1) / 2 -> VoiceCue.HALFWAY
            isExtendedVoiceMode && currentRep == 2 && currentSet >= 2 -> VoiceCue.RELAX_EXTRA_1
            else -> null
        }

        try {
            tones.prepare()
            voice.prepareTrainingCues(
                voicePackId,
                listOf(VoiceCue.CONTRACT, VoiceCue.QUICK_CONTRACT, VoiceCue.INHALE, VoiceCue.RELAX, VoiceCue.RELAX_SHORT),
            )
            val firstExercise = exercises.first()
            if (phase == TrainingPhase.INTRO_GREETING) {
                playStandaloneCue(VoiceCue.SESSION_START)
                delay(130)
                if (firstExercise.kind == ExerciseKind.QUICK_PULSE) {
                    playStandaloneCue(VoiceCue.BURST_INTRO)
                    delay(130)
                }
                playTone(BeatTone.COUNTDOWN)
                delay((nextSpeechAt - SystemClock.elapsedRealtime()).coerceAtLeast(0))
                switchPhase(TrainingPhase.INTRO_COUNTDOWN, 1_000)
            }

            if (phase == TrainingPhase.INTRO_COUNTDOWN) {
                while (introStep >= 1) {
                    val cue = when (introStep) {
                        3 -> VoiceCue.COUNTDOWN_3
                        2 -> VoiceCue.COUNTDOWN_2
                        else -> VoiceCue.COUNTDOWN_1
                    }
                    val nextTone = if (introStep == 1) contractionTone(firstExercise) else BeatTone.COUNTDOWN
                    runPhase(nextTone, onEntry = { queueSpeech(it, cue, isPhaseCue = true) })
                    introStep -= 1
                    if (introStep > 0) switchPhase(TrainingPhase.INTRO_COUNTDOWN, 1_000)
                }
                switchPhase(TrainingPhase.CONTRACT, firstExercise.contractSec * 1_000)
            }

            while (phase != TrainingPhase.COMPLETED) {
                val exercise = exercises[exerciseIdx]
                val isFast = exercise.kind == ExerciseKind.QUICK_PULSE
                val isReverse = exercise.kind == ExerciseKind.REVERSE_RELAX
                val releaseCue = if (isFast) VoiceCue.RELAX_SHORT else VoiceCue.RELAX
                when (phase) {
                    TrainingPhase.CONTRACT -> {
                        runPhase(if (isFast) BeatTone.FAST_RELAX else BeatTone.RELAX, onEntry = { deadline ->
                            val guidance = VoiceCue.LONG_HOLD_START.takeIf {
                                !isReverse && exercise.contractSec >= 15 && currentRep == 1
                            }
                            val speakEdge = shouldSpeakEdgeCue(exercise, isFast)
                            val isEdgeRep = currentRep == 1 || currentRep == exercise.reps
                            when {
                                !speakEdge && guidance == null -> Unit
                                isReverse -> queueSpeech(deadline, VoiceCue.INHALE, guidance, isPhaseCue = true)
                                isFast -> queueSpeech(deadline, VoiceCue.QUICK_CONTRACT, guidance, isPhaseCue = true)
                                isExtendedVoiceMode && !isEdgeRep && guidance == null ->
                                    queueSpeech(deadline, VoiceCue.CONTRACT_SOFT_1, isPhaseCue = true)
                                else -> queueSpeech(deadline, VoiceCue.CONTRACT, guidance, isPhaseCue = true)
                            }
                        }) { deadline ->
                            val midTriggerRatio = if (isExtendedVoiceMode) 0.72f else 0.50f
                            if (!midHoldSpoken && !isFast && !isReverse && exercise.contractSec >= 6 && remainingMs <= phaseTotalMs * midTriggerRatio) {
                                midHoldSpoken = true
                                if (exercise.contractSec >= 15 || (repsSinceLastMidCue >= 3 && currentRep >= 2)) {
                                    repsSinceLastMidCue = 0
                                    val late = completedSessionReps.toFloat() / totalSessionReps >= 0.65f ||
                                        (exercise.contractSec >= 15 && (currentSet >= 2 || currentRep >= 2))
                                    val cue = if (isExtendedVoiceMode) {
                                        if (late) cycle("hold_late", listOf(VoiceCue.HOLD_LATE_1, VoiceCue.HOLD_LATE_2, VoiceCue.HOLD_EXTRA_2))
                                        else cycle("hold_early", listOf(VoiceCue.HOLD_EARLY_1, VoiceCue.HOLD_EARLY_2, VoiceCue.HOLD_EXTRA_1))
                                    } else {
                                        if (late) alternate("hold_late", VoiceCue.HOLD_LATE_1, VoiceCue.HOLD_LATE_2)
                                        else alternate("hold_early", VoiceCue.HOLD_EARLY_1, VoiceCue.HOLD_EARLY_2)
                                    }
                                    queueSpeech(deadline, cue)
                                }
                            }
                        }
                        completedSessionReps += 1
                        repsSinceLastMidCue += 1
                        if (exercise.hasGroupRestAfter(currentSet, currentRep)) {
                            currentSet += 1
                            currentRep = 1
                            isExerciseBreak = false
                            switchPhase(TrainingPhase.INTER_SET_REST, exercise.groupRestSec * 1_000)
                        } else {
                            switchPhase(TrainingPhase.RELAX, exercise.relaxSec * 1_000)
                        }
                    }

                    TrainingPhase.RELAX -> {
                        val repeats = currentRep < exercise.reps
                        runPhase(if (repeats) contractionTone(exercise) else BeatTone.REST_OR_COMPLETE, onEntry = { deadline ->
                            val companion = relaxCompanion(exercise)
                            val isEdgeRep = currentRep == 1 || currentRep == exercise.reps
                            val speakEdge = shouldSpeakEdgeCue(exercise, isFast)
                            when {
                                // 挑逗模式中间次数有对话时，直接播对话，不再机械先喊一声“放”
                                isExtendedVoiceMode && !isEdgeRep && companion != null ->
                                    queueSpeech(deadline, companion, isPhaseCue = true)
                                !speakEdge && companion == null -> Unit
                                isExtendedVoiceMode && !isEdgeRep && !isFast ->
                                    queueSpeech(deadline, VoiceCue.RELAX_SOFT_1, isPhaseCue = true)
                                else -> queueSpeech(deadline, releaseCue, companion, isPhaseCue = true)
                            }
                        })
                        when {
                            repeats -> {
                                currentRep += 1
                                switchPhase(TrainingPhase.CONTRACT, exercise.contractSec * 1_000)
                            }
                            exerciseIdx < exercises.lastIndex -> {
                                exerciseIdx += 1
                                currentSet = 1
                                currentRep = 1
                                isExerciseBreak = true
                                val nextExercise = exercises[exerciseIdx]
                                val switchRestSec = if (isExtendedVoiceMode) maxOf(20, nextExercise.groupRestSec) else 20
                                switchPhase(TrainingPhase.INTER_SET_REST, switchRestSec * 1_000)
                            }
                            else -> {
                                phase = TrainingPhase.COMPLETED
                                publish()
                                playStandaloneCue(VoiceCue.COMPLETE)
                            }
                        }
                    }

                    TrainingPhase.INTER_SET_REST -> {
                        runPhase(contractionTone(exercise), onEntry = {
                            val restCue = if (isExerciseBreak && isFast) VoiceCue.BURST_INTRO
                                else alternate("rest", VoiceCue.REST, VoiceCue.REST_2)
                            if (isExerciseBreak) {
                                queueSpeech(it, restCue, isPhaseCue = true)
                            } else {
                                queueSpeech(it, releaseCue, restCue, isPhaseCue = true)
                            }
                        }) { deadline ->
                            val restChatRatio = if (isExtendedVoiceMode) 0.80f else 0.62f
                            val readyWindowMax = if (isExtendedVoiceMode) 6_000 else 4_500
                            if (phaseTotalMs >= 15_000 && !restChatSpoken &&
                                remainingMs <= phaseTotalMs * restChatRatio && remainingMs > readyWindowMax + 1_500
                            ) {
                                restChatSpoken = true
                                val cue = if (forceLocationSpoken) {
                                    if (isExtendedVoiceMode) {
                                        cycle("rest_chat", listOf(VoiceCue.REST_CHAT_1, VoiceCue.REST_CHAT_2, VoiceCue.REST_CHAT_3))
                                    } else {
                                        alternate("rest_chat", VoiceCue.REST_CHAT_1, VoiceCue.REST_CHAT_2)
                                    }
                                } else {
                                    forceLocationSpoken = true
                                    VoiceCue.FORCE_LOCATION
                                }
                                queueSpeech(deadline, cue)
                            } else if (!restReadySpoken && remainingMs in 1_501..readyWindowMax) {
                                restReadySpoken = true
                                queueSpeech(deadline, VoiceCue.REST_READY)
                            }
                        }
                        switchPhase(TrainingPhase.CONTRACT, exercise.contractSec * 1_000)
                    }

                    else -> break
                }
            }
        } finally {
            stopAudio()
            voice.releasePreparedTrainingCues()
            focus.release()
        }
    }
}
