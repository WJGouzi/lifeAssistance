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
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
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
import com.lifeassistance.core.ui.ProfileGender
import com.lifeassistance.feature.pctrainer.data.CustomTrainingSettings
import com.lifeassistance.feature.pctrainer.data.ExerciseKind
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import com.lifeassistance.feature.pctrainer.training.PcTrainingSession
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PcPlansViewModel @Inject constructor(
    val repository: PcTrainerRepository,
    private val training: PcTrainingSession,
) : ViewModel() {
    val hasTrainingSession = training.hasSession
    val state = repository.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = null,
    )

    suspend fun savePlan(planId: String, customSettings: CustomTrainingSettings?): Boolean =
        !training.isActive && repository.selectPlan(planId, customSettings)

    suspend fun resetActivePlanProgress() {
        if (!training.isActive) repository.resetActivePlanProgress()
    }
}

@Composable
fun PcPlansScreen(
    onBack: () -> Unit,
    viewModel: PcPlansViewModel = hiltViewModel(),
) {
    val loadedState by viewModel.state.collectAsStateWithLifecycle()
    val hasTrainingSession by viewModel.hasTrainingSession.collectAsStateWithLifecycle(initialValue = false)
    val state = loadedState ?: return
    val profileGender = state.profileGender
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    var showResetConfirmDialog by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }

    val activePlan = state.activePlanId?.let { viewModel.repository.resolvePlan(state, it) }
    var selectedAudience by rememberSaveable(profileGender) {
        mutableStateOf(profileGender ?: ProfileGender.MALE)
    }
    val plans = viewModel.repository.allPlans.filter { it.audience == selectedAudience }
    var selectedFamilyId by rememberSaveable(state.activePlanId) {
        mutableStateOf(activePlan?.familyId ?: plans.first().familyId)
    }
    val selectedPlan = plans.firstOrNull { it.familyId == selectedFamilyId } ?: plans.first().also {
        selectedFamilyId = it.familyId
    }
    val savedCustom = state.customSettings(selectedPlan.id)
    var draftCustom by remember(selectedPlan.id, savedCustom) { mutableStateOf(savedCustom) }
    val previewPlan = viewModel.repository.resolvePlan(state, selectedPlan.id, draftCustom)
    val isEditingTiming = selectedPlan.isCustom &&
        (draftCustom.contractSec != savedCustom.contractSec || draftCustom.relaxSec != savedCustom.relaxSec)

    val canActivate = profileGender == selectedAudience
    val isCurrentActivePlan = canActivate && activePlan?.id == previewPlan.id
    val canKeepLegacyProgress = canActivate && activePlan?.let {
        it.audience == null && it.familyId == previewPlan.familyId
    } == true
    val showsCurrentProgress = isCurrentActivePlan || canKeepLegacyProgress
    val trainedDays = if (showsCurrentProgress) {
        state.completedDaysFor(previewPlan)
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
        !canActivate -> "仅预览"
        canKeepLegacyProgress -> "可沿用 · $trainedDays/${previewPlan.totalDays} 天"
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
            BackNavigationHeader(
                title = "训练计划与完整课表",
                onBack = onBack,
                titleStyle = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
            ) {
                PcGenderSwitch(selectedAudience) { selectedAudience = it }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    plans.forEach { plan ->
                        val selected = plan.id == selectedPlan.id
                        val isActive = canActivate && plan.id == state.activePlanId
                        val shape = RoundedCornerShape(999.dp)
                        Surface(
                            shape = shape,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected || isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier.clip(shape).selectable(
                                selected = selected,
                                role = Role.Tab,
                                onClick = { selectedFamilyId = plan.familyId },
                            ),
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
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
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
                                    text = if (canActivate) "$statusLabel · $progressPercent%" else statusLabel,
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
                                .progressSemantics(progressRatio)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            if (progressRatio > 0f) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressRatio)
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
                            text = if (previewPlan.isCustom) "基础节拍 · ${previewPlan.summaryLine}" else previewPlan.summaryLine,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        if (isCurrentActivePlan && !isEditingTiming && !state.lastRpeLabel.isNullOrBlank()) {
                            Text(
                                text = "⚡ RPE 联动：${state.lastRpeLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        if (isCurrentActivePlan && !hasTrainingSession) {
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

                        if (canKeepLegacyProgress) {
                            Text(
                                text = "选择此版本会沿用旧计划的打卡和进度。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        if (canActivate && previewPlan.isCustom) {
                            Spacer(Modifier.height(4.dp))
                            CustomStepperRow("收紧时长", "${draftCustom.contractSec} 秒",
                                { draftCustom = draftCustom.copy(contractSec = draftCustom.contractSec - 1).withinEditableRange() },
                                { draftCustom = draftCustom.copy(contractSec = draftCustom.contractSec + 1).withinEditableRange() })
                            CustomStepperRow("放松时长", "${draftCustom.relaxSec} 秒",
                                { draftCustom = draftCustom.copy(relaxSec = draftCustom.relaxSec - 1).withinEditableRange() },
                                { draftCustom = draftCustom.copy(relaxSec = draftCustom.relaxSec + 1).withinEditableRange() })
                            CustomStepperRow("每组动作次数", "${draftCustom.reps} 次",
                                { draftCustom = draftCustom.copy(reps = draftCustom.reps - 1).withinEditableRange() },
                                { draftCustom = draftCustom.copy(reps = draftCustom.reps + 1).withinEditableRange() })
                            CustomStepperRow("每日训练组数", "${draftCustom.sets} 组",
                                { draftCustom = draftCustom.copy(sets = draftCustom.sets - 1).withinEditableRange() },
                                { draftCustom = draftCustom.copy(sets = draftCustom.sets + 1).withinEditableRange() })
                            if (draftCustom.contractSec > 10) {
                                Text(
                                    text = "常规预设的收紧时间最多 10 秒。需要屏气时请缩短保持时间，出现疼痛或反复难以松开时请暂停训练。",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

                        val currentDay = if (showsCurrentProgress) (trainedDays + 1).coerceIn(1, previewPlan.totalDays) else -1

                        previewPlan.stages.forEach { defaultStage ->
                            val isCurrentStage = currentDay in defaultStage.dayStart..defaultStage.dayEnd
                            val stage = if (isCurrentStage && !isEditingTiming) {
                                viewModel.repository.resolveTodayStage(state, previewPlan)
                            } else {
                                defaultStage
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isCurrentStage) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
                                        .compositeOver(MaterialTheme.colorScheme.surface)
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
                                            text = (if (isCurrentStage && !isEditingTiming) "下次训练 · " else "") +
                                                "${stage.rangeLabel} · ${stage.title}",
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
                                        val startingCue = if (ex.kind == ExerciseKind.REVERSE_RELAX) "轻吸" else "收"
                                        val groupRest = if (ex.sets > 1) " · 组休共 ${ex.groupRestSec}s" else ""
                                        val feedbackLabel = if (ex.acceptsTimingFeedback) " · 体感可调" else ""
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.65f))
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(3.dp),
                                        ) {
                                            Text(
                                                text = "${idx + 1}. ${ex.name} · ${ex.kind.label}$feedbackLabel",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "${ex.sets} 组 × ${ex.reps} 次 · $startingCue ${ex.contractSec}s / 放 ${ex.relaxSec}s$groupRest",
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
                            text = "发力与放松提示",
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

            val canSaveCustomUpdate = isCurrentActivePlan && previewPlan.isCustom && draftCustom != savedCustom

            Button(
                enabled = !hasTrainingSession && canActivate && !isSaving && (!isCurrentActivePlan || canSaveCustomUpdate),
                onClick = {
                    scope.launch {
                        isSaving = true
                        try {
                            if (viewModel.savePlan(previewPlan.id, draftCustom.takeIf { previewPlan.isCustom })) {
                                onBack()
                            } else {
                                snackbarHostState.showSnackbar("只能启用与系统性别一致的计划")
                            }
                        } catch (_: java.io.IOException) {
                            snackbarHostState.showSnackbar("训练计划保存失败，请重试")
                        } finally {
                            isSaving = false
                        }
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
                        hasTrainingSession -> "本次训练结算后可修改计划"
                        profileGender == null -> "请先在系统设置选择性别"
                        !canActivate -> "与系统性别不符 · 仅预览"
                        canSaveCustomUpdate -> "✓ 保存自定义参数"
                        isCurrentActivePlan -> "已选择训练计划"
                        canKeepLegacyProgress -> "沿用进度并启用此版本"
                        else -> "✓ 设为当前训练计划"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    if (showResetConfirmDialog && isCurrentActivePlan && !hasTrainingSession) {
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
