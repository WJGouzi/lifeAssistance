package com.lifeassistance.feature.pctrainer.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.audio.VoiceCue
import com.lifeassistance.core.audio.VoicePackRepository
import com.lifeassistance.core.audio.VoicePreviewPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

@HiltViewModel
class PcForceTutorialViewModel @Inject constructor(
    voicePackRepository: VoicePackRepository,
    val voicePlayer: VoicePreviewPlayer,
) : ViewModel() {
    val selectedVoiceId = voicePackRepository.selectedVoiceId.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = "yujie_v1",
    )
}

@Composable
fun PcForceTutorialScreen(
    onBack: () -> Unit,
    viewModel: PcForceTutorialViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val voiceId by viewModel.selectedVoiceId.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var trialRunning by remember { mutableStateOf(false) }
    var trialSecondsLeft by remember { mutableIntStateOf(5) }

    // Deterministic infinite cycle: 0f = relaxed, 1f = contracted/lifted
    val cycleTransition = rememberInfiniteTransition(label = "pelvic_cycle")
    val autoPhase by cycleTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "autoPhase",
    )

    val phase = if (trialRunning) 1f else autoPhase
    val isExhaleLift = phase >= 0.5f

    DisposableEffect(Unit) {
        onDispose { viewModel.voicePlayer.stop() }
    }

    LaunchedEffect(trialRunning) {
        if (trialRunning) {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.vibrate(VibrationEffect.createOneShot(45, 220))
            viewModel.voicePlayer.playCue(VoiceCue.CONTRACT, voiceId)
            for (sec in 5 downTo 1) {
                trialSecondsLeft = sec
                delay(1000L)
            }
            vibrator?.vibrate(VibrationEffect.createOneShot(80, 90))
            viewModel.voicePlayer.playCue(VoiceCue.RELAX, voiceId)
            trialRunning = false
            trialSecondsLeft = 5
        }
    }

    val tabHeaders = listOf("1. 找准发力感", "2. 防代偿自检", "3. 呼吸配合")
    val stageTitle = when (selectedTab) {
        0 -> "矢状面解剖矢量动画 · PC 肌悬吊提拉"
        1 -> "三区孤立监测动画 · 腹臀零借力"
        else -> "膈肌-盆底联动动画 · 呼提吸沉"
    }
    val stageStatus = when (selectedTab) {
        0 -> if (isExhaleLift) "向上提拉" else "彻底回落"
        1 -> "仅盆底微动"
        else -> if (isExhaleLift) "呼气上提" else "吸气下沉"
    }
    val stageBadge = when (selectedTab) {
        0 -> if (isExhaleLift) "▲ PC肌悬吊带：向内向上提拉收紧 ▲" else "▼ PC肌悬吊带：完全放松回位 ▼"
        1 -> "✓ 腹肌/臀部保持松软 · 仅中心孤立发力"
        else -> if (isExhaleLift) "呼气：膈肌上升 + 盆底同步上提" else "吸气：膈肌下沉 + 盆底舒展放松"
    }

    val primary = MaterialTheme.colorScheme.primary
    val accentCyan = Color(0xFF38BDF8)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Top bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onBack),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回",
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    Text(
                        text = "零基础发力指南",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // 3 compact pill tabs
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    tabHeaders.forEachIndexed { idx, label ->
                        val selected = idx == selectedTab
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (selected) primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { selectedTab = idx },
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 9.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }

                // Deterministic Vector Anatomical Animation Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stageTitle,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentCyan,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isExhaleLift) primary else accentCyan),
                                )
                                Text(
                                    text = stageStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isExhaleLift) primary else accentCyan,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(255.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0B111A)),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                when (selectedTab) {
                                    0 -> drawSagittalSlingAnatomy(phase, primary, accentCyan)
                                    1 -> drawIsolationCheckDiagram(phase, primary, accentCyan)
                                    else -> drawBreathingPistonDiagram(phase, primary, accentCyan)
                                }
                            }

                            // Crisp vector anatomical labels overlay (deterministic per tab)
                            when (selectedTab) {
                                0 -> {
                                    AnatomyTag("膀胱", Alignment.TopCenter, Modifier.padding(top = 26.dp), Color(0xFF94A3B8))
                                    AnatomyTag("耻骨", Alignment.CenterStart, Modifier.padding(start = 18.dp, top = 28.dp), Color(0xFF94A3B8))
                                    AnatomyTag("前列腺", Alignment.Center, Modifier.padding(bottom = 18.dp), accentCyan)
                                    AnatomyTag("尾骨", Alignment.CenterEnd, Modifier.padding(end = 18.dp, top = 28.dp), Color(0xFF94A3B8))
                                }

                                1 -> {
                                    AnatomyTag("小腹：松软 ✓", Alignment.TopStart, Modifier.padding(start = 16.dp, top = 24.dp), accentCyan)
                                    AnatomyTag("臀部：松软 ✓", Alignment.TopEnd, Modifier.padding(end = 16.dp, top = 24.dp), accentCyan)
                                    AnatomyTag("PC 肌：孤立提拉", Alignment.Center, Modifier.padding(top = 34.dp), primary)
                                }

                                else -> {
                                    AnatomyTag(
                                        if (isExhaleLift) "横膈膜 · 呼气上升 ↑" else "横膈膜 · 吸气下沉 ↓",
                                        Alignment.TopCenter,
                                        Modifier.padding(top = 18.dp),
                                        accentCyan,
                                    )
                                    AnatomyTag(
                                        if (isExhaleLift) "盆底肌 · 同步提拉 ↑" else "盆底肌 · 同步放松 ↓",
                                        Alignment.Center,
                                        Modifier.padding(top = 56.dp),
                                        primary,
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = (if (isExhaleLift || selectedTab == 1) primary else accentCyan).copy(alpha = 0.92f),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp),
                            ) {
                                Text(
                                    text = stageBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF04140E),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }

                // Direct physiological guidance card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = when (selectedTab) {
                                0 -> "💡 最直白的发力感觉"
                                1 -> "💡 3 秒防代偿自检法"
                                else -> "💡 呼吸与盆底联动口诀"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val bodyText = when (selectedTab) {
                            0 -> "1. 想象小便到一半突然强行憋住、切断尿流的那股劲。\n2. 发力瞬间阴茎根部微向内抽动、睾丸微微上提、肛门同步收紧。"
                            1 -> "1. 一手轻放小腹，一手轻触臀大肌：发力时两处必须保持完全松软。\n2. 大腿内侧不要夹紧，若觉得发硬或憋气说明借力过猛，请降至 5 成力。"
                            else -> "1. 呼气发力：嘴唇微张缓慢吐气，横膈膜上升，同步把 PC 肌向上提拉。\n2. 吸气放松：鼻子深吸气，横膈膜与盆底同步下沉（逆向凯格尔）。"
                        }
                        Text(
                            text = bodyText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 22.sp,
                        )
                    }
                }
            }

            // Bottom 5-second guided trial CTA
            Button(
                onClick = { if (!trialRunning) trialRunning = true },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .height(50.dp),
            ) {
                Text(
                    text = if (trialRunning) {
                        "▲ 保持夹紧上提 · 还剩 ${trialSecondsLeft} 秒"
                    } else {
                        "🖐 跟着动画试练 1 次 (5秒)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.AnatomyTag(
    text: String,
    alignment: Alignment,
    modifier: Modifier = Modifier,
    color: Color,
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color(0xCC111926),
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.45f)),
        modifier = modifier.align(alignment),
    ) {
        Text(
            text = text,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
        )
    }
}

/**
 * Tab 1: Pure vector sagittal pelvic floor diagram with smooth PC muscle hammock lift.
 */
private fun DrawScope.drawSagittalSlingAnatomy(
    phase: Float,
    primary: Color,
    cyan: Color,
) {
    val w = size.width
    val h = size.height
    val lift = phase * 22.dp.toPx()

    // Subtle grid lines
    val gridColor = Color(0xFF1A2433)
    for (i in 1..4) {
        val y = h * (i / 5f)
        drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
    }

    // Bladder outline (upper oval)
    drawOval(
        color = cyan.copy(alpha = 0.14f),
        topLeft = Offset(w * 0.35f, h * 0.14f - lift * 0.25f),
        size = Size(w * 0.30f, h * 0.22f),
    )
    drawOval(
        color = cyan.copy(alpha = 0.55f),
        topLeft = Offset(w * 0.35f, h * 0.14f - lift * 0.25f),
        size = Size(w * 0.30f, h * 0.22f),
        style = Stroke(width = 2.dp.toPx()),
    )

    // Prostate gland (below bladder, gently lifted by PC sling)
    drawCircle(
        color = cyan.copy(alpha = 0.24f),
        radius = 16.dp.toPx(),
        center = Offset(w * 0.50f, h * 0.44f - lift * 0.5f),
    )
    drawCircle(
        color = cyan.copy(alpha = 0.75f),
        radius = 16.dp.toPx(),
        center = Offset(w * 0.50f, h * 0.44f - lift * 0.5f),
        style = Stroke(width = 2.dp.toPx()),
    )

    // Pubic bone (left anchor) & Coccyx (right anchor)
    drawRoundRect(
        color = Color(0xFF3B4B62),
        topLeft = Offset(w * 0.16f, h * 0.52f),
        size = Size(16.dp.toPx(), 28.dp.toPx()),
        cornerRadius = CornerRadius(6.dp.toPx()),
    )
    drawRoundRect(
        color = Color(0xFF3B4B62),
        topLeft = Offset(w * 0.80f, h * 0.52f),
        size = Size(14.dp.toPx(), 26.dp.toPx()),
        cornerRadius = CornerRadius(6.dp.toPx()),
    )

    // Baseline relaxed reference arc (dashed)
    val basePath = Path().apply {
        moveTo(w * 0.20f, h * 0.58f)
        quadraticTo(w * 0.50f, h * 0.76f, w * 0.80f, h * 0.58f)
    }
    drawPath(
        path = basePath,
        color = Color(0xFF475569).copy(alpha = 0.5f),
        style = Stroke(
            width = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        ),
    )

    // Animated glowing PC Muscle Hammock Sling
    val slingPath = Path().apply {
        moveTo(w * 0.20f, h * 0.58f)
        quadraticTo(w * 0.50f, h * 0.75f - lift * 1.4f, w * 0.80f, h * 0.58f)
    }
    drawPath(
        path = slingPath,
        color = primary.copy(alpha = 0.28f + 0.32f * phase),
        style = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Round),
    )
    drawPath(
        path = slingPath,
        color = primary,
        style = Stroke(width = 5.dp.toPx(), cap = StrokeCap.Round),
    )

    // 3 upward vector arrows under the hammock
    val arrowXs = listOf(w * 0.38f, w * 0.50f, w * 0.62f)
    arrowXs.forEach { ax ->
        val baseY = h * 0.77f - lift * 0.5f
        val tipY = baseY - (14.dp.toPx() + phase * 8.dp.toPx())
        drawLine(primary, Offset(ax, baseY), Offset(ax, tipY), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(primary, Offset(ax, tipY), Offset(ax - 5.dp.toPx(), tipY + 6.dp.toPx()), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(primary, Offset(ax, tipY), Offset(ax + 5.dp.toPx(), tipY + 6.dp.toPx()), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
    }
}

/**
 * Tab 2: 3-Zone isolation check (Abdomen relaxed, Glutes relaxed, Pelvic core lifting).
 */
private fun DrawScope.drawIsolationCheckDiagram(
    phase: Float,
    primary: Color,
    cyan: Color,
) {
    val w = size.width
    val h = size.height
    val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))

    // Left zone: Abdomen (stays completely calm & static)
    drawCircle(
        color = cyan.copy(alpha = 0.10f),
        radius = 34.dp.toPx(),
        center = Offset(w * 0.23f, h * 0.45f),
    )
    drawCircle(
        color = cyan.copy(alpha = 0.6f),
        radius = 34.dp.toPx(),
        center = Offset(w * 0.23f, h * 0.45f),
        style = Stroke(width = 2.dp.toPx(), pathEffect = dash),
    )

    // Right zone: Glutes (stays completely calm & static)
    drawCircle(
        color = cyan.copy(alpha = 0.10f),
        radius = 34.dp.toPx(),
        center = Offset(w * 0.77f, h * 0.45f),
    )
    drawCircle(
        color = cyan.copy(alpha = 0.6f),
        radius = 34.dp.toPx(),
        center = Offset(w * 0.77f, h * 0.45f),
        style = Stroke(width = 2.dp.toPx(), pathEffect = dash),
    )

    // Center isolated PC core (only this zone pulses and lifts)
    val lift = phase * 14.dp.toPx()
    val pulseRadius = (26f + phase * 10f).dp.toPx()
    drawCircle(
        color = primary.copy(alpha = 0.16f + 0.24f * phase),
        radius = pulseRadius,
        center = Offset(w * 0.50f, h * 0.56f - lift),
    )
    drawCircle(
        color = primary,
        radius = 22.dp.toPx(),
        center = Offset(w * 0.50f, h * 0.56f - lift),
        style = Stroke(width = 3.dp.toPx()),
    )

    // Isolation barrier dividers
    drawLine(
        color = Color(0xFF334155),
        start = Offset(w * 0.37f, h * 0.22f),
        end = Offset(w * 0.37f, h * 0.78f),
        strokeWidth = 1.5.dp.toPx(),
        pathEffect = dash,
    )
    drawLine(
        color = Color(0xFF334155),
        start = Offset(w * 0.63f, h * 0.22f),
        end = Offset(w * 0.63f, h * 0.78f),
        strokeWidth = 1.5.dp.toPx(),
        pathEffect = dash,
    )
}

/**
 * Tab 3: Synchronized Diaphragm & Pelvic Floor breathing piston animation.
 */
private fun DrawScope.drawBreathingPistonDiagram(
    phase: Float,
    primary: Color,
    cyan: Color,
) {
    val w = size.width
    val h = size.height
    // phase = 1f -> exhale (both move UP); phase = 0f -> inhale (both move DOWN)
    val pistonShift = (0.5f - phase) * 26.dp.toPx()
    val activeColor = if (phase >= 0.5f) primary else cyan

    // Core cylinder guide walls
    drawRoundRect(
        color = Color(0xFF1E293B),
        topLeft = Offset(w * 0.24f, h * 0.18f),
        size = Size(w * 0.52f, h * 0.60f),
        cornerRadius = CornerRadius(18.dp.toPx()),
        style = Stroke(width = 1.5.dp.toPx()),
    )

    // Upper dome: Diaphragm
    val diaY = h * 0.31f + pistonShift
    val diaPath = Path().apply {
        moveTo(w * 0.28f, diaY + 12.dp.toPx())
        quadraticTo(w * 0.50f, diaY - 16.dp.toPx(), w * 0.72f, diaY + 12.dp.toPx())
    }
    drawPath(diaPath, cyan.copy(alpha = 0.25f), style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round))
    drawPath(diaPath, cyan, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))

    // Lower hammock: Pelvic floor (moves in exact unison with diaphragm)
    val pfY = h * 0.64f + pistonShift
    val pfPath = Path().apply {
        moveTo(w * 0.28f, pfY - 8.dp.toPx())
        quadraticTo(w * 0.50f, pfY + 16.dp.toPx(), w * 0.72f, pfY - 8.dp.toPx())
    }
    drawPath(pfPath, primary.copy(alpha = 0.25f), style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round))
    drawPath(pfPath, primary, style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))

    // Synchronized vertical linkage arrows
    val centerArrowTop = diaY + 20.dp.toPx()
    val centerArrowBottom = pfY - 16.dp.toPx()
    drawLine(
        color = activeColor.copy(alpha = 0.75f),
        start = Offset(w * 0.50f, centerArrowTop),
        end = Offset(w * 0.50f, centerArrowBottom),
        strokeWidth = 2.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f)),
    )
}
