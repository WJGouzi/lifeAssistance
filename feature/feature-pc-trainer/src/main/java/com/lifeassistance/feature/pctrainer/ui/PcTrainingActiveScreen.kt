package com.lifeassistance.feature.pctrainer.ui

import android.os.Build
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
import androidx.compose.material.icons.rounded.CloseFullscreen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeassistance.core.ui.ProfileGender
import com.lifeassistance.core.ui.ProfilePreferencesRepository
import com.lifeassistance.feature.pctrainer.data.ExerciseKind
import com.lifeassistance.feature.pctrainer.training.PcTrainingSession
import com.lifeassistance.feature.pctrainer.training.TrainingPhase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import kotlin.math.roundToInt

@HiltViewModel
class PcTrainingViewModel @Inject constructor(
    private val training: PcTrainingSession,
    profilePreferences: ProfilePreferencesRepository,
) : ViewModel() {
    internal val session = training.state
    val gender = profilePreferences.gender

    fun togglePause() = training.togglePause()

    fun setStopConfirmation(open: Boolean) = training.setStopConfirmation(open)

    fun stop() = training.stop()

    fun submitFeedback(level: Int) = training.submitFeedback(level)
}

@Composable
fun PcTrainingActiveScreen(
    onExit: () -> Unit,
    onMinimize: () -> Unit,
    viewModel: PcTrainingViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val gender by viewModel.gender.collectAsStateWithLifecycle(initialValue = null)
    val scope = rememberCoroutineScope()

    BackHandler {}
    val state = session
    LaunchedEffect(state == null) {
        if (state == null) onExit()
    }
    if (state == null) return

    val (phase, introStep, exerciseIdx, currentSet, currentRep, phaseTotalMs, remainingMs) = state.progress
    val plan = state.plan
    val stage = state.stage
    val exercises = stage.exercises
    val currentExercise = exercises[exerciseIdx]
    val isPaused = state.isPaused
    val showStopConfirm = state.isStopConfirmationOpen
    val isHeadsetDisconnected = state.isHeadsetDisconnected && phase != TrainingPhase.COMPLETED
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var showMini3DWindow by remember { mutableStateOf(true) }

    val hostView = LocalView.current
    val keepScreenOn = !state.isBlocked && phase != TrainingPhase.COMPLETED
    DisposableEffect(hostView, keepScreenOn) {
        hostView.keepScreenOn = keepScreenOn
        onDispose { hostView.keepScreenOn = false }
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
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "${plan.name} · ${stage.rangeLabel}",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        MinimizeTrainingButton(onMinimize, iconSize = 16.8.dp)
                    }
                    Text(
                        text = "动作 ${exerciseIdx + 1}/${exercises.size} · ${currentExercise.name}（${currentExercise.posture}）",
                        style = MaterialTheme.typography.labelMedium,
                        color = primary,
                    )
                }

                // Center timer ring with the same short cues as the voice pack
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Text(
                        text = when (phase) {
                            TrainingPhase.INTRO_GREETING -> "语音引导中 · ${currentExercise.posture}"
                            TrainingPhase.INTRO_COUNTDOWN -> "准备倒计时 · ${currentExercise.posture}"
                            TrainingPhase.INTER_SET_REST -> "组间休息 · 下一组 ${currentSet}/${currentExercise.sets}"
                            TrainingPhase.COMPLETED -> "本次训练任务全部完成"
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
                                            ExerciseKind.REVERSE_RELAX -> "🌬️ 轻吸"
                                            else -> "▲ 收"
                                        }
                                        TrainingPhase.RELAX -> "▼ 放"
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
                                        TrainingPhase.CONTRACT -> if (currentExercise.hasGroupRestAfter(currentSet, currentRep)) {
                                            "下一拍：组休 ${currentExercise.groupRestSec}s"
                                        } else {
                                            "下一拍：放 ${currentExercise.relaxSec}s"
                                        }
                                        TrainingPhase.INTER_SET_REST -> when (currentExercise.kind) {
                                            ExerciseKind.REVERSE_RELAX -> "恢复后：轻吸 ${currentExercise.contractSec}s"
                                            else -> "恢复后：收 ${currentExercise.contractSec}s"
                                        }
                                        else -> when (currentExercise.kind) {
                                            ExerciseKind.REVERSE_RELAX -> "下一拍：轻吸 ${currentExercise.contractSec}s"
                                            else -> "下一拍：收 ${currentExercise.contractSec}s"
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
                                            ExerciseKind.REVERSE_RELAX -> "轻吸"
                                            else -> "收"
                                        }
                                        TrainingPhase.RELAX -> "放"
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
                                    text = if (currentExercise.kind == ExerciseKind.REVERSE_RELAX) {
                                        "轻吸和放两拍都保持盆底放松。${currentExercise.cueHint}"
                                    } else {
                                        currentExercise.cueHint
                                    },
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
                                            viewModel.setStopConfirmation(true)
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
                        enabled = phase != TrainingPhase.COMPLETED && (isPaused ||
                            (phase != TrainingPhase.INTRO_GREETING && phase != TrainingPhase.INTRO_COUNTDOWN)),
                        onClick = viewModel::togglePause,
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
        if (showMini3DWindow && !isHeadsetDisconnected) {
            DraggableMini3DWindow(
                isMale = (plan.audience ?: gender) != ProfileGender.FEMALE,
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
                            text = "训练已暂停，语音已停止。重新连接蓝牙或有线耳机后可继续训练。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        MinimizeTrainingButton(onMinimize)
                        TextButton(onClick = viewModel::stop) {
                            Text("退出训练")
                        }
                    }
                }
            }
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { viewModel.setStopConfirmation(false) },
            properties = DialogProperties(dismissOnBackPress = false),
            title = { Text("确认终止本次训练？") },
            text = {
                Text("当前进度：${currentExercise.name} 第 $currentSet/${currentExercise.sets} 组。提前终止不会计入今日打卡。")
            },
            confirmButton = {
                TextButton(
                    onClick = viewModel::stop,
                ) {
                    Text("确认终止", color = Color(0xFFF87171))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setStopConfirmation(false) }) {
                    Text("继续训练")
                }
            },
        )
    }

    if (phase == TrainingPhase.COMPLETED) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text("本次训练任务全部完成") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        if (exercises.any { it.acceptsTimingFeedback }) {
                            "选择体感后保存打卡。下次可调主练的收放各加减 1 秒，达到上下限时保持。"
                        } else {
                            "选择本次体感后保存打卡。下次沿用课表节拍。"
                        },
                    )
                    if (state.feedbackError) {
                        Text("保存失败，请重新选择体感。", color = MaterialTheme.colorScheme.error)
                    }
                    listOf(
                        0 to "😌 太轻松",
                        1 to "👍 刚刚好",
                        2 to "🥵 有点吃力",
                    ).forEach { (level, label) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !state.isSavingFeedback) { viewModel.submitFeedback(level) },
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
private fun MinimizeTrainingButton(onMinimize: () -> Unit, iconSize: Dp = 24.dp) {
    IconButton(onClick = onMinimize) {
        Icon(
            imageVector = Icons.Rounded.CloseFullscreen,
            contentDescription = "收起训练",
            modifier = Modifier.size(iconSize),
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
        val windowWidthDp = minOf(TrainingPreviewWidth, maxWidth)
        val windowHeightDp = minOf(TrainingPreviewHeight, maxHeight)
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
