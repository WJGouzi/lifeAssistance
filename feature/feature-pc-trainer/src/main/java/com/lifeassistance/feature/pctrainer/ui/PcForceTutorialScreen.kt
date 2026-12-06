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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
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
import com.lifeassistance.feature.pctrainer.R
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class PcForceTutorialViewModel @Inject constructor(
    voicePackRepository: VoicePackRepository,
    val voicePlayer: VoicePreviewPlayer,
) : ViewModel() {
    val selectedVoiceId = voicePackRepository.selectedVoiceId.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = "yujie_v4",
    )
}

@Composable
fun PcForceTutorialScreen(
    onBack: () -> Unit,
    viewModel: PcForceTutorialViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voiceId by viewModel.selectedVoiceId.collectAsStateWithLifecycle()

    // HorizontalPager: Page 0 = Male medical sagittal anatomy, Page 1 = Female medical sagittal anatomy
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { 2 })
    val isMale = pagerState.currentPage == 0

    var selectedTab by remember { mutableIntStateOf(0) }
    var trialRunning by remember { mutableStateOf(false) }
    var trialSecondsLeft by remember { mutableIntStateOf(5) }

    val pulseTransition = rememberInfiniteTransition(label = "medical_lift")
    val autoPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "autoPhase",
    )
    val phase = if (trialRunning) 1f else autoPhase
    val isLifting = phase >= 0.5f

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
                // Top bar + Male/Female pill switcher synced to HorizontalPager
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
                            text = "医学解剖发力指南",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Row(modifier = Modifier.padding(3.dp)) {
                            listOf(0 to "♂ 男生", 1 to "♀ 女生").forEach { (idx, label) ->
                                val active = pagerState.currentPage == idx
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (active) primary else Color.Transparent,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        },
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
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

                // Real Medical Sagittal Anatomy Pager (Swipe left/right between Male & Female)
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
                                text = if (isMale) "♂ 男性盆底医学矢状面图" else "♀ 女性盆底医学矢状面图",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentCyan,
                            )
                            Text(
                                text = "← 左右滑动切换男女图 →",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp),
                        ) { page ->
                            val drawableRes = if (page == 0) {
                                R.drawable.anatomy_male_medical
                            } else {
                                R.drawable.anatomy_female_medical
                            }
                            val bgColor = if (page == 0) Color(0xFF0E141C) else Color(0xFFF8FAFC)

                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(bgColor),
                                contentAlignment = Alignment.BottomCenter,
                            ) {
                                Image(
                                    painter = painterResource(id = drawableRes),
                                    contentDescription = if (page == 0) "男性盆底医学解剖图" else "女性盆底医学解剖图",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(bottom = 32.dp),
                                )

                                // Clean animated force direction indicator synced to Tab
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height
                                    val shift = phase * 12.dp.toPx()
                                    val arrowColor = if (isLifting) primary else accentCyan
                                    val baseY = h * 0.78f - shift
                                    val tipY = baseY - 16.dp.toPx()
                                    listOf(w * 0.42f, w * 0.50f, w * 0.58f).forEach { ax ->
                                        drawLine(arrowColor, Offset(ax, baseY), Offset(ax, tipY), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                                        drawLine(arrowColor, Offset(ax, tipY), Offset(ax - 5.dp.toPx(), tipY + 6.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                                        drawLine(arrowColor, Offset(ax, tipY), Offset(ax + 5.dp.toPx(), tipY + 6.dp.toPx()), strokeWidth = 3.dp.toPx(), cap = StrokeCap.Round)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = (if (isLifting) primary else accentCyan).copy(alpha = 0.94f),
                                    modifier = Modifier.padding(bottom = 8.dp),
                                ) {
                                    Text(
                                        text = when (selectedTab) {
                                            0 -> if (isLifting) "▲ PC 肌悬吊带：向内向上提拉 ▲" else "▼ PC 肌悬吊带：彻底下沉放松 ▼"
                                            1 -> "✓ 腹肌与臀部保持松软 · 仅盆底发力"
                                            else -> if (isLifting) "呼气上提 · 吸气下沉放松" else "吸气下沉 · 盆底彻底舒展"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF04140E),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }

                        // Pager dots
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            repeat(2) { idx ->
                                Box(
                                    modifier = Modifier
                                        .padding(horizontal = 4.dp)
                                        .size(if (pagerState.currentPage == idx) 8.dp else 6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (pagerState.currentPage == idx) primary else MaterialTheme.colorScheme.outline
                                        ),
                                )
                            }
                        }
                    }
                }

                // Physiological cue card adapted to Male vs Female
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(15.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = when (selectedTab) {
                                0 -> if (isMale) "💡 男生最直白的发力感觉" else "💡 女生最直白的发力感觉"
                                1 -> "💡 3 秒防代偿自检法"
                                else -> "💡 呼吸与盆底联动口诀"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        val bodyText = when (selectedTab) {
                            0 -> if (isMale) {
                                "1. 想象小便到一半突然强行憋住、切断尿流的那股劲。\n2. 发力瞬间阴茎根部微向内抽动、睾丸微微上提、肛门同步收紧。"
                            } else {
                                "1. 想象排尿中途轻轻截断尿流、同时向上吸住一颗小蓝莓的感觉。\n2. 发力瞬间阴道口与肛门向内向上轻微收拢，托起盆腔核心。"
                            }

                            1 -> "1. 一手轻放小腹，一手轻触臀部：发力时两处必须保持完全松软。\n2. 大腿内侧不要夹紧，若觉得憋气或发硬说明借力过猛，降至 5 成力。"
                            else -> "1. 呼气发力：嘴唇微张缓慢吐气，横膈膜上升，同步把 PC 肌向上提拉。\n2. 吸气放松：鼻子深吸气，横膈膜与盆底同步下沉彻底放松。"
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
                        "▲ 保持夹紧 · 还剩 ${trialSecondsLeft} 秒"
                    } else {
                        "🖐 跟着解剖图试练 1 次 (5秒)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
