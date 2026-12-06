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
import androidx.compose.foundation.Image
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeassistance.feature.pctrainer.R
import kotlinx.coroutines.delay

@Composable
fun PcForceTutorialScreen(
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var trialRunning by remember { mutableStateOf(false) }
    var trialSecondsLeft by remember { mutableIntStateOf(5) }

    val pulseTransition = rememberInfiniteTransition(label = "anatomy_pulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    LaunchedEffect(trialRunning) {
        if (trialRunning) {
            @Suppress("DEPRECATION")
            val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            vibrator?.vibrate(VibrationEffect.createOneShot(45, 220))
            for (sec in 5 downTo 1) {
                trialSecondsLeft = sec
                delay(1000L)
            }
            vibrator?.vibrate(VibrationEffect.createOneShot(80, 90))
            trialRunning = false
            trialSecondsLeft = 5
        }
    }

    val tabHeaders = listOf("1. 找准发力感", "2. 防代偿自检", "3. 呼吸配合")
    val stageTitle = when (selectedTab) {
        0 -> "盆底矢状面解剖动画 · 找准发力"
        1 -> "盆底矢状面解剖动画 · 防代偿孤立"
        else -> "盆底矢状面解剖动画 · 呼吸联动"
    }
    val stageStatus = when (selectedTab) {
        0 -> "提拉脉冲"
        1 -> "腹臀松弛"
        else -> "吸沉呼提"
    }
    val stageBadge = when (selectedTab) {
        0 -> "▲ PC肌悬吊带：向内向上提拉 ▲"
        1 -> "✓ 仅盆底中心微动 · 小腹臀部完全松软"
        else -> "呼气上提收紧 · 吸气下沉彻底放松"
    }

    val primary = MaterialTheme.colorScheme.primary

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
                // Top bar matching 03_force_tutorial.png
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

                // 3 compact pill tabs matching 03_force_tutorial.png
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

                // Anatomy reference visual card with live animated overlay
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
                                color = Color(0xFF38BDF8),
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(primary.copy(alpha = 0.45f + 0.55f * pulse)),
                                )
                                Text(
                                    text = stageStatus,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primary,
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(212.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF0E141C)),
                            contentAlignment = Alignment.BottomCenter,
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.anatomy_reference),
                                contentDescription = "男性盆底矢状面解剖图",
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier.fillMaxSize(),
                            )

                            // Animated vector overlay synchronized to the selected tab
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val w = size.width
                                val h = size.height
                                val liftOffset = pulse * 14.dp.toPx()

                                when (selectedTab) {
                                    0 -> {
                                        // Glowing PC sling upward pulse
                                        val slingPath = Path().apply {
                                            moveTo(w * 0.30f, h * 0.56f)
                                            quadraticTo(w * 0.54f, h * 0.65f - liftOffset, w * 0.72f, h * 0.45f)
                                        }
                                        drawPath(
                                            path = slingPath,
                                            color = primary.copy(alpha = 0.25f + 0.45f * pulse),
                                            style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round),
                                        )
                                        drawCircle(
                                            color = primary.copy(alpha = 0.4f + 0.5f * pulse),
                                            radius = (8 + pulse * 6).dp.toPx(),
                                            center = Offset(w * 0.52f, h * 0.58f - liftOffset),
                                        )
                                    }

                                    1 -> {
                                        // Isolation rings: relax abdomen & glute (blue dashed/soft), focus center (green)
                                        drawCircle(
                                            color = Color(0xFF38BDF8).copy(alpha = 0.25f),
                                            radius = 24.dp.toPx(),
                                            center = Offset(w * 0.26f, h * 0.28f),
                                            style = Stroke(width = 2.dp.toPx()),
                                        )
                                        drawCircle(
                                            color = Color(0xFF38BDF8).copy(alpha = 0.25f),
                                            radius = 24.dp.toPx(),
                                            center = Offset(w * 0.80f, h * 0.58f),
                                            style = Stroke(width = 2.dp.toPx()),
                                        )
                                        drawCircle(
                                            color = primary.copy(alpha = 0.4f + 0.45f * pulse),
                                            radius = 16.dp.toPx(),
                                            center = Offset(w * 0.52f, h * 0.56f),
                                            style = Stroke(width = 3.dp.toPx()),
                                        )
                                    }

                                    else -> {
                                        // Breathing sync wave (diaphragm <-> pelvic floor)
                                        val waveY = h * 0.35f - liftOffset
                                        drawLine(
                                            color = Color(0xFF38BDF8).copy(alpha = 0.7f),
                                            start = Offset(w * 0.32f, waveY),
                                            end = Offset(w * 0.68f, waveY),
                                            strokeWidth = 3.dp.toPx(),
                                            cap = StrokeCap.Round,
                                        )
                                        drawLine(
                                            color = primary.copy(alpha = 0.85f),
                                            start = Offset(w * 0.34f, h * 0.60f - liftOffset),
                                            end = Offset(w * 0.66f, h * 0.60f - liftOffset),
                                            strokeWidth = 4.dp.toPx(),
                                            cap = StrokeCap.Round,
                                        )
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = primary.copy(alpha = 0.90f),
                                modifier = Modifier.padding(bottom = 10.dp),
                            ) {
                                Text(
                                    text = stageBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }

                // Direct physiological guidance card matching 03_force_tutorial.png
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
                            1 -> "1. 一手轻放小腹，一手摸臀部：发力时两处必须保持完全松软。\n2. 大腿内侧不要夹紧，若觉得憋气或发硬说明借力过猛，请降至 5 成力。"
                            else -> "1. 呼气发力：嘴唇微张缓慢吐气，同时把 PC 肌向内向上轻轻提拉。\n2. 吸气放松：鼻子深吸气，感受盆底像降落伞一样彻底下沉放松。"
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

            // Bottom 5-second guided trial CTA matching 03_force_tutorial.png
            Button(
                onClick = {
                    if (!trialRunning) trialRunning = true
                },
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
