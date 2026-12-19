package com.lifeassistance.feature.shouldercare

import android.content.Intent
import android.net.Uri
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.lifeassistance.core.ui.R as CoreUiR
import kotlin.math.roundToInt
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.audio.BeatTone
import com.lifeassistance.core.audio.TrainingAudioFocus
import com.lifeassistance.core.notify.ReminderRepeatMode
import com.lifeassistance.core.notify.ReminderRepeatSchedule
import com.lifeassistance.core.ui.BackNavigationHeader
import com.lifeassistance.core.ui.CompanionGreetingPlayer
import com.lifeassistance.core.ui.CompanionRole
import com.lifeassistance.core.ui.CompanionRoleRepository
import com.lifeassistance.core.ui.ReminderRepeatLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min

@HiltViewModel
class ShoulderCareViewModel @Inject constructor(
    private val preferences: ShoulderCarePreferences,
    private val roleRepository: CompanionRoleRepository,
) : ViewModel() {
    val selectedPlanId = preferences.selectedPlanId.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ShoulderCareCatalog.plans.first().id,
    )

    val selectedRole = roleRepository.role.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = CompanionRole.LIN,
    )

    val reminders = preferences.reminders.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList(),
    )

    val repeatSchedule = preferences.repeatSchedule.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReminderRepeatSchedule(),
    )

    fun setRepeatSchedule(schedule: ReminderRepeatSchedule) {
        viewModelScope.launch { preferences.setRepeatSchedule(schedule) }
    }

    fun selectPlan(planId: String) {
        viewModelScope.launch { preferences.setSelectedPlanId(planId) }
    }

    fun selectRole(role: CompanionRole) {
        viewModelScope.launch { roleRepository.setRole(role) }
    }

    fun toggleReminder(id: String, enabled: Boolean) {
        viewModelScope.launch { preferences.toggleReminder(id, enabled) }
    }

    fun deleteReminder(id: String) {
        viewModelScope.launch { preferences.deleteReminder(id) }
    }

    suspend fun upsertReminder(existingId: String?, title: String, hour: Int, minute: Int): String? =
        preferences.upsertReminder(existingId, title, hour, minute)
}

@Composable
private fun ShoulderTopBar(
    title: String,
    onBack: () -> Unit,
    trailing: @Composable () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        BackNavigationHeader(title = title, onBack = onBack, trailingContent = trailing)
    }
}

@Composable
fun ShoulderCareHomeScreen(
    onBack: () -> Unit,
    onOpenPlans: () -> Unit,
    onOpenHandbook: () -> Unit,
    onOpenSettings: () -> Unit,
    onStartWorkout: (String) -> Unit,
    viewModel: ShoulderCareViewModel = hiltViewModel(),
) {
    val planId by viewModel.selectedPlanId.collectAsStateWithLifecycle()
    val role by viewModel.selectedRole.collectAsStateWithLifecycle()
    val plan = remember(planId) { ShoulderCareCatalog.planById(planId) }
    val estMinutes = remember(plan) { ShoulderCareCatalog.estimatedMinutes(plan) }

    var showRoleModal by remember { mutableStateOf(false) }
    var showStartConfirm by remember { mutableStateOf(false) }
    var holdProgress by remember { mutableFloatStateOf(0f) }

    val context = LocalContext.current
    val greetingPlayer = remember(context) { CompanionGreetingPlayer(context) }
    DisposableEffect(greetingPlayer) {
        onDispose { greetingPlayer.stop() }
    }

    if (showRoleModal) {
        RolePickerModal(
            selectedRole = role,
            onSelectRole = { picked ->
                viewModel.selectRole(picked)
            },
            onPlayGreeting = { picked ->
                greetingPlayer.play(picked)
            },
            onDismiss = {
                greetingPlayer.stop()
                showRoleModal = false
            },
        )
    }

    if (showStartConfirm) {
        val posture = if (plan.lessonIds.contains("wall")) "坐姿与站姿" else "坐姿"
        AlertDialog(
            onDismissRequest = { showStartConfirm = false },
            title = { Text("确认开始今日训练？") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("计划 · ${plan.name}（${plan.lessonIds.size} 项动作）")
                    Text("体位 · $posture · 预计约 $estMinutes 分钟")
                    Text("点击确认后开始 3、2、1 准备倒数。")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStartConfirm = false
                        onStartWorkout(plan.id)
                    },
                ) { Text("确认开始", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showStartConfirm = false }) { Text("取消") }
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShoulderTopBar(title = "肩颈保健", onBack = onBack) {
                IconButton(onClick = onOpenPlans) {
                    Icon(
                        painter = painterResource(CoreUiR.drawable.ic_training_plan_cards),
                        contentDescription = "训练计划",
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(onClick = onOpenHandbook) {
                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = "保养手册")
                }
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = "设置")
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Full-height hero launch card eliminating awkward bottom whitespace
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = plan.name,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${plan.lessonIds.size} 个动作 · 约 $estMinutes 分钟",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { showRoleModal = true }
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                        ) {
                            Image(
                                painter = painterResource(role.avatarRes),
                                contentDescription = "切换陪伴角色，当前为${role.displayName}",
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .border(2.dp, MaterialTheme.colorScheme.primary, CircleShape),
                            )
                            Text(
                                text = role.displayName,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }

                    // Centered Press-and-hold 1.2s circular launch ring + concise lesson preview
                    val accent = MaterialTheme.colorScheme.primary
                    val trackColor = accent.copy(alpha = 0.25f)
                    val scope = rememberCoroutineScope()
                    val previewNames = remember(plan) {
                        plan.lessonIds.map { ShoulderCareCatalog.lessonById(it).title }.joinToString(" · ")
                    }
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(196.dp)
                                .pointerInput(Unit) {
                                    awaitEachGesture {
                                        awaitFirstDown(requireUnconsumed = false)
                                        val job = scope.launch {
                                            val durationMs = 1200L
                                            val start = System.currentTimeMillis()
                                            while (true) {
                                                val p = ((System.currentTimeMillis() - start).toFloat() / durationMs).coerceIn(0f, 1f)
                                                holdProgress = p
                                                if (p >= 1f) {
                                                    showStartConfirm = true
                                                    break
                                                }
                                                delay(16)
                                            }
                                        }
                                        waitForUpOrCancellation()
                                        job.cancel()
                                        holdProgress = 0f
                                    }
                                },
                        ) {
                            Canvas(Modifier.fillMaxSize()) {
                                val stroke = Stroke(width = 16f, cap = StrokeCap.Round)
                                drawCircle(color = trackColor, style = stroke)
                                if (holdProgress > 0f) {
                                    drawArc(
                                        color = accent,
                                        startAngle = -90f,
                                        sweepAngle = 360f * holdProgress,
                                        useCenter = false,
                                        style = stroke,
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "长按开始训练",
                                tint = accent,
                                modifier = Modifier.size(62.dp),
                            )
                        }
                        Text(
                            text = "长按开始训练",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = previewNames,
                            fontSize = 12.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                    }

                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }
}

@Composable
private fun RolePickerModal(
    selectedRole: CompanionRole,
    onSelectRole: (CompanionRole) -> Unit,
    onPlayGreeting: (CompanionRole) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("选择陪伴角色", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭")
                    }
                }
                CompanionRole.entries.forEach { item ->
                    val selected = item == selectedRole
                    val accent = MaterialTheme.colorScheme.primary
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) accent.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(
                            width = if (selected) 1.5.dp else 1.dp,
                            color = if (selected) accent else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectRole(item) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Image(
                                painter = painterResource(item.avatarRes),
                                contentDescription = item.displayName,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.displayName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) accent else MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = item.style,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onPlayGreeting(item) }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = "播放${item.displayName}欢迎语音",
                                    tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShoulderPlansScreen(
    onBack: () -> Unit,
    onOpenPlanDetail: (String) -> Unit,
    viewModel: ShoulderCareViewModel = hiltViewModel(),
) {
    val activePlanId by viewModel.selectedPlanId.collectAsStateWithLifecycle()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ShoulderTopBar(title = "训练计划", onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShoulderCareCatalog.plans.forEach { plan ->
                val isCurrent = plan.id == activePlanId
                val mins = ShoulderCareCatalog.estimatedMinutes(plan)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        if (isCurrent) 1.5.dp else 1.dp,
                        if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenPlanDetail(plan.id) },
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(plan.name, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = "${plan.lessonIds.size} 个动作 · 约 $mins 分钟" + if (isCurrent) " · 当前计划" else "",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = if (isCurrent) Icons.Rounded.CheckCircle else Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShoulderPlanDetailScreen(
    planId: String,
    onBack: () -> Unit,
    onOpenLesson: (String) -> Unit,
    onAppliedPlan: () -> Unit,
    viewModel: ShoulderCareViewModel = hiltViewModel(),
) {
    val activePlanId by viewModel.selectedPlanId.collectAsStateWithLifecycle()
    val plan = remember(planId) { ShoulderCareCatalog.planById(planId) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ShoulderTopBar(title = plan.name, onBack = onBack) },
        bottomBar = {
            if (activePlanId != plan.id) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Button(
                        onClick = {
                            viewModel.selectPlan(plan.id)
                            onAppliedPlan()
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                    ) {
                        Text("使用这个计划", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            plan.lessonIds.forEachIndexed { index, lessonId ->
                val lesson = ShoulderCareCatalog.lessonById(lessonId)
                // Clean full-row clickable card with NO eye icon
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenLesson(lessonId) },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "${index + 1}. ${lesson.title}",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = "${lesson.muscleGroup} · ${lesson.dosageText}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShoulderLessonDetailScreen(
    lessonId: String,
    onBack: () -> Unit,
    viewModel: ShoulderCareViewModel = hiltViewModel(),
) {
    val lesson = remember(lessonId) { ShoulderCareCatalog.lessonById(lessonId) }
    val role by viewModel.selectedRole.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val audioPlayer = remember(context) { ShoulderCareAudioPlayer(context) }

    var showShell by remember { mutableStateOf(true) }
    var playing by remember { mutableStateOf(false) }
    var pose by remember(lessonId) { mutableStateOf(ShoulderPoseCommand(lessonId = lessonId)) }

    val hostView = LocalView.current
    DisposableEffect(hostView, playing) {
        hostView.keepScreenOn = playing
        onDispose { hostView.keepScreenOn = false }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                playing = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(audioPlayer) {
        onDispose { audioPlayer.release() }
    }

    LaunchedEffect(lessonId, role.id) {
        val cues = listOfNotNull(
            lesson.moveCue ?: "neck_${lessonId}_left",
            if (lesson.bilateral && lesson.moveCue == null) "neck_${lessonId}_right" else null,
            lesson.returnCue,
        )
        audioPlayer.prepare(role.id, cues)
    }

    LaunchedEffect(playing, lessonId, role) {
        if (!playing) {
            audioPlayer.stop()
            pose = ShoulderPoseCommand(lessonId = lessonId)
            return@LaunchedEffect
        }
        val sides = if (lesson.bilateral) 2 else 1
        val moveSec = lesson.moveSec
        val holdSec = if (lesson.isContinuousRoll) 0f else lesson.holdSec
        val relSec = if (lesson.isContinuousRoll) 0f else lesson.releaseSec
        val cycleLen = if (lesson.isContinuousRoll) moveSec else (moveSec + holdSec + relSec)
        val totalLen = cycleLen * sides
        val startMs = SystemClock.elapsedRealtime()
        var lastCueTag = ""

        while (playing) {
            val elapsedTotal = ((SystemClock.elapsedRealtime() - startMs) / 1000f).coerceAtMost(totalLen)
            val cycle = min(sides - 1, (elapsedTotal / cycleLen).toInt())
            val sec = elapsedTotal - cycle * cycleLen
            val sideVal = if (cycle == 0) 1 else -1
            val phase = when {
                lesson.isContinuousRoll || sec < moveSec -> "move"
                sec < moveSec + holdSec -> "hold"
                else -> "return"
            }
            val phaseElapsed = when (phase) {
                "return" -> sec - moveSec - holdSec
                "hold" -> sec - moveSec
                else -> sec
            }
            val phaseDur = when (phase) {
                "hold" -> holdSec.coerceAtLeast(0.1f)
                "return" -> relSec.coerceAtLeast(0.1f)
                else -> moveSec.coerceAtLeast(0.1f)
            }
            val beat = (phaseElapsed / phaseDur).coerceIn(0f, 1f)
            val ease = ((1.0 - cos(PI * beat)) / 2.0).toFloat()
            val fraction = when (phase) {
                "move" -> ease
                "hold" -> 1f
                "return" -> 1f - ease
                else -> 0f
            }
            pose = ShoulderPoseCommand(lessonId, fraction, sideVal, phase, beat, 0f)

            val cueTag = "$cycle/$phase"
            if (cueTag != lastCueTag) {
                lastCueTag = cueTag
                if (phase == "move") {
                    val moveCue = lesson.moveCue ?: "neck_${lessonId}_${if (sideVal == 1) "left" else "right"}"
                    audioPlayer.playCue(role.id, "up", moveCue)
                } else if (phase == "return" && lesson.returnCue != null) {
                    audioPlayer.playCue(role.id, "down", lesson.returnCue)
                }
            }
            if (elapsedTotal >= totalLen) {
                playing = false
                break
            }
            delay(16)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShoulderTopBar(
                title = lesson.title,
                onBack = {
                    playing = false
                    audioPlayer.stop()
                    onBack()
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "目标肌群 · ${lesson.muscleGroup}",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
            )

            // 3D Anatomy Stage: top-left 隐藏躯体/显示躯体, bottom-right pure icon Play/Pause, NO top-right reset
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(270.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFF263650), RoundedCornerShape(16.dp)),
            ) {
                ShoulderAnatomyWebView(
                    pose = pose,
                    showShell = showShell,
                    workoutMode = false,
                    modifier = Modifier.fillMaxSize(),
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (showShell) Color(0xD00C1325) else Color(0xFF74F1D6),
                    border = if (showShell) BorderStroke(1.dp, Color(0xFF2A3D5A)) else null,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { showShell = !showShell },
                ) {
                    Text(
                        text = if (showShell) "隐藏躯体" else "显示躯体",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (showShell) Color(0xFFDBEAFE) else Color(0xFF06231F),
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = Color(0xD60C1325),
                    border = BorderStroke(1.dp, Color(0x8C74F1D6)),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(10.dp)
                        .size(44.dp),
                ) {
                    IconButton(onClick = { playing = !playing }) {
                        Icon(
                            imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (playing) "暂停动作示范" else "播放动作示范",
                            tint = Color(0xFF74F1D6),
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text("动作要点（${lesson.dosageText}）", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    if (lesson.setup.isNotBlank()) {
                        Text(lesson.setup, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(lesson.tip, fontSize = 13.sp, lineHeight = 20.sp)
                    lesson.steps.forEachIndexed { idx, step ->
                        Text("${idx + 1}. $step", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0x1FF59E0B),
                border = BorderStroke(1.dp, Color(0x55F59E0B)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "安全提示：${lesson.caution}",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = Color(0xFFF59E0B),
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }
}

@Composable
fun ShoulderWorkoutScreen(
    planId: String,
    onExitToHome: () -> Unit,
    viewModel: ShoulderCareViewModel = hiltViewModel(),
) {
    val plan = remember(planId) { ShoulderCareCatalog.planById(planId) }
    val phases = remember(plan) { ShoulderCareCatalog.buildTimeline(plan) }
    val role by viewModel.selectedRole.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val audioPlayer = remember(context) { ShoulderCareAudioPlayer(context) }
    val focusScope = rememberCoroutineScope()
    val audioFocus = remember(context, audioPlayer) {
        TrainingAudioFocus(
            context = context,
            scope = focusScope,
            onDuckingChanged = { ducked -> audioPlayer.setVolume(if (ducked) 0.2f else 1f) },
            onFocusInterrupted = { audioPlayer.stop() },
        )
    }

    var phaseIndex by remember { mutableIntStateOf(0) }
    var phaseRemainingMs by remember(plan) {
        mutableIntStateOf((phases.first().seconds * 1000f).roundToInt().coerceAtLeast(1))
    }
    var phaseCueSpoken by remember { mutableStateOf(false) }
    var introPreTonePlayed by remember { mutableStateOf(false) }
    var visualReady by remember { mutableStateOf(false) }
    var audioReady by remember { mutableStateOf(false) }
    var paused by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var pausedBeforeStop by remember { mutableStateOf(false) }
    var stopHoldProgress by remember { mutableFloatStateOf(0f) }

    val ready = visualReady && audioReady

    // Keep screen awake while active training is running (release on pause, stop dialog, or completion).
    val hostView = LocalView.current
    val keepScreenOn = !paused && !completed && !showStopConfirm
    DisposableEffect(hostView, keepScreenOn) {
        hostView.keepScreenOn = keepScreenOn
        onDispose { hostView.keepScreenOn = false }
    }

    // Pause automatically when app moves to background so audio and timer never drift off-screen.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, completed) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && !completed) {
                if (showStopConfirm) pausedBeforeStop = true
                paused = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Block system back gesture during active training (exit only via intentional press-and-hold stop).
    BackHandler(enabled = !completed) {}

    DisposableEffect(audioPlayer, audioFocus) {
        onDispose {
            audioFocus.release()
            audioPlayer.release()
        }
    }

    LaunchedEffect(Unit) {
        delay(3_000L)
        visualReady = true
    }

    LaunchedEffect(role.id, plan.id) {
        audioReady = false
        val cues = (phases.mapNotNull { it.voiceCue } + "shoulder_done").distinct()
        audioPlayer.prepare(role.id, cues)
        audioReady = true
    }

    LaunchedEffect(ready, paused, completed, role.id) {
        if (paused) {
            audioPlayer.stop()
            audioFocus.release()
            return@LaunchedEffect
        }
        if (completed || !ready) return@LaunchedEffect

        try {
            if (!introPreTonePlayed && phaseIndex == 0 &&
                phaseRemainingMs == (phases.first().seconds * 1000f).roundToInt().coerceAtLeast(1)
            ) {
                val introTone = BeatTone.COUNTDOWN
                if (audioFocus.holdFor(introTone.durationMs + 200L)) {
                    audioPlayer.playTone(introTone)
                }
                delay(introTone.durationMs + ShoulderCareCatalog.Timing.TONE_TO_VOICE_GAP_MS)
                introPreTonePlayed = true
            }

            while (!paused && !completed && phaseIndex < phases.size) {
                val current = phases[phaseIndex]
                val nextPhase = phases.getOrNull(phaseIndex + 1)
                val nextTone = if (nextPhase != null) {
                    audioPlayer.toneForCue(nextPhase.toneCue)
                } else {
                    BeatTone.REST_OR_COMPLETE
                }
                val nextToneDurationMs = nextTone?.durationMs ?: 0L
                var boundaryMs = SystemClock.elapsedRealtime() + phaseRemainingMs
                val toneStartMs = ShoulderCareCatalog.Timing.preBeatToneStartMs(boundaryMs, nextToneDurationMs)
                val speechDeadlineMs = ShoulderCareCatalog.Timing.speechDeadlineMs(boundaryMs, nextToneDurationMs)

                if (!phaseCueSpoken && current.voiceCue != null) {
                    val voiceDurMs = audioPlayer.voiceDurationMs(role.id, current.voiceCue)
                    val nowMs = SystemClock.elapsedRealtime()
                    if (ShoulderCareCatalog.Timing.canFitVoiceInPhase(nowMs, voiceDurMs, speechDeadlineMs)) {
                        if (audioFocus.holdFor(voiceDurMs + 200L)) {
                            audioPlayer.playVoice(role.id, current.voiceCue)
                        }
                    }
                    phaseCueSpoken = true
                }

                var tonePlayed = false
                while (!paused && !completed) {
                    val now = SystemClock.elapsedRealtime()
                    if (nextTone != null && !tonePlayed && now >= toneStartMs) {
                        if (audioFocus.holdFor(nextToneDurationMs + 200L)) {
                            audioPlayer.playTone(nextTone)
                        }
                        tonePlayed = true
                        boundaryMs = maxOf(
                            boundaryMs,
                            now + nextToneDurationMs + ShoulderCareCatalog.Timing.TONE_TO_VOICE_GAP_MS,
                        )
                    }
                    val left = (boundaryMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L).toInt()
                    phaseRemainingMs = left
                    if (left == 0) break
                    val nextWake = if (!tonePlayed && nextTone != null) minOf(boundaryMs, toneStartMs) else boundaryMs
                    delay((nextWake - SystemClock.elapsedRealtime()).coerceIn(1L, 16L))
                }

                if (paused) return@LaunchedEffect
                if (phaseIndex + 1 >= phases.size) {
                    completed = true
                    val doneDurMs = audioPlayer.voiceDurationMs(role.id, "shoulder_done")
                    if (audioFocus.holdFor(doneDurMs + 200L)) {
                        audioPlayer.playVoice(role.id, "shoulder_done")
                    }
                    break
                } else {
                    val nextIdx = phaseIndex + 1
                    phaseIndex = nextIdx
                    phaseRemainingMs = (phases[nextIdx].seconds * 1000f).roundToInt().coerceAtLeast(1)
                    phaseCueSpoken = false
                }
            }
        } finally {
            if (!completed) {
                audioPlayer.stop()
            }
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = {
                showStopConfirm = false
                paused = pausedBeforeStop
            },
            title = { Text("确认终止本次训练？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showStopConfirm = false
                        audioPlayer.stop()
                        onExitToHome()
                    },
                ) { Text("确认终止", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showStopConfirm = false
                        paused = pausedBeforeStop
                    },
                ) { Text("取消") }
            },
        )
    }

    if (completed) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = { ShoulderTopBar("训练结束", onExitToHome) },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(16.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Image(
                            painter = painterResource(role.avatarRes),
                            contentDescription = role.displayName,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier
                                .size(60.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("${plan.name} · 已完成", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            Text(
                                text = "已完成 ${plan.lessonIds.size} 个动作。${role.displayName}提醒你：平时久坐记得多活动肩颈。",
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Button(
                    onClick = onExitToHome,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("返回训练首页", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    val current = phases[phaseIndex]
    val nextPhase = phases.getOrNull(phaseIndex + 1)
    val lesson = ShoulderCareCatalog.lessonById(current.lessonId)
    val phaseTotalMs = (current.seconds * 1000f).roundToInt().coerceAtLeast(1)
    val elapsed = ((phaseTotalMs - phaseRemainingMs) / 1000f).coerceIn(0f, current.seconds)
    val beat = (1f - phaseRemainingMs.toFloat() / phaseTotalMs).coerceIn(0f, 1f)
    val ease = ((1.0 - cos(PI * beat)) / 2.0).toFloat()
    val fraction = when (current.type) {
        ShoulderPhaseType.MOVE -> ease
        ShoulderPhaseType.HOLD -> 1f
        ShoulderPhaseType.RETURN -> 1f - ease
        else -> 0f
    }
    val phaseKey = when (current.type) {
        ShoulderPhaseType.MOVE -> "move"
        ShoulderPhaseType.HOLD -> "hold"
        ShoulderPhaseType.RETURN -> "return"
        else -> "settle"
    }
    val angleMix = when {
        current.type == ShoulderPhaseType.REST -> (elapsed / 0.9f).coerceIn(0f, 1f)
        current.setIndex > 1 -> 1f
        else -> 0f
    }
    val pose = ShoulderPoseCommand(current.lessonId, fraction, current.side, phaseKey, beat, angleMix)
    val phaseColor = when (current.type) {
        ShoulderPhaseType.COUNTDOWN, ShoulderPhaseType.REST, ShoulderPhaseType.TRANSITION -> Color(0xFFF59E0B)
        ShoulderPhaseType.RETURN -> Color(0xFF38BDF8)
        else -> MaterialTheme.colorScheme.primary
    }
    val remaining = (phaseRemainingMs / 1000f).coerceAtLeast(0f)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(plan.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            }
        },
        bottomBar = {
            val scope = rememberCoroutineScope()
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // Press-and-hold stop button
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(Color(0xFF28191E))
                        .border(1.dp, Color(0xFF7F1D1D), RoundedCornerShape(13.dp))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                val job = scope.launch {
                                    val start = System.currentTimeMillis()
                                    while (true) {
                                        val p = ((System.currentTimeMillis() - start) / 1000f).coerceIn(0f, 1f)
                                        stopHoldProgress = p
                                        if (p >= 1f) {
                                            pausedBeforeStop = paused
                                            paused = true
                                            showStopConfirm = true
                                            break
                                        }
                                        delay(16)
                                    }
                                }
                                waitForUpOrCancellation()
                                job.cancel()
                                stopHoldProgress = 0f
                            }
                        },
                ) {
                    if (stopHoldProgress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color(0x889D383D)),
                        )
                    }
                    Text(
                        text = if (stopHoldProgress > 0f) "蓄力终止…" else "长按终止",
                        color = Color(0xFFF87171),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                    )
                }

                Button(
                    onClick = { paused = !paused },
                    enabled = current.type != ShoulderPhaseType.COUNTDOWN || paused,
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier
                        .weight(1.3f)
                        .height(48.dp),
                ) {
                    Icon(if (paused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (paused) "继续训练" else "暂停", fontWeight = FontWeight.Bold)
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "动作 ${current.lessonIndex + 1}/${plan.lessonIds.size} · ${lesson.title}（${lesson.posture}）",
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val subText = when (current.type) {
                ShoulderPhaseType.COUNTDOWN -> "准备倒计时 · ${lesson.posture}"
                ShoulderPhaseType.REST -> "组间休息 · 下一组 ${current.setIndex + 1}/${lesson.sets}"
                ShoulderPhaseType.TRANSITION -> "下一动作 · ${lesson.posture}"
                else -> "第 ${current.setIndex} / ${lesson.sets} 组 · 第 ${current.repIndex} / ${lesson.reps} 次"
            }
            Text(subText, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            // Progress ring
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(164.dp)) {
                val track = MaterialTheme.colorScheme.surfaceVariant
                Canvas(Modifier.fillMaxSize()) {
                    val stroke = Stroke(width = 16f, cap = StrokeCap.Round)
                    drawCircle(color = track, style = stroke)
                    drawArc(
                        color = if (paused) Color.Gray else phaseColor,
                        startAngle = -90f,
                        sweepAngle = 360f * beat,
                        useCenter = false,
                        style = stroke,
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when {
                            paused -> "已暂停"
                            !ready -> "准备加载…"
                            else -> current.label
                        },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = phaseColor,
                    )
                    Text(
                        text = if (current.type == ShoulderPhaseType.COUNTDOWN) {
                            "${current.countValue}"
                        } else {
                            String.format(Locale.US, "00:%04.1f", remaining)
                        },
                        style = TextStyle(
                            fontSize = 30.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }
            }

            // Dynamic rep dots card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${lesson.title}（${if (lesson.bilateral) "左右各 ${lesson.reps / 2} 次" else "${lesson.reps} 次"}）",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        if (nextPhase != null) {
                            Text(
                                text = "下一拍：${nextPhase.label} ${nextPhase.seconds.toInt()}s",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        for (i in 1..lesson.reps) {
                            val done = i < current.repIndex || (i == current.repIndex && current.type in listOf(ShoulderPhaseType.SETTLE, ShoulderPhaseType.REST))
                            val now = i == current.repIndex && !done
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        when {
                                            done -> MaterialTheme.colorScheme.primary
                                            now -> phaseColor
                                            else -> MaterialTheme.colorScheme.surfaceVariant
                                        },
                                    ),
                            )
                        }
                    }
                }
            }

            // 3D BodyParts3D Anatomy Stage (supports 360° horizontal drag rotation)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(232.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, Color(0xFF263650), RoundedCornerShape(14.dp)),
            ) {
                ShoulderAnatomyWebView(
                    pose = pose,
                    showShell = true,
                    workoutMode = true,
                    modifier = Modifier.fillMaxSize(),
                    onReady = { visualReady = true },
                )
            }
        }
    }
}

@Composable
fun ShoulderSettingsScreen(
    onBack: () -> Unit,
    onOpenSystemRoleSettings: () -> Unit,
    onOpenReminders: () -> Unit,
    viewModel: ShoulderCareViewModel = hiltViewModel(),
) {
    val role by viewModel.selectedRole.collectAsStateWithLifecycle()
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val enabledCount = reminders.count { it.enabled }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ShoulderTopBar("设置", onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenSystemRoleSettings),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(role.avatarRes),
                        contentDescription = role.displayName,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text("陪伴角色 · ${role.displayName}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("${role.style} · 前往系统设置切换", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            // Activity Reminders entry matching prototype
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenReminders),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccessTime,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("活动提醒", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = if (enabledCount > 0) "已开启 $enabledCount 个时段" else "暂无开启的时段",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun ShoulderRemindersScreen(
    onBack: () -> Unit,
    viewModel: ShoulderCareViewModel = hiltViewModel(),
) {
    val reminders by viewModel.reminders.collectAsStateWithLifecycle()
    val repeatSchedule by viewModel.repeatSchedule.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    var editingReminder by remember { mutableStateOf<ShoulderReminder?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    if (showAddDialog || editingReminder != null) {
        ReminderEditorDialog(
            initial = editingReminder,
            onDismiss = {
                showAddDialog = false
                editingReminder = null
            },
            onSave = { title, hour, minute ->
                viewModel.upsertReminder(editingReminder?.id, title, hour, minute)
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShoulderTopBar("活动提醒", onBack) {
                ReminderRepeatLabel(
                    label = repeatSchedule.topBarLabel,
                    selectedModeIndex = repeatSchedule.mode.ordinal,
                    customDaysMask = repeatSchedule.customDaysMask,
                    onSelectEveryDay = {
                        viewModel.setRepeatSchedule(repeatSchedule.copy(mode = ReminderRepeatMode.EVERY_DAY))
                    },
                    onSelectWorkdays = {
                        viewModel.setRepeatSchedule(repeatSchedule.copy(mode = ReminderRepeatMode.WORKDAYS))
                    },
                    onSelectCustomDays = { mask ->
                        viewModel.setRepeatSchedule(ReminderRepeatSchedule(ReminderRepeatMode.CUSTOM, mask))
                    },
                )
            }
        },
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Button(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("添加提醒时间", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (reminders.isEmpty()) {
                Text(
                    text = "暂无提醒时段，点击下方按钮添加。",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
            reminders.forEach { item ->
                ShoulderSwipeToDeleteRow(
                    title = item.title,
                    onDelete = { scope.launch { viewModel.deleteReminder(item.id) } },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { editingReminder = item }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = item.timeText,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (item.enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = item.title,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = item.enabled,
                            onCheckedChange = { checked -> viewModel.toggleReminder(item.id, checked) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShoulderSwipeToDeleteRow(
    title: String,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    val deleteWidthDp = 76.dp
    val deleteWidthPx = with(LocalDensity.current) { deleteWidthDp.toPx() }
    var offsetX by remember { mutableFloatStateOf(0f) }
    val animatedOffset = animateFloatAsState(offsetX, label = "肩颈提醒滑动位置")

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(16.dp))
            .semantics {
                customActions = listOf(
                    CustomAccessibilityAction("删除$title") {
                        onDelete()
                        true
                    },
                )
            },
    ) {
        if (offsetX < 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(deleteWidthDp)
                    .fillMaxHeight()
                    .background(Color(0xFFEF4444))
                    .clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Text("删除", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedOffset.value.roundToInt(), 0) }
                .pointerInput(deleteWidthPx) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount).coerceIn(-deleteWidthPx, 0f)
                        },
                        onDragEnd = {
                            offsetX = if (offsetX < -deleteWidthPx * 0.4f) -deleteWidthPx else 0f
                        },
                        onDragCancel = { offsetX = 0f },
                    )
                },
            content = content,
        )
    }
}

@Composable
private fun ReminderEditorDialog(
    initial: ShoulderReminder?,
    onDismiss: () -> Unit,
    onSave: suspend (title: String, hour: Int, minute: Int) -> String?,
) {
    val scope = rememberCoroutineScope()
    var title by remember(initial) { mutableStateOf(initial?.title ?: "肩颈活动提醒") }
    var hour by remember(initial) { mutableIntStateOf(initial?.hour ?: 15) }
    var minute by remember(initial) { mutableIntStateOf(initial?.minute ?: 30) }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text(
                    text = if (initial != null) "编辑提醒时间" else "添加提醒时间",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )

                // Hour & Minute Wheel-style Stepper
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimeSpinnerColumn(
                        value = hour,
                        onIncrement = { hour = (hour + 1) % 24; errorText = null },
                        onDecrement = { hour = (hour + 23) % 24; errorText = null },
                    )
                    Text(
                        text = ":",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                    TimeSpinnerColumn(
                        value = minute,
                        onIncrement = { minute = (minute + 5) % 60; errorText = null },
                        onDecrement = { minute = (minute + 55) % 60; errorText = null },
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("提醒标题") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (errorText != null) {
                    Text(
                        text = errorText!!,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    TextButton(onClick = onDismiss) { Text("取消") }
                    TextButton(
                        onClick = {
                            scope.launch {
                                val err = onSave(title, hour, minute)
                                if (err != null) errorText = err else onDismiss()
                            }
                        },
                    ) { Text("保存", fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

@Composable
private fun TimeSpinnerColumn(
    value: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onIncrement) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "增加")
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Text(
                text = "%02d".format(value),
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            )
        }
        IconButton(onClick = onDecrement) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "减少")
        }
    }
}

@Composable
fun ShoulderHandbookScreen(
    onBack: () -> Unit,
    onOpenChapter: (String) -> Unit,
) {
    val grouped = remember { ShoulderCareCatalog.handbookChapters.groupBy { it.group } }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ShoulderTopBar("保养手册", onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            grouped.forEach { (groupName, chapters) ->
                Text(
                    text = groupName,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                chapters.forEach { chapter ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenChapter(chapter.id) },
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(chapter.title, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                                Text(chapter.summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShoulderChapterScreen(
    chapterId: String,
    onBack: () -> Unit,
) {
    val chapter = remember(chapterId) {
        ShoulderCareCatalog.handbookChapters.firstOrNull { it.id == chapterId }
            ?: ShoulderCareCatalog.handbookChapters.first()
    }
    val context = LocalContext.current
    var activeLessonId by remember(chapterId) { mutableStateOf(chapter.demoLessonIds.firstOrNull()) }
    var showShell by remember { mutableStateOf(true) }
    var showReferences by remember { mutableStateOf(false) }

    if (showReferences) {
        AlertDialog(
            onDismissRequest = { showReferences = false },
            title = { Text("参考资料") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    chapter.sources.forEach { (label, url) ->
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                }
                                .padding(vertical = 4.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showReferences = false }) { Text("关闭") }
            },
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ShoulderTopBar(chapter.title, onBack) {
                if (chapter.sources.isNotEmpty()) {
                    IconButton(onClick = { showReferences = true }) {
                        Icon(Icons.Rounded.Link, contentDescription = "参考资料")
                    }
                }
            }
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(chapter.description, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

            if (activeLessonId != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(240.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .border(1.dp, Color(0xFF263650), RoundedCornerShape(14.dp)),
                ) {
                    ShoulderAnatomyWebView(
                        pose = ShoulderPoseCommand(lessonId = activeLessonId!!),
                        showShell = showShell,
                        workoutMode = false,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (showShell) Color(0xD00C1325) else Color(0xFF74F1D6),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { showShell = !showShell },
                    ) {
                        Text(
                            text = if (showShell) "隐藏躯体" else "显示躯体",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (showShell) Color(0xFFDBEAFE) else Color(0xFF06231F),
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        )
                    }
                }
                if (chapter.demoLessonIds.size > 1) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        chapter.demoLessonIds.forEach { id ->
                            val l = ShoulderCareCatalog.lessonById(id)
                            val sel = id == activeLessonId
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { activeLessonId = id },
                            ) {
                                Text(
                                    text = l.title,
                                    fontSize = 12.sp,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            chapter.checks.forEach { (heading, body) ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(heading, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(body, fontSize = 13.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
