package com.lifeassistance.feature.knowledgebase

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class KnowledgeBaseSessionReducerTest {
    private var seq = 0
    private fun nextId(): String {
        seq += 1
        return "conv-gen-$seq"
    }

    @Test
    fun switchingBetweenAskAndSearchPreservesDraftsAndCreatesSeparateModeSessions() {
        val askConv = KbConversation(
            id = "conv-ask-1",
            title = "新对话",
            mode = KbQaSubMode.ASK,
            createdAtEpochMs = 100L,
            updatedAtEpochMs = 100L,
        )

        val toSearch = KbSessionReducer.switchMode(
            conversations = listOf(askConv),
            activeConversationId = "conv-ask-1",
            targetMode = KbQaSubMode.SEARCH,
            scopeCategoryId = "cat-tech",
            currentInput = "还没发出的 AI 问题",
            nowEpochMs = 200L,
            newId = ::nextId,
        )

        assertEquals(KbQaSubMode.SEARCH, toSearch.activeConversation.mode)
        assertEquals("新检索", toSearch.activeConversation.title)
        assertEquals(2, toSearch.conversations.size)
        val savedAsk = toSearch.conversations.first { it.id == "conv-ask-1" }
        assertEquals(KbQaSubMode.ASK, savedAsk.mode)
        assertEquals("还没发出的 AI 问题", savedAsk.draftInput)

        val toAskAgain = KbSessionReducer.switchMode(
            conversations = toSearch.conversations,
            activeConversationId = toSearch.activeConversation.id,
            targetMode = KbQaSubMode.ASK,
            scopeCategoryId = "cat-tech",
            currentInput = "WebDAV 草稿",
            nowEpochMs = 300L,
            newId = ::nextId,
        )

        assertEquals(KbQaSubMode.ASK, toAskAgain.activeConversation.mode)
        val savedSearch = toAskAgain.conversations.first { it.id == toSearch.activeConversation.id }
        assertEquals(KbQaSubMode.SEARCH, savedSearch.mode)
        assertEquals("WebDAV 草稿", savedSearch.draftInput)
    }

    @Test
    fun keywordSearchPersistsModeQueryResultsAndReopensInSearchMode() {
        val blankSearch = KbConversation(
            id = "conv-search-1",
            title = "新检索",
            mode = KbQaSubMode.SEARCH,
            createdAtEpochMs = 100L,
            updatedAtEpochMs = 100L,
        )
        val askConv = KbConversation(
            id = "conv-ask-1",
            title = "备份策略",
            mode = KbQaSubMode.ASK,
            turns = listOf(
                KbChatTurn(id = "t1", question = "怎么备份", content = "使用 WebDAV"),
            ),
            createdAtEpochMs = 50L,
            updatedAtEpochMs = 50L,
        )

        val prepared = KbSessionReducer.prepareSearchSession(
            conversations = listOf(blankSearch, askConv),
            activeConversationId = "conv-search-1",
            scopeCategoryId = null,
            query = "WebDAV",
            nowEpochMs = 200L,
            newId = ::nextId,
        )
        assertEquals("conv-search-1", prepared.activeConversation.id)

        val fakeResult = KbGlobalSearchResult(
            notes = listOf(KbGlobalSearchHit(id = "w1", title = "NAS 备份策略")),
        )
        val updated = KbSessionReducer.applySearchResult(
            conversations = prepared.conversations,
            targetId = "conv-search-1",
            query = "WebDAV",
            scopeCategoryId = null,
            result = fakeResult,
            nowEpochMs = 250L,
        )

        // Running a second distinct search creates a separate search history item without overwriting the first
        val secondPrepared = KbSessionReducer.prepareSearchSession(
            conversations = KbSessionReducer.syncDraft(updated, "conv-search-1", null, "Qdrant", 280L),
            activeConversationId = "conv-search-1",
            scopeCategoryId = null,
            query = "Qdrant",
            nowEpochMs = 300L,
            newId = ::nextId,
        )
        val finalList = KbSessionReducer.applySearchResult(
            conversations = secondPrepared.conversations,
            targetId = secondPrepared.activeConversation.id,
            query = "Qdrant",
            scopeCategoryId = null,
            result = KbGlobalSearchResult(),
            nowEpochMs = 350L,
        )

        val firstSearch = finalList.first { it.id == "conv-search-1" }
        assertEquals(KbQaSubMode.SEARCH, firstSearch.mode)
        assertEquals("WebDAV", firstSearch.searchQuery)
        assertEquals("", firstSearch.draftInput)
        assertNotNull(firstSearch.searchResults)
        assertEquals(1, firstSearch.searchResults?.notes?.size)

        // Opening the first search session from history restores SEARCH mode; opening ASK restores ASK mode
        val openedSearch = KbSessionReducer.openSession(
            conversations = finalList,
            activeConversationId = secondPrepared.activeConversation.id,
            targetConv = firstSearch,
            scopeCategoryId = null,
            currentInput = "",
            nowEpochMs = 400L,
        )
        assertEquals(KbQaSubMode.SEARCH, openedSearch.activeConversation.mode)
        assertEquals("WebDAV", openedSearch.activeConversation.searchQuery)

        val openedAsk = KbSessionReducer.openSession(
            conversations = openedSearch.conversations,
            activeConversationId = firstSearch.id,
            targetConv = askConv,
            scopeCategoryId = null,
            currentInput = "",
            nowEpochMs = 450L,
        )
        assertEquals(KbQaSubMode.ASK, openedAsk.activeConversation.mode)
        assertEquals("", openedAsk.activeConversation.searchQuery)
    }

    @Test
    fun createNewInSearchModeNoOpsWhenBlankAndPreservesDraftWhenNonBlank() {
        val blankSearch = KbConversation(
            id = "s1",
            title = "新检索",
            mode = KbQaSubMode.SEARCH,
            createdAtEpochMs = 100L,
            updatedAtEpochMs = 100L,
        )
        val ignored = KbSessionReducer.createNewSession(
            conversations = listOf(blankSearch),
            activeConversationId = "s1",
            mode = KbQaSubMode.SEARCH,
            scopeCategoryId = null,
            currentInput = "",
            forceIfEmpty = false,
            nowEpochMs = 200L,
            newId = ::nextId,
        )
        assertNull(ignored)

        val created = KbSessionReducer.createNewSession(
            conversations = listOf(blankSearch),
            activeConversationId = "s1",
            mode = KbQaSubMode.SEARCH,
            scopeCategoryId = null,
            currentInput = "关键词草稿",
            forceIfEmpty = false,
            nowEpochMs = 200L,
            newId = ::nextId,
        )
        assertNotNull(created)
        assertEquals(KbQaSubMode.SEARCH, created?.activeConversation?.mode)
        assertEquals("关键词草稿", created?.conversations?.first { it.id == "s1" }?.draftInput)
    }

    @Test
    fun deletingLastSearchSessionKeepsActiveModeInSearch() {
        val askConv = KbConversation(
            id = "ask-1",
            title = "AI 问题",
            mode = KbQaSubMode.ASK,
            turns = listOf(KbChatTurn(id = "t1", question = "q", content = "a")),
        )
        val searchConv = KbConversation(
            id = "search-1",
            title = "WebDAV",
            mode = KbQaSubMode.SEARCH,
            searchQuery = "WebDAV",
        )
        val res = KbSessionReducer.deleteSession(
            conversations = listOf(searchConv, askConv),
            activeConversationId = "search-1",
            activeMode = KbQaSubMode.SEARCH,
            scopeCategoryId = null,
            convId = "search-1",
            nowEpochMs = 500L,
            newId = ::nextId,
        )
        assertEquals(KbQaSubMode.SEARCH, res.activeConversation.mode)
        assertEquals("新检索", res.activeConversation.title)
        assertEquals(2, res.conversations.size)
    }
}
