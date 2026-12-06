package com.lifeassistance.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.audio.ManifestStatus
import com.lifeassistance.core.audio.VoicePack
import com.lifeassistance.core.audio.VoicePackRepository
import com.lifeassistance.core.audio.VoicePreviewPlayer
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VoiceHubUiState(
    val packs: List<VoicePack> = emptyList(),
    val selectedVoiceId: String = "yujie_v1",
    val manifestStatus: ManifestStatus = ManifestStatus(),
)

@HiltViewModel
class VoiceHubViewModel @Inject constructor(
    private val repository: VoicePackRepository,
    private val previewPlayer: VoicePreviewPlayer,
) : ViewModel() {
    val uiState = combine(
        repository.packs,
        repository.selectedVoiceId,
        repository.manifestStatus,
    ) { packs, selectedId, status ->
        VoiceHubUiState(
            packs = packs,
            selectedVoiceId = selectedId,
            manifestStatus = status,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VoiceHubUiState(),
    )

    fun selectVoice(packId: String) {
        viewModelScope.launch { repository.selectVoicePack(packId) }
    }

    fun previewVoice(pack: VoicePack) {
        previewPlayer.speakCue(pack.previewLine, pack.id)
    }

    suspend fun downloadVoice(packId: String, onProgress: (Float) -> Unit) {
        repository.downloadVoicePack(packId, onProgress)
    }

    suspend fun importLocalPack(name: String) {
        repository.importLocalPack(name)
    }

    suspend fun refreshRemoteManifest(): Result<ManifestStatus> = repository.refreshManifest()
}

@Composable
fun VoiceHubScreen(
    onBack: () -> Unit,
    viewModel: VoiceHubViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showLocalOnly by remember { mutableStateOf(false) }
    var isRefreshing by remember { mutableStateOf(false) }
    val downloadingProgress = remember { mutableStateMapOf<String, Float>() }

    LaunchedEffect(Unit) {
        viewModel.refreshRemoteManifest()
    }

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val rawName = uri.lastPathSegment?.substringAfterLast('/') ?: "自定义语音包.zip"
            scope.launch {
                viewModel.importLocalPack(rawName)
                snackbarHostState.showSnackbar("已导入本地语音包：$rawName")
            }
        }
    }

    val visiblePacks = if (showLocalOnly) {
        state.packs.filter { it.isDownloaded }
    } else {
        state.packs
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Top bar matching 06_voice_hub.png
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
                        text = "系统语音包管理",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(enabled = !isRefreshing) {
                            isRefreshing = true
                            scope.launch {
                                val res = viewModel.refreshRemoteManifest()
                                isRefreshing = false
                                res.onSuccess { status ->
                                    snackbarHostState.showSnackbar(
                                        "已同步清单（${status.sourceLabel} · 共 ${status.count} 款）"
                                    )
                                }
                            }
                        },
                ) {
                    Text(
                        text = if (isRefreshing) "🔄 刷新中" else "🔄 刷新清单",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            // 2 pill tabs matching 06_voice_hub.png
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceTabPill(
                    label = "🌐 在线语音广场 (联网)",
                    selected = !showLocalOnly,
                    onClick = { showLocalOnly = false },
                )
                VoiceTabPill(
                    label = "💾 本地已缓存",
                    selected = showLocalOnly,
                    onClick = { showLocalOnly = true },
                )
            }

            // Status bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (state.manifestStatus.online) Color(0xFF22C55E) else Color(0xFFF59E0B)),
                )
                Text(
                    text = "已同步清单 (${state.manifestStatus.sourceLabel}) · 共 ${state.manifestStatus.count} 款自然音色",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Voice pack list
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(visiblePacks, key = { it.id }) { pack ->
                    val isSelected = pack.id == state.selectedVoiceId
                    val progress = downloadingProgress[pack.id]

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = "${pack.emoji} ${pack.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = pack.description.ifBlank { "${pack.sizeMb} MB · ${pack.styleTag}" },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                viewModel.previewVoice(pack)
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("正在试听「${pack.name}」3秒样音")
                                                }
                                            },
                                    ) {
                                        Text(
                                            text = "▶ 试听3s",
                                            style = MaterialTheme.typography.labelMedium,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                                        )
                                    }

                                    when {
                                        isSelected -> {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primary,
                                            ) {
                                                Text(
                                                    text = "使用中",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                )
                                            }
                                        }

                                        pack.isDownloaded -> {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { viewModel.selectVoice(pack.id) },
                                            ) {
                                                Text(
                                                    text = "选用",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                                )
                                            }
                                        }

                                        else -> {
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable(enabled = progress == null) {
                                                        downloadingProgress[pack.id] = 0.05f
                                                        scope.launch {
                                                            viewModel.downloadVoice(pack.id) { p ->
                                                                downloadingProgress[pack.id] = p
                                                            }
                                                            downloadingProgress.remove(pack.id)
                                                            snackbarHostState.showSnackbar("「${pack.name}」已缓存到本地")
                                                        }
                                                    },
                                            ) {
                                                Text(
                                                    text = if (progress != null) "${(progress * 100).toInt()}%" else "↓ 下载",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            if (progress != null) {
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(999.dp)),
                                )
                            }
                        }
                    }
                }
            }

            // Bottom import local ZIP button matching 06_voice_hub.png
            Button(
                onClick = { zipPickerLauncher.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("📁 从手机导入本地语音包 ZIP", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun VoiceTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}
