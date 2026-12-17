package com.lifeassistance.feature.knowledgebase

import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.view.textclassifier.TextClassifier
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeassistance.core.ui.BackNavigationHeader
import kotlinx.coroutines.delay

@Composable
internal fun KnowledgeBaseScreen(
    onExit: () -> Unit,
    viewModel: KnowledgeBaseViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > WindowInsets.navigationBars.getBottom(density)
    val windowInfo = LocalWindowInfo.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(windowInfo.isWindowFocused, state.serviceOnline, state.loading) {
        if (windowInfo.isWindowFocused && !state.loading && state.serviceOnline) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return@LaunchedEffect
            if (!clipboard.hasPrimaryClip()) return@LaunchedEffect
            var desc = clipboard.primaryClipDescription ?: return@LaunchedEffect
            val isText = desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_PLAIN) ||
                desc.hasMimeType(ClipDescription.MIMETYPE_TEXT_HTML)
            if (!isText) return@LaunchedEffect
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                desc.classificationStatus == ClipDescription.CLASSIFICATION_NOT_COMPLETE
            ) {
                delay(200L)
                desc = clipboard.primaryClipDescription ?: desc
            }
            val shouldRead = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                when (desc.classificationStatus) {
                    ClipDescription.CLASSIFICATION_COMPLETE ->
                        desc.getConfidenceScore(TextClassifier.TYPE_URL) >= 0.5f
                    else -> true
                }
            } else {
                true
            }
            viewModel.checkClipboardWithPrecheck(
                timestamp = desc.timestamp,
                shouldReadAccordingToMetadata = shouldRead,
                readClipboardText = {
                    clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)
                },
            )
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
                    null -> "知序"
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                                ) {
                                    IconButton(
                                        onClick = { viewModel.openCaptureDialog(source = "manual", mode = CaptureMode.NOTE) },
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(Icons.Rounded.Add, contentDescription = "新增笔记或收藏", modifier = Modifier.size(21.dp))
                                    }
                                    Box {
                                        IconButton(
                                            onClick = { viewModel.openSubView(KbSubView.JOBS) },
                                            modifier = Modifier.size(40.dp),
                                        ) {
                                            Icon(Icons.Rounded.Schedule, contentDescription = "AI 归档队列", modifier = Modifier.size(20.dp))
                                        }
                                        if (state.runningJobCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(top = 8.dp, end = 7.dp)
                                                    .size(7.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary),
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.openSubView(KbSubView.CATEGORIES) },
                                        modifier = Modifier.size(40.dp),
                                    ) {
                                        Icon(Icons.Rounded.Settings, contentDescription = "知序设置与分类管理", modifier = Modifier.size(20.dp))
                                    }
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
            if (state.serviceOnline && state.subView == null && !imeVisible) {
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
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding(),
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
                            onReprobeRoute = viewModel::reprobeRoute,
                            onSaveCustomLanUrl = viewModel::saveCustomLanUrl,
                        )
                    }
                    KbSubView.JOBS -> {
                        JobsQueueView(
                            jobs = state.jobs,
                            onRetryJob = viewModel::retryJob,
                        )
                    }
                    null -> {
                        val clipboardManager = LocalClipboardManager.current
                        when (state.mainTab) {
                            KbMainTab.QA_SEARCH -> QaSearchTab(
                                state = state,
                                onOpenDrawer = { viewModel.setHistoryDrawerVisible(true) },
                                onOpenScopePicker = { viewModel.openCategoryPicker(KbCategoryPickerTarget.QA_SCOPE) },
                                onNewAction = {
                                    if (state.qaSubMode == KbQaSubMode.ASK) {
                                        viewModel.createNewConversation()
                                    } else {
                                        viewModel.selectQaMode(KbQaSubMode.SEARCH)
                                    }
                                },
                                onInputChange = viewModel::updateComposerInput,
                                onSubmit = viewModel::submitComposerAction,
                                onSelectMode = viewModel::selectQaMode,
                                onOpenWikiById = viewModel::openWikiById,
                                onClickEvidence = viewModel::showEvidence,
                                onClickWikiLink = viewModel::openWikiByTitle,
                                onCopyText = { text ->
                                    clipboardManager.setText(AnnotatedString(text))
                                    viewModel.showToast("已复制回答内容")
                                },
                            )
                            KbMainTab.VAULT -> VaultExplorerTab(
                                state = state,
                                onEnterFolder = viewModel::enterVaultFolder,
                                onUpdateFolderFilter = viewModel::updateVaultFolderFilter,
                                onUpdateNoteFilter = viewModel::updateVaultNoteFilter,
                                onOpenSwitchFolder = { viewModel.openCategoryPicker(KbCategoryPickerTarget.VAULT_FOLDER) },
                                onOpenNewCategory = { viewModel.openCategoryDialog() },
                                onOpenWiki = { wiki -> viewModel.openWiki(wiki) },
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

    HistoryDrawerOverlay(
        visible = state.showHistoryDrawer,
        conversations = state.conversations,
        activeConversationId = state.activeConversation?.id,
        backendAnswers = state.backendAnswers,
        categories = state.categories,
        onDismiss = { viewModel.setHistoryDrawerVisible(false) },
        onCreateNew = { viewModel.createNewConversation() },
        onSelectConversation = viewModel::openConversation,
        onDeleteConversation = viewModel::deleteConversation,
        onImportBackendAnswer = viewModel::openBackendAnswer,
    )

    state.categoryPickerTarget?.let { target ->
        CategoryPickerDialog(
            title = if (target == KbCategoryPickerTarget.QA_SCOPE) "切换问答 / 检索范围" else "切换到其他分类目录",
            categories = state.categories,
            wikis = state.wikis,
            selectedCategoryId = if (target == KbCategoryPickerTarget.QA_SCOPE) state.qaScopeCategoryId else state.vaultSelectedCategoryId,
            includeAll = target == KbCategoryPickerTarget.QA_SCOPE,
            onSelect = { selectedId ->
                if (target == KbCategoryPickerTarget.QA_SCOPE) {
                    viewModel.setQaScope(selectedId)
                } else if (selectedId != null) {
                    viewModel.enterVaultFolder(selectedId)
                }
            },
            onDismiss = { viewModel.openCategoryPicker(null) },
        )
    }

    state.activeEvidence?.let { ev ->
        KbEvidenceDialog(
            evidence = ev,
            onDismiss = { viewModel.showEvidence(null) },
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
                    label = "问答快搜",
                    icon = Icons.Rounded.Search,
                    selected = activeTab == KbMainTab.QA_SEARCH,
                    badgeCount = 0,
                    onClick = { onSelectTab(KbMainTab.QA_SEARCH) },
                    modifier = Modifier.weight(1f),
                )
                BottomTabItem(
                    label = "库目录",
                    icon = Icons.Rounded.FolderOpen,
                    selected = activeTab == KbMainTab.VAULT,
                    badgeCount = 0,
                    onClick = { onSelectTab(KbMainTab.VAULT) },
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
