package com.lifeassistance.feature.pctrainer.ui

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Female
import androidx.compose.material.icons.rounded.Male
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.ui.BackNavigationHeader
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
        initialValue = "yujie_v5",
    )
}

@Composable
fun PcForceTutorialScreen(
    onBack: () -> Unit,
    viewModel: PcForceTutorialViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val voiceId by viewModel.selectedVoiceId.collectAsStateWithLifecycle()

    var isMale by remember { mutableStateOf(true) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var trialRunning by remember { mutableStateOf(false) }
    var trialSecondsLeft by remember { mutableIntStateOf(5) }
    var cameraResetTrigger by remember { mutableIntStateOf(0) }
    var showSources by remember { mutableStateOf(false) }

    val currentPage = when (selectedTab) {
        0 -> PelvicFloorPage.TRAINING
        1 -> PelvicFloorPage.COMPENSATION
        else -> PelvicFloorPage.BREATHING
    }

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
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BackNavigationHeader("零基础教学指南", onBack) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Row(
                        modifier = Modifier.padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        listOf(
                            Triple(true, Icons.Rounded.Male, "男性"),
                            Triple(false, Icons.Rounded.Female, "女性"),
                        ).forEach { (maleOption, icon, desc) ->
                            val active = isMale == maleOption
                            Surface(
                                shape = CircleShape,
                                color = if (active) primary else Color.Transparent,
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .clickable { isMale = maleOption },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = desc,
                                        tint = if (active) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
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

                // Three.js Offline 3D Anatomy Animation Card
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
                                text = if (isMale) "男性盆底 3D 解剖动画 · 拖拽旋转" else "女性盆底 3D 解剖动画 · 拖拽旋转",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = accentCyan,
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable { cameraResetTrigger += 1 },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "重置视角",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "重置视角",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        PelvicFloor3DWebView(
                            page = currentPage,
                            isMale = isMale,
                            resetTrigger = cameraResetTrigger,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(370.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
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
                                "1. 想象小便到一半突然轻柔截断尿流的那股向内向上提拉感。\n2. 发力瞬间阴茎根部微向内收、睾丸轻抬、肛门同步柔和收紧（保持 5–6 成力即可）。"
                            } else {
                                "1. 想象排尿中途轻轻截断尿流、同时向内向上轻托一颗小蓝莓的感觉。\n2. 发力瞬间阴道口与肛门向内向上柔和收拢，托起盆腔核心。"
                            }

                            1 -> "1. 一手轻放小腹，一手轻触臀部：发力时两处必须保持完全松软静止。\n2. 大腿内侧不要夹紧，若觉得憋气或发硬说明借力过猛，降至 5 成力。"
                            else -> "1. 呼气发力：嘴唇微张缓慢吐气，横膈膜上升，同步把 PC 肌向上提拉。\n2. 吸气放松：鼻子深吸气，横膈膜与盆底同步自然舒展下沉，零主动向下推挤。"
                        }
                        Text(
                            text = bodyText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            lineHeight = 22.sp,
                        )
                    }
                }

                // Collapsible 3D model & clinical reference attribution
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { showSources = !showSources },
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "解剖模型与教学依据来源",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Medium,
                            )
                            Icon(
                                imageVector = if (showSources) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showSources) "收起" else "展开",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        if (showSources) {
                            Text(
                                text = "• 男性解剖网格：BodyParts3D (© DBCLS, CC BY 4.0)\n" +
                                    "• 女性盆底及器官网格：Female Pelvic Floor Visualiser (© 2025 University of West Bohemia, MIT)\n" +
                                    "• 女性骨骼与肌群参考：HuBMAP Human Reference Atlas & Visible Human Female (CC BY 4.0)\n" +
                                    "• 动作与呼吸教学参考：NHS 盆底肌训练指南及动态 MRI 研究（动画幅度与节奏为教学示意）",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 18.sp,
                            )
                        }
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
                        "🖐 跟着 3D 动效试练 1 次 (5秒)"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
