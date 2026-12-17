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
import java.util.UUID
import javax.inject.Inject

enum class KbMainTab { QA_SEARCH, VAULT, REVIEWS }

enum class KbSubView {
    WIKI_DETAIL,
    WIKI_EDIT,
    REVIEW_DETAIL,
    CATEGORIES,
    JOBS,
}

enum class KbCategoryPickerTarget {
    QA_SCOPE,
    VAULT_FOLDER,
}

enum class CaptureMode { URL, NOTE, FILE }

data class CaptureDialogState(
    val source: String = "manual", // manual | clipboard | share
    val mode: CaptureMode = CaptureMode.NOTE,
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
    val saving: Boolean = false,
    val error: String? = null,
    val returnToCapture: Boolean = false,
)

data class KnowledgeBaseUiState(
    val loading: Boolean = true,
    val refreshing: Boolean = false,
    val serviceOnline: Boolean = true,
    val routeMode: KbRouteMode = KbRouteMode.PUBLIC_TUNNEL,
    val customLanUrl: String = "",
    val unauthorized: Boolean = false,
    val statusMessage: String? = null,
    val toastMessage: String? = null,
    val mainTab: KbMainTab = KbMainTab.QA_SEARCH,
    val subView: KbSubView? = null,
    val categories: List<KbCategory> = emptyList(),
    val wikis: List<KbWiki> = emptyList(),
    val sources: List<KbSource> = emptyList(),
    val jobs: List<KbJob> = emptyList(),
    val inboxItems: List<KbInboxItem> = emptyList(),
    val qaSubMode: KbQaSubMode = KbQaSubMode.ASK,
    val qaScopeCategoryId: String? = null,
    val composerInput: String = "",
    val pendingAskQuery: String? = null,
    val asking: Boolean = false,
    val askProgress: String = "",
    val conversations: List<KbConversation> = emptyList(),
    val activeConversationId: String? = null,
    val backendAnswers: List<KbAnswer> = emptyList(),
    val submittedSearchQuery: String = "",
    val searchLoading: Boolean = false,
    val searchResults: KbGlobalSearchResult? = null,
    val vaultSelectedCategoryId: String? = null,
    val vaultFolderFilter: String = "",
    val vaultNoteFilter: String = "",
    val showHistoryDrawer: Boolean = false,
    val categoryPickerTarget: KbCategoryPickerTarget? = null,
    val selectedWiki: KbWiki? = null,
    val selectedReview: KbInboxItem? = null,
    val activeEvidence: KbEvidence? = null,
    val captureDialog: CaptureDialogState? = null,
    val categoryDialog: CategoryDialogState? = null,
) {
    val pendingReviewCount: Int get() = inboxItems.count { it.isPending }
    val runningJobCount: Int get() = jobs.count { it.status == "queued" || it.status == "running" }
    val activeConversation: KbConversation?
        get() = conversations.firstOrNull { it.id == activeConversationId } ?: conversations.firstOrNull()
}

@HiltViewModel
class KnowledgeBaseViewModel @Inject constructor(
    private val api: KnowledgeBaseApi,
    private val prefs: KnowledgeBasePreferences,
) : ViewModel() {

    private val _uiState = MutableStateFlow(KnowledgeBaseUiState())
    val uiState: StateFlow<KnowledgeBaseUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val customLan = prefs.getCustomLanUrl()
            val (savedActiveId, savedConversations) = prefs.loadConversations()
            val initialList = if (savedConversations.isEmpty()) {
                val now = System.currentTimeMillis()
                listOf(
                    KbConversation(
                        id = newConversationId(),
                        title = "新对话",
                        createdAtEpochMs = now,
                        updatedAtEpochMs = now,
                    ),
                )
            } else {
                savedConversations
            }
            val active = initialList.firstOrNull { it.id == savedActiveId } ?: initialList.first()
            _uiState.update {
                it.copy(
                    customLanUrl = customLan,
                    conversations = initialList,
                    activeConversationId = active.id,
                    qaSubMode = active.mode,
                    qaScopeCategoryId = active.scopeCategoryId,
                    composerInput = active.draftInput,
                    submittedSearchQuery = if (active.mode == KbQaSubMode.SEARCH) active.searchQuery else "",
                    searchResults = if (active.mode == KbQaSubMode.SEARCH) active.searchResults else null,
                )
            }
        }
        refreshAll(initial = true)
    }

    private fun newConversationId(): String = "conv-${UUID.randomUUID().toString().take(8)}"

    private fun persistConversationsAsync(
        activeId: String? = _uiState.value.activeConversationId,
        list: List<KbConversation> = _uiState.value.conversations,
    ) {
        viewModelScope.launch {
            prefs.saveConversations(activeId, list)
        }
    }

    private fun syncCurrentDraftInState(
        state: KnowledgeBaseUiState,
        draftOverride: String = state.composerInput,
    ): List<KbConversation> = KbSessionReducer.syncDraft(
        conversations = state.conversations,
        activeConversationId = state.activeConversation?.id,
        qaScopeCategoryId = state.qaScopeCategoryId,
        draftInput = draftOverride,
        nowEpochMs = System.currentTimeMillis(),
    )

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
                    val answersDeferred = async { runCatching { api.answers() }.getOrDefault(emptyList()) }
                    val relationsDeferred = async { runCatching { api.relations().items }.getOrDefault(emptyList()) }
                    val importsDeferred = async { runCatching { api.fileImports() }.getOrDefault(emptyList()) }

                    val categories = categoriesDeferred.await()
                    val wikis = wikisDeferred.await()
                    val resolvedMode = api.currentRouteMode

                    _uiState.update { current ->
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
                            routeMode = resolvedMode,
                            unauthorized = false,
                            categories = categories,
                            wikis = wikis,
                            selectedWiki = updatedSelectedWiki,
                        )
                    }

                    val sourcesResult = sourcesDeferred.await()
                    val jobsResult = jobsDeferred.await()
                    val reviewsResult = reviewsDeferred.await()
                    val backendAnswers = answersDeferred.await()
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
                    val finalMode = api.currentRouteMode
                    prefs.updateSummary(
                        online = true,
                        pendingReviews = pendingCount,
                        runningJobs = runningCount,
                        lanDirect = finalMode == KbRouteMode.LAN_DIRECT,
                    )

                    _uiState.update { current ->
                        current.copy(
                            loading = false,
                            refreshing = false,
                            serviceOnline = true,
                            routeMode = finalMode,
                            unauthorized = false,
                            sources = sources,
                            jobs = jobs,
                            backendAnswers = backendAnswers,
                            inboxItems = inbox,
                            statusMessage = auxiliaryFailure?.message,
                        )
                    }
                }
            } catch (e: KbApiException.Unauthorized) {
                prefs.updateSummary(online = true, pendingReviews = 0, runningJobs = 0, lanDirect = false)
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        serviceOnline = false,
                        routeMode = KbRouteMode.OFFLINE,
                        unauthorized = true,
                        statusMessage = e.message,
                    )
                }
            } catch (e: KbApiException.ServiceOffline) {
                prefs.updateSummary(online = false, pendingReviews = 0, runningJobs = 0, lanDirect = false)
                _uiState.update {
                    it.copy(
                        loading = false,
                        refreshing = false,
                        serviceOnline = false,
                        routeMode = KbRouteMode.OFFLINE,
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

    fun reprobeRoute() {
        viewModelScope.launch {
            val mode = api.reselectRoute()
            _uiState.update {
                it.copy(
                    routeMode = mode,
                    toastMessage = if (mode == KbRouteMode.LAN_DIRECT) "已切换至内网直连" else "当前使用公网隧道（kb.wjlhm.top）",
                )
            }
            refreshAll()
        }
    }

    fun saveCustomLanUrl(raw: String) {
        viewModelScope.launch {
            prefs.setCustomLanUrl(raw)
            val mode = api.reselectRoute()
            _uiState.update {
                it.copy(
                    customLanUrl = prefs.getCustomLanUrl(),
                    routeMode = mode,
                    toastMessage = if (raw.isBlank()) "已恢复自动探测内网" else "已保存局域网地址并重测线路",
                )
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
                beforeText = rel.sourceEvidence.take(2).joinToString("\n\n") { "【${it.title}】${it.text}" }.ifBlank { "关联卡片原文片段" },
                afterText = rel.targetEvidence.take(2).joinToString("\n\n") { "【${it.title}】${it.text}" }.ifBlank { "来源文档原文片段" },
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
        var nextList: List<KbConversation>? = null
        var nextActiveId: String? = null
        _uiState.update { state ->
            val synced = syncCurrentDraftInState(state)
            nextList = synced
            nextActiveId = state.activeConversation?.id
            state.copy(
                mainTab = tab,
                subView = null,
                conversations = synced,
            )
        }
        persistConversationsAsync(nextActiveId, nextList ?: return)
    }

    fun openSubView(view: KbSubView?) {
        val state = _uiState.value
        val synced = syncCurrentDraftInState(state)
        _uiState.update { it.copy(subView = view, conversations = synced) }
        persistConversationsAsync(state.activeConversation?.id, synced)
    }

    fun enterVaultFolder(categoryId: String?) {
        _uiState.update {
            it.copy(
                vaultSelectedCategoryId = categoryId,
                vaultNoteFilter = "",
            )
        }
    }

    fun updateVaultFolderFilter(text: String) {
        _uiState.update { it.copy(vaultFolderFilter = text) }
    }

    fun updateVaultNoteFilter(text: String) {
        _uiState.update { it.copy(vaultNoteFilter = text) }
    }

    fun setHistoryDrawerVisible(visible: Boolean) {
        val synced = syncCurrentDraftInState(_uiState.value)
        _uiState.update { it.copy(showHistoryDrawer = visible, conversations = synced) }
        if (visible) {
            persistConversationsAsync(_uiState.value.activeConversation?.id, synced)
        }
    }

    fun openCategoryPicker(target: KbCategoryPickerTarget?) {
        _uiState.update { it.copy(categoryPickerTarget = target) }
    }

    fun updateComposerInput(text: String) {
        _uiState.update { state ->
            val synced = syncCurrentDraftInState(state, draftOverride = text)
            state.copy(composerInput = text, conversations = synced)
        }
    }

    fun createNewConversation(forceIfEmpty: Boolean = false) {
        val state = _uiState.value
        val transition = KbSessionReducer.createNewSession(
            conversations = state.conversations,
            activeConversationId = state.activeConversation?.id,
            mode = state.qaSubMode,
            scopeCategoryId = state.qaScopeCategoryId,
            currentInput = state.composerInput,
            forceIfEmpty = forceIfEmpty,
            nowEpochMs = System.currentTimeMillis(),
            newId = ::newConversationId,
        ) ?: return
        _uiState.update {
            it.copy(
                conversations = transition.conversations,
                activeConversationId = transition.activeConversation.id,
                qaSubMode = transition.activeConversation.mode,
                composerInput = "",
                submittedSearchQuery = "",
                searchResults = null,
                searchLoading = false,
                showHistoryDrawer = false,
            )
        }
        persistConversationsAsync(transition.activeConversation.id, transition.conversations)
    }

    fun selectQaMode(mode: KbQaSubMode) {
        val state = _uiState.value
        val transition = KbSessionReducer.switchMode(
            conversations = state.conversations,
            activeConversationId = state.activeConversation?.id,
            targetMode = mode,
            scopeCategoryId = state.qaScopeCategoryId,
            currentInput = state.composerInput,
            nowEpochMs = System.currentTimeMillis(),
            newId = ::newConversationId,
        )
        _uiState.update {
            it.copy(
                conversations = transition.conversations,
                activeConversationId = transition.activeConversation.id,
                qaSubMode = transition.activeConversation.mode,
                composerInput = "",
                submittedSearchQuery = "",
                searchResults = null,
                searchLoading = false,
            )
        }
        persistConversationsAsync(transition.activeConversation.id, transition.conversations)
    }

    fun openConversation(conv: KbConversation) {
        val state = _uiState.value
        val transition = KbSessionReducer.openSession(
            conversations = state.conversations,
            activeConversationId = state.activeConversation?.id,
            targetConv = conv,
            scopeCategoryId = state.qaScopeCategoryId,
            currentInput = state.composerInput,
            nowEpochMs = System.currentTimeMillis(),
        )
        val target = transition.activeConversation
        _uiState.update {
            it.copy(
                conversations = transition.conversations,
                activeConversationId = target.id,
                qaSubMode = target.mode,
                qaScopeCategoryId = target.scopeCategoryId,
                composerInput = target.draftInput,
                submittedSearchQuery = if (target.mode == KbQaSubMode.SEARCH) target.searchQuery else "",
                searchResults = if (target.mode == KbQaSubMode.SEARCH) target.searchResults else null,
                searchLoading = false,
                showHistoryDrawer = false,
            )
        }
        persistConversationsAsync(target.id, transition.conversations)
        if (target.mode == KbQaSubMode.SEARCH && target.searchQuery.isNotBlank() && target.searchResults == null) {
            fetchSearchResultForConversation(target.id, target.searchQuery, target.scopeCategoryId, restoreQueryOnError = false)
        }
    }

    fun openBackendAnswer(answer: KbAnswer) {
        val state = _uiState.value
        val synced = syncCurrentDraftInState(state)
        val existing = synced.firstOrNull { conv ->
            conv.turns.any { it.backendAnswerId.isNotBlank() && it.backendAnswerId == answer.id }
        }
        if (existing != null) {
            openConversation(existing)
            return
        }
        val now = System.currentTimeMillis()
        val imported = KbConversation(
            id = "cloud-${answer.id.ifBlank { UUID.randomUUID().toString().take(8) }}",
            title = answer.question.ifBlank { "历史问答" },
            scopeCategoryId = null,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            turns = listOf(
                KbChatTurn(
                    id = "turn-${answer.id.ifBlank { now.toString() }}",
                    question = answer.question,
                    content = answer.content,
                    evidence = answer.evidence,
                    answerState = answer.answerState,
                    backendAnswerId = answer.id,
                    createdAtEpochMs = now,
                ),
            ),
        )
        val nextList = listOf(imported) + synced
        _uiState.update {
            it.copy(
                conversations = nextList,
                activeConversationId = imported.id,
                qaSubMode = KbQaSubMode.ASK,
                composerInput = "",
                showHistoryDrawer = false,
            )
        }
        persistConversationsAsync(imported.id, nextList)
    }

    fun deleteConversation(convId: String) {
        val state = _uiState.value
        val transition = KbSessionReducer.deleteSession(
            conversations = state.conversations,
            activeConversationId = state.activeConversationId,
            activeMode = state.qaSubMode,
            scopeCategoryId = state.qaScopeCategoryId,
            convId = convId,
            nowEpochMs = System.currentTimeMillis(),
            newId = ::newConversationId,
        )
        val nextActive = transition.activeConversation
        _uiState.update {
            it.copy(
                conversations = transition.conversations,
                activeConversationId = nextActive.id,
                qaSubMode = nextActive.mode,
                qaScopeCategoryId = nextActive.scopeCategoryId,
                composerInput = nextActive.draftInput,
                submittedSearchQuery = if (nextActive.mode == KbQaSubMode.SEARCH) nextActive.searchQuery else "",
                searchResults = if (nextActive.mode == KbQaSubMode.SEARCH) nextActive.searchResults else null,
            )
        }
        persistConversationsAsync(nextActive.id, transition.conversations)
    }

    fun setQaScope(categoryId: String?) {
        _uiState.update { state ->
            val activeId = state.activeConversation?.id
            val nextConvs = state.conversations.map { conv ->
                if (conv.id == activeId && conv.turns.isEmpty() && conv.searchQuery.isBlank()) {
                    conv.copy(scopeCategoryId = categoryId)
                } else {
                    conv
                }
            }
            state.copy(qaScopeCategoryId = categoryId, conversations = nextConvs)
        }
        persistConversationsAsync()
    }

    fun submitComposerAction() {
        val state = _uiState.value
        val query = state.composerInput.trim()
        if (query.isEmpty()) return
        if (state.qaSubMode == KbQaSubMode.SEARCH) {
            runKeywordSearch(query)
        } else {
            submitAsk(query)
        }
    }

    private fun runKeywordSearch(query: String) {
        val state = _uiState.value
        val now = System.currentTimeMillis()
        val transition = KbSessionReducer.prepareSearchSession(
            conversations = state.conversations,
            activeConversationId = state.activeConversation?.id,
            scopeCategoryId = state.qaScopeCategoryId,
            query = query,
            nowEpochMs = now,
            newId = ::newConversationId,
        )
        val targetConv = transition.activeConversation
        _uiState.update {
            it.copy(
                conversations = transition.conversations,
                activeConversationId = targetConv.id,
                qaSubMode = KbQaSubMode.SEARCH,
                composerInput = "",
                submittedSearchQuery = query,
                searchLoading = true,
            )
        }
        fetchSearchResultForConversation(targetConv.id, query, state.qaScopeCategoryId, restoreQueryOnError = true)
    }

    private fun fetchSearchResultForConversation(
        targetId: String,
        query: String,
        scopeCategoryId: String?,
        restoreQueryOnError: Boolean,
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(searchLoading = true) }
            try {
                val res = api.globalSearch(query)
                val now = System.currentTimeMillis()
                var persistedList: List<KbConversation> = emptyList()
                _uiState.update { current ->
                    val nextList = KbSessionReducer.applySearchResult(
                        conversations = current.conversations,
                        targetId = targetId,
                        query = query,
                        scopeCategoryId = scopeCategoryId,
                        result = res,
                        nowEpochMs = now,
                    )
                    persistedList = nextList
                    current.copy(
                        searchLoading = false,
                        searchResults = res,
                        conversations = nextList,
                    )
                }
                persistConversationsAsync(targetId, persistedList)
            } catch (e: Exception) {
                _uiState.update { current ->
                    val restoredConvs = if (restoreQueryOnError && current.composerInput.isBlank()) {
                        current.conversations.map { c ->
                            if (c.id == targetId) c.copy(draftInput = query) else c
                        }
                    } else {
                        current.conversations
                    }
                    current.copy(
                        searchLoading = false,
                        composerInput = if (restoreQueryOnError && current.composerInput.isBlank()) query else current.composerInput,
                        conversations = restoredConvs,
                    )
                }
                showToast(e.message ?: "检索失败")
            }
        }
    }

    private fun submitAsk(query: String) {
        val state = _uiState.value
        if (state.asking) return
        val activeConv = state.activeConversation ?: KbConversation(
            id = newConversationId(),
            title = query.take(40),
            scopeCategoryId = state.qaScopeCategoryId,
            createdAtEpochMs = System.currentTimeMillis(),
            updatedAtEpochMs = System.currentTimeMillis(),
        )
        viewModelScope.launch {
            _uiState.update { current ->
                val baseList = if (current.conversations.any { it.id == activeConv.id }) {
                    current.conversations
                } else {
                    listOf(activeConv) + current.conversations
                }
                val clearedConvs = baseList.map { c ->
                    if (c.id == activeConv.id) c.copy(draftInput = "") else c
                }
                current.copy(
                    conversations = clearedConvs,
                    activeConversationId = activeConv.id,
                    composerInput = "",
                    pendingAskQuery = query,
                    asking = true,
                    askProgress = "正在检索有效原文与 Wiki…",
                )
            }
            try {
                val answer = api.askStream(query, state.qaScopeCategoryId) { progress ->
                    _uiState.update { it.copy(askProgress = progress) }
                }
                val now = System.currentTimeMillis()
                val newTurn = KbChatTurn(
                    id = "turn-${answer.id.ifBlank { now.toString() }}",
                    question = query,
                    content = answer.content,
                    evidence = answer.evidence,
                    answerState = answer.answerState,
                    backendAnswerId = answer.id,
                    createdAtEpochMs = now,
                )
                var persistedList: List<KbConversation> = emptyList()
                _uiState.update { current ->
                    val nextList = current.conversations.map { conv ->
                        if (conv.id != activeConv.id) {
                            conv
                        } else {
                            conv.copy(
                                title = if (conv.turns.isEmpty()) query.take(40) else conv.title,
                                scopeCategoryId = current.qaScopeCategoryId,
                                draftInput = "",
                                updatedAtEpochMs = now,
                                turns = conv.turns + newTurn,
                            )
                        }
                    }.sortedByDescending { it.updatedAtEpochMs }
                    persistedList = nextList
                    current.copy(
                        asking = false,
                        pendingAskQuery = null,
                        askProgress = "",
                        conversations = nextList,
                        activeConversationId = activeConv.id,
                    )
                }
                persistConversationsAsync(activeConv.id, persistedList)
            } catch (e: Exception) {
                _uiState.update { current ->
                    // Restore failed query back into composer so user doesn't have to retype
                    val restoredConvs = current.conversations.map { c ->
                        if (c.id == activeConv.id && current.composerInput.isBlank()) {
                            c.copy(draftInput = query)
                        } else {
                            c
                        }
                    }
                    current.copy(
                        asking = false,
                        pendingAskQuery = null,
                        askProgress = "",
                        composerInput = current.composerInput.ifBlank { query },
                        conversations = restoredConvs,
                    )
                }
                showToast(e.message ?: "提问失败")
            }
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

    fun openWikiById(id: String) {
        val target = _uiState.value.wikis.firstOrNull { it.id == id }
        if (target != null) {
            openWiki(target)
        } else {
            openWiki(KbWiki(id = id, title = "正在打开…"))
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

    fun showEvidence(evidence: KbEvidence?) {
        _uiState.update { it.copy(activeEvidence = evidence) }
    }

    fun checkClipboardWithPrecheck(
        timestamp: Long,
        shouldReadAccordingToMetadata: Boolean,
        readClipboardText: () -> CharSequence?,
    ) {
        val current = _uiState.value
        if (!current.serviceOnline || current.captureDialog != null) return
        viewModelScope.launch {
            if (timestamp > 0L && prefs.getLastObservedClipTimestamp() == timestamp) {
                return@launch
            }
            if (timestamp > 0L) {
                prefs.markClipTimestampChecked(timestamp)
            }
            if (!shouldReadAccordingToMetadata) return@launch
            val url = ClipboardUrlExtractor.extractFirstHttpUrl(readClipboardText()) ?: return@launch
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
        if (state.categoryPickerTarget != null) {
            openCategoryPicker(null)
            return true
        }
        if (state.showHistoryDrawer) {
            setHistoryDrawerVisible(false)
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
            null -> {
                if (state.mainTab == KbMainTab.VAULT && state.vaultSelectedCategoryId != null) {
                    enterVaultFolder(null)
                    true
                } else {
                    false
                }
            }
        }
    }
}

internal object KbSessionReducer {
    data class SessionTransition(
        val conversations: List<KbConversation>,
        val activeConversation: KbConversation,
    )

    fun defaultTitle(mode: KbQaSubMode): String =
        if (mode == KbQaSubMode.SEARCH) "新检索" else "新对话"

    fun syncDraft(
        conversations: List<KbConversation>,
        activeConversationId: String?,
        qaScopeCategoryId: String?,
        draftInput: String,
        nowEpochMs: Long,
    ): List<KbConversation> {
        val activeId = activeConversationId ?: conversations.firstOrNull()?.id ?: return conversations
        val trimmed = draftInput.trim()
        return conversations.map { conv ->
            if (conv.id != activeId) {
                conv
            } else {
                val hasCommittedHistory = conv.turns.isNotEmpty() || conv.searchQuery.isNotBlank()
                val nextTitle = if (!hasCommittedHistory) {
                    if (trimmed.isNotEmpty()) trimmed.take(40) else defaultTitle(conv.mode)
                } else {
                    conv.title
                }
                val nextUpdated = if (draftInput != conv.draftInput && trimmed.isNotEmpty()) nowEpochMs else conv.updatedAtEpochMs
                conv.copy(
                    draftInput = draftInput,
                    title = nextTitle,
                    scopeCategoryId = qaScopeCategoryId,
                    updatedAtEpochMs = nextUpdated,
                )
            }
        }
    }

    fun createNewSession(
        conversations: List<KbConversation>,
        activeConversationId: String?,
        mode: KbQaSubMode,
        scopeCategoryId: String?,
        currentInput: String,
        forceIfEmpty: Boolean,
        nowEpochMs: Long,
        newId: () -> String,
    ): SessionTransition? {
        val synced = syncDraft(conversations, activeConversationId, scopeCategoryId, currentInput, nowEpochMs)
        val cur = synced.firstOrNull { it.id == activeConversationId } ?: synced.firstOrNull()
        if (cur != null && cur.mode == mode && cur.isBlankSession && currentInput.isBlank() && !forceIfEmpty) {
            return null
        }
        val fresh = KbConversation(
            id = newId(),
            title = defaultTitle(mode),
            mode = mode,
            scopeCategoryId = scopeCategoryId,
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
        )
        val cleaned = synced.filter { !it.isBlankSession }
        return SessionTransition(
            conversations = listOf(fresh) + cleaned,
            activeConversation = fresh,
        )
    }

    fun switchMode(
        conversations: List<KbConversation>,
        activeConversationId: String?,
        targetMode: KbQaSubMode,
        scopeCategoryId: String?,
        currentInput: String,
        nowEpochMs: Long,
        newId: () -> String,
    ): SessionTransition {
        val synced = syncDraft(conversations, activeConversationId, scopeCategoryId, currentInput, nowEpochMs)
        val cur = synced.firstOrNull { it.id == activeConversationId } ?: synced.firstOrNull()
        if (cur != null && cur.mode == targetMode && cur.isBlankSession) {
            val cleaned = synced.filter { it.id == cur.id || !it.isBlankSession }
            return SessionTransition(conversations = cleaned, activeConversation = cur)
        }
        val fresh = KbConversation(
            id = newId(),
            title = defaultTitle(targetMode),
            mode = targetMode,
            scopeCategoryId = scopeCategoryId,
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
        )
        val cleaned = synced.filter { !it.isBlankSession }
        return SessionTransition(
            conversations = listOf(fresh) + cleaned,
            activeConversation = fresh,
        )
    }

    fun openSession(
        conversations: List<KbConversation>,
        activeConversationId: String?,
        targetConv: KbConversation,
        scopeCategoryId: String?,
        currentInput: String,
        nowEpochMs: Long,
    ): SessionTransition {
        val synced = syncDraft(conversations, activeConversationId, scopeCategoryId, currentInput, nowEpochMs)
        val target = synced.firstOrNull { it.id == targetConv.id } ?: targetConv
        val cleaned = synced.filter { it.id == target.id || !it.isBlankSession }
        return SessionTransition(
            conversations = if (cleaned.any { it.id == target.id }) cleaned else listOf(target) + cleaned,
            activeConversation = target,
        )
    }

    fun prepareSearchSession(
        conversations: List<KbConversation>,
        activeConversationId: String?,
        scopeCategoryId: String?,
        query: String,
        nowEpochMs: Long,
        newId: () -> String,
    ): SessionTransition {
        val cur = conversations.firstOrNull { it.id == activeConversationId } ?: conversations.firstOrNull()
        val reuseCurrent = cur != null && cur.mode == KbQaSubMode.SEARCH &&
            (cur.searchQuery.isBlank() || cur.searchQuery == query)
        if (reuseCurrent) {
            val cleared = conversations.map { c ->
                if (c.id == cur.id) c.copy(draftInput = "", title = query.take(40)) else c
            }
            val updated = cleared.first { it.id == cur.id }
            return SessionTransition(conversations = cleared, activeConversation = updated)
        }
        val clearedPrevious = if (cur != null && cur.draftInput.isNotBlank()) {
            conversations.map { c -> if (c.id == cur.id) c.copy(draftInput = "") else c }
        } else {
            conversations
        }
        val fresh = KbConversation(
            id = newId(),
            title = query.take(40),
            mode = KbQaSubMode.SEARCH,
            scopeCategoryId = scopeCategoryId,
            draftInput = "",
            createdAtEpochMs = nowEpochMs,
            updatedAtEpochMs = nowEpochMs,
        )
        val cleaned = clearedPrevious.filter { !it.isBlankSession }
        return SessionTransition(
            conversations = listOf(fresh) + cleaned,
            activeConversation = fresh,
        )
    }

    fun deleteSession(
        conversations: List<KbConversation>,
        activeConversationId: String?,
        activeMode: KbQaSubMode,
        scopeCategoryId: String?,
        convId: String,
        nowEpochMs: Long,
        newId: () -> String,
    ): SessionTransition {
        val remaining = conversations.filterNot { it.id == convId }
        val sameModeRemaining = remaining.filter { it.mode == activeMode }
        return if (sameModeRemaining.isEmpty()) {
            val fresh = KbConversation(
                id = newId(),
                title = defaultTitle(activeMode),
                mode = activeMode,
                scopeCategoryId = scopeCategoryId,
                createdAtEpochMs = nowEpochMs,
                updatedAtEpochMs = nowEpochMs,
            )
            SessionTransition(conversations = listOf(fresh) + remaining, activeConversation = fresh)
        } else {
            val nextActive = if (activeConversationId == convId) {
                sameModeRemaining.first()
            } else {
                sameModeRemaining.firstOrNull { it.id == activeConversationId } ?: sameModeRemaining.first()
            }
            SessionTransition(conversations = remaining, activeConversation = nextActive)
        }
    }

    fun applySearchResult(
        conversations: List<KbConversation>,
        targetId: String,
        query: String,
        scopeCategoryId: String?,
        result: KbGlobalSearchResult,
        nowEpochMs: Long,
    ): List<KbConversation> {
        val summary = "命中笔记 ${result.notes.size} 篇 · 原文片段 ${result.chunks.size} 条 · 资料 ${result.files.size} 份"
        val turn = KbChatTurn(
            id = "search-$targetId-$nowEpochMs",
            question = query,
            content = summary,
            createdAtEpochMs = nowEpochMs,
        )
        return conversations.map { conv ->
            if (conv.id != targetId) {
                conv
            } else {
                conv.copy(
                    title = query.take(40),
                    mode = KbQaSubMode.SEARCH,
                    scopeCategoryId = scopeCategoryId,
                    draftInput = "",
                    updatedAtEpochMs = nowEpochMs,
                    searchQuery = query,
                    searchResults = result,
                    turns = listOf(turn),
                )
            }
        }.sortedByDescending { it.updatedAtEpochMs }
    }
}
