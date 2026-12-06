package com.lifeassistance.feature.pctrainer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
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
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.data.TrainingPlan
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PcHomeUiState(
    val headsetState: HeadsetState = HeadsetState.Disconnected,
    val activeVoice: VoicePack? = null,
    val allVoices: List<VoicePack> = emptyList(),
    val activePlan: TrainingPlan? = null,
)

@HiltViewModel
class PcTrainerHomeViewModel @Inject constructor(
    headsetMonitor: HeadsetMonitor,
    private val voicePackRepository: VoicePackRepository,
    pcTrainerRepository: PcTrainerRepository,
) : ViewModel() {
    val uiState = combine(
        headsetMonitor.state,
        voicePackRepository.packs,
        voicePackRepository.selectedVoiceId,
        pcTrainerRepository.state,
    ) { headset, packs, selectedId, pcState ->
        PcHomeUiState(
            headsetState = headset,
            activeVoice = packs.firstOrNull { it.id == selectedId } ?: packs.firstOrNull(),
            allVoices = packs,
            activePlan = pcTrainerRepository.resolvePlan(pcState),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PcHomeUiState(activePlan = pcTrainerRepository.allPlans[2]),
    )

    fun selectVoice(packId: String) {
        viewModelScope.launch { voicePackRepository.selectVoicePack(packId) }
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
    var showHeadsetGateDialog by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }

    // Auto-unlock and start training the moment a headset connects while the gate dialog is open
    LaunchedEffect(state.headsetState, showHeadsetGateDialog) {
        if (showHeadsetGateDialog && state.headsetState is HeadsetState.Connected) {
            showHeadsetGateDialog = false
            onStartTraining()
        }
    }

    val plan = state.activePlan
    val connected = state.headsetState as? HeadsetState.Connected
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar matching 02_pc_home.png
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
                        text = "PC 肌训练",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenPlans),
                    ) {
                        Text(
                            text = "📅 切换计划",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenReminders),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("⏰", fontSize = 16.sp)
                        }
                    }
                }
            }

            // Main hero glass container matching 02_pc_home.png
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
                        // Top info header: plan pill + voice selector pill + schedule line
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
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable(onClick = onOpenPlans),
                                ) {
                                    Text(
                                        text = "🔥 ${plan?.badgeTitle ?: "1个月挑战 · Day 8/30"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }

                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showVoiceSheet = true },
                                ) {
                                    Text(
                                        text = "🎙 ${state.activeVoice?.name ?: "御姐风"} ▾",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }

                            Text(
                                text = plan?.scheduleSummary
                                    ?: "今日课表：快收闪击 + 慢收长憋 · 4 组 (约 6 分 20 秒)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        // Central glowing circular Start button matching 02_pc_home.png
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(204.dp)
                                .shadow(
                                    elevation = 28.dp,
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
                                .clickable {
                                    if (connected != null) {
                                        onStartTraining()
                                    } else {
                                        showHeadsetGateDialog = true
                                    }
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
                                    text = "开始今日训练",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "需佩戴耳机",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                                )
                            }
                        }

                        // Bottom section: headset status pill + tutorial entry pill
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (connected != null) {
                                    primary.copy(alpha = 0.12f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (connected != null) primary else MaterialTheme.colorScheme.outline,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (connected != null) primary else Color(0xFFF59E0B)),
                                    )
                                    Spacer(Modifier.size(8.dp))
                                    Text(
                                        text = if (connected != null) {
                                            "已连接${connected.type.label} · ${connected.deviceName}"
                                        } else {
                                            "未检测到耳机 · 请先佩戴蓝牙或有线耳机"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (connected != null) primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(onClick = onOpenTutorial),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 13.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "📖 零基础发力教学 & 解剖动画指南",
                                        style = MaterialTheme.typography.bodyMedium,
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

    // Half-screen bottom voice picker sheet (only available on PC Home, never during training)
    if (showVoiceSheet) {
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
                    text = "选择训练引导音色",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "训练开始后为防止分心将锁定音色，可在系统设置下载更多语音包",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(2.dp))
                state.allVoices.forEach { pack ->
                    val selected = pack.id == state.activeVoice?.id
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
                            .clickable {
                                viewModel.selectVoice(pack.id)
                                showVoiceSheet = false
                            },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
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
                            if (selected) {
                                Text(
                                    text = "使用中",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Real-time headset gate modal
    if (showHeadsetGateDialog) {
        AlertDialog(
            onDismissRequest = { showHeadsetGateDialog = false },
            title = { Text("🎧 需先佩戴耳机") },
            text = {
                Text("为防止训练语音外放社死，系统正在实时监听蓝牙/有线耳机连接。连上耳机瞬间将自动解锁并开始训练。")
            },
            confirmButton = {
                TextButton(onClick = { showHeadsetGateDialog = false }) {
                    Text("取消")
                }
            },
        )
    }
}
