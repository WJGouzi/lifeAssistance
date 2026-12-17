package com.lifeassistance.feature.knowledgebase

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class KbMainTab { VAULT, QA, REVIEWS }

enum class KbSubView { WIKI_DETAIL, WIKI_EDIT, REVIEW_DETAIL, CATEGORIES, JOBS }

enum class CaptureMode { NOTE, URL, FILE }

data class CaptureDialogState(
    val source: String, // "manual" | "clipboard" | "share"
    val mode: CaptureMode,
    val url: String = "",
    val noteTitle: String = "",
    val noteBody: String = "",
    val fileName: String = "",
    val fileMime: String = "application/octet-stream",
    val fileBytes: ByteArray? = null,
    val selectedCategoryId: String = "",
    val submitting: Boolean = false,
    val error: String? = null,
)

data class CategoryDialogState(
    val existing: KbCategory? = null,
    val name: String = "",
    val color: String = "#10b981",
    val description: String = "",
    val rules: String = "",
    val enabled: Boolean = true,
    val returnToCapture: Boolean = false,
    val saving: Boolean = false,
    val error: String? = null,
)

data class KnowledgeBaseUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val serviceOnline: Boolean = true,
    val unauthorized: Boolean = false,
    val statusMessage: String? = null,
    val toastMessage: String? = null,
    val mainTab: KbMainTab = KbMainTab.VAULT,
    val subView: KbSubView? = null,
    val categories: List<KbCategory> = emptyList(),
    val wikis: List<KbWiki> = emptyList(),
    val sources: List<KbSource> = emptyList(),
    val jobs: List<KbJob> = emptyList(),
    val inboxItems: List<KbInboxItem> = emptyList(),
    val expandedFolderIds: Set<String> = emptySet(),
    val qaScopeCategoryId: String? = null,
    val searchQuery: String = "",
    val searchLoading: Boolean = false,
    val searchResults: KbGlobalSearchResult? = null,
    val askInput: String = "",
    val asking: Boolean = false,
    val askProgress: String = "",
    val answers: List<KbAnswer> = emptyList(),
    val selectedWiki: KbWiki? = null,
    val selectedReview: KbInboxItem? = null,
    val activeEvidence: KbEvidence? = null,
    val captureDialog: CaptureDialogState? = null,
    val categoryDialog: CategoryDialogState? = null,
) {
    val pendingReviewCount: Int get() = inboxItems.count { it.isPending }
    val runningJobCount: Int get() = jobs.count { it.status == "queued" || it.status == "running" }
}

@HiltViewModel
class KnowledgeBaseViewModel @Inject constructor(
    private val api: KnowledgeBaseApi,
    private val prefs: KnowledgeBasePreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(KnowledgeBaseUiState())
    val uiState: StateFlow<KnowledgeBaseUiState> = _uiState.asStateFlow()

    init {
        refreshAll(initial = true)
    }

    fun refreshAll(initial: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                if (initial) it.copy(loading = true, statusMessage = null)
                else it.copy(refreshing = true, statusMessage = null)
            }
            try {
                coroutineScope {
                    val categoriesDeferred = async { api.categories() }
                    val wikisDeferred = async { api.wikis() }
                    val sourcesDeferred = async { runCatching { api.sources() } }
                    val jobsDeferred = async { runCatching { api.jobs() } }
                    val reviewsDeferred = async { runCatching { api.reviews() } }
                    val relationsDeferred = async { runCatching { api.relations().items }.getOrDefault(emptyList()) }
                    val importsDeferred = async { runCatching { api.fileImports() }.getOrDefault(emptyList()) }

                    val categories = categoriesDeferred.await()
                    val wikis = wikisDeferred.await()

                    _uiState.update { current ->
                        val defaultExpanded = if (current.expandedFolderIds.isEmpty()) {
                            categories.filter { it.canUpload }.take(2).map { it.id }.toSet()
                        } else {
                            current.expandedFolderIds
                        }
                        val updatedSelectedWiki = current.selectedWiki?.let { sel ->
                            val matched = wikis.firstOrNull { it.id == sel.id }
                            when {
                                matched == null -> sel
                                matched.content.isNotBlank() || sel.content.isBlank() -> matched
                                else -> sel
                            }
                        }
                        current.copy(
                            loading = false,
                            refreshing = true,
                            serviceOnline = true,
                            unauthorized = false,
                            categories = categories,
                            wikis = wikis,
                            expandedFolderIds = defaultExpanded,
                            selectedWiki = updatedSelectedWiki,
                        )
                    }

                    val sourcesResult = sourcesDeferred.await()
                    val jobsResult = jobsDeferred.await()
                    val reviewsResult = reviewsDeferred.await()
                    val relations = relationsDeferred.await()
                    val fileImports = importsDeferred.await()

                    val sources = sourcesResult.getOrElse { _uiState.value.sources }
                    val jobs = jobsResult.getOrElse { _uiState.value.jobs }
                    val reviews = reviewsResult.getOrElse { emptyList() }
                    val auxiliaryFailure = sourcesResult.exceptionOrNull()
                        ?: jobsResult.exceptionOrNull()
                        ?: reviewsResult.exceptionOrNull()

                    val inbox = buildInbox(wikis, sources, reviews, relations, fileImports)
                    val pendingCount = inbox.count { it.isPending }
                    val runningCount = jobs.count { it.status == "queued" || it.status == "running" }
                    prefs.updateSummary(online = true, pendingReviews = pendingCount, runningJobs = runningCount)

                    _uiState.update { current ->
                        current.copy(
                            loading = false,
                            refreshing = false,
                            serviceOnline = true,
                            unauthorized = false,
                            sources = sources,
                            jobs = jobs,
                            inboxItems = inbox,
                            statusMessage = auxiliaryFailure?.message,
                        )
                    }
                }
            } catch (e: KbApiException.Unauthorized) {
                prefs.updateSummary(online = true, pendingReviews = 0, runningJobs = 0)
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        serviceOnline = false,
                        unauthorized = true,
                        statusMessage = e.message,
                    )
                }
            } catch (e: KbApiException.ServiceOffline) {
                prefs.updateSummary(online = false, pendingReviews = 0, runningJobs = 0)
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        serviceOnline = false,
                        unauthorized = false,
                        statusMessage = e.message,
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        statusMessage = e.message ?: "刷新失败，请重试",
                    )
                }
            }
        }
    }

    private fun buildInbox(
        wikis: List<KbWiki>,
        sources: List<KbSource>,
        reviews: List<KbReview>,
        relations: List<KbRelationReview>,
        fileImports: List<KbWikiFileImport>,
    ): List<KbInboxItem> {
        val sourcesById = sources.associateBy { it.id }
        val wikisById = wikis.associateBy { it.id }
        val list = mutableListOf<KbInboxItem>()

        for (wiki in wikis) {
            wiki.history.forEachIndexed { index, rev ->
                if (rev.kind != "suggestion") return@forEachIndexed
                val status = rev.reviewStatus
                val isPending = status.isNullOrBlank()
                val realPosition = rev.position ?: index
                list += KbInboxItem.WikiSuggestion(
                    key = "sugg:${wiki.id}:$realPosition",
                    wiki = wiki,
                    position = realPosition,
                    suggestion = rev,
                    isPending = isPending,
                    statusText = when (status) {
                        "accepted" -> "已应用"
                        "rejected" -> "已忽略"
                        else -> "待核查"
                    },
                )
            }
        }

        for (review in reviews) {
            if (review.kind == "related" && review.job == null) continue
            val isPending = review.status == "pending" && review.canConfirm
            val titles = review.sourceIds.joinToString(" / ") { id ->
                sourcesById[id]?.title ?: "资料 ${id.take(8)}"
            }
            list += KbInboxItem.Comparison(
                key = "cmp:${review.id}",
                review = review,
                label = if (review.kind == "duplicate") "重复资料" else "资料比较",
                title = titles,
                detail = if (review.kind == "duplicate") "检测到重复或高度相似资料，请确认处理。" else "AI 对多份来源进行了初步对比，请核对原文片段。",
                beforeText = review.content.ifBlank { "等待生成比较结果" },
                afterText = review.evidence.take(3).joinToString("\n\n") { ev ->
                    "【${ev.title} · ${ev.location}】\n${ev.text}"
                }.ifBlank { "暂无可展示证据" },
                isPending = isPending,
                statusText = when (review.status) {
                    "accepted" -> "已记录"
                    "rejected" -> "已驳回"
                    else -> if (isPending) "待核查" else "处理中"
                },
            )
        }

        for (rel in relations) {
            if (rel.reviewStatus == "pending" && rel.targetEvidence.isEmpty()) continue
            list += KbInboxItem.Relation(
                key = "rel:${rel.cardId}:${rel.sourceId}",
                relation = rel,
                beforeText = rel.sourceEvidence.firstOrNull()?.text ?: "暂无来源摘要",
                afterText = rel.targetEvidence.firstOrNull()?.text ?: "暂无目标原文",
                isPending = rel.reviewStatus == "pending",
                statusText = when (rel.reviewStatus) {
                    "accepted" -> "已确认"
                    "rejected" -> "已驳回"
                    else -> "待核查"
                },
            )
        }

        for (imp in fileImports) {
            val wiki = wikisById[imp.wikiId]
            if (imp.status == "pending" && wiki?.content == imp.content) continue
            list += KbInboxItem.NasFileEdit(
                key = "file:${imp.wikiId}:${imp.diskSha256}",
                fileImport = imp,
                wiki = wiki,
                isPending = imp.status == "pending" && wiki != null,
                statusText = when (imp.status) {
                    "rejected" -> "已忽略"
                    "blocked" -> "无法导入"
                    else -> "待核查"
                },
            )
        }

        return list.sortedByDescending { it.isPending }
    }

    fun selectTab(tab: KbMainTab) {
        _uiState.update { it.copy(mainTab = tab, subView = null) }
    }

    fun openSubView(view: KbSubView?) {
        _uiState.update { it.copy(subView = view) }
    }

    fun toggleFolder(categoryId: String) {
        _uiState.update { state ->
            val next = if (categoryId in state.expandedFolderIds) {
                state.expandedFolderIds - categoryId
            } else {
                state.expandedFolderIds + categoryId
            }
            state.copy(expandedFolderIds = next)
        }
    }

    fun openWiki(wiki: KbWiki, editMode: Boolean = false) {
        _uiState.update {
            it.copy(
                selectedWiki = wiki,
                subView = if (editMode) KbSubView.WIKI_EDIT else KbSubView.WIKI_DETAIL,
            )
        }
        viewModelScope.launch {
            runCatching { api.wiki(wiki.id) }.onSuccess { latest ->
                _uiState.update { state ->
                    if (state.selectedWiki?.id == latest.id) state.copy(selectedWiki = latest) else state
                }
            }
        }
    }

    fun openWikiByTitle(title: String) {
        val target = _uiState.value.wikis.firstOrNull { it.title == title.trim() }
        if (target != null) {
            openWiki(target)
        } else {
            showToast("未找到关联笔记：$title")
        }
    }

    fun saveWikiEdit(title: String, tagsRaw: String, content: String, publish: Boolean) {
        val current = _uiState.value.selectedWiki ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty() || content.isBlank()) {
            showToast("标题和正文不能为空")
            return
        }
        val tags = tagsRaw.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }
        viewModelScope.launch {
            try {
                val updated = api.updateWiki(
                    wikiId = current.id,
                    body = KbWikiUpdate(
                        content = content,
                        revision = current.revision,
                        publish = publish,
                        title = cleanTitle,
                        tags = tags,
                    ),
                )
                _uiState.update { state ->
                    state.copy(
                        selectedWiki = updated,
                        wikis = state.wikis.map { if (it.id == updated.id) updated else it },
                        subView = KbSubView.WIKI_DETAIL,
                        toastMessage = if (publish) "已发布新版本并同步 NAS Wiki" else "已保存为草稿",
                    )
                }
            } catch (e: Exception) {
                showToast(e.message ?: "保存失败")
            }
        }
    }

    fun decideWikiSuggestion(wiki: KbWiki, position: Int, accept: Boolean) {
        viewModelScope.launch {
            try {
                val updated = api.decideSuggestion(wiki.id, position, wiki.revision, accept)
                _uiState.update { state ->
                    state.copy(
                        selectedWiki = if (state.selectedWiki?.id == updated.id) updated else state.selectedWiki,
                        wikis = state.wikis.map { if (it.id == updated.id) updated else it },
                        toastMessage = if (accept) "已应用建议为草稿并同步 NAS" else "已忽略该更新建议",
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                showToast(e.message ?: "处理建议失败")
            }
        }
    }

    fun openReviewDetail(item: KbInboxItem) {
        _uiState.update { it.copy(selectedReview = item, subView = KbSubView.REVIEW_DETAIL) }
    }

    fun decideInboxItem(item: KbInboxItem, accept: Boolean) {
        viewModelScope.launch {
            try {
                when (item) {
                    is KbInboxItem.WikiSuggestion -> {
                        api.decideSuggestion(item.wiki.id, item.position, item.wiki.revision, accept)
                    }
                    is KbInboxItem.Comparison -> api.decideReview(item.review.id, accept)
                    is KbInboxItem.Relation -> api.decideRelation(item.relation, accept)
                    is KbInboxItem.NasFileEdit -> api.decideFileImport(item.fileImport, accept)
                }
                _uiState.update {
                    it.copy(
                        selectedReview = null,
                        subView = null,
                        toastMessage = if (accept) "已确认并同步" else "已忽略该核查项",
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                showToast(e.message ?: "核查处理失败")
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _uiState.update { it.copy(searchResults = null, searchLoading = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(searchLoading = true) }
            try {
                val res = api.globalSearch(trimmed)
                _uiState.update { it.copy(searchLoading = false, searchResults = res) }
            } catch (e: Exception) {
                _uiState.update { it.copy(searchLoading = false) }
                showToast(e.message ?: "检索失败")
            }
        }
    }

    fun setQaScope(categoryId: String?) {
        _uiState.update { it.copy(qaScopeCategoryId = categoryId) }
    }

    fun updateAskInput(text: String) {
        _uiState.update { it.copy(askInput = text) }
    }

    fun submitAsk() {
        val state = _uiState.value
        val query = state.askInput.trim()
        if (query.isEmpty() || state.asking) return
        viewModelScope.launch {
            _uiState.update { it.copy(asking = true, askProgress = "正在检索有效原文与 Wiki…") }
            try {
                val answer = api.askStream(query, state.qaScopeCategoryId) { progress ->
                    _uiState.update { it.copy(askProgress = progress) }
                }
                _uiState.update {
                    it.copy(
                        asking = false,
                        askProgress = "",
                        askInput = "",
                        answers = listOf(answer) + it.answers,
                    )
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(asking = false, askProgress = "") }
                showToast(e.message ?: "提问失败")
            }
        }
    }

    fun showEvidence(evidence: KbEvidence?) {
        _uiState.update { it.copy(activeEvidence = evidence) }
    }

    fun onClipboardTextObserved(rawText: CharSequence?) {
        val url = ClipboardUrlExtractor.extractFirstHttpUrl(rawText) ?: return
        val current = _uiState.value
        if (!current.serviceOnline || current.captureDialog != null) return
        viewModelScope.launch {
            if (prefs.shouldPromptClipboardUrl(url)) {
                openCaptureDialog(source = "clipboard", mode = CaptureMode.URL, initialUrl = url)
            }
        }
    }

    fun openCaptureDialog(
        source: String = "manual",
        mode: CaptureMode = CaptureMode.NOTE,
        initialUrl: String = "",
        initialText: String = "",
        initialFileName: String = "",
        initialFileMime: String = "application/octet-stream",
        initialFileBytes: ByteArray? = null,
    ) {
        val firstUploadable = _uiState.value.categories.firstOrNull { it.canUpload }?.id.orEmpty()
        _uiState.update {
            it.copy(
                captureDialog = CaptureDialogState(
                    source = source,
                    mode = mode,
                    url = initialUrl,
                    noteBody = initialText,
                    fileName = initialFileName,
                    fileMime = initialFileMime,
                    fileBytes = initialFileBytes,
                    selectedCategoryId = firstUploadable,
                ),
            )
        }
    }

    fun updateCaptureDialog(transform: (CaptureDialogState) -> CaptureDialogState) {
        _uiState.update { state ->
            state.captureDialog?.let { state.copy(captureDialog = transform(it)) } ?: state
        }
    }

    fun dismissCaptureDialog() {
        val dialog = _uiState.value.captureDialog
        if (dialog?.source == "clipboard" && dialog.url.isNotBlank()) {
            viewModelScope.launch { prefs.markClipboardUrlHandled(dialog.url) }
        }
        _uiState.update { it.copy(captureDialog = null) }
    }

    fun submitCapture() {
        val dialog = _uiState.value.captureDialog ?: return
        if (dialog.selectedCategoryId.isBlank()) {
            updateCaptureDialog { it.copy(error = "请先选择一个已启用的分类（可点击 ＋ 新建分类）") }
            return
        }
        viewModelScope.launch {
            updateCaptureDialog { it.copy(submitting = true, error = null) }
            try {
                when (dialog.mode) {
                    CaptureMode.URL -> {
                        val url = dialog.url.trim()
                        if (!url.startsWith("http://") && !url.startsWith("https://")) {
                            updateCaptureDialog { it.copy(submitting = false, error = "请输入有效的 http/https 链接") }
                            return@launch
                        }
                        api.uploadUrl(url, dialog.selectedCategoryId)
                        if (dialog.source == "clipboard") prefs.markClipboardUrlHandled(url)
                    }
                    CaptureMode.NOTE -> {
                        val body = dialog.noteBody.trim()
                        if (body.isEmpty()) {
                            updateCaptureDialog { it.copy(submitting = false, error = "请输入笔记正文") }
                            return@launch
                        }
                        val rawTitle = dialog.noteTitle.trim().ifEmpty { "手机随手笔记_${System.currentTimeMillis() / 1000}" }
                        val safeName = rawTitle.replace(Regex("[/\\\\:*?\"<>|\\r\\n]"), "_") + ".md"
                        val mdContent = "# $rawTitle\n\n$body\n".toByteArray(Charsets.UTF_8)
                        api.uploadFile(safeName, "text/markdown", mdContent, dialog.selectedCategoryId)
                    }
                    CaptureMode.FILE -> {
                        val bytes = dialog.fileBytes
                        if (bytes == null || bytes.isEmpty() || dialog.fileName.isBlank()) {
                            updateCaptureDialog { it.copy(submitting = false, error = "请先选择要上传的本地文件") }
                            return@launch
                        }
                        api.uploadFile(dialog.fileName, dialog.fileMime, bytes, dialog.selectedCategoryId)
                    }
                }
                _uiState.update {
                    it.copy(
                        captureDialog = null,
                        toastMessage = "已提交至后端队列，原件写入 NAS 并开始 AI 归档",
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                updateCaptureDialog { it.copy(submitting = false, error = e.message ?: "提交失败") }
            }
        }
    }

    fun openCategoryDialog(existing: KbCategory? = null, returnToCapture: Boolean = false) {
        _uiState.update {
            it.copy(
                categoryDialog = CategoryDialogState(
                    existing = existing,
                    name = existing?.name.orEmpty(),
                    color = existing?.color ?: "#10b981",
                    description = existing?.description.orEmpty(),
                    rules = existing?.rules.orEmpty(),
                    enabled = existing?.enabled ?: true,
                    returnToCapture = returnToCapture,
                ),
            )
        }
    }

    fun updateCategoryDialog(transform: (CategoryDialogState) -> CategoryDialogState) {
        _uiState.update { state ->
            state.categoryDialog?.let { state.copy(categoryDialog = transform(it)) } ?: state
        }
    }

    fun dismissCategoryDialog() {
        _uiState.update { it.copy(categoryDialog = null) }
    }

    fun saveCategory() {
        val dialog = _uiState.value.categoryDialog ?: return
        val name = dialog.name.trim()
        if (name.isEmpty() || name == "全部分类" || name == "未分类") {
            updateCategoryDialog { it.copy(error = "请输入有效的分类名称（不能为系统保留名）") }
            return
        }
        viewModelScope.launch {
            updateCategoryDialog { it.copy(saving = true, error = null) }
            try {
                val body = KbCategoryBody(
                    name = name,
                    description = dialog.description.trim(),
                    color = dialog.color,
                    enabled = dialog.enabled,
                    rules = dialog.rules.trim(),
                    directories = emptyList(),
                    revision = dialog.existing?.revision,
                )
                val targetId = if (dialog.existing == null) {
                    api.createCategory(body)
                } else {
                    api.updateCategory(dialog.existing.id, body)
                    dialog.existing.id
                }
                val latestCategories = api.categories()
                _uiState.update { state ->
                    val nextCapture = if (dialog.returnToCapture && state.captureDialog != null) {
                        state.captureDialog.copy(selectedCategoryId = targetId, error = null)
                    } else {
                        state.captureDialog
                    }
                    state.copy(
                        categories = latestCategories,
                        categoryDialog = null,
                        captureDialog = nextCapture,
                        toastMessage = if (dialog.existing == null) "已新建分类「$name」" else "已更新分类「$name」",
                    )
                }
            } catch (e: Exception) {
                updateCategoryDialog { it.copy(saving = false, error = e.message ?: "保存分类失败") }
            }
        }
    }

    fun deleteCategory(category: KbCategory) {
        viewModelScope.launch {
            try {
                api.deleteCategory(category.id)
                _uiState.update {
                    it.copy(
                        categoryDialog = null,
                        toastMessage = "已删除分类「${category.name}」",
                    )
                }
                refreshAll()
            } catch (e: Exception) {
                updateCategoryDialog { it.copy(error = e.message ?: "删除分类失败") }
            }
        }
    }

    fun retryJob(job: KbJob) {
        viewModelScope.launch {
            try {
                api.retryJob(job.id)
                showToast("已重新提交后台处理")
                refreshAll()
            } catch (e: Exception) {
                showToast(e.message ?: "重试失败")
            }
        }
    }

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
    }

    fun consumeToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        if (state.activeEvidence != null) {
            showEvidence(null)
            return true
        }
        if (state.categoryDialog != null) {
            dismissCategoryDialog()
            return true
        }
        if (state.captureDialog != null) {
            dismissCaptureDialog()
            return true
        }
        return when (state.subView) {
            KbSubView.WIKI_EDIT -> {
                openSubView(KbSubView.WIKI_DETAIL)
                true
            }
            KbSubView.WIKI_DETAIL, KbSubView.REVIEW_DETAIL, KbSubView.CATEGORIES, KbSubView.JOBS -> {
                openSubView(null)
                true
            }
            null -> false
        }
    }
}
