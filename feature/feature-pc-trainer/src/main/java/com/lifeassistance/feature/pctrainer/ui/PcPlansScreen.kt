package com.lifeassistance.feature.pctrainer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.ui.BackNavigationHeader
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.data.PcTrainerState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PcPlansViewModel @Inject constructor(
    val repository: PcTrainerRepository,
) : ViewModel() {
    val state = repository.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PcTrainerState(),
    )

    suspend fun savePlan(planId: String, contractSec: Int, relaxSec: Int, sets: Int, reps: Int) {
        if (planId == "custom") {
            repository.updateCustomPlan(contractSec, relaxSec, sets, reps)
        }
        repository.selectPlan(planId)
    }

    suspend fun resetActivePlanProgress() {
        repository.resetActivePlanProgress()
    }
}

@Composable
fun PcPlansScreen(
    onBack: () -> Unit,
    viewModel: PcPlansViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    var selectedTabId by remember(state.activePlanId) {
        mutableStateOf(state.activePlanId ?: viewModel.repository.allPlans.first().id)
    }
    var customContract by remember(state.customContractSec) { mutableIntStateOf(state.customContractSec) }
    var customRelax by remember(state.customRelaxSec) { mutableIntStateOf(state.customRelaxSec) }
    var customSets by remember(state.customSets) { mutableIntStateOf(state.customSets) }
    var customReps by remember(state.customReps) { mutableIntStateOf(state.customReps) }

    val previewPlan = viewModel.repository.resolvePlan(
        state = state.copy(
            customContractSec = customContract,
            customRelaxSec = customRelax,
            customSets = customSets,
            customReps = customReps,
        ),
        planId = selectedTabId,
    )

    val isCurrentActivePlan = state.activePlanId == previewPlan.id
    val trainedDays = if (isCurrentActivePlan) {
        state.trainedDaysCount.coerceAtMost(previewPlan.totalDays)
    } else {
        0
    }
    val progressRatio = if (previewPlan.totalDays > 0) {
        trainedDays.toFloat() / previewPlan.totalDays.toFloat()
    } else {
        0f
    }
    val progressPercent = (progressRatio * 100).toInt()
    val statusLabel = when {
        !isCurrentActivePlan -> "未开始"
        trainedDays == 0 -> "已选择 · 0/${previewPlan.totalDays} 天"
        trainedDays >= previewPlan.totalDays -> "已完成 · ${previewPlan.totalDays}/${previewPlan.totalDays} 天"
        else -> "进行中 · $trainedDays/${previewPlan.totalDays} 天"
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BackNavigationHeader("训练计划与完整课表", onBack)

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 5-dimension horizontal pill tabs
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    viewModel.repository.allPlans.forEach { plan ->
                        val selected = plan.id == selectedTabId
                        val isActive = plan.id == state.activePlanId
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected || isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedTabId = plan.id },
                        ) {
                            Text(
                                text = if (isActive) "✓ ${plan.tabLabel}" else plan.tabLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                // Plan summary & REAL progress card (shows 未开始 when not selected!)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "🔥 ${previewPlan.name}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (isCurrentActivePlan) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                            ) {
                                Text(
                                    text = "$statusLabel · $progressPercent%",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isCurrentActivePlan) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }

                        // Real progress bar (0% when未开始)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            if (progressRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressRatio.coerceIn(0.03f, 1f))
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(Color(0xFF38BDF8), MaterialTheme.colorScheme.primary)
                                            )
                                        ),
                                )
                            }
                        }

                        Text(
                            text = previewPlan.headline,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = previewPlan.summaryLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (isCurrentActivePlan && !state.lastRpeLabel.isNullOrBlank()) {
                            Text(
                                text = "⚡ RPE 联动：${state.lastRpeLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (isCurrentActivePlan) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LongPressResetProgressPill(
                                    onLongPressComplete = { showResetConfirmDialog = true },
                                )
                            }
                        }

                        if (selectedTabId == "custom") {
                            Spacer(Modifier.height(4.dp))
                            CustomStepperRow("收缩保持时长", "${customContract} 秒", { if (customContract > 2) customContract-- }, { if (customContract < 30) customContract++ })
                            CustomStepperRow("彻底放松时长", "${customRelax} 秒", { if (customRelax > 2) customRelax-- }, { if (customRelax < 40) customRelax++ })
                            CustomStepperRow("每组动作次数", "${customReps} 次", { if (customReps > 1) customReps-- }, { if (customReps < 20) customReps++ })
                            CustomStepperRow("每日训练组数", "${customSets} 组", { if (customSets > 1) customSets-- }, { if (customSets < 8) customSets++ })
                            if (customContract >= 15) {
                                Text(
                                    text = "⚠️ 15~30s 长耐力请保持 5 成亚极量发力、全程匀速呼吸切勿屏气，且放松时长建议 ≥ 收缩时长。",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFF59E0B),
                                )
                            }
                        }
                    }
                }

                // Full phase-by-phase / day-by-day curriculum card (3.1 & 3.7)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "📅 完整训练课表规划（共 ${previewPlan.totalDays} 天）",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )

                        val currentDay = if (isCurrentActivePlan) (trainedDays + 1).coerceIn(1, previewPlan.totalDays) else -1

                        previewPlan.stages.forEach { stage ->
                            val isCurrentStage = currentDay in stage.dayStart..stage.dayEnd
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isCurrentStage) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (isCurrentStage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    // Uncrowded 2-row stage header for vivo X200 Pro mini 347dp width
                                    Text(
                                        text = "${stage.rangeLabel} · ${stage.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCurrentStage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        ) {
                                            Text(
                                                text = "体位：${stage.posture}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        ) {
                                            Text(
                                                text = "预计 ${stage.totalMinutesText}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                            )
                                        }
                                    }

                                    stage.exercises.forEachIndexed { idx, ex ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = "${idx + 1}. ${ex.name} · ${ex.kind.label}",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "${ex.sets} 组 × ${ex.reps} 次 · 夹紧 ${ex.contractSec}s / 放松 ${ex.relaxSec}s · 组休 ${ex.restBetweenSetsSec}s",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Scientific recommended tutorial card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "📚 本阶段科学推荐教程",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        previewPlan.tutorials.forEach { point ->
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(
                                        SpanStyle(
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    ) {
                                        append("• ${point.title}：")
                                    }
                                    append(point.detail)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 21.sp,
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
            }

            // Bottom button: disabled "已选择训练计划" if already selected, otherwise enabled "✓ 设为当前训练计划"
            val canSaveCustomUpdate = isCurrentActivePlan && selectedTabId == "custom" && (
                customContract != state.customContractSec ||
                    customRelax != state.customRelaxSec ||
                    customSets != state.customSets ||
                    customReps != state.customReps
                )

            Button(
                enabled = !isCurrentActivePlan || canSaveCustomUpdate,
                onClick = {
                    scope.launch {
                        viewModel.savePlan(
                            planId = selectedTabId,
                            contractSec = customContract,
                            relaxSec = customRelax,
                            sets = customSets,
                            reps = customReps,
                        )
                        onBack()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp)
                    .height(50.dp),
            ) {
                Text(
                    text = when {
                        canSaveCustomUpdate -> "✓ 保存自定义参数"
                        isCurrentActivePlan -> "已选择训练计划"
                        else -> "✓ 设为当前训练计划"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showResetConfirmDialog && isCurrentActivePlan) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            title = { Text("确认重置训练进度？") },
            text = {
                Text(
                    "将清空当前计划「${previewPlan.name}」已累计的 $trainedDays/${previewPlan.totalDays} 天进度、" +
                        "本周期打卡记录及 RPE 自适应调整，并从第 1 天重新开始。此操作不可撤销。"
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirmDialog = false
                        scope.launch {
                            viewModel.resetActivePlanProgress()
                            snackbarHostState.showSnackbar("已重置「${previewPlan.name}」的训练进度")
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
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
internal fun LongPressResetProgressPill(
    onLongPressComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var holdProgress by remember { mutableFloatStateOf(0f) }
    var triggeredByHold by remember { mutableStateOf(false) }
    var showTapHint by remember { mutableStateOf(false) }

    LaunchedEffect(showTapHint) {
        if (showTapHint) {
            delay(1800L)
            showTapHint = false
        }
    }

    val errorColor = MaterialTheme.colorScheme.error

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (showTapHint) {
            Text(
                text = "请长按蓄力",
                style = MaterialTheme.typography.labelSmall,
                color = errorColor.copy(alpha = 0.85f),
            )
        }
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = errorColor.copy(alpha = 0.08f),
            border = BorderStroke(
                width = 1.dp,
                color = if (holdProgress > 0f) errorColor else errorColor.copy(alpha = 0.35f),
            ),
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = {
                            if (triggeredByHold) {
                                triggeredByHold = false
                            } else {
                                showTapHint = true
                            }
                        },
                        onPress = {
                            triggeredByHold = false
                            val job = scope.launch {
                                val steps = 16 // 16 * 50ms = 800ms
                                for (s in 1..steps) {
                                    delay(50L)
                                    holdProgress = s / steps.toFloat()
                                }
                                triggeredByHold = true
                                holdProgress = 0f
                                onLongPressComplete()
                            }
                            tryAwaitRelease()
                            job.cancel()
                            holdProgress = 0f
                        },
                    )
                },
        ) {
            Box(
                modifier = Modifier.drawBehind {
                    if (holdProgress > 0f) {
                        drawRect(
                            color = errorColor.copy(alpha = 0.22f),
                            size = size.copy(width = size.width * holdProgress),
                        )
                    }
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = null,
                        tint = errorColor,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "重置进度",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = errorColor,
                    )
                }
            }
        }
    }
}

@Composable
private fun CustomStepperRow(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onMinus),
            ) {
                Box(contentAlignment = Alignment.Center) { Text("-") }
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onPlus),
            ) {
                Box(contentAlignment = Alignment.Center) { Text("+") }
            }
        }
    }
}
