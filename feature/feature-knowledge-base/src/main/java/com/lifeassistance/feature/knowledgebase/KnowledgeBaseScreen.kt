package com.lifeassistance.feature.knowledgebase

import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeassistance.core.ui.BackNavigationHeader

@Composable
internal fun KnowledgeBaseScreen(
    onExit: () -> Unit,
    viewModel: KnowledgeBaseViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val windowInfo = LocalWindowInfo.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(windowInfo.isWindowFocused, state.serviceOnline, state.loading) {
        if (windowInfo.isWindowFocused && !state.loading && state.serviceOnline) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clipText = clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)
            viewModel.onClipboardTextObserved(clipText)
        }
    }

    LaunchedEffect(state.toastMessage) {
        val message = state.toastMessage
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeToast()
        }
    }

    BackHandler {
        if (!viewModel.navigateBack()) {
            onExit()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp),
            ) {
                val title = when (state.subView) {
                    KbSubView.WIKI_DETAIL -> "阅读笔记"
                    KbSubView.WIKI_EDIT -> "Markdown 编辑"
                    KbSubView.REVIEW_DETAIL -> "核查详情"
                    KbSubView.CATEGORIES -> "知序设置与分类管理"
                    KbSubView.JOBS -> "AI 归档队列"
                    null -> "知序 Vault"
                }
                BackNavigationHeader(
                    title = title,
                    onBack = {
                        if (!viewModel.navigateBack()) onExit()
                    },
                    trailingContent = {
                        when (state.subView) {
                            KbSubView.WIKI_DETAIL -> {
                                IconButton(onClick = { viewModel.openSubView(KbSubView.WIKI_EDIT) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "切换编辑模式")
                                }
                            }
                            KbSubView.WIKI_EDIT -> {
                                IconButton(onClick = { viewModel.openSubView(KbSubView.WIKI_DETAIL) }) {
                                    Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = "切回阅读模式")
                                }
                            }
                            null -> {
                                IconButton(
                                    onClick = { viewModel.openCaptureDialog(source = "manual", mode = CaptureMode.NOTE) },
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "新增笔记或收藏")
                                }
                                Box {
                                    IconButton(onClick = { viewModel.openSubView(KbSubView.JOBS) }) {
                                        Icon(Icons.Rounded.Schedule, contentDescription = "AI 归档队列")
                                    }
                                    if (state.runningJobCount > 0) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(top = 10.dp, end = 9.dp)
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                        )
                                    }
                                }
                                IconButton(onClick = { viewModel.openSubView(KbSubView.CATEGORIES) }) {
                                    Icon(Icons.Rounded.Settings, contentDescription = "知序设置与分类管理")
                                }
                            }
                            else -> Unit
                        }
                    },
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                if (state.loading || state.refreshing) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (state.serviceOnline && !state.statusMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = state.statusMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { viewModel.refreshAll() }) {
                                Text("重试")
                            }
                        }
                    }
                }
            }
        },
        bottomBar = {
            if (state.serviceOnline && state.subView == null) {
                KnowledgeBaseBottomBar(
                    activeTab = state.mainTab,
                    pendingReviews = state.pendingReviewCount,
                    onSelectTab = viewModel::selectTab,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (!state.serviceOnline && state.subView != KbSubView.CATEGORIES) {
                KbOfflineCard(
                    unauthorized = state.unauthorized,
                    message = state.statusMessage,
                    onRetry = { viewModel.refreshAll() },
                )
            } else {
                when (state.subView) {
                    KbSubView.WIKI_DETAIL -> {
                        val wiki = state.selectedWiki
                        if (wiki != null) {
                            WikiDetailView(
                                wiki = wiki,
                                categories = state.categories,
                                allWikis = state.wikis,
                                onDecideSuggestion = { pos, accept -> viewModel.decideWikiSuggestion(wiki, pos, accept) },
                                onClickCitation = viewModel::showEvidence,
                                onClickWikiLink = viewModel::openWikiByTitle,
                            )
                        }
                    }
                    KbSubView.WIKI_EDIT -> {
                        val wiki = state.selectedWiki
                        if (wiki != null) {
                            WikiEditView(
                                wiki = wiki,
                                onSave = viewModel::saveWikiEdit,
                            )
                        }
                    }
                    KbSubView.REVIEW_DETAIL -> {
                        val review = state.selectedReview
                        if (review != null) {
                            ReviewDetailView(
                                item = review,
                                onDecide = { accept -> viewModel.decideInboxItem(review, accept) },
                            )
                        }
                    }
                    KbSubView.CATEGORIES -> {
                        CategoriesSettingsView(
                            state = state,
                            onEditCategory = { cat -> viewModel.openCategoryDialog(existing = cat) },
                            onCreateCategory = { viewModel.openCategoryDialog() },
                        )
                    }
                    KbSubView.JOBS -> {
                        JobsQueueView(
                            jobs = state.jobs,
                            onRetryJob = viewModel::retryJob,
                        )
                    }
                    null -> {
                        when (state.mainTab) {
                            KbMainTab.VAULT -> VaultExplorerTab(
                                state = state,
                                onToggleFolder = viewModel::toggleFolder,
                                onOpenNewCategory = { viewModel.openCategoryDialog() },
                                onOpenWiki = { wiki -> viewModel.openWiki(wiki) },
                            )
                            KbMainTab.QA -> QaSearchTab(
                                state = state,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSelectScope = viewModel::setQaScope,
                                onAskInputChange = viewModel::updateAskInput,
                                onSubmitAsk = viewModel::submitAsk,
                                onOpenWikiById = { id ->
                                    state.wikis.firstOrNull { it.id == id }?.let { viewModel.openWiki(it) }
                                },
                                onClickEvidence = viewModel::showEvidence,
                                onClickWikiLink = viewModel::openWikiByTitle,
                            )
                            KbMainTab.REVIEWS -> ReviewsInboxTab(
                                state = state,
                                onOpenReview = viewModel::openReviewDetail,
                            )
                        }
                    }
                }
            }
        }
    }

    state.activeEvidence?.let { ev ->
        AlertDialog(
            onDismissRequest = { viewModel.showEvidence(null) },
            title = { Text(ev.title.ifBlank { "原文证据" }, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (ev.location.isNotBlank()) {
                        Text(
                            text = "${ev.location} · 版本 v${ev.version}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = ev.text,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.showEvidence(null) }) {
                    Text("关闭")
                }
            },
        )
    }

    state.captureDialog?.let { capture ->
        KnowledgeCaptureDialog(
            state = capture,
            categories = state.categories,
            onUpdate = viewModel::updateCaptureDialog,
            onOpenNewCategory = { viewModel.openCategoryDialog(returnToCapture = true) },
            onDismiss = viewModel::dismissCaptureDialog,
            onSubmit = viewModel::submitCapture,
        )
    }

    state.categoryDialog?.let { categoryDialog ->
        CategoryEditorDialog(
            state = categoryDialog,
            onUpdate = viewModel::updateCategoryDialog,
            onDismiss = viewModel::dismissCategoryDialog,
            onSave = viewModel::saveCategory,
            onDelete = viewModel::deleteCategory,
        )
    }
}

@Composable
private fun KnowledgeBaseBottomBar(
    activeTab: KbMainTab,
    pendingReviews: Int,
    onSelectTab: (KbMainTab) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                BottomTabItem(
                    label = "库目录",
                    icon = Icons.Rounded.FolderOpen,
                    selected = activeTab == KbMainTab.VAULT,
                    badgeCount = 0,
                    onClick = { onSelectTab(KbMainTab.VAULT) },
                    modifier = Modifier.weight(1f),
                )
                BottomTabItem(
                    label = "问答快搜",
                    icon = Icons.Rounded.Search,
                    selected = activeTab == KbMainTab.QA,
                    badgeCount = 0,
                    onClick = { onSelectTab(KbMainTab.QA) },
                    modifier = Modifier.weight(1f),
                )
                BottomTabItem(
                    label = "待核查",
                    icon = Icons.Rounded.Inbox,
                    selected = activeTab == KbMainTab.REVIEWS,
                    badgeCount = pendingReviews,
                    onClick = { onSelectTab(KbMainTab.REVIEWS) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun BottomTabItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    badgeCount: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    val fg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                modifier = Modifier.padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
                if (badgeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = Color(0xFFF59E0B),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(start = 18.dp),
                    ) {
                        Text(
                            text = badgeCount.toString(),
                            color = Color(0xFF111827),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = fg,
            )
        }
    }
}
