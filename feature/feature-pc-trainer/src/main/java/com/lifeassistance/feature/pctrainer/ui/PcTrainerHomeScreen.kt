package com.lifeassistance.feature.pctrainer.ui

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headset
import androidx.compose.material.icons.rounded.HeadsetOff
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.audio.HeadsetMonitor
import com.lifeassistance.core.audio.HeadsetState
import com.lifeassistance.core.audio.VoicePack
import com.lifeassistance.core.audio.VoicePackRepository
import com.lifeassistance.core.ui.BackNavigationButton
import com.lifeassistance.feature.pctrainer.R
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.data.PcTrainerState
import com.lifeassistance.feature.pctrainer.data.PlanStage
import com.lifeassistance.feature.pctrainer.data.TrainingPlan
import com.lifeassistance.feature.pctrainer.training.PcTrainingSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import javax.inject.Inject

data class PcHomeUiState(
    val headsetState: HeadsetState = HeadsetState.Disconnected,
    val activeVoice: VoicePack? = null,
    val allVoices: List<VoicePack> = emptyList(),
    val pcState: PcTrainerState = PcTrainerState(),
    val activePlan: TrainingPlan? = null,
    val todayStage: PlanStage? = null,
)

@HiltViewModel
class PcTrainerHomeViewModel @Inject constructor(
    headsetMonitor: HeadsetMonitor,
    private val voicePackRepository: VoicePackRepository,
    private val pcTrainerRepository: PcTrainerRepository,
    private val training: PcTrainingSession,
) : ViewModel() {
    val hasTrainingSession = training.hasSession
    val uiState = combine(
        headsetMonitor.state,
        voicePackRepository.packs,
        voicePackRepository.selectedVoiceId,
        pcTrainerRepository.state,
    ) { headset, packs, selectedId, pcState ->
        val plan = pcTrainerRepository.resolveActivePlan(pcState)
        val todayStage = plan?.let { pcTrainerRepository.resolveTodayStage(pcState, it) }
        PcHomeUiState(
            headsetState = headset,
            activeVoice = packs.firstOrNull { it.id == selectedId } ?: packs.firstOrNull(),
            allVoices = packs,
            pcState = pcState,
            activePlan = plan,
            todayStage = todayStage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PcHomeUiState(),
    )

    suspend fun startTraining(): Boolean {
        if (training.isActive) return true
        val pcState = pcTrainerRepository.state.first()
        val plan = pcTrainerRepository.resolveActivePlan(pcState) ?: return false
        val stage = pcTrainerRepository.resolveTodayStage(pcState, plan)
        return training.start(plan, stage, uiState.value.activeVoice?.id ?: "yujie_v5")
    }

    fun selectVoice(packId: String) {
        viewModelScope.launch { voicePackRepository.selectVoicePack(packId) }
    }

    suspend fun downloadAndSelectVoice(pack: VoicePack): Result<Unit> {
        val res = voicePackRepository.downloadVoicePack(pack) {}
        if (res.isSuccess) {
            voicePackRepository.selectVoicePack(pack.id)
        }
        return res
    }

    suspend fun resetActivePlanProgress() {
        if (!training.isActive) pcTrainerRepository.resetActivePlanProgress()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PcTrainerHomeScreen(
    onBack: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenTutorial: () -> Unit,
    onStartTraining: () -> Unit,
    viewModel: PcTrainerHomeViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val hasTrainingSession by viewModel.hasTrainingSession.collectAsStateWithLifecycle(initialValue = false)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showStartConfirmDialog by remember { mutableStateOf(false) }
    var showHeadsetGateDialog by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showCalendarSheet by remember { mutableStateOf(false) }
    var showResetProgressConfirmDialog by remember { mutableStateOf(false) }
    var startHoldProgress by remember { mutableFloatStateOf(0f) }

    fun startTraining() {
        scope.launch {
            val started = try {
                viewModel.startTraining()
            } catch (_: java.io.IOException) {
                false
            }
            if (started) {
                onStartTraining()
            } else {
                snackbarHostState.showSnackbar("无法开始训练，请检查当前计划与耳机连接")
            }
        }
    }

    // Auto-unlock and start training the moment a headset connects while the gate dialog is open
    LaunchedEffect(state.headsetState, showHeadsetGateDialog) {
        if (showHeadsetGateDialog && state.headsetState is HeadsetState.Connected) {
            showHeadsetGateDialog = false
            startTraining()
        }
    }

    val plan = state.activePlan
    val todayStage = state.todayStage
    val connected = state.headsetState as? HeadsetState.Connected
    val primary = MaterialTheme.colorScheme.primary
    val trainedDays = plan?.let(state.pcState::completedDaysFor) ?: 0

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BackNavigationButton(onBack = onBack)
                    Text(
                        text = "PC 肌训练",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onOpenPlans,
                        modifier = Modifier
                            .size(38.dp)
                            .semantics { contentDescription = "切换计划" },
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_training_plan_cards),
                            contentDescription = null,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(
                        onClick = onOpenReminders,
                        modifier = Modifier
                            .size(38.dp)
                            .semantics { contentDescription = "时间设置" },
                    ) {
                        Text("⏰", fontSize = 16.sp)
                    }
                }
            }

            // Main hero glass container
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    primary.copy(alpha = 0.08f),
                                    MaterialTheme.colorScheme.surface,
                                )
                            )
                        )
                        .padding(16.dp),
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Top info header: Plan badge (opens Training Calendar Sheet per 3.3!) + Voice selector
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = primary.copy(alpha = 0.10f),
                                    border = BorderStroke(1.dp, primary.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .weight(1f, fill = false)
                                        .padding(end = 8.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showCalendarSheet = true },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    ) {
                                        Text(
                                            text = if (plan != null) {
                                                "${plan.tabLabel} · $trainedDays/${plan.totalDays}天"
                                            } else {
                                                "尚未选择计划"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .widthIn(min = 84.dp, max = 148.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showVoiceSheet = true },
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = null,
                                            tint = primary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = state.activeVoice?.name ?: "御姐风",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false),
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }

                            Text(
                                text = if (plan != null && todayStage != null) {
                                    "今日课表（${todayStage.rangeLabel}）：${todayStage.title} · ${todayStage.exercises.size} 项动作 (${todayStage.totalMinutesText})"
                                } else {
                                    when {
                                        state.pcState.profileGender == null -> "请先在系统设置中选择性别，再启用对应训练计划"
                                        state.pcState.activePlanId != null -> "请在「切换计划」中启用与系统性别一致的版本"
                                        else -> "请先在「切换计划」中启用训练计划"
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Central glowing circular Start button: LONG-PRESS (0.8s) + CONFIRM (per 3.4!)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(216.dp),
                        ) {
                            // Outer charging ring when holding
                            if (startHoldProgress > 0f) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawArc(
                                        color = Color.White,
                                        startAngle = -90f,
                                        sweepAngle = 360f * startHoldProgress,
                                        useCenter = false,
                                        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
                                    )
                                }
                            }

                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(200.dp)
                                    .shadow(
                                        elevation = 26.dp,
                                        shape = CircleShape,
                                        ambientColor = primary,
                                        spotColor = primary,
                                    )
                                    .clip(CircleShape)
                                    .background(
                                        Brush.radialGradient(
                                            colors = listOf(
                                                primary,
                                                primary.copy(alpha = 0.84f),
                                            )
                                        )
                                    )
                                    .pointerInput(plan?.id, hasTrainingSession) {
                                        detectTapGestures(
                                            onTap = {
                                                if (hasTrainingSession) {
                                                    onStartTraining()
                                                } else if (plan == null) {
                                                    onOpenPlans()
                                                } else {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("请长按圆环蓄力后确认开始今日训练")
                                                    }
                                                }
                                            },
                                            onPress = {
                                                if (plan == null || hasTrainingSession) return@detectTapGestures
                                                val job = scope.launch {
                                                    val steps = 16 // 16 * 50ms = 800ms
                                                    for (s in 1..steps) {
                                                        delay(50L)
                                                        startHoldProgress = s / steps.toFloat()
                                                    }
                                                    showStartConfirmDialog = true
                                                    startHoldProgress = 0f
                                                }
                                                tryAwaitRelease()
                                                job.cancel()
                                                startHoldProgress = 0f
                                            },
                                        )
                                    },
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(44.dp),
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = when {
                                            hasTrainingSession -> "返回本次训练"
                                            plan == null -> "先选择计划"
                                            startHoldProgress > 0f -> "松手取消 · 蓄力中"
                                            else -> "长按开始训练"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = when {
                                            hasTrainingSession -> "点按查看进度"
                                            plan == null -> "点击前往计划页"
                                            else -> "需佩戴耳机 · 长按确认"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                                    )
                                }
                            }
                        }

                        // Redesigned minimalist bottom bar: subtle headset indicator (left) + compact "零基础教学指南" pill (bottom-right)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Low-profile headset connection status indicator
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(start = 2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (connected != null) {
                                                primary.copy(alpha = 0.9f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                            }
                                        ),
                                )
                                Icon(
                                    imageVector = if (connected != null) Icons.Rounded.Headset else Icons.Rounded.HeadsetOff,
                                    contentDescription = null,
                                    tint = if (connected != null) {
                                        primary.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                    },
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = if (connected != null) "耳机已连接" else "未连耳机",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (connected != null) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f)
                                    },
                                    maxLines = 1,
                                )
                            }

                            // Compact bottom-right entry pill: 零基础教学指南
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable(onClick = onOpenTutorial),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MenuBook,
                                        contentDescription = null,
                                        tint = primary,
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "零基础教学指南",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 3.3 Training Calendar ModalBottomSheet (green dot = trained, orange dot = missed)
    if (showCalendarSheet) {
        TrainingCalendarSheet(
            pcState = state.pcState,
            plan = plan,
            onDismiss = { showCalendarSheet = false },
            onJumpToPlans = {
                showCalendarSheet = false
                onOpenPlans()
            },
            onRequestResetProgress = if (plan != null) {
                {
                    showCalendarSheet = false
                    showResetProgressConfirmDialog = true
                }
            } else {
                null
            },
        )
    }

    // Half-screen bottom voice picker sheet showing ALL female voice packs (Bug #4 fix)
    if (showVoiceSheet) {
        var downloadingVoiceId by remember { mutableStateOf<String?>(null) }
        ModalBottomSheet(
            onDismissRequest = { showVoiceSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "选择训练引导音色（共 ${state.allVoices.size} 款女生音色）",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "训练开始后为防止分心将锁定音色；未缓存音色点击即可直接下载并启用",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                androidx.compose.foundation.lazy.LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(state.allVoices.size) { index ->
                        val pack = state.allVoices[index]
                        val selected = pack.id == state.activeVoice?.id
                        val isDownloading = downloadingVoiceId == pack.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(enabled = downloadingVoiceId == null) {
                                    if (pack.isDownloaded) {
                                        viewModel.selectVoice(pack.id)
                                        showVoiceSheet = false
                                    } else {
                                        downloadingVoiceId = pack.id
                                        scope.launch {
                                            val res = viewModel.downloadAndSelectVoice(pack)
                                            downloadingVoiceId = null
                                            if (res.isSuccess) {
                                                showVoiceSheet = false
                                                snackbarHostState.showSnackbar("已下载并切换至「${pack.name}」")
                                            } else {
                                                snackbarHostState.showSnackbar("下载失败：${res.exceptionOrNull()?.message}")
                                            }
                                        }
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${pack.emoji} ${pack.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = pack.styleTag,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = when {
                                        selected -> "使用中"
                                        isDownloading -> "下载中..."
                                        pack.isDownloaded -> "选用"
                                        else -> "↓ 下载并选用"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected || !pack.isDownloaded) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // 3.4 Start Training Confirmation Dialog
    if (showStartConfirmDialog && plan != null && todayStage != null) {
        AlertDialog(
            onDismissRequest = { showStartConfirmDialog = false },
            title = { Text("确认开始今日训练？") },
            text = {
                Text(
                    "计划：${plan.name}（${todayStage.rangeLabel} · ${todayStage.title}）\n" +
                        "体位：${todayStage.posture} · 预计 ${todayStage.totalMinutesText}\n" +
                        "进入后将进行 3-2-1 真人语音倒计时引导。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStartConfirmDialog = false
                        if (connected != null) {
                            startTraining()
                        } else {
                            showHeadsetGateDialog = true
                        }
                    },
                ) {
                    Text("确认开始", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showStartConfirmDialog = false }) {
                    Text("取消")
                }
            },
        )
    }

    // Real-time headset gate modal
    if (showHeadsetGateDialog) {
        AlertDialog(
            onDismissRequest = { showHeadsetGateDialog = false },
            title = { Text("🎧 需先佩戴耳机") },
            text = {
                Text("为防止训练语音外放社死，系统正在实时监听蓝牙/有线耳机连接。连上耳机瞬间将自动解锁并进入 3-2-1 倒计时。")
            },
            confirmButton = {
                TextButton(onClick = { showHeadsetGateDialog = false }) {
                    Text("取消")
                }
            },
        )
    }

    // Secondary confirmation dialog for resetting active training plan progress
    if (showResetProgressConfirmDialog && plan != null) {
        val completedRounds = state.pcState.progressFor(plan).completedRounds
        AlertDialog(
            onDismissRequest = { showResetProgressConfirmDialog = false },
            title = { Text("确认重置本轮进度？") },
            text = {
                Text(
                    "仅清空「${plan.name}」本轮已累计的 $trainedDays/${plan.totalDays} 天进度及体感微调，" +
                        "历史训练记录与已完成的 $completedRounds 轮不会删除。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetProgressConfirmDialog = false
                        scope.launch {
                            viewModel.resetActivePlanProgress()
                            snackbarHostState.showSnackbar("已重置本轮进度（历史记录与完成轮次已保留）")
                        }
                    },
                ) {
                    Text(
                        text = "确认重置",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.Bold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetProgressConfirmDialog = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TrainingCalendarSheet(
    pcState: PcTrainerState,
    plan: TrainingPlan?,
    onDismiss: () -> Unit,
    onJumpToPlans: () -> Unit,
    onRequestResetProgress: (() -> Unit)? = null,
) {
    val today = remember { LocalDate.now() }
    val planStartDate = remember(pcState.planStartDateIso) {
        pcState.planStartDateIso?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    }
    var displayMonth by remember { mutableStateOf(YearMonth.from(today)) }
    var selectedDate by remember { mutableStateOf(today) }

    val primary = MaterialTheme.colorScheme.primary
    val missedOrange = Color(0xFFF59E0B)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "📅 训练打卡日历",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = onJumpToPlans) {
                    Text(if (plan == null) "去选择计划 ›" else "查看完整课表 ›")
                }
            }

            // Month switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { displayMonth = displayMonth.minusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "上个月")
                }
                Text(
                    text = "${displayMonth.year} 年 ${displayMonth.monthValue} 月",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                IconButton(onClick = { displayMonth = displayMonth.plusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "下个月")
                }
            }

            // Weekday header
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { d ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Calendar grid
            val firstDay = displayMonth.atDay(1)
            val leadingBlanks = firstDay.dayOfWeek.value - 1
            val daysInMonth = displayMonth.lengthOfMonth()
            val totalCells = ((leadingBlanks + daysInMonth + 6) / 7) * 7

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (row in 0 until totalCells / 7) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        for (col in 0 until 7) {
                            val cellIndex = row * 7 + col
                            val dayNum = cellIndex - leadingBlanks + 1
                            if (dayNum !in 1..daysInMonth) {
                                Box(modifier = Modifier.weight(1f).height(42.dp))
                            } else {
                                val date = displayMonth.atDay(dayNum)
                                val iso = date.toString()
                                val isCompleted = iso in pcState.completedDatesIso
                                val isMissed = !isCompleted &&
                                    !date.isAfter(today) &&
                                    planStartDate != null &&
                                    !date.isBefore(planStartDate)
                                val isSelected = date == selectedDate

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(42.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) primary.copy(alpha = 0.18f) else Color.Transparent
                                        )
                                        .clickable { selectedDate = date },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                ) {
                                    Text(
                                        text = "$dayNum",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (date == today || isSelected) FontWeight.Bold else FontWeight.Normal,
                                        color = if (date.isAfter(today)) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isCompleted -> primary
                                                    isMissed -> missedOrange
                                                    else -> Color.Transparent
                                                }
                                            ),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Legend + selected date status
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(primary))
                        Text("已完成训练", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(missedOrange))
                        Text("缺练记录", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                val selectedIso = selectedDate.toString()
                val statusText = when {
                    selectedIso in pcState.completedDatesIso -> "${selectedDate.monthValue}/${selectedDate.dayOfMonth} 已完成"
                    selectedDate.isAfter(today) -> "${selectedDate.monthValue}/${selectedDate.dayOfMonth} 未来日程"
                    planStartDate != null && !selectedDate.isBefore(planStartDate) -> "${selectedDate.monthValue}/${selectedDate.dayOfMonth} 缺练"
                    else -> "${selectedDate.monthValue}/${selectedDate.dayOfMonth} 未开始计划"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = primary,
                )
            }

            if (plan != null && onRequestResetProgress != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LongPressResetProgressPill(
                        onLongPressComplete = onRequestResetProgress,
                    )
                }
            }
        }
    }
}
