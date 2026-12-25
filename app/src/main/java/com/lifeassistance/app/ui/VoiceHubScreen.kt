package com.lifeassistance.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.audio.ManifestStatus
import com.lifeassistance.core.audio.VoicePack
import com.lifeassistance.core.audio.VoicePackRepository
import com.lifeassistance.core.audio.VoicePreviewPlayer
import com.lifeassistance.core.audio.VoiceStyleMode
import com.lifeassistance.core.ui.BackNavigationHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VoiceHubUiState(
    val allPacks: List<VoicePack> = emptyList(),
    val selectedVoiceId: String = "yujie_v5",
    val styleMode: VoiceStyleMode = VoiceStyleMode.STANDARD,
    val flirtUnlocked: Boolean = false,
    val manifestStatus: ManifestStatus = ManifestStatus(),
) {
    val visiblePacks: List<VoicePack>
        get() = when {
            !flirtUnlocked -> allPacks.filter { it.styleMode != VoiceStyleMode.FLIRT.id }
            styleMode == VoiceStyleMode.FLIRT -> allPacks.filter { it.styleMode == VoiceStyleMode.FLIRT.id || it.id.startsWith("local_") }
            else -> allPacks.filter { it.styleMode != VoiceStyleMode.FLIRT.id }
        }
}

@HiltViewModel
class VoiceHubViewModel @Inject constructor(
    private val repository: VoicePackRepository,
    val previewPlayer: VoicePreviewPlayer,
) : ViewModel() {

    val uiState = combine(
        repository.packs,
        repository.selectedVoiceId,
        repository.voiceStyleMode,
        repository.manifestStatus,
    ) { allPacks, selectedId, styleMode, status ->
        VoiceHubUiState(
            allPacks = allPacks,
            selectedVoiceId = selectedId,
            styleMode = styleMode,
            flirtUnlocked = repository.isFlirtUnlocked,
            manifestStatus = status,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VoiceHubUiState(),
    )

    suspend fun refreshRemoteManifest(): Result<ManifestStatus> = repository.refreshManifest()

    fun selectStyleMode(mode: VoiceStyleMode) {
        viewModelScope.launch { repository.setVoiceStyleMode(mode) }
    }

    fun selectVoice(packId: String) {
        viewModelScope.launch { repository.selectVoicePack(packId) }
    }

    suspend fun previewVoice(pack: VoicePack): Result<Unit> = previewPlayer.playOnlinePreview(pack)

    suspend fun downloadVoice(pack: VoicePack, onProgress: (Float) -> Unit): Result<Unit> =
        repository.downloadVoicePack(pack, onProgress)

    suspend fun importLocalPackZip(uri: Uri, name: String): Result<String> =
        repository.importLocalPackZip(uri, name)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceHubScreen(
    onBack: () -> Unit,
    viewModel: VoiceHubViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val trainingAudioReserved by viewModel.previewPlayer.trainingAudioReserved.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var isRefreshing by remember { mutableStateOf(false) }
    var previewingId by remember { mutableStateOf<String?>(null) }
    val downloadingProgress = remember { mutableStateMapOf<String, Float>() }

    DisposableEffect(Unit) {
        onDispose { viewModel.previewPlayer.stopPreview() }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshRemoteManifest()
    }

    val zipPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            val rawName = uri.lastPathSegment?.substringAfterLast('/') ?: "自定义语音包.zip"
            scope.launch {
                val res = viewModel.importLocalPackZip(uri, rawName)
                snackbarHostState.showSnackbar(
                    res.fold(
                        onSuccess = { "已导入本地语音包：$it" },
                        onFailure = { "导入失败：${it.message}" },
                    )
                )
            }
        }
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
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BackNavigationHeader("系统语音包管理", onBack)

            // 仅本机私有解锁后才渲染互动风格切换开关；外发 APK 完全无此入口
            if (state.flirtUnlocked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VoiceStyleMode.entries.forEach { mode ->
                        val active = state.styleMode == mode
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .clickable {
                                    viewModel.previewPlayer.stopPreview()
                                    previewingId = null
                                    viewModel.selectStyleMode(mode)
                                },
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                if (state.styleMode == VoiceStyleMode.FLIRT) {
                    Text(
                        text = "🎧 建议佩戴耳机试听与训练；切换风格不会删除原版语音，训练中切换不影响当前场次。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                    text = if (state.styleMode == VoiceStyleMode.FLIRT) {
                        "挑逗互动 · 女声清单 v6 · 共 ${state.visiblePacks.size} 款（含许宁 PC 肌专用）"
                    } else {
                        "下拉刷新 · ${state.manifestStatus.sourceLabel} · 共 ${state.visiblePacks.size} 款女生语音包"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (trainingAudioReserved) {
                    Text(
                        text = "训练语音优先，训练结束后可试听。",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Pull-to-refresh list filtered by active voice style mode
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    isRefreshing = true
                    scope.launch {
                        val res = viewModel.refreshRemoteManifest()
                        isRefreshing = false
                        res.onSuccess { status ->
                            snackbarHostState.showSnackbar("已刷新女声语音清单（共 ${status.count} 款）")
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.visiblePacks, key = { it.id }) { pack ->
                        val isSelected = pack.id == state.selectedVoiceId
                        val progress = downloadingProgress[pack.id]
                        val isPreviewing = previewingId == pack.id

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
                                            text = pack.description.ifBlank { pack.styleTag },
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
                                            color = if (isPreviewing) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (isPreviewing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                            ),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable(enabled = !trainingAudioReserved) {
                                                    previewingId = pack.id
                                                    scope.launch {
                                                        val res = viewModel.previewVoice(pack)
                                                        res.onFailure {
                                                            snackbarHostState.showSnackbar("试听失败：${it.message}")
                                                        }
                                                        delay(3200L)
                                                        if (previewingId == pack.id) previewingId = null
                                                    }
                                                },
                                        ) {
                                            Text(
                                                text = if (isPreviewing && !trainingAudioReserved) "🔊 播放中" else "▶ 试听",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = when {
                                                    trainingAudioReserved -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                                                    isPreviewing -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.onSurface
                                                },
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
                                                                val res = viewModel.downloadVoice(pack) { p ->
                                                                    downloadingProgress[pack.id] = p
                                                                }
                                                                downloadingProgress.remove(pack.id)
                                                                snackbarHostState.showSnackbar(
                                                                    res.fold(
                                                                        onSuccess = { "「${pack.name}」已下载到本地" },
                                                                        onFailure = { "下载失败：${it.message}" },
                                                                    )
                                                                )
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

                    item(key = "list_footer") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "— 已展示全部 ${state.allPacks.size} 款女生真人语音包 —",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                            )
                        }
                    }
                }
            }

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
                    .height(46.dp),
            ) {
                Text("📁 从手机导入本地语音包 ZIP", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
