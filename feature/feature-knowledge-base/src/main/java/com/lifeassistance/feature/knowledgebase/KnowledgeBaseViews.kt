package com.lifeassistance.feature.knowledgebase

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val ObsidianViolet = Color(0xFFA78BFA)
private val ObsidianVioletSoft = Color(0x24A78BFA)

internal fun wikiStatusLabel(status: String): String = when (status) {
    "published" -> "已审核"
    "compiled" -> "AI 归档"
    else -> "草稿"
}

private fun Modifier.clearFocusOnBlankTap(
    focusManager: FocusManager,
    keyboardController: SoftwareKeyboardController?,
): Modifier = pointerInput(focusManager, keyboardController) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        var moved = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Final)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (change.pressed) {
                if ((change.position - down.position).getDistanceSquared() > 144f) {
                    moved = true
                }
            } else {
                if (!moved && !change.isConsumed) {
                    focusManager.clearFocus(force = true)
                    keyboardController?.hide()
                }
                break
            }
        }
    }
}

@Composable
internal fun VaultExplorerTab(
    state: KnowledgeBaseUiState,
    onEnterFolder: (String?) -> Unit,
    onUpdateFolderFilter: (String) -> Unit,
    onUpdateNoteFilter: (String) -> Unit,
    onOpenSwitchFolder: () -> Unit,
    onOpenNewCategory: () -> Unit,
    onOpenWiki: (KbWiki) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uploadableCategories = remember(state.categories) {
        state.categories.filter { it.canUpload }
    }
    val selectedCategory = remember(state.vaultSelectedCategoryId, uploadableCategories) {
        state.vaultSelectedCategoryId?.let { id ->
            uploadableCategories.firstOrNull { it.id == id }
        }
    }

    if (uploadableCategories.isEmpty()) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text("还没有可用的知识分类", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                text = "先创建一个分类文件夹，即可开始收藏网页、文件或记笔记。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = onOpenNewCategory,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.height(48.dp),
            ) {
                Text("新建知识分类")
            }
        }
        return
    }

    if (selectedCategory == null) {
        val folderTerm = state.vaultFolderFilter.trim().lowercase()
        val filteredFolders = remember(uploadableCategories, folderTerm) {
            uploadableCategories.filter { cat ->
                folderTerm.isEmpty() ||
                    cat.name.lowercase().contains(folderTerm) ||
                    cat.description.lowercase().contains(folderTerm)
            }
        }

        Column(modifier = modifier.fillMaxSize()) {
            OutlinedTextField(
                value = state.vaultFolderFilter,
                onValueChange = onUpdateFolderFilter,
                placeholder = { Text("按名称筛选分类文件夹…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.vaultFolderFilter.isNotEmpty()) {
                        IconButton(onClick = { onUpdateFolderFilter("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清空筛选")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            )

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            ) {
                if (filteredFolders.isEmpty()) {
                    item(key = "no_matching_folders") {
                        Text(
                            text = "没有匹配的分类文件夹，可点右上角 ＋ 新建或进入设置管理。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 24.dp),
                        )
                    }
                }
                items(filteredFolders, key = { it.id }) { category ->
                    val noteCount = state.wikis.count { it.categoryId == category.id }
                    val dotColor = parseHexColor(category.color, MaterialTheme.colorScheme.primary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onEnterFolder(category.id) }
                            .padding(vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = category.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (category.description.isNotBlank()) {
                                Text(
                                    text = category.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Text(
                            text = "$noteCount 篇",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                }
            }
        }
        return
    }

    val folderNotes = remember(state.wikis, selectedCategory.id) {
        state.wikis.filter { it.categoryId == selectedCategory.id }
    }
    val noteTerm = state.vaultNoteFilter.trim().lowercase()
    val filteredNotes = remember(folderNotes, noteTerm) {
        folderNotes.filter { wiki ->
            noteTerm.isEmpty() ||
                wiki.title.lowercase().contains(noteTerm) ||
                wiki.summary.lowercase().contains(noteTerm)
        }
    }
    val dotColor = parseHexColor(selectedCategory.color, MaterialTheme.colorScheme.primary)

    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onEnterFolder(null) },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                    )
                    Text("所有分类", style = MaterialTheme.typography.labelMedium)
                }
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenSwitchFolder),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = "${selectedCategory.name} (${folderNotes.size})",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "切换目录",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        OutlinedTextField(
            value = state.vaultNoteFilter,
            onValueChange = onUpdateNoteFilter,
            placeholder = {
                Text(
                    text = "筛选「${selectedCategory.name}」笔记…",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (state.vaultNoteFilter.isNotEmpty()) {
                    IconButton(onClick = { onUpdateNoteFilter("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "清空筛选")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 6.dp),
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        ) {
            if (filteredNotes.isEmpty()) {
                item(key = "empty_folder_notes") {
                    Text(
                        text = "当前分类暂无匹配笔记，点右上角 ＋ 可收藏或记笔记。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            items(filteredNotes, key = { it.id }) { wiki ->
                val hasPendingSuggestion = wiki.history.any {
                    it.kind == "suggestion" && it.reviewStatus.isNullOrBlank()
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenWiki(wiki) }
                        .padding(vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${wiki.title}.md",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.size(8.dp))
                        KbStatusPill(
                            text = if (hasPendingSuggestion) "AI 建议" else wikiStatusLabel(wiki.status),
                            highlight = hasPendingSuggestion || wiki.status == "published",
                            warning = hasPendingSuggestion,
                        )
                    }
                    val preview = remember(wiki.content, wiki.summary) {
                        wiki.summary.ifBlank {
                            wiki.content
                                .lineSequence()
                                .map { it.trim().trimStart('#', '-', '*', '>', ' ') }
                                .firstOrNull { it.isNotEmpty() }
                                .orEmpty()
                        }
                    }
                    if (preview.isNotEmpty()) {
                        Text(
                            text = preview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
internal fun QaSearchTab(
    state: KnowledgeBaseUiState,
    onOpenDrawer: () -> Unit,
    onOpenScopePicker: () -> Unit,
    onNewAction: () -> Unit,
    onInputChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onSelectMode: (KbQaSubMode) -> Unit,
    onOpenWikiById: (String) -> Unit,
    onClickEvidence: (KbEvidence) -> Unit,
    onClickWikiLink: (String) -> Unit,
    onCopyText: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val activeConv = state.activeConversation
    val activeScopeName = remember(state.qaScopeCategoryId, state.categories) {
        if (state.qaScopeCategoryId == null) "全库"
        else state.categories.firstOrNull { it.id == state.qaScopeCategoryId }?.name ?: "已选分类"
    }
    val listState = rememberLazyListState()
    var modeMenuExpanded by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val turnCount = activeConv?.turns?.size ?: 0
    LaunchedEffect(activeConv?.id, turnCount, state.asking) {
        if (state.qaSubMode == KbQaSubMode.ASK && turnCount > 0) {
            listState.animateScrollToItem(turnCount - 1)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // 顶部 Gemini 风格会话栏：历史抽屉 + 范围分类选择器 + 新建空白对话/清空搜索
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(
                onClick = onOpenDrawer,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(Icons.Rounded.Menu, contentDescription = "打开对话历史抽屉", modifier = Modifier.size(21.dp))
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (state.qaScopeCategoryId != null) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    1.dp,
                    if (state.qaScopeCategoryId != null) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                ),
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onOpenScopePicker),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = if (state.qaScopeCategoryId == null) "范围：全库" else activeScopeName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (state.qaScopeCategoryId != null) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "选择分类范围",
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            IconButton(
                onClick = onNewAction,
                modifier = Modifier.size(40.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = if (state.qaSubMode == KbQaSubMode.ASK) "新建对话" else "清空检索",
                    modifier = Modifier.size(21.dp),
                )
            }
        }

        // 中间内容区：AI 问答对话流 或 关键词快搜结果（点空白处收起输入法）
        Box(
            modifier = Modifier
                .weight(1f)
                .clearFocusOnBlankTap(focusManager, keyboardController),
        ) {
            if (state.qaSubMode == KbQaSubMode.SEARCH) {
                val query = state.submittedSearchQuery.trim()
                if (query.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("关键词快搜", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "输入笔记标题、标签或原文关键词，按输入法确认键检索",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    val searchResults = state.searchResults
                    val notes = searchResults?.notes.orEmpty()
                    val chunks = searchResults?.chunks.orEmpty()
                    val files = searchResults?.files.orEmpty()
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (state.searchLoading) {
                            item(key = "search_loading") {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                        item(key = "search_summary") {
                            Text(
                                text = "「$query」 · 笔记 ${notes.size} · 原文片段 ${chunks.size} · 资料 ${files.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (!state.searchLoading && notes.isEmpty() && chunks.isEmpty() && files.isEmpty()) {
                            item(key = "search_empty") {
                                Text(
                                    text = "未找到匹配结果，可尝试更换关键词或点输入框右侧切换「AI 提问」。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 16.dp),
                                )
                            }
                        }
                        items(notes, key = { "note:${it.id}" }) { hit ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onOpenWikiById(hit.id) }
                                    .padding(vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "📄 ${hit.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f),
                                    )
                                    KbStatusPill(text = hit.detail.ifBlank { "笔记" })
                                }
                                if (hit.snippet.isNotBlank()) {
                                    Text(
                                        text = hit.snippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                        items(chunks, key = { "chunk:${it.id}" }) { hit ->
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = hit.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.weight(1f),
                                    )
                                    KbStatusPill(text = hit.detail.ifBlank { "原文" })
                                }
                                Text(
                                    text = hit.snippet,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                }
            } else {
                val turns = activeConv?.turns.orEmpty()
                if (turns.isEmpty() && !state.asking) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(34.dp),
                        )
                        Spacer(Modifier.height(10.dp))
                        Text("你好，向「知序」提问", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "仅基于真实原文与已核验 Wiki 作答",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(turns, key = { it.id }) { turn ->
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // 右对齐用户气泡
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier.widthIn(max = 290.dp),
                                    ) {
                                        Text(
                                            text = turn.question,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        )
                                    }
                                }

                                // 左对齐 Gemini/ChatGPT 风格无框正文
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "知序 · 基于原文证据",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        KbStatusPill(
                                            text = if (turn.answerState == "verified") "已核验" else "原文参考",
                                            highlight = turn.answerState == "verified",
                                        )
                                    }
                                    ObsidianProseText(
                                        markdown = turn.content,
                                        evidence = turn.evidence,
                                        onClickCitation = onClickEvidence,
                                        onClickWikiLink = onClickWikiLink,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .clickable { onCopyText(turn.content) }
                                                .padding(vertical = 4.dp, horizontal = 2.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.ContentCopy,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = "复制回答",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        if (turn.evidence.isNotEmpty()) {
                                            Text(
                                                text = "查看证据 (${turn.evidence.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = ObsidianViolet,
                                                modifier = Modifier
                                                    .clip(RoundedCornerShape(6.dp))
                                                    .clickable { onClickEvidence(turn.evidence.first()) }
                                                    .padding(vertical = 4.dp, horizontal = 2.dp),
                                            )
                                        }
                                    }
                                }
                                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                            }
                        }

                        if (state.asking && !state.pendingAskQuery.isNullOrBlank()) {
                            item(key = "asking_pending") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 4.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            modifier = Modifier.widthIn(max = 290.dp),
                                        ) {
                                            Text(
                                                text = state.pendingAskQuery,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                            )
                                        }
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        Text(
                                            text = state.askProgress.ifBlank { "正在检索与核验…" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 底部 Gemini 风格单一圆角输入胶囊（输入法确认键提交 + 右侧紧凑锚定切换菜单）
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 6.dp),
                ) {
                    if (state.composerInput.isEmpty()) {
                        Text(
                            text = if (state.qaSubMode == KbQaSubMode.ASK) "输入提问，按键盘确认键发送…" else "输入关键词，按键盘确认键搜索…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = state.composerInput,
                        onValueChange = onInputChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface,
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            imeAction = if (state.qaSubMode == KbQaSubMode.ASK) ImeAction.Send else ImeAction.Search,
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = { onSubmit() },
                            onSearch = { onSubmit() },
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Box {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { modeMenuExpanded = true },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Text(
                                text = if (state.qaSubMode == KbQaSubMode.ASK) "✨ AI提问" else "🔍 快搜",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "切换模式",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = modeMenuExpanded,
                        onDismissRequest = { modeMenuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("✨ AI 提问", fontWeight = if (state.qaSubMode == KbQaSubMode.ASK) FontWeight.Bold else FontWeight.Normal) },
                            trailingIcon = {
                                if (state.qaSubMode == KbQaSubMode.ASK) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            },
                            onClick = {
                                modeMenuExpanded = false
                                onSelectMode(KbQaSubMode.ASK)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("🔍 关键词快搜", fontWeight = if (state.qaSubMode == KbQaSubMode.SEARCH) FontWeight.Bold else FontWeight.Normal) },
                            trailingIcon = {
                                if (state.qaSubMode == KbQaSubMode.SEARCH) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                }
                            },
                            onClick = {
                                modeMenuExpanded = false
                                onSelectMode(KbQaSubMode.SEARCH)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun ReviewsInboxTab(
    state: KnowledgeBaseUiState,
    onOpenReview: (KbInboxItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val pending = state.inboxItems.filter { it.isPending }
    val reviewed = state.inboxItems.filterNot { it.isPending }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
    ) {
        item(key = "reviews_summary") {
            Text(
                text = "待核查 ${pending.size} 项 · 已处理 ${reviewed.size} 项",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        }

        if (pending.isEmpty()) {
            item(key = "reviews_empty") {
                Text(
                    text = "暂无待核查事项。后端 AI 归档生成新的 Wiki 更新建议或资料比较后会显示在这里。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 20.dp),
                )
            }
        }

        items(pending, key = { it.key }) { item ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenReview(item) }
                    .padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    KbStatusPill(text = item.label, warning = true)
                    Text(
                        text = "点击核对原文",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = item.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        }

        if (reviewed.isNotEmpty()) {
            item(key = "reviewed_header") {
                Text(
                    text = "最近已处理",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp, bottom = 6.dp),
                )
            }
            items(reviewed.take(15), key = { "done:${it.key}" }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenReview(item) }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(item.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    KbStatusPill(text = item.statusText, highlight = item.statusText == "已确认" || item.statusText == "已应用" || item.statusText == "已记录")
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            }
        }
    }
}

@Composable
internal fun WikiDetailView(
    wiki: KbWiki,
    categories: List<KbCategory>,
    allWikis: List<KbWiki>,
    onDecideSuggestion: (Int, Boolean) -> Unit,
    onClickCitation: (KbEvidence) -> Unit,
    onClickWikiLink: (String) -> Unit,
) {
    val category = categories.firstOrNull { it.id == wiki.categoryId }
    val dotColor = parseHexColor(category?.color.orEmpty(), MaterialTheme.colorScheme.primary)
    var propertiesExpanded by rememberSaveable { mutableStateOf(false) }
    var backlinksExpanded by rememberSaveable { mutableStateOf(false) }
    val backlinks = remember(wiki.id, allWikis) {
        allWikis.filter { it.id != wiki.id && it.content.contains("[[${wiki.title}]]") }
    }
    val pendingSuggestions = remember(wiki.history) {
        wiki.history.mapIndexedNotNull { idx, rev ->
            if (rev.kind == "suggestion" && rev.reviewStatus.isNullOrBlank()) idx to rev else null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor),
            )
            Text(
                text = "${category?.name ?: "未分类"} / ${wiki.title}.md",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Text(
            text = wiki.title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.ExtraBold,
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { propertiesExpanded = !propertiesExpanded },
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "笔记属性 Properties",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    KbStatusPill(
                        text = "${wikiStatusLabel(wiki.status)} · v${wiki.revision}",
                        highlight = wiki.status == "published",
                    )
                }
                AnimatedVisibility(visible = propertiesExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        Text(
                            text = "标签：${if (wiki.tags.isEmpty()) "无" else wiki.tags.joinToString(" ") { "#$it" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = ObsidianViolet,
                        )
                        Text(
                            text = "更新时间：${wiki.updatedAt.ifBlank { "刚刚" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        pendingSuggestions.forEach { (position, _) ->
            Surface(
                shape = RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp),
                color = Color(0x18F59E0B),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .size(width = 3.dp, height = 108.dp)
                            .background(Color(0xFFF59E0B)),
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "💡 AI 归档更新建议",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFF59E0B),
                            )
                            KbStatusPill(text = "待确认", warning = true)
                        }
                        Text(
                            text = "后台检测到新资料涉及本主题，已生成更新草稿建议。",
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            TextButton(onClick = { onDecideSuggestion(position, false) }) {
                                Text("忽略")
                            }
                            TextButton(onClick = { onDecideSuggestion(position, true) }) {
                                Text("应用建议为草稿", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        ObsidianProseText(
            markdown = wiki.content.ifBlank { "（正文为空，点右上角 ✏️ 开始编写）" },
            evidence = wiki.evidence,
            onClickCitation = onClickCitation,
            onClickWikiLink = onClickWikiLink,
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { backlinksExpanded = !backlinksExpanded },
        ) {
            Column(modifier = Modifier.padding(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "反向链接 Backlinks",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = backlinks.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                AnimatedVisibility(visible = backlinksExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        if (backlinks.isEmpty()) {
                            Text(
                                text = "暂无其他笔记双链到此页",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            backlinks.forEach { target ->
                                Text(
                                    text = "[[${target.title}]]",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ObsidianViolet,
                                    textDecoration = TextDecoration.Underline,
                                    modifier = Modifier.clickable { onClickWikiLink(target.title) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun WikiEditView(
    wiki: KbWiki,
    onSave: (title: String, tags: String, content: String, publish: Boolean) -> Unit,
) {
    var title by rememberSaveable(wiki.id, wiki.revision) { mutableStateOf(wiki.title) }
    var tags by rememberSaveable(wiki.id, wiki.revision) { mutableStateOf(wiki.tags.joinToString(", ")) }
    var content by rememberSaveable(wiki.id, wiki.revision, wiki.content.isNotEmpty()) { mutableStateOf(wiki.content) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("标题") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = tags,
            onValueChange = { tags = it },
            label = { Text("标签（逗号分隔）") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = "Markdown 正文（修订 v${wiki.revision} 保护）",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(
                "H2" to "\n## ",
                "- [ ]" to "\n- [ ] ",
                "[[]]" to "[[]]",
                "**B**" to "****",
                "`code`" to "``",
                ">" to "\n> ",
            ).forEach { (label, snippet) ->
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { content += snippet },
                ) {
                    Text(
                        text = label,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
        }
        OutlinedTextField(
            value = content,
            onValueChange = { content = it },
            minLines = 10,
            maxLines = 18,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(4.dp))
        Button(
            onClick = { onSave(title, tags, content, true) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text("保存并发布已审核版本")
        }
        OutlinedButton(
            onClick = { onSave(title, tags, content, false) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text("保存为草稿")
        }
    }
}

@Composable
internal fun ReviewDetailView(
    item: KbInboxItem,
    onDecide: (Boolean) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            KbStatusPill(text = item.label, warning = item.isPending)
            KbStatusPill(text = item.statusText, highlight = !item.isPending)
        }
        Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(item.detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        Text("当前内容 / 依据 A", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = item.beforeText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp),
            )
        }

        Text("建议更新 / 依据 B", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = item.afterText,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp),
            )
        }

        if (item.isPending) {
            Spacer(Modifier.height(6.dp))
            Button(
                onClick = { onDecide(true) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(if (item is KbInboxItem.WikiSuggestion) "采纳并应用更新" else "确认并记录核查结果")
            }
            OutlinedButton(
                onClick = { onDecide(false) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text("忽略 / 驳回")
            }
        }
    }
}

@Composable
internal fun CategoriesSettingsView(
    state: KnowledgeBaseUiState,
    onEditCategory: (KbCategory) -> Unit,
    onCreateCategory: () -> Unit,
    onReprobeRoute: () -> Unit,
    onSaveCustomLanUrl: (String) -> Unit,
) {
    var lanDraft by rememberSaveable(state.customLanUrl) { mutableStateOf(state.customLanUrl) }
    val routeBadge = when {
        !state.serviceOnline -> "未连接"
        state.routeMode == KbRouteMode.LAN_DIRECT -> "内网直连"
        else -> "kb.wjlhm.top"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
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
                    Text("智能连接（内网优先 + 公网兜底）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    KbStatusPill(
                        text = routeBadge,
                        highlight = state.serviceOnline,
                    )
                }
                Text(
                    text = "同 Wi-Fi 下自动探测 Mac 局域网直连，离家或 4G/5G 自动切回 kb.wjlhm.top；问答对话历史已接入「系统设置 → NAS 备份」。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = lanDraft,
                    onValueChange = { lanDraft = it },
                    label = { Text("可选：自定义内网 IP（留空则自动探测）") },
                    placeholder = { Text("例如 192.168.31.26") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onReprobeRoute,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                    ) {
                        Text("重新优选线路")
                    }
                    Button(
                        onClick = { onSaveCustomLanUrl(lanDraft) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp),
                    ) {
                        Text("保存并测试")
                    }
                }
            }
        }

        Text(
            text = "分类目录管理（点击整行可编辑名称、颜色与 AI 整理重点）",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        state.categories.forEach { category ->
            val dotColor = parseHexColor(category.color, MaterialTheme.colorScheme.primary)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onEditCategory(category) }
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(category.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    }
                    KbStatusPill(
                        text = (if (category.enabled) "已启用" else "已停用") + " · v${category.revision}",
                        highlight = category.enabled,
                    )
                }
                Text(
                    text = category.description.ifBlank { "暂无简介" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (category.rules.isNotBlank()) {
                    Text(
                        text = "AI 重点：${category.rules}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianViolet,
                    )
                }
                Text(
                    text = "资料 ${category.sources} 份 · Wiki ${category.wiki} 篇",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        }

        Spacer(Modifier.height(6.dp))
        Button(
            onClick = onCreateCategory,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            Text("新建知识分类")
        }
    }
}

@Composable
internal fun JobsQueueView(
    jobs: List<KbJob>,
    onRetryJob: (KbJob) -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
    ) {
        item(key = "jobs_hint") {
            Text(
                text = "手机提交的原件会先存入你的 NAS，再由 Mac 后端写入本地 PG 与 Qdrant 并触发 AI 归档。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 10.dp),
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        }

        if (jobs.isEmpty()) {
            item(key = "jobs_empty") {
                Text(
                    text = "暂无后台归档任务",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            }
        }

        items(jobs, key = { it.id }) { job ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = job.title?.ifBlank { null } ?: "${job.kind} 任务",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    KbStatusPill(
                        text = when (job.status) {
                            "done" -> "已完成"
                            "running", "queued" -> "AI 归档中"
                            "failed" -> "失败"
                            "cancelled" -> "已取消"
                            else -> job.status
                        },
                        highlight = job.status == "done",
                        warning = job.status == "running" || job.status == "queued",
                    )
                }
                Text(
                    text = "${job.kind} · 阶段：${job.stage.ifBlank { "排队" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (job.error.isNotBlank()) {
                    Text(
                        text = job.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (job.status == "failed") {
                    TextButton(onClick = { onRetryJob(job) }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("重新处理")
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        }
    }
}

@Composable
internal fun KbOfflineCard(
    unauthorized: Boolean,
    message: String?,
    onRetry: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(text = if (unauthorized) "🔑" else "💻", fontSize = 36.sp)
                Text(
                    text = if (unauthorized) "设备令牌未配置或已失效" else "知序 Mac 服务当前不可用",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = message ?: "当前无法连接 ${BuildConfig.KB_BASE_URL}。如果 Mac 已关机或休眠，请开机唤醒后重试。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onRetry,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Text("重新检测连接")
                }
            }
        }
    }
}

@Composable
internal fun KbStatusPill(
    text: String,
    highlight: Boolean = false,
    warning: Boolean = false,
) {
    val bg = when {
        warning -> Color(0x28F59E0B)
        highlight -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }
    val fg = when {
        warning -> Color(0xFFF59E0B)
        highlight -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(6.dp), color = bg) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
private fun ScopeFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Suppress("DEPRECATION")
@Composable
internal fun ObsidianProseText(
    markdown: String,
    evidence: List<KbEvidence>,
    onClickCitation: (KbEvidence) -> Unit,
    onClickWikiLink: (String) -> Unit,
) {
    val tokenRegex = remember { Regex("""\[\[([^\]\n]{1,255})]]|\[([1-9]\d{0,4})]|\*\*([^\n*]+)\*\*|`([^`\n]+)`""") }
    val baseColor = MaterialTheme.colorScheme.onSurface
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val annotated = remember(markdown, baseColor, codeBg) {
        buildAnnotatedString {
            var cursor = 0
            for (match in tokenRegex.findAll(markdown)) {
                if (match.range.first > cursor) {
                    append(markdown.substring(cursor, match.range.first))
                }
                val wikiGroup = match.groups[1]?.value
                val citeGroup = match.groups[2]?.value
                val boldGroup = match.groups[3]?.value
                val codeGroup = match.groups[4]?.value
                when {
                    wikiGroup != null -> {
                        val title = wikiGroup.substringBefore('|').trim()
                        val label = wikiGroup.substringAfter('|', title).trim()
                        pushStringAnnotation(tag = "WIKI", annotation = title)
                        withStyle(SpanStyle(color = ObsidianViolet, fontWeight = FontWeight.SemiBold, textDecoration = TextDecoration.Underline)) {
                            append("[[$label]]")
                        }
                        pop()
                    }
                    citeGroup != null -> {
                        pushStringAnnotation(tag = "CITE", annotation = citeGroup)
                        withStyle(SpanStyle(color = ObsidianViolet, background = ObsidianVioletSoft, fontWeight = FontWeight.Bold)) {
                            append(" [$citeGroup] ")
                        }
                        pop()
                    }
                    boldGroup != null -> {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                            append(boldGroup)
                        }
                    }
                    codeGroup != null -> {
                        withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg)) {
                            append(" $codeGroup ")
                        }
                    }
                }
                cursor = match.range.last + 1
            }
            if (cursor < markdown.length) {
                append(markdown.substring(cursor))
            }
        }
    }

    ClickableText(
        text = annotated,
        style = MaterialTheme.typography.bodyMedium.copy(color = baseColor, lineHeight = 24.sp),
        onClick = { offset ->
            annotated.getStringAnnotations(tag = "WIKI", start = offset, end = offset).firstOrNull()?.let {
                onClickWikiLink(it.item)
                return@ClickableText
            }
            annotated.getStringAnnotations(tag = "CITE", start = offset, end = offset).firstOrNull()?.let { ann ->
                val number = ann.item.toIntOrNull() ?: return@ClickableText
                val item = evidence.getOrNull(number - 1) ?: evidence.firstOrNull() ?: return@ClickableText
                onClickCitation(item)
            }
        },
    )
}

@Composable
internal fun CategoryPickerDialog(
    title: String,
    categories: List<KbCategory>,
    wikis: List<KbWiki>,
    selectedCategoryId: String?,
    includeAll: Boolean,
    onSelect: (String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var search by remember { mutableStateOf("") }
    val term = search.trim().lowercase()
    val uploadable = remember(categories) { categories.filter { it.canUpload } }
    val matched = remember(uploadable, term) {
        uploadable.filter { cat ->
            term.isEmpty() ||
                cat.name.lowercase().contains(term) ||
                cat.description.lowercase().contains(term)
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭", modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("输入分类名称快速定位…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "清空")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.weight(1f, fill = false)) {
                    if (includeAll && (term.isEmpty() || "全库全部".contains(term))) {
                        item(key = "cat_all") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelect(null)
                                        onDismiss()
                                    }
                                    .padding(vertical = 11.dp, horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("全部知识库（全库）", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                    Text("跨所有启用分类检索与作答", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                KbStatusPill(
                                    text = if (selectedCategoryId == null) "当前 · ${wikis.size} 篇" else "${wikis.size} 篇",
                                    highlight = selectedCategoryId == null,
                                )
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        }
                    }
                    items(matched, key = { it.id }) { cat ->
                        val cnt = wikis.count { it.categoryId == cat.id }
                        val dotColor = parseHexColor(cat.color, MaterialTheme.colorScheme.primary)
                        val isCurrent = selectedCategoryId == cat.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(cat.id)
                                    onDismiss()
                                }
                                .padding(vertical = 11.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(dotColor),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                if (cat.description.isNotBlank()) {
                                    Text(
                                        text = cat.description,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            KbStatusPill(
                                text = if (isCurrent) "当前 · $cnt 篇" else "$cnt 篇",
                                highlight = isCurrent,
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                    }
                }
            }
        }
    }
}

@Composable
internal fun HistoryDrawerOverlay(
    visible: Boolean,
    activeMode: KbQaSubMode,
    conversations: List<KbConversation>,
    activeConversationId: String?,
    backendAnswers: List<KbAnswer>,
    categories: List<KbCategory>,
    onDismiss: () -> Unit,
    onCreateNew: () -> Unit,
    onSelectConversation: (KbConversation) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onImportBackendAnswer: (KbAnswer) -> Unit,
) {
    val todayEpoch = remember {
        LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }
    val formatter = remember {
        DateTimeFormatter.ofPattern("MM-dd HH:mm").withZone(ZoneId.systemDefault())
    }
    val visibleConversations = remember(conversations, activeConversationId, activeMode) {
        conversations.filter {
            it.mode == activeMode && (!it.isBlankSession || it.id == activeConversationId)
        }
    }
    val todayConvs = remember(visibleConversations, todayEpoch) {
        visibleConversations.filter { it.updatedAtEpochMs >= todayEpoch }
    }
    val earlierConvs = remember(visibleConversations, todayEpoch) {
        visibleConversations.filter { it.updatedAtEpochMs < todayEpoch }
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss,
                ),
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInHorizontally(initialOffsetX = { -it }),
                exit = slideOutHorizontally(targetOffsetX = { -it }),
                modifier = Modifier.align(Alignment.CenterStart),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .statusBarsPadding()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = if (activeMode == KbQaSubMode.SEARCH) "关键词快搜历史" else "AI 提问历史",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (activeMode == KbQaSubMode.SEARCH) "仅展示关键词检索记录" else "已接入「系统设置 → NAS 备份」",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = onDismiss, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "关闭", modifier = Modifier.size(20.dp))
                            }
                        }

                        Button(
                            onClick = onCreateNew,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                        ) {
                            Text(if (activeMode == KbQaSubMode.SEARCH) "＋ 新建空白检索" else "＋ 新建空白对话")
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (visibleConversations.isEmpty()) {
                                item(key = "grp_empty") {
                                    Text(
                                        text = if (activeMode == KbQaSubMode.SEARCH) "暂无关键词快搜记录" else "暂无 AI 提问记录",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 12.dp),
                                    )
                                }
                            }
                            if (todayConvs.isNotEmpty()) {
                                item(key = "grp_today") {
                                    Text(
                                        text = "今天",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 4.dp),
                                    )
                                }
                                items(todayConvs, key = { it.id }) { conv ->
                                    DrawerConversationRow(
                                        conv = conv,
                                        isActive = conv.id == activeConversationId,
                                        categories = categories,
                                        timeText = formatter.format(Instant.ofEpochMilli(conv.updatedAtEpochMs)),
                                        onSelect = { onSelectConversation(conv) },
                                        onDelete = { onDeleteConversation(conv.id) },
                                    )
                                }
                            }
                            if (earlierConvs.isNotEmpty()) {
                                item(key = "grp_earlier") {
                                    Text(
                                        text = "更早",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                                items(earlierConvs, key = { it.id }) { conv ->
                                    DrawerConversationRow(
                                        conv = conv,
                                        isActive = conv.id == activeConversationId,
                                        categories = categories,
                                        timeText = formatter.format(Instant.ofEpochMilli(conv.updatedAtEpochMs)),
                                        onSelect = { onSelectConversation(conv) },
                                        onDelete = { onDeleteConversation(conv.id) },
                                    )
                                }
                            }
                            if (backendAnswers.isNotEmpty() && activeMode == KbQaSubMode.ASK) {
                                item(key = "grp_cloud") {
                                    Text(
                                        text = "Mac 端历史 AI 问答（${backendAnswers.size} 条）",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(top = 10.dp),
                                    )
                                }
                                items(backendAnswers.take(15), key = { "ans:${it.id}" }) { ans ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onImportBackendAnswer(ans) },
                                    ) {
                                        Text(
                                            text = ans.question.ifBlank { "历史问答" },
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerConversationRow(
    conv: KbConversation,
    isActive: Boolean,
    categories: List<KbCategory>,
    timeText: String,
    onSelect: () -> Unit,
    onDelete: () -> Unit,
) {
    val isSearch = conv.mode == KbQaSubMode.SEARCH
    val hasDraft = conv.draftInput.isNotBlank()
    val scopeName = conv.scopeCategoryId?.let { id ->
        categories.firstOrNull { it.id == id }?.name
    } ?: "全库"
    val displayTitle = if (conv.turns.isEmpty() && conv.searchQuery.isBlank() && hasDraft) {
        conv.draftInput.trim()
    } else {
        conv.title
    }
    val modeIcon = if (isSearch) "🔍" else "✨"
    val modeLabel = if (isSearch) "关键词快搜" else "AI 提问"
    val countLabel = if (isSearch) {
        val res = conv.searchResults
        when {
            res != null -> "${res.notes.size + res.chunks.size + res.files.size} 条命中"
            conv.searchQuery.isNotBlank() -> "已检索"
            hasDraft -> "未检索草稿"
            else -> "空白"
        }
    } else {
        when {
            conv.turns.isNotEmpty() -> "${conv.turns.size} 轮"
            hasDraft -> "未发送草稿"
            else -> "空白"
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = if (hasDraft) "$modeIcon 📝 $displayTitle" else "$modeIcon $displayTitle",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (hasDraft) {
                        KbStatusPill(text = "草稿", warning = true)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    KbStatusPill(text = modeLabel, highlight = !isSearch)
                    Text(
                        text = "$countLabel · $scopeName · $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = if (isSearch) "删除检索记录" else "删除对话",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
internal fun KbEvidenceDialog(
    evidence: KbEvidence,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = evidence.title.ifBlank { "原文证据" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "关闭", modifier = Modifier.size(18.dp))
                    }
                }
                if (evidence.location.isNotBlank()) {
                    Text(
                        text = "${evidence.location} · 版本 v${evidence.version}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                ) {
                    Text(
                        text = evidence.text,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                    )
                }
            }
        }
    }
}
