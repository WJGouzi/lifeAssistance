package com.lifeassistance.feature.knowledgebase

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class KbOverview(
    val sources: Int = 0,
    @SerialName("active_sources") val activeSources: Int = 0,
    val chunks: Int = 0,
    @SerialName("pending_reviews") val pendingReviews: Int = 0,
    val revision: Int = 0,
    val jobs: List<KbJob> = emptyList(),
)

@Serializable
data class KbCategory(
    val id: String,
    val name: String,
    val description: String = "",
    val color: String = "#10b981",
    val enabled: Boolean = true,
    val rules: String = "",
    val revision: Int = 1,
    val sources: Int = 0,
    val wiki: Int = 0,
) {
    val canUpload: Boolean
        get() = enabled && !(id == "unclassified" && name == "未分类")
}

@Serializable
data class KbCategoryBody(
    val name: String,
    val description: String = "",
    val color: String = "#10b981",
    val enabled: Boolean = true,
    val rules: String = "",
    val directories: List<String> = emptyList(),
    val revision: Int? = null,
)

@Serializable
data class KbEvidence(
    @SerialName("chunk_id") val chunkId: String = "",
    @SerialName("source_id") val sourceId: String = "",
    @SerialName("version_id") val versionId: String = "",
    val title: String = "",
    val version: Int = 1,
    val location: String = "",
    val text: String = "",
)

@Serializable
data class KbWikiRevision(
    val kind: String = "",
    val content: String = "",
    val evidence: List<KbEvidence> = emptyList(),
    val revision: Int? = null,
    val position: Int? = null,
    @SerialName("review_status") val reviewStatus: String? = null,
)

@Serializable
data class KbWiki(
    val id: String,
    val title: String,
    val content: String = "",
    val summary: String = "",
    val status: String = "draft",
    val revision: Int = 1,
    val evidence: List<KbEvidence> = emptyList(),
    val history: List<KbWikiRevision> = emptyList(),
    @SerialName("category_id") val categoryId: String? = null,
    @SerialName("manually_edited") val manuallyEdited: Boolean = false,
    @SerialName("updated_at") val updatedAt: String = "",
    val tags: List<String> = emptyList(),
)

@Serializable
data class KbWikiUpdate(
    val content: String,
    val revision: Int,
    val publish: Boolean = false,
    val title: String? = null,
    val tags: List<String>? = null,
)

@Serializable
data class KbSource(
    val id: String,
    val title: String = "",
    val active: Boolean = true,
    @SerialName("current_version_id") val currentVersionId: String? = null,
    @SerialName("category_id") val categoryId: String = "unclassified",
    @SerialName("category_name") val categoryName: String = "未分类",
)

@Serializable
data class KbGlobalSearchHit(
    val id: String,
    val title: String,
    val detail: String = "",
    val snippet: String = "",
    @SerialName("source_id") val sourceId: String? = null,
    @SerialName("version_id") val versionId: String? = null,
    val unavailable: Boolean = false,
)

@Serializable
data class KbGlobalSearchResult(
    val files: List<KbGlobalSearchHit> = emptyList(),
    val chunks: List<KbGlobalSearchHit> = emptyList(),
    val notes: List<KbGlobalSearchHit> = emptyList(),
    val answers: List<KbGlobalSearchHit> = emptyList(),
)

@Serializable
data class KbAskRequest(
    val query: String,
    val mode: String = "hybrid",
    @SerialName("category_id") val categoryId: String? = null,
)

@Serializable
enum class KbQaSubMode {
    ASK,
    SEARCH,
}

enum class KbRouteMode {
    LAN_DIRECT,
    PUBLIC_TUNNEL,
    OFFLINE,
}

@Serializable
data class KbAnswer(
    val id: String = "",
    val question: String = "",
    val content: String = "",
    val evidence: List<KbEvidence> = emptyList(),
    @SerialName("answer_state") val answerState: String? = null,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class KbChatTurn(
    val id: String,
    val question: String,
    val content: String,
    val evidence: List<KbEvidence> = emptyList(),
    @SerialName("answer_state") val answerState: String? = null,
    @SerialName("backend_answer_id") val backendAnswerId: String = "",
    @SerialName("created_at_epoch_ms") val createdAtEpochMs: Long = 0L,
)

@Serializable
data class KbConversation(
    val id: String,
    val title: String = "新对话",
    val mode: KbQaSubMode = KbQaSubMode.ASK,
    @SerialName("scope_category_id") val scopeCategoryId: String? = null,
    @SerialName("draft_input") val draftInput: String = "",
    @SerialName("created_at_epoch_ms") val createdAtEpochMs: Long = 0L,
    @SerialName("updated_at_epoch_ms") val updatedAtEpochMs: Long = 0L,
    val turns: List<KbChatTurn> = emptyList(),
    @SerialName("search_query") val searchQuery: String = "",
    @SerialName("search_results") val searchResults: KbGlobalSearchResult? = null,
) {
    val isBlankSession: Boolean
        get() = turns.isEmpty() && searchQuery.isBlank() && draftInput.isBlank()
}

@Serializable
data class KbBackupPayload(
    val schemaVersion: Int = 1,
    val customLanUrl: String = "",
    val activeConversationId: String? = null,
    val conversations: List<KbConversation> = emptyList(),
)

@Serializable
data class KbJob(
    val id: String,
    val title: String? = null,
    @SerialName("target_id") val targetId: String? = null,
    @SerialName("source_id") val sourceId: String? = null,
    val kind: String = "",
    val status: String = "",
    val stage: String = "",
    val error: String = "",
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class KbReview(
    val id: String,
    @SerialName("source_ids") val sourceIds: List<String> = emptyList(),
    val kind: String = "",
    val content: String = "",
    val evidence: List<KbEvidence> = emptyList(),
    val status: String = "pending",
    val decision: String = "",
    @SerialName("can_confirm") val canConfirm: Boolean = false,
    val job: KbJob? = null,
)

@Serializable
data class KbRelationList(
    val items: List<KbRelationReview> = emptyList(),
)

@Serializable
data class KbRelationReview(
    @SerialName("card_id") val cardId: String,
    @SerialName("to") val sourceId: String,
    @SerialName("card_title") val cardTitle: String = "",
    @SerialName("source_title") val sourceTitle: String = "",
    @SerialName("card_version_id") val cardVersionId: String = "",
    @SerialName("source_version_id") val sourceVersionId: String = "",
    @SerialName("review_status") val reviewStatus: String = "pending",
    @SerialName("source_evidence") val sourceEvidence: List<KbEvidence> = emptyList(),
    @SerialName("target_evidence") val targetEvidence: List<KbEvidence> = emptyList(),
)

@Serializable
data class KbWikiFileImport(
    @SerialName("wiki_id") val wikiId: String,
    val title: String = "",
    val path: String = "",
    @SerialName("disk_sha256") val diskSha256: String = "",
    val revision: Int = 1,
    val status: String = "pending",
    val content: String = "",
)

@Serializable
data class KbFeedback(
    val id: String,
    @SerialName("answer_id") val answerId: String = "",
    val kind: String = "",
    val comment: String = "",
    val status: String = "open",
    val question: String? = null,
)

@Serializable
data class KbUploadReceipt(
    @SerialName("source_id") val sourceId: String,
    @SerialName("version_id") val versionId: String,
    @SerialName("job_id") val jobId: String,
    @SerialName("category_id") val categoryId: String,
)

sealed class KbInboxItem {
    abstract val key: String
    abstract val label: String
    abstract val title: String
    abstract val detail: String
    abstract val beforeText: String
    abstract val afterText: String
    abstract val isPending: Boolean
    abstract val statusText: String

    data class WikiSuggestion(
        override val key: String,
        val wiki: KbWiki,
        val position: Int,
        val suggestion: KbWikiRevision,
        override val label: String = "Wiki 更新建议",
        override val title: String = wiki.title,
        override val detail: String = "AI 归档生成了新的主题更新建议，请核对后应用或忽略。",
        override val beforeText: String = wiki.content,
        override val afterText: String = suggestion.content,
        override val isPending: Boolean,
        override val statusText: String,
    ) : KbInboxItem()

    data class Comparison(
        override val key: String,
        val review: KbReview,
        override val label: String,
        override val title: String,
        override val detail: String,
        override val beforeText: String,
        override val afterText: String,
        override val isPending: Boolean,
        override val statusText: String,
    ) : KbInboxItem()

    data class Relation(
        override val key: String,
        val relation: KbRelationReview,
        override val label: String = "章节关系",
        override val title: String = "${relation.cardTitle} ↔ ${relation.sourceTitle}",
        override val detail: String = "AI 发现两份资料存在主题关联，请核对原文片段后确认或驳回。",
        override val beforeText: String,
        override val afterText: String,
        override val isPending: Boolean,
        override val statusText: String,
    ) : KbInboxItem()

    data class NasFileEdit(
        override val key: String,
        val fileImport: KbWikiFileImport,
        val wiki: KbWiki?,
        override val label: String = "NAS Wiki 修改",
        override val title: String = fileImport.title,
        override val detail: String = "检测到 NAS 文件 ${fileImport.path} 存在人工修改，请确认是否导入。",
        override val beforeText: String = wiki?.content ?: "（暂无当前 Wiki 正文）",
        override val afterText: String = fileImport.content,
        override val isPending: Boolean,
        override val statusText: String,
    ) : KbInboxItem()
}

internal object ClipboardUrlExtractor {
    private val urlRegex = Regex("""https?://[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+""", RegexOption.IGNORE_CASE)

    fun extractFirstHttpUrl(text: CharSequence?): String? {
        if (text.isNullOrBlank()) return null
        val match = urlRegex.find(text.toString().trim()) ?: return null
        return match.value.trimEnd('.', ',', ';', '!', '?', ')', ']')
            .takeIf { it.length > 10 }
    }
}
