package com.lifeassistance.feature.pctrainer.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.audio.HeadsetMonitor
import com.lifeassistance.core.audio.HeadsetState
import com.lifeassistance.core.audio.VoicePackRepository
import com.lifeassistance.core.audio.VoicePreviewPlayer
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.data.TrainingPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

data class TrainingUiState(
    val plan: TrainingPlan,
    val headsetState: HeadsetState = HeadsetState.Connected("蓝牙耳机", com.lifeassistance.core.audio.HeadsetType.BLUETOOTH),
    val voicePackId: String = "yujie_v1",
)

@HiltViewModel
class PcTrainingViewModel @Inject constructor(
    headsetMonitor: HeadsetMonitor,
    private val repository: PcTrainerRepository,
    voicePackRepository: VoicePackRepository,
    val voicePlayer: VoicePreviewPlayer,
) : ViewModel() {
    val uiState = combine(
        repository.state,
        headsetMonitor.state,
        voicePackRepository.selectedVoiceId,
    ) { pcState, headset, voiceId ->
        TrainingUiState(
            plan = repository.resolvePlan(pcState),
            headsetState = headset,
            voicePackId = voiceId,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TrainingUiState(plan = repository.allPlans[2]),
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
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val plan = state.plan
    var isPaused by remember { mutableStateOf(false) }
    var isContracting by remember { mutableStateOf(true) }
    var currentSet by remember { mutableIntStateOf(1) }
    var currentRep by remember { mutableIntStateOf(1) }
    var remainingMs by remember(plan.contractSec) { mutableIntStateOf(plan.contractSec * 1000) }
    var simulatedDisconnect by remember { mutableStateOf(false) }

    var showStopConfirm by remember { mutableStateOf(false) }
    var showRpeDialog by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    val isHeadsetDisconnected = state.headsetState is HeadsetState.Disconnected || simulatedDisconnect

    // 0ms immediate mute + freeze on headset disconnect
    LaunchedEffect(isHeadsetDisconnected) {
        if (isHeadsetDisconnected) {
            viewModel.voicePlayer.stop()
        }
    }

    DisposableEffect(Unit) {
        onDispose { viewModel.voicePlayer.stop() }
    }

    // Main training cadence loop
    LaunchedEffect(isPaused, isHeadsetDisconnected, showStopConfirm, showRpeDialog, plan.id) {
        if (isPaused || isHeadsetDisconnected || showStopConfirm || showRpeDialog) return@LaunchedEffect
        @Suppress("DEPRECATION")
        val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator

        while (true) {
            delay(100L)
            remainingMs -= 100
            if (remainingMs <= 0) {
                if (isContracting) {
                    isContracting = false
                    remainingMs = plan.relaxSec * 1000
                    vibrator?.vibrate(VibrationEffect.createOneShot(80, 90))
                    viewModel.voicePlayer.speakCue("彻底放松", state.voicePackId)
                } else {
                    if (currentRep < plan.repsPerSet) {
                        currentRep += 1
                    } else if (currentSet < plan.totalSets) {
                        currentSet += 1
                        currentRep = 1
                    } else {
                        showRpeDialog = true
                        break
                    }
                    isContracting = true
                    remainingMs = plan.contractSec * 1000
                    vibrator?.vibrate(VibrationEffect.createOneShot(45, 220))
                    viewModel.voicePlayer.speakCue("用力夹紧上提", state.voicePackId)
                }
            }
        }
    }

    val phaseDurationMs = (if (isContracting) plan.contractSec else plan.relaxSec) * 1000
    val ringProgress = (1f - remainingMs.toFloat() / phaseDurationMs.coerceAtLeast(1)).coerceIn(0f, 1f)
    val primary = MaterialTheme.colorScheme.primary
    val accentCyan = Color(0xFF38BDF8)
    val activeColor = if (isContracting) primary else accentCyan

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
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Top bar matching 04_training_active.png (NO voice switcher during training)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF2B141A),
                            border = BorderStroke(1.dp, Color(0xFF7F1D1D)),
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showStopConfirm = true },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "退出",
                                    tint = Color(0xFFF87171),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = plan.shortCode.replace(" · ", " "),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    // Headset disconnect protection indicator / quick test trigger
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { simulatedDisconnect = true },
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.HeadsetOff,
                                contentDescription = "断连保护测试",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }

                // Set & Rep indicator + circular timer ring
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(
                        text = "第 $currentSet / ${plan.totalSets} 组 · 第 $currentRep 次${if (isContracting) "收缩" else "放松"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Box(
                        modifier = Modifier.size(210.dp),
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
                            Text(
                                text = if (isContracting) "▲ 用力夹紧上提" else "▼ 彻底放松下沉",
                                style = MaterialTheme.typography.labelMedium,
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
                            // 5 animated breath equalizer bars
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.height(22.dp),
                            ) {
                                listOf(0.55f, 0.85f, 1.0f, 0.85f, 0.55f).forEachIndexed { idx, factor ->
                                    val heightFraction = if (isPaused) {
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

                // Middle cards: 10-rep sequence + real-time direction & anti-compensation card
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
                                    text = "本组动作序列 (${plan.repsPerSet} 次)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = accentCyan,
                                )
                                Text(
                                    text = if (isContracting) "下一拍：彻底放松 ${plan.relaxSec}s" else "下一拍：用力夹紧 ${plan.contractSec}s",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                for (i in 1..plan.repsPerSet) {
                                    val segColor = when {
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
                                        text = if (isContracting) "▲" else "▼",
                                        fontSize = 16.sp,
                                        color = Color.White,
                                    )
                                }
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = if (isContracting) "呼气 · PC 肌向上悬吊夹紧" else "吸气 · 盆底彻底下沉放松",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = activeColor,
                                )
                                Text(
                                    text = "纠偏：小腹与臀部保持完全松软",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                // Bottom 3-button bar matching 04_training_active.png
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    // Long-press 1.2s to stop with charging fill bar
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF28151B))
                            .pointerInput(Unit) {
                                detectTapGestures(
                                    onPress = {
                                        val job = scope.launch {
                                            val totalSteps = 24 // 24 * 50ms = 1200ms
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
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFF87171),
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { isPaused = !isPaused },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1.15f)
                            .height(48.dp),
                    ) {
                        Text(
                            text = if (isPaused) "▶ 继续" else "⏸ 暂停",
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Button(
                        onClick = { showRpeDialog = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(0.95f)
                            .height(48.dp),
                    ) {
                        Text("完成", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Anti-awkwardness disconnect overlay
        if (isHeadsetDisconnected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.72f)),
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
                            text = "为防止外放社死，计时器与语音已 0ms 冻结。重新连接耳机后即可恢复训练。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (simulatedDisconnect) {
                                Button(onClick = { simulatedDisconnect = false }) {
                                    Text("恢复模拟连接")
                                }
                            }
                            TextButton(onClick = onExit) {
                                Text("退出训练")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text("确认终止本次训练？") },
            text = { Text("当前进度为第 $currentSet/${plan.totalSets} 组，终止后本次训练记录将不会计入完成。") },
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

    if (showRpeDialog) {
        AlertDialog(
            onDismissRequest = { showRpeDialog = false },
            title = { Text("🎉 训练完成 · 体感反馈") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("请选择本次训练的体感强度，系统将自动微调下次负荷：")
                    listOf(
                        0 to "😌 太轻松（下次适当加量 +1s）",
                        1 to "👍 刚刚好（保持当前科学节奏）",
                        2 to "🥵 有点吃力（下次自动降载保护）",
                    ).forEach { (level, label) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    scope.launch {
                                        viewModel.finishSession(level)
                                        showRpeDialog = false
                                        onExit()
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
