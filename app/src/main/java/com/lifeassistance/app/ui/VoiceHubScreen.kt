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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.snapshotFlow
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VoiceHubUiState(
    val displayedPacks: List<VoicePack> = emptyList(),
    val totalAvailableCount: Int = 0,
    val selectedVoiceId: String = "yujie_v1",
    val manifestStatus: ManifestStatus = ManifestStatus(),
    val isLoadingMore: Boolean = false,
    val hasMore: Boolean = false,
    val searchQuery: String = "",
    val showLocalOnly: Boolean = false,
)

@HiltViewModel
class VoiceHubViewModel @Inject constructor(
    private val repository: VoicePackRepository,
    val previewPlayer: VoicePreviewPlayer,
) : ViewModel() {

    private val pageSize = 4
    private val _page = MutableStateFlow(1)
    private val _isLoadingMore = MutableStateFlow(false)
    private val _searchQuery = MutableStateFlow("")
    private val _showLocalOnly = MutableStateFlow(false)

    val uiState = combine(
        repository.packs,
        repository.selectedVoiceId,
        repository.manifestStatus,
        combine(_page, _isLoadingMore, _searchQuery, _showLocalOnly) { p, lm, q, local ->
            Quad(p, lm, q, local)
        },
    ) { allPacks, selectedId, status, ui ->
        val base = if (ui.local) allPacks.filter { it.isDownloaded } else allPacks
        val q = ui.query.trim()
        val displayed = if (q.isEmpty()) {
            // Paginated browsing mode: strictly show loaded pages only
            base.take((ui.page * pageSize).coerceAtMost(base.size))
        } else {
            // Explicit online search mode: search across the catalog
            base.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.title.contains(q, ignoreCase = true) ||
                    it.styleTag.contains(q, ignoreCase = true) ||
                    it.description.contains(q, ignoreCase = true)
            }
        }
        val hasMore = q.isEmpty() && displayed.size < base.size
        VoiceHubUiState(
            displayedPacks = displayed,
            totalAvailableCount = base.size,
            selectedVoiceId = selectedId,
            manifestStatus = status,
            isLoadingMore = ui.loadingMore,
            hasMore = hasMore,
            searchQuery = ui.query,
            showLocalOnly = ui.local,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = VoiceHubUiState(),
    )

    private data class Quad(val page: Int, val loadingMore: Boolean, val query: String, val local: Boolean)

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setShowLocalOnly(localOnly: Boolean) {
        _showLocalOnly.value = localOnly
        _page.value = 1
        _isLoadingMore.value = false
    }

    fun loadNextPage() {
        val current = uiState.value
        if (!current.hasMore || _isLoadingMore.value) return
        viewModelScope.launch {
            _isLoadingMore.value = true
            delay(320L)
            _page.value += 1
            _isLoadingMore.value = false
        }
    }

    suspend fun refreshRemoteManifest(): Result<ManifestStatus> {
        _page.value = 1
        _isLoadingMore.value = false
        return repository.refreshManifest()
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
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var isRefreshing by remember { mutableStateOf(false) }
    var previewingId by remember { mutableStateOf<String?>(null) }
    val downloadingProgress = remember { mutableStateMapOf<String, Float>() }

    DisposableEffect(Unit) {
        onDispose { viewModel.previewPlayer.stop() }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshRemoteManifest()
    }

    // Properly observe scroll-to-bottom via snapshotFlow (NEVER re-keys on isLoadingMore!)
    LaunchedEffect(listState) {
        snapshotFlow {
            val total = listState.layoutInfo.totalItemsCount
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && lastVisible >= total - 1
        }
            .distinctUntilChanged()
            .collect { atBottom ->
                if (atBottom) {
                    viewModel.loadNextPage()
                }
            }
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
            // Top bar WITHOUT refresh button
            Row(
                modifier = Modifier.fillMaxWidth(),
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

            // Online search bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = viewModel::setSearchQuery,
                placeholder = { Text("联网搜索女生音色（御姐 / 粤语 / 台腔）", fontSize = 12.sp, maxLines = 1) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { viewModel.setSearchQuery("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除搜索",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // 2 pill tabs
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                VoiceTabPill(
                    label = "🌐 在线语音广场 (女声)",
                    selected = !state.showLocalOnly,
                    onClick = { viewModel.setShowLocalOnly(false) },
                )
                VoiceTabPill(
                    label = "💾 本地已缓存",
                    selected = state.showLocalOnly,
                    onClick = { viewModel.setShowLocalOnly(true) },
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
                    text = if (state.searchQuery.isNotBlank()) {
                        "在线搜索结果：共匹配 ${state.displayedPacks.size} 款女生音色"
                    } else {
                        "下拉刷新 · ${state.manifestStatus.sourceLabel} · 已加载 ${state.displayedPacks.size}/${state.totalAvailableCount} 款"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Pull-to-refresh + properly paginated list
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    isRefreshing = true
                    scope.launch {
                        val res = viewModel.refreshRemoteManifest()
                        isRefreshing = false
                        res.onSuccess { status ->
                            snackbarHostState.showSnackbar("已刷新在线女声清单（共 ${status.count} 款）")
                        }
                    }
                },
                modifier = Modifier.weight(1f),
            ) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(state.displayedPacks, key = { it.id }) { pack ->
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
                                                .clickable {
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
                                                text = if (isPreviewing) "🔊 播放中" else "▶ 试听",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (isPreviewing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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

                    // Pagination footer (never stuck in pending!)
                    item(key = "pagination_footer") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                state.displayedPacks.isEmpty() -> {
                                    Text(
                                        text = "未找到匹配的女生语音包",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }

                                state.isLoadingMore -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        Text(
                                            text = "正在加载下一页女生语音包...",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }

                                state.hasMore -> {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable { viewModel.loadNextPage() },
                                    ) {
                                        Text(
                                            text = "上拉或点击加载更多 (${state.displayedPacks.size}/${state.totalAvailableCount})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                                        )
                                    }
                                }

                                else -> {
                                    Text(
                                        text = "— 已展示全部 ${state.displayedPacks.size} 款女生真人语音包 —",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    )
                                }
                            }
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
