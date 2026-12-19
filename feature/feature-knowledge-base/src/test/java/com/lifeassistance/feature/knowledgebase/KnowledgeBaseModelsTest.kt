package com.lifeassistance.feature.knowledgebase

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KnowledgeBaseModelsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
    }

    @Test
    fun missingDeviceTokenIsAnAuthErrorBeforeTheNetworkRequest() {
        for (token in listOf("", "  ")) {
            val error = runCatching { mobileAuthorization(token) }.exceptionOrNull()
            assertTrue(error is KbApiException.Unauthorized)
        }
        assertEquals("Bearer test-device-token", mobileAuthorization("test-device-token"))
    }

    @Test
    fun clipboardExtractorExtractsCleanHttpUrls() {
        assertEquals(
            "https://developer.android.com/guide/components/intents-filters",
            ClipboardUrlExtractor.extractFirstHttpUrl(
                "看看这篇文档 https://developer.android.com/guide/components/intents-filters，很有用。",
            ),
        )
        assertEquals(
            "http://127.0.0.1:5174/test",
            ClipboardUrlExtractor.extractFirstHttpUrl("http://127.0.0.1:5174/test!"),
        )
        assertNull(ClipboardUrlExtractor.extractFirstHttpUrl("这是一段普通备忘录文本，没有网址"))
        assertNull(ClipboardUrlExtractor.extractFirstHttpUrl("https://a"))
    }

    @Test
    fun categoryCanUploadRejectsUnclassifiedAndDisabled() {
        assertFalse(KbCategory(id = "unclassified", name = "未分类", enabled = false).canUpload)
        assertFalse(KbCategory(id = "unclassified", name = "未分类", enabled = true).canUpload)
        assertFalse(KbCategory(id = "cat-1", name = "旧分类", enabled = false).canUpload)
        assertTrue(KbCategory(id = "cat-2", name = "技术架构", enabled = true).canUpload)
    }

    @Test
    fun deserializesRealBackendOverviewAndWikiPayloads() {
        val overviewRaw = """
            {"nas":{"root":"/Volumes/wangjun_dataHouse/knowledgeBase","mounted":false},"revision":57,"sources":6,"active_sources":6,"chunks":636,"pending_reviews":3,"jobs":[]}
        """.trimIndent()
        val overview = json.decodeFromString<KbOverview>(overviewRaw)
        assertEquals(6, overview.sources)
        assertEquals(3, overview.pendingReviews)

        val wikiRaw = """
            {
              "id": "wiki-1",
              "title": "NAS 备份策略",
              "content": "内容 [[双链]]",
              "status": "published",
              "revision": 4,
              "category_id": "cat-tech",
              "updated_at": "2026-12-17",
              "tags": ["NAS", "备份"],
              "history": [
                {"kind": "suggestion", "content": "新建议内容", "review_status": null}
              ]
            }
        """.trimIndent()
        val wiki = json.decodeFromString<KbWiki>(wikiRaw)
        assertEquals(4, wiki.revision)
        assertEquals(1, wiki.history.size)
        val compactRaw = """
            {
              "id": "wiki-2",
              "title": "精简列表项",
              "summary": "正文摘要预览",
              "status": "draft",
              "revision": 2,
              "history": [
                {"kind": "suggestion", "position": 3, "content": "建议摘要", "review_status": null}
              ]
            }
        """.trimIndent()
        val compact = json.decodeFromString<KbWiki>(compactRaw)
        assertEquals("", compact.content)
        assertEquals("正文摘要预览", compact.summary)
        assertEquals(3, compact.history[0].position)
    }

    @Test
    fun backupPayloadSerializesConversationsAndDrafts() {
        val payload = KbBackupPayload(
            schemaVersion = 1,
            customLanUrl = "192.168.31.26",
            activeConversationId = "conv-1",
            conversations = listOf(
                KbConversation(
                    id = "conv-1",
                    title = "NAS 备份策略",
                    scopeCategoryId = "cat-tech",
                    draftInput = "待发送追问",
                    createdAtEpochMs = 1_700_000_000_000L,
                    updatedAtEpochMs = 1_700_000_060_000L,
                    turns = listOf(
                        KbChatTurn(
                            id = "turn-1",
                            question = "如何备份？",
                            content = "通过 WebDAV 自动备份 [1]。",
                            evidence = listOf(
                                KbEvidence(title = "备份规范.md", location = "第 1 节", text = "原文片段"),
                            ),
                            answerState = "verified",
                        ),
                    ),
                ),
            ),
        )
        val encoded = kotlinx.serialization.json.Json { encodeDefaults = true }.encodeToString(
            KbBackupPayload.serializer(),
            payload,
        )
        val decoded = json.decodeFromString<KbBackupPayload>(encoded)
        assertEquals("192.168.31.26", decoded.customLanUrl)
        assertEquals(1, decoded.conversations.size)
        assertEquals(KbQaSubMode.ASK, decoded.conversations[0].mode)
        assertEquals("待发送追问", decoded.conversations[0].draftInput)
        assertEquals("如何备份？", decoded.conversations[0].turns[0].question)
    }

    @Test
    fun legacyConversationWithoutModeDefaultsToAskAndSearchSerializes() {
        val legacyJson = """{"id":"conv-legacy","title":"旧问答","draft_input":"未发送"}"""
        val legacy = json.decodeFromString<KbConversation>(legacyJson)
        assertEquals(KbQaSubMode.ASK, legacy.mode)
        assertEquals("", legacy.searchQuery)
        assertEquals(false, legacy.isBlankSession)

        val searchConv = KbConversation(
            id = "conv-search",
            title = "WebDAV",
            mode = KbQaSubMode.SEARCH,
            searchQuery = "WebDAV",
            searchResults = KbGlobalSearchResult(
                notes = listOf(KbGlobalSearchHit(id = "wiki-1", title = "NAS 备份策略")),
            ),
        )
        val encoded = kotlinx.serialization.json.Json { encodeDefaults = true }.encodeToString(
            KbConversation.serializer(),
            searchConv,
        )
        val decoded = json.decodeFromString<KbConversation>(encoded)
        assertEquals(KbQaSubMode.SEARCH, decoded.mode)
        assertEquals("WebDAV", decoded.searchQuery)
        assertEquals(1, decoded.searchResults?.notes?.size)
    }
}
