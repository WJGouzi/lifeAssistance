package com.lifeassistance.feature.knowledgebase

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ObsidianViolet = Color(0xFFA78BFA)
private val ObsidianVioletSoft = Color(0x24A78BFA)

internal fun wikiStatusLabel(status: String): String = when (status) {
    "published" -> "已审核"
    "compiled" -> "AI 归档"
    else -> "草稿"
}

@Composable
internal fun VaultExplorerTab(
    state: KnowledgeBaseUiState,
    onToggleFolder: (String) -> Unit,
    onOpenNewCategory: () -> Unit,
    onOpenWiki: (KbWiki) -> Unit,
    modifier: Modifier = Modifier,
) {
    val uploadableCategories = remember(state.categories) {
        state.categories.filter { it.canUpload }
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
    ) {
        item(key = "vault_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "分类文件夹 · ${uploadableCategories.size} 个（共 ${state.wikis.size} 篇笔记）",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = onOpenNewCategory,
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        text = "＋ 新建分类",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
        }

        if (uploadableCategories.isEmpty()) {
            item(key = "empty_vault") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("还没有可用的知识分类", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "先创建一个分类文件夹，即可开始收藏网页、文件或记笔记。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onOpenNewCategory,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(48.dp),
                    ) {
                        Text("新建知识分类")
                    }
                }
            }
        }

        items(uploadableCategories, key = { it.id }) { category ->
            val notes = state.wikis.filter { it.categoryId == category.id }
            val expanded = category.id in state.expandedFolderIds
            val dotColor = parseHexColor(category.color, MaterialTheme.colorScheme.primary)

            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleFolder(category.id) }
                        .padding(vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.KeyboardArrowDown else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = notes.size.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(visible = expanded) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, bottom = 6.dp),
                    ) {
                        if (notes.isEmpty()) {
                            Text(
                                text = "暂无主题笔记，点右上角 ＋ 可收藏或记笔记",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            notes.forEach { wiki ->
                                val hasPendingSuggestion = wiki.history.any {
                                    it.kind == "suggestion" && it.reviewStatus.isNullOrBlank()
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenWiki(wiki) }
                                        .padding(vertical = 9.dp, horizontal = 8.dp),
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
                            }
                        }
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
    onSearchQueryChange: (String) -> Unit,
    onSelectScope: (String?) -> Unit,
    onAskInputChange: (String) -> Unit,
    onSubmitAsk: () -> Unit,
    onOpenWikiById: (String) -> Unit,
    onClickEvidence: (KbEvidence) -> Unit,
    onClickWikiLink: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item(key = "search_input") {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("快速跳转笔记 / 搜索原文片段…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "清空搜索")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item(key = "scope_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                ScopeFilterChip(
                    label = "范围：全库",
                    selected = state.qaScopeCategoryId == null,
                    onClick = { onSelectScope(null) },
                )
                state.categories.filter { it.canUpload }.forEach { cat ->
                    ScopeFilterChip(
                        label = cat.name,
                        selected = state.qaScopeCategoryId == cat.id,
                        onClick = { onSelectScope(cat.id) },
                    )
                }
            }
        }

        val searchResults = state.searchResults
        if (state.searchQuery.isNotBlank()) {
            if (state.searchLoading) {
                item(key = "search_loading") {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }
            val notes = searchResults?.notes.orEmpty()
            val chunks = searchResults?.chunks.orEmpty()
            val files = searchResults?.files.orEmpty()

            item(key = "search_summary") {
                Text(
                    text = "Quick Switcher · 笔记 ${notes.size} · 原文片段 ${chunks.size} · 资料 ${files.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
        } else {
            item(key = "ask_box") {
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
                        OutlinedTextField(
                            value = state.askInput,
                            onValueChange = onAskInputChange,
                            placeholder = { Text("向知序提问（仅基于真实原文切片作答）…") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (state.asking) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            if (state.askProgress.isNotBlank()) {
                                Text(
                                    text = state.askProgress,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Button(
                            onClick = onSubmitAsk,
                            enabled = !state.asking && state.askInput.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text(if (state.asking) "正在检索与核验…" else "提问")
                        }
                    }
                }
            }

            if (state.answers.isEmpty()) {
                item(key = "qa_empty") {
                    Text(
                        text = "每次提问都会实时检索当前有效资料与已审核 Wiki，并在结论后标注可点击的原文证据编号。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }

            items(state.answers, key = { it.id.ifEmpty { it.question } }) { answer ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = answer.question,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.size(8.dp))
                        KbStatusPill(
                            text = if (answer.answerState == "verified") "已核验" else "原文参考",
                            highlight = answer.answerState == "verified",
                        )
                    }
                    ObsidianProseText(
                        markdown = answer.content,
                        evidence = answer.evidence,
                        onClickCitation = onClickEvidence,
                        onClickWikiLink = onClickWikiLink,
                    )
                    if (answer.evidence.isNotEmpty()) {
                        Text(
                            text = "点击 [编号] 查看原文证据切片（共 ${answer.evidence.size} 条）",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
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
) {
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
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("服务状态（内置零配置）", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    KbStatusPill(
                        text = if (state.serviceOnline) "kb.wjlhm.top 在线" else "未连接",
                        highlight = state.serviceOnline,
                    )
                }
                Text(
                    text = "原件与 Wiki 存放在 NAS，PG 17 与向量库位于 Mac 本机并定时冷备至 NAS；访问令牌打包时已自动注入。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
