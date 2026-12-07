package com.lifeassistance.feature.pctrainer.ui

import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.audio.BeatTone
import com.lifeassistance.core.audio.HeadsetMonitor
import com.lifeassistance.core.audio.HeadsetState
import com.lifeassistance.core.audio.TrainingBeatTonePlayer
import com.lifeassistance.core.audio.VoiceCue
import com.lifeassistance.core.audio.VoicePackRepository
import com.lifeassistance.core.audio.VoicePreviewPlayer
import com.lifeassistance.core.ui.ProfileGender
import com.lifeassistance.core.ui.ProfilePreferencesRepository
import com.lifeassistance.feature.pctrainer.data.ExerciseBlock
import com.lifeassistance.feature.pctrainer.data.ExerciseKind
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.data.PlanStage
import com.lifeassistance.feature.pctrainer.data.TrainingPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

private enum class TrainingPhase {
    INTRO_GREETING,
    INTRO_COUNTDOWN,
    CONTRACT,
    RELAX,
    INTER_SET_REST,
    COMPLETED,
}

data class TrainingUiState(
    val plan: TrainingPlan,
    val stage: PlanStage,
    val headsetState: HeadsetState = HeadsetState.Disconnected,
    val voicePackId: String = "yujie_v5",
    val isMaleModel: Boolean? = null,
)

@HiltViewModel
class PcTrainingViewModel @Inject constructor(
    headsetMonitor: HeadsetMonitor,
    private val repository: PcTrainerRepository,
    voicePackRepository: VoicePackRepository,
    profilePreferences: ProfilePreferencesRepository,
    val voicePlayer: VoicePreviewPlayer,
    val beatTonePlayer: TrainingBeatTonePlayer,
) : ViewModel() {
    private val fallbackPlan = repository.allPlans.first()
    private val fallbackStage = fallbackPlan.stages.first()

    val uiState = combine(
        repository.state,
        headsetMonitor.state,
        voicePackRepository.selectedVoiceId,
        profilePreferences.gender,
    ) { pcState, headset, voiceId, gender ->
        val plan = repository.resolvePlan(pcState, pcState.activePlanId ?: fallbackPlan.id)
        val stage = repository.resolveTodayStage(pcState, plan)
        TrainingUiState(
            plan = plan,
            stage = stage,
            headsetState = headset,
            voicePackId = voiceId,
            isMaleModel = gender != ProfileGender.FEMALE,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrainingUiState(plan = fallbackPlan, stage = fallbackStage),
    )

    suspend fun finishSession(rpeLevel: Int) {
        repository.recordSessionCompleted(rpeLevel)
    }
}

@Composable
fun PcTrainingActiveScreen(
    onExit: () -> Unit,
    viewModel: PcTrainingViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    // The session closes through its explicit exit and completion actions.
    BackHandler {}

    // Lock the workout snapshot once when entering training so DataStore updates never reset mid-session
    val plan = remember(state.plan.id) { state.plan }
    val stage = remember(state.stage.rangeLabel, state.plan.id) { state.stage }
    val exercises = stage.exercises

    var phase by remember { mutableStateOf(TrainingPhase.INTRO_GREETING) }
    var introStep by remember { mutableIntStateOf(3) }
    var exerciseIdx by remember { mutableIntStateOf(0) }
    val currentExercise = exercises.getOrElse(exerciseIdx) { exercises.first() }
    val totalSessionReps = remember(exercises) { exercises.sumOf { it.sets * it.reps }.coerceAtLeast(1) }
    var completedSessionReps by remember { mutableIntStateOf(0) }

    var isPaused by remember { mutableStateOf(false) }
    var currentSet by remember { mutableIntStateOf(1) }
    var currentRep by remember { mutableIntStateOf(1) }
    var phaseTotalMs by remember { mutableIntStateOf(3600) }
    var remainingMs by remember { mutableIntStateOf(3600) }

    var showStopConfirm by remember { mutableStateOf(false) }
    var showRpeDialog by remember { mutableStateOf(false) }
    var rpeSubmitted by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }
    // Always visible when entering a new training session; user can drag or close it
    var showMini3DWindow by remember { mutableStateOf(true) }

    val isHeadsetDisconnected = state.headsetState is HeadsetState.Disconnected

    // Keep screen awake while actively training; restore normal timeout when paused/disconnected/completed/exited
    val hostView = LocalView.current
    val keepScreenOn = !isPaused && !isHeadsetDisconnected && !showStopConfirm && phase != TrainingPhase.COMPLETED
    DisposableEffect(hostView, keepScreenOn) {
        hostView.keepScreenOn = keepScreenOn
        onDispose { hostView.keepScreenOn = false }
    }

    LaunchedEffect(isHeadsetDisconnected) {
        if (isHeadsetDisconnected) {
            viewModel.voicePlayer.stop()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.voicePlayer.stop() }
    }

    // SINGLE unified monotonic-clock engine with 3-tier audio scheduling:
    // P0: Exact-timestamp beat tone (zero vibration, zero delay)
    // P1: Core action cue smoothly staggered 135ms after beat tone (soft fade-out on any tail)
    // P2: Companion coaching cue queued AFTER P1 and strictly duration-budgeted (never truncated!)
    LaunchedEffect(isPaused, isHeadsetDisconnected, showStopConfirm, rpeSubmitted) {
        if (isPaused || isHeadsetDisconnected || showStopConfirm || rpeSubmitted || phase == TrainingPhase.COMPLETED) {
            return@LaunchedEffect
        }

        // Non-repeating cue selector & natural human coaching cadence
        val lastVariant = mutableMapOf<String, Int>()
        fun pickCue(category: String, options: List<VoiceCue>): VoiceCue {
            if (options.size == 1) return options.first()
            val prev = lastVariant[category] ?: -1
            val next = (prev + 1) % options.size
            lastVariant[category] = next
            return options[next]
        }
        val contractVariants = listOf(VoiceCue.CONTRACT, VoiceCue.CONTRACT_2, VoiceCue.CONTRACT_3)
        val relaxVariants = listOf(VoiceCue.RELAX, VoiceCue.RELAX_2, VoiceCue.RELAX_3)
        val reverseRelaxVariants = listOf(VoiceCue.RELAX_2, VoiceCue.RELAX_3)
        val earlyHoldVariants = listOf(VoiceCue.HOLD_EARLY_1, VoiceCue.HOLD_EARLY_2)
        val lateHoldVariants = listOf(VoiceCue.HOLD_LATE_1, VoiceCue.HOLD_LATE_2)
        val antiCompVariants = listOf(VoiceCue.ANTI_COMP, VoiceCue.ANTI_COMP_2)
        val restVariants = listOf(VoiceCue.REST, VoiceCue.REST_2)
        val restChatVariants = listOf(VoiceCue.REST_CHAT_1, VoiceCue.REST_CHAT_2)

        fun playContractTransition(ex: ExerciseBlock, isFirstRepOfEx: Boolean) {
            when (ex.kind) {
                // 逆向凯格尔深呼吸: 2s inhale prep -> gentle countdown/breath tick ONLY, NEVER shout "夹紧"!
                ExerciseKind.REVERSE_RELAX -> {
                    viewModel.beatTonePlayer.play(BeatTone.COUNTDOWN)
                }
                // 爆发训练: crisp 80ms upward tone + strictly "快收" (QUICK_CONTRACT) aligned 100% with UI "⚡ 快收"
                ExerciseKind.QUICK_PULSE -> {
                    viewModel.beatTonePlayer.play(BeatTone.CONTRACT)
                    viewModel.voicePlayer.playActionCue(
                        cue = VoiceCue.QUICK_CONTRACT,
                        voicePackId = state.voicePackId,
                        leadInDelayMs = 55L,
                    )
                }
                // 慢速耐力 / 阶梯组合 / 金字塔递增
                else -> {
                    viewModel.beatTonePlayer.play(BeatTone.CONTRACT)
                    val cue = if (ex.contractSec >= 15 && isFirstRepOfEx) {
                        VoiceCue.LONG_HOLD_START
                    } else {
                        pickCue("contract", contractVariants)
                    }
                    viewModel.voicePlayer.playActionCue(
                        cue = cue,
                        voicePackId = state.voicePackId,
                        leadInDelayMs = 75L,
                    )
                }
            }
        }

        fun playRelaxTransition(
            ex: ExerciseBlock,
            repNum: Int,
            setNum: Int,
        ) {
            viewModel.beatTonePlayer.play(BeatTone.RELAX)
            when (ex.kind) {
                // 爆发训练: crisp 95ms tone + ultra-short "放松" (55ms handoff -> lands right as tone ends)
                ExerciseKind.QUICK_PULSE -> {
                    viewModel.voicePlayer.playActionCue(
                        cue = VoiceCue.RELAX_SHORT,
                        voicePackId = state.voicePackId,
                        leadInDelayMs = 55L,
                    )
                }
                // 逆向凯格尔深呼吸: gentle deep-release cue + optional breathing reminder if budget fits
                ExerciseKind.REVERSE_RELAX -> {
                    viewModel.voicePlayer.playActionCue(
                        cue = pickCue("reverse_relax", reverseRelaxVariants),
                        voicePackId = state.voicePackId,
                        leadInDelayMs = 75L,
                    )
                    if (repNum == 1 || repNum == 3) {
                        viewModel.voicePlayer.enqueueCompanionCueIfFits(
                            cue = VoiceCue.ANTI_COMP_2,
                            voicePackId = state.voicePackId,
                            remainingPhaseMsProvider = { remainingMs.toLong() },
                        )
                    }
                }
                // 慢速耐力 / 阶梯组合 / 金字塔递增:
                // ALWAYS speak a genuine relax cue FIRST (never replaced by coaching!),
                // then queue optional companion cue ONLY if remaining relax time fits its real MP3 duration.
                else -> {
                    viewModel.voicePlayer.playActionCue(
                        cue = pickCue("relax", relaxVariants),
                        voicePackId = state.voicePackId,
                        leadInDelayMs = 75L,
                    )
                    val companionCue: VoiceCue? = when {
                        repNum == 3 && setNum == 1 -> pickCue("anti_comp", antiCompVariants)
                        repNum == (ex.reps / 2) && ex.reps >= 8 && setNum == (ex.sets + 1) / 2 -> VoiceCue.HALFWAY
                        repNum == ex.reps - 1 && setNum == ex.sets -> VoiceCue.LAST_REP
                        else -> null
                    }
                    if (companionCue != null) {
                        viewModel.voicePlayer.enqueueCompanionCueIfFits(
                            cue = companionCue,
                            voicePackId = state.voicePackId,
                            remainingPhaseMsProvider = { remainingMs.toLong() },
                        )
                    }
                }
            }
        }

        // 1A. Opening greeting plays 100% to completion BEFORE 3-2-1 countdown starts (zero overlap!)
        if (phase == TrainingPhase.INTRO_GREETING) {
            viewModel.voicePlayer.playCueAndWait(
                cue = VoiceCue.SESSION_START,
                voicePackId = state.voicePackId,
                extraGapMs = 350L,
            )
            phase = TrainingPhase.INTRO_COUNTDOWN
        }

        // 1B. Synchronized 3-2-1 intro countdown with exact beat tick + smooth voice handoff
        if (phase == TrainingPhase.INTRO_COUNTDOWN) {
            while (introStep >= 1) {
                val cue = when (introStep) {
                    3 -> VoiceCue.COUNTDOWN_3
                    2 -> VoiceCue.COUNTDOWN_2
                    else -> VoiceCue.COUNTDOWN_1
                }
                phaseTotalMs = 1000
                remainingMs = 1000
                viewModel.beatTonePlayer.play(BeatTone.COUNTDOWN)
                viewModel.voicePlayer.playActionCue(cue, state.voicePackId, leadInDelayMs = 55L)
                var stepTick = SystemClock.elapsedRealtime()
                while (remainingMs > 0) {
                    delay(50L)
                    val now = SystemClock.elapsedRealtime()
                    val delta = (now - stepTick).toInt().coerceIn(0, 200)
                    stepTick = now
                    remainingMs = (remainingMs - delta).coerceAtLeast(0)
                }
                introStep -= 1
            }
            val firstEx = exercises.first()
            // If the very first exercise is 爆发训练, deliver pre-set guidance BEFORE fast short cues start!
            if (firstEx.kind == ExerciseKind.QUICK_PULSE) {
                viewModel.voicePlayer.playCueAndWait(
                    cue = VoiceCue.BURST_INTRO,
                    voicePackId = state.voicePackId,
                    extraGapMs = 300L,
                )
            }
            phaseTotalMs = firstEx.contractSec * 1000
            remainingMs = phaseTotalMs
            phase = TrainingPhase.CONTRACT
            playContractTransition(firstEx, isFirstRepOfEx = true)
        }

        // 2. Monotonic wall-clock tick loop with duration-budgeted coaching cues
        var lastTick = SystemClock.elapsedRealtime()
        var midHoldSpoken = false
        var restChatSpoken = false
        var restReadySpoken = false
        var forceLocationSpoken = false
        var repsSinceLastMidCue = 2
        while (phase != TrainingPhase.COMPLETED) {
            delay(50L)
            val now = SystemClock.elapsedRealtime()
            val delta = (now - lastTick).toInt().coerceIn(0, 250)
            lastTick = now
            remainingMs = (remainingMs - delta).coerceAtLeast(0)

            // Spacious inter-set rest companion guidance (strictly duration-budgeted!)
            if (phase == TrainingPhase.INTER_SET_REST && phaseTotalMs >= 15_000) {
                if (!restChatSpoken && remainingMs <= (phaseTotalMs * 0.62f).toInt() && remainingMs > 7_000) {
                    restChatSpoken = true
                    val restCompanion = if (!forceLocationSpoken) {
                        forceLocationSpoken = true
                        VoiceCue.FORCE_LOCATION
                    } else {
                        pickCue("rest_chat", restChatVariants)
                    }
                    viewModel.voicePlayer.enqueueCompanionCueIfFits(
                        cue = restCompanion,
                        voicePackId = state.voicePackId,
                        remainingPhaseMsProvider = { remainingMs.toLong() },
                    )
                } else if (!restReadySpoken && remainingMs <= 4_500 && remainingMs > 1_500) {
                    restReadySpoken = true
                    viewModel.voicePlayer.enqueueCompanionCueIfFits(
                        cue = VoiceCue.REST_READY,
                        voicePackId = state.voicePackId,
                        remainingPhaseMsProvider = { remainingMs.toLong() },
                        breathGapMs = 150L,
                        safetyMarginMs = 450L,
                    )
                }
            }

            // Progress-aware mid-hold coaching (NEVER during QUICK_PULSE or REVERSE_RELAX, and strictly duration-budgeted!)
            val activeEx = exercises.getOrElse(exerciseIdx) { exercises.first() }
            if (
                phase == TrainingPhase.CONTRACT &&
                !midHoldSpoken &&
                activeEx.kind != ExerciseKind.QUICK_PULSE &&
                activeEx.kind != ExerciseKind.REVERSE_RELAX &&
                activeEx.contractSec >= 6 &&
                remainingMs <= phaseTotalMs / 2
            ) {
                midHoldSpoken = true
                val sessionProgress = completedSessionReps.toFloat() / totalSessionReps.toFloat()
                val isLongEnduranceLate = activeEx.contractSec >= 15 && (currentSet >= 2 || currentRep >= 2)
                val shouldSpeakMid = activeEx.contractSec >= 15 || (repsSinceLastMidCue >= 3 && currentRep >= 2)
                if (shouldSpeakMid) {
                    repsSinceLastMidCue = 0
                    val midCue = if (sessionProgress >= 0.65f || isLongEnduranceLate) {
                        pickCue("hold_late", lateHoldVariants)
                    } else {
                        pickCue("hold_early", earlyHoldVariants)
                    }
                    viewModel.voicePlayer.enqueueCompanionCueIfFits(
                        cue = midCue,
                        voicePackId = state.voicePackId,
                        remainingPhaseMsProvider = { remainingMs.toLong() },
                    )
                }
            }

            if (remainingMs == 0) {
                midHoldSpoken = false
                restChatSpoken = false
                restReadySpoken = false
                val ex = exercises.getOrElse(exerciseIdx) { exercises.first() }
                when (phase) {
                    TrainingPhase.CONTRACT -> {
                        completedSessionReps += 1
                        repsSinceLastMidCue += 1
                        phaseTotalMs = ex.relaxSec * 1000
                        remainingMs = phaseTotalMs
                        phase = TrainingPhase.RELAX
                        playRelaxTransition(ex = ex, repNum = currentRep, setNum = currentSet)
                    }

                    TrainingPhase.RELAX -> {
                        if (currentRep < ex.reps) {
                            currentRep += 1
                            phaseTotalMs = ex.contractSec * 1000
                            remainingMs = phaseTotalMs
                            phase = TrainingPhase.CONTRACT
                            playContractTransition(ex, isFirstRepOfEx = false)
                        } else if (currentSet < ex.sets) {
                            currentSet += 1
                            currentRep = 1
                            phaseTotalMs = ex.restBetweenSetsSec * 1000
                            remainingMs = phaseTotalMs
                            phase = TrainingPhase.INTER_SET_REST
                            viewModel.beatTonePlayer.play(BeatTone.REST_OR_COMPLETE)
                            viewModel.voicePlayer.playActionCue(
                                cue = pickCue("rest", restVariants),
                                voicePackId = state.voicePackId,
                                leadInDelayMs = 120L,
                            )
                        } else if (exerciseIdx < exercises.lastIndex) {
                            exerciseIdx += 1
                            currentSet = 1
                            currentRep = 1
                            phaseTotalMs = 20_000
                            remainingMs = phaseTotalMs
                            phase = TrainingPhase.INTER_SET_REST
                            viewModel.beatTonePlayer.play(BeatTone.REST_OR_COMPLETE)
                            val upcomingEx = exercises.getOrElse(exerciseIdx) { exercises.first() }
                            if (upcomingEx.kind == ExerciseKind.QUICK_PULSE) {
                                viewModel.voicePlayer.playActionCue(
                                    cue = VoiceCue.BURST_INTRO,
                                    voicePackId = state.voicePackId,
                                    leadInDelayMs = 120L,
                                )
                            } else {
                                viewModel.voicePlayer.playActionCue(
                                    cue = pickCue("rest", restVariants),
                                    voicePackId = state.voicePackId,
                                    leadInDelayMs = 120L,
                                )
                            }
                        } else {
                            phase = TrainingPhase.COMPLETED
                            viewModel.beatTonePlayer.play(BeatTone.REST_OR_COMPLETE)
                            viewModel.voicePlayer.playActionCue(
                                cue = VoiceCue.COMPLETE,
                                voicePackId = state.voicePackId,
                                leadInDelayMs = 120L,
                            )
                            showRpeDialog = true
                            break
                        }
                    }

                    TrainingPhase.INTER_SET_REST -> {
                        val nextEx = exercises.getOrElse(exerciseIdx) { exercises.first() }
                        phaseTotalMs = nextEx.contractSec * 1000
                        remainingMs = phaseTotalMs
                        phase = TrainingPhase.CONTRACT
                        playContractTransition(nextEx, isFirstRepOfEx = true)
                    }

                    else -> break
                }
                lastTick = SystemClock.elapsedRealtime()
            }
        }
    }

    val ringProgress = when (phase) {
        TrainingPhase.INTRO_GREETING -> 0.08f
        TrainingPhase.COMPLETED -> 1f
        // Unified smooth continuous sweep for BOTH 3-2-1 countdown AND active training phases!
        else -> (1f - remainingMs.toFloat() / phaseTotalMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    }

    val primary = MaterialTheme.colorScheme.primary
    val accentCyan = Color(0xFF38BDF8)
    val restAmber = Color(0xFFF59E0B)
    val activeColor = when (phase) {
        TrainingPhase.INTRO_GREETING, TrainingPhase.INTRO_COUNTDOWN, TrainingPhase.INTER_SET_REST -> restAmber
        TrainingPhase.CONTRACT, TrainingPhase.COMPLETED -> primary
        TrainingPhase.RELAX -> accentCyan
    }

    val barTransition = rememberInfiniteTransition(label = "eq")
    val barPulse by barTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "barPulse",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        val blurModifier = if (isHeadsetDisconnected && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(12.dp)
        } else {
            Modifier
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            modifier = blurModifier,
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(bottom = innerPadding.calculateBottomPadding())
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "${plan.name} · ${stage.rangeLabel}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "动作 ${exerciseIdx + 1}/${exercises.size} · ${currentExercise.name}（${currentExercise.posture}）",
                        style = MaterialTheme.typography.labelMedium,
                        color = primary,
                    )
                }

                // Center timer ring with short, crisp cues ("夹紧" / "放松" / "休息")
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = when (phase) {
                            TrainingPhase.INTRO_GREETING -> "语音引导中 · ${currentExercise.posture}"
                            TrainingPhase.INTRO_COUNTDOWN -> "准备倒计时 · ${currentExercise.posture}"
                            TrainingPhase.INTER_SET_REST -> "组间休息 · 下一组 ${currentSet}/${currentExercise.sets}"
                            TrainingPhase.COMPLETED -> "今日训练已完成"
                            else -> "第 $currentSet / ${currentExercise.sets} 组 · 第 $currentRep / ${currentExercise.reps} 次"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Box(
                        modifier = Modifier.size(214.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 11.dp.toPx()
                            drawArc(
                                color = Color(0xFF232C3A),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = activeColor,
                                startAngle = -90f,
                                sweepAngle = 360f * ringProgress,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (phase == TrainingPhase.INTRO_GREETING) {
                                Text(
                                    text = "🎙 语音引导",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = activeColor,
                                )
                                Text(
                                    text = "准备",
                                    style = TextStyle(
                                        fontSize = 42.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                    ),
                                )
                            } else if (phase == TrainingPhase.INTRO_COUNTDOWN) {
                                Text(
                                    text = "准备",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = activeColor,
                                )
                                Text(
                                    text = "${introStep.coerceAtLeast(1)}",
                                    style = TextStyle(
                                        fontSize = 56.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.height(22.dp),
                                ) {
                                    listOf(0.55f, 0.85f, 1.0f, 0.85f, 0.55f).forEachIndexed { idx, factor ->
                                        val heightFraction = (factor * (if (idx % 2 == 0) barPulse else 1.25f - barPulse)).coerceIn(0.3f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .fillMaxHeight(heightFraction)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(activeColor),
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = when (phase) {
                                        TrainingPhase.CONTRACT -> when (currentExercise.kind) {
                                            ExerciseKind.QUICK_PULSE -> "⚡ 快收"
                                            ExerciseKind.REVERSE_RELAX -> "🌬️ 轻吸准备"
                                            else -> "▲ 夹紧"
                                        }
                                        TrainingPhase.RELAX -> when (currentExercise.kind) {
                                            ExerciseKind.REVERSE_RELAX -> "▼ 深度舒展"
                                            else -> "▼ 放松"
                                        }
                                        TrainingPhase.INTER_SET_REST -> "🌿 休息"
                                        else -> "✓ 完成"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = activeColor,
                                )
                                Text(
                                    text = String.format(Locale.US, "00:%04.1f", remainingMs / 1000f),
                                    style = TextStyle(
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        fontFeatureSettings = "tnum",
                                    ),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.height(22.dp),
                                ) {
                                    listOf(0.55f, 0.85f, 1.0f, 0.85f, 0.55f).forEachIndexed { idx, factor ->
                                        val heightFraction = if (isPaused || phase == TrainingPhase.COMPLETED) {
                                            0.3f
                                        } else {
                                            (factor * (if (idx % 2 == 0) barPulse else 1.25f - barPulse)).coerceIn(0.3f, 1f)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .fillMaxHeight(heightFraction)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(activeColor),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Middle cards: clean short action cue
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "${currentExercise.name} (${currentExercise.reps} 次)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentCyan,
                                )
                                Text(
                                    text = when (phase) {
                                        TrainingPhase.CONTRACT -> when (currentExercise.kind) {
                                            ExerciseKind.REVERSE_RELAX -> "下一拍：深度舒展 ${currentExercise.relaxSec}s"
                                            else -> "下一拍：放松 ${currentExercise.relaxSec}s"
                                        }
                                        TrainingPhase.INTER_SET_REST -> when (currentExercise.kind) {
                                            ExerciseKind.QUICK_PULSE -> "恢复后：快收 ${currentExercise.contractSec}s"
                                            ExerciseKind.REVERSE_RELAX -> "恢复后：轻吸准备 ${currentExercise.contractSec}s"
                                            else -> "恢复后：夹紧 ${currentExercise.contractSec}s"
                                        }
                                        else -> when (currentExercise.kind) {
                                            ExerciseKind.QUICK_PULSE -> "下一拍：快收 ${currentExercise.contractSec}s"
                                            ExerciseKind.REVERSE_RELAX -> "下一拍：轻吸准备 ${currentExercise.contractSec}s"
                                            else -> "下一拍：夹紧 ${currentExercise.contractSec}s"
                                        }
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                for (i in 1..currentExercise.reps) {
                                    val segColor = when {
                                        phase == TrainingPhase.INTRO_GREETING || phase == TrainingPhase.INTRO_COUNTDOWN || phase == TrainingPhase.INTER_SET_REST ->
                                            MaterialTheme.colorScheme.surfaceVariant
                                        i < currentRep -> primary
                                        i == currentRep -> accentCyan
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    }
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp))
                                            .background(segColor),
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = activeColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, activeColor),
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = when (phase) {
                                            TrainingPhase.CONTRACT -> "▲"
                                            TrainingPhase.RELAX -> "▼"
                                            else -> "🌿"
                                        },
                                        fontSize = 16.sp,
                                        color = Color.White,
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = when (phase) {
                                        TrainingPhase.CONTRACT -> when (currentExercise.kind) {
                                            ExerciseKind.QUICK_PULSE -> "快收爆发"
                                            ExerciseKind.REVERSE_RELAX -> "轻吸准备"
                                            else -> "夹紧"
                                        }
                                        TrainingPhase.RELAX -> when (currentExercise.kind) {
                                            ExerciseKind.REVERSE_RELAX -> "深度舒展"
                                            else -> "放松"
                                        }
                                        TrainingPhase.INTER_SET_REST -> "组间休息"
                                        TrainingPhase.INTRO_GREETING -> "语音引导中"
                                        TrainingPhase.INTRO_COUNTDOWN -> "准备开始"
                                        TrainingPhase.COMPLETED -> "已完成"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = activeColor,
                                )
                                Text(
                                    text = currentExercise.cueHint,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Bottom 2-button bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF28151B))
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        val job = scope.launch {
                                            val totalSteps = 24
                                            for (s in 1..totalSteps) {
                                                delay(50L)
                                                holdProgress = s / totalSteps.toFloat()
                                            }
                                            showStopConfirm = true
                                            holdProgress = 0f
                                        }
                                        tryAwaitRelease()
                                        job.cancel()
                                        holdProgress = 0f
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (holdProgress > 0f) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .fillMaxHeight()
                                    .fillMaxWidth(holdProgress)
                                    .background(Color(0xFFEF4444).copy(alpha = 0.45f)),
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.Transparent,
                            border = BorderStroke(1.dp, Color(0xFF7F1D1D)),
                            modifier = Modifier.fillMaxSize(),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = if (holdProgress > 0f) "蓄力终止..." else "长按终止",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF87171),
                                )
                            }
                        }
                    }

                    Button(
                        enabled = phase != TrainingPhase.INTRO_GREETING && phase != TrainingPhase.INTRO_COUNTDOWN && phase != TrainingPhase.COMPLETED,
                        onClick = { isPaused = !isPaused },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(50.dp),
                    ) {
                        Text(
                            text = if (isPaused) "▶ 继续训练" else "⏸ 暂停",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }

        // Draggable, closable 3D pelvic floor muscle motion mini window (shown every time user enters training)
        val isMaleModel = state.isMaleModel
        if (showMini3DWindow && !isHeadsetDisconnected && isMaleModel != null) {
            DraggableMini3DWindow(
                isMale = isMaleModel,
                onClose = { showMini3DWindow = false },
            )
        }

        if (isHeadsetDisconnected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.74f)),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, Color(0xFFEF4444)),
                    modifier = Modifier.padding(horizontal = 24.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HeadsetOff,
                            contentDescription = null,
                            tint = Color(0xFFF87171),
                            modifier = Modifier.size(40.dp),
                        )
                        Text(
                            text = "耳机已断开 · 已自动静音暂停",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "为防止外放社死，计时器与语音已 0ms 冻结。重新连接蓝牙或有线耳机后将自动恢复。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        TextButton(onClick = onExit) {
                            Text("退出训练")
                        }
                    }
                }
            }
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            properties = DialogProperties(dismissOnBackPress = false),
            title = { Text("确认终止本次训练？") },
            text = {
                Text("当前进度：${currentExercise.name} 第 $currentSet/${currentExercise.sets} 组。提前终止不会计入今日打卡。")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStopConfirm = false
                        onExit()
                    },
                ) {
                    Text("确认终止", color = Color(0xFFF87171))
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) {
                    Text("继续训练")
                }
            },
        )
    }

    if (showRpeDialog && !rpeSubmitted) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("🎉 今日课表已圆满完成") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("已自动记录今日打卡（日历标绿）。请选择本次体感，系统将自动联动调整下次强度：")
                    listOf(
                        0 to "😌 太轻松（下次耐力组自动 +1s）",
                        1 to "👍 刚刚好（保持当前科学负荷）",
                        2 to "🥵 有点吃力（下次耐力组自动 -1s）",
                    ).forEach { (level, label) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    if (!rpeSubmitted) {
                                        rpeSubmitted = true
                                        showRpeDialog = false
                                        scope.launch {
                                            viewModel.finishSession(level)
                                            onExit()
                                        }
                                    }
                                },
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {},
        )
    }
}

@Composable
private fun DraggableMini3DWindow(
    isMale: Boolean,
    onClose: () -> Unit,
) {
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        val windowWidthDp = minOf(111.dp, maxWidth)
        val windowHeightDp = minOf(123.dp, maxHeight)
        val maxWidthPx = with(density) { (maxWidth - windowWidthDp - 12.dp).coerceAtLeast(0.dp).toPx() }
        val maxHeightPx = with(density) { (maxHeight - windowHeightDp - 12.dp).coerceAtLeast(0.dp).toPx() }
        val initialX = with(density) { (maxWidth - windowWidthDp - 16.dp).coerceAtLeast(0.dp).toPx() }
        val initialY = with(density) { 86.dp.toPx().coerceAtMost(maxHeightPx) }

        var offsetX by remember(maxWidthPx) { mutableFloatStateOf(initialX) }
        var offsetY by remember(maxHeightPx) { mutableFloatStateOf(initialY) }

        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF090E1E),
            border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)),
            shadowElevation = 10.dp,
            modifier = Modifier
                .offset { IntOffset(offsetX.roundToInt(), offsetY.roundToInt()) }
                .size(width = windowWidthDp, height = windowHeightDp),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .background(Color(0xFF111A2E)),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier.weight(1f).fillMaxHeight()
                            .semantics { contentDescription = "拖动三维小窗" }
                            .pointerInput(maxWidthPx, maxHeightPx) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    offsetX = (offsetX + dragAmount.x).coerceIn(0f, maxWidthPx)
                                    offsetY = (offsetY + dragAmount.y).coerceIn(0f, maxHeightPx)
                                }
                            }
                            .padding(start = 8.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        Text(
                            text = "☰ 3D 发力",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF94A3B8),
                            maxLines = 1,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "关闭小窗",
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(13.dp),
                        )
                    }
                }

                PelvicFloor3DWebView(
                    page = PelvicFloorPage.TRAINING,
                    isMale = isMale,
                    resetTrigger = 0,
                    mini = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .semantics { contentDescription = if (isMale) "男性三维训练动画" else "女性三维训练动画" },
                )
            }
        }
    }
}
