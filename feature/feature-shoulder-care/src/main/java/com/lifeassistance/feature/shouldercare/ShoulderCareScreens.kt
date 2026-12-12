package com.lifeassistance.feature.shouldercare

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.ui.BackNavigationHeader
import com.lifeassistance.core.ui.CompanionGreetingPlayer
import com.lifeassistance.core.ui.CompanionRole
import com.lifeassistance.core.ui.CompanionRoleRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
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

    fun selectPlan(planId: String) {
        viewModelScope.launch { preferences.setSelectedPlanId(planId) }
    }

    fun selectRole(role: CompanionRole) {
        viewModelScope.launch { roleRepository.setRole(role) }
    }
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
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // Top Plan & Clickable Role Avatar (no speaker button on home)
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(24.dp),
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
                                fontSize = 18.sp,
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
                                    .size(36.dp)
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

                    // Press-and-hold 1.2s circular launch ring
                    val accent = MaterialTheme.colorScheme.primary
                    val trackColor = accent.copy(alpha = 0.25f)
                    val scope = rememberCoroutineScope()
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(172.dp)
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
                                val stroke = Stroke(width = 14f, cap = StrokeCap.Round)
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
                                modifier = Modifier.size(56.dp),
                            )
                        }
                        Text(
                            text = "长按开始训练",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    // Pure icon button for Training Plans (no text label)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Start,
                    ) {
                        IconButton(onClick = onOpenPlans) {
                            Icon(
                                imageVector = Icons.Rounded.FormatListBulleted,
                                contentDescription = "训练计划",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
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
                                    imageVector = Icons.Rounded.VolumeUp,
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

    DisposableEffect(audioPlayer) {
        onDispose { audioPlayer.stop() }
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
        val startNs = System.nanoTime()
        var lastCueTag = ""

        while (playing) {
            val elapsedTotal = ((System.nanoTime() - startNs) / 1_000_000_000f).coerceAtMost(totalLen)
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

    var phaseIndex by remember { mutableIntStateOf(0) }
    var elapsed by remember { mutableFloatStateOf(0f) }
    var paused by remember { mutableStateOf(false) }
    var completed by remember { mutableStateOf(false) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var stopHoldProgress by remember { mutableFloatStateOf(0f) }

    DisposableEffect(audioPlayer) {
        onDispose { audioPlayer.stop() }
    }

    LaunchedEffect(phaseIndex, completed) {
        if (completed || phaseIndex >= phases.size) return@LaunchedEffect
        val current = phases[phaseIndex]
        if (!paused) {
            audioPlayer.playCue(role.id, current.toneCue, current.voiceCue)
        }
    }

    LaunchedEffect(paused, completed) {
        if (paused) {
            audioPlayer.stop()
            return@LaunchedEffect
        }
        if (completed) return@LaunchedEffect
        var lastNs = System.nanoTime()
        while (!paused && !completed && phaseIndex < phases.size) {
            delay(16)
            val now = System.nanoTime()
            val dt = ((now - lastNs) / 1_000_000_000f).coerceAtMost(0.1f)
            lastNs = now
            val nextElapsed = elapsed + dt
            if (nextElapsed >= phases[phaseIndex].seconds) {
                if (phaseIndex + 1 >= phases.size) {
                    completed = true
                    audioPlayer.playCue(role.id, "change", "shoulder_done")
                    break
                } else {
                    phaseIndex += 1
                    elapsed = 0f
                }
            } else {
                elapsed = nextElapsed
            }
        }
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = {
                showStopConfirm = false
                paused = false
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
                        paused = false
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
    val beat = (elapsed / current.seconds.coerceAtLeast(0.1f)).coerceIn(0f, 1f)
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
    val remaining = (current.seconds - elapsed).coerceAtLeast(0f)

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
                        text = if (paused) "已暂停" else current.label,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = phaseColor,
                    )
                    Text(
                        text = if (current.type == ShoulderPhaseType.COUNTDOWN) "${current.countValue}" else "00:%04.1f".format(remaining),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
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
                )
            }
        }
    }
}

@Composable
fun ShoulderSettingsScreen(
    onBack: () -> Unit,
    onOpenSystemRoleSettings: () -> Unit,
    viewModel: ShoulderCareViewModel = hiltViewModel(),
) {
    val role by viewModel.selectedRole.collectAsStateWithLifecycle()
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
            // Read-only summary jumping to System Settings -> Role Settings (no voice pack picker)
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ShoulderTopBar(chapter.title, onBack) },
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

            if (chapter.sources.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("中文参考资料", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        chapter.sources.forEach { (label, url) ->
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
