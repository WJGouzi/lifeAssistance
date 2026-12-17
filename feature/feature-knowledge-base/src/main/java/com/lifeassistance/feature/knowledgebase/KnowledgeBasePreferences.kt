package com.lifeassistance.feature.knowledgebase

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.knowledgeBaseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "knowledge_base_prefs",
)

data class KnowledgeBaseSummaryCache(
    val online: Boolean = true,
    val lanDirect: Boolean = false,
    val pendingReviews: Int = 0,
    val runningJobs: Int = 0,
    val hasSyncedOnce: Boolean = false,
)

@Singleton
class KnowledgeBasePreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val handledClipboardUrlKey = stringPreferencesKey("handled_clipboard_url")
    private val lastObservedClipTimestampKey = longPreferencesKey("last_observed_clip_timestamp")
    private val cachedOnlineKey = booleanPreferencesKey("cached_online")
    private val cachedLanDirectKey = booleanPreferencesKey("cached_lan_direct")
    private val cachedPendingKey = intPreferencesKey("cached_pending_reviews")
    private val cachedRunningJobsKey = intPreferencesKey("cached_running_jobs")
    private val cachedHasSyncedKey = booleanPreferencesKey("cached_has_synced")
    private val conversationsJsonKey = stringPreferencesKey("conversations_json_v1")
    private val activeConversationIdKey = stringPreferencesKey("active_conversation_id_v1")
    private val customLanUrlKey = stringPreferencesKey("custom_lan_url_v1")

    val summaryCache: Flow<KnowledgeBaseSummaryCache> = context.knowledgeBaseDataStore.data.map { prefs ->
        KnowledgeBaseSummaryCache(
            online = prefs[cachedOnlineKey] ?: true,
            lanDirect = prefs[cachedLanDirectKey] ?: false,
            pendingReviews = prefs[cachedPendingKey] ?: 0,
            runningJobs = prefs[cachedRunningJobsKey] ?: 0,
            hasSyncedOnce = prefs[cachedHasSyncedKey] ?: false,
        )
    }

    suspend fun shouldPromptClipboardUrl(url: String): Boolean {
        val lastHandled = context.knowledgeBaseDataStore.data.first()[handledClipboardUrlKey]
        return lastHandled != url
    }

    suspend fun markClipboardUrlHandled(url: String) {
        context.knowledgeBaseDataStore.edit { prefs ->
            prefs[handledClipboardUrlKey] = url
        }
    }

    suspend fun getLastObservedClipTimestamp(): Long =
        context.knowledgeBaseDataStore.data.first()[lastObservedClipTimestampKey] ?: 0L

    suspend fun markClipTimestampChecked(timestamp: Long) {
        context.knowledgeBaseDataStore.edit { prefs ->
            prefs[lastObservedClipTimestampKey] = timestamp
        }
    }

    suspend fun updateSummary(
        online: Boolean,
        pendingReviews: Int,
        runningJobs: Int,
        lanDirect: Boolean = false,
    ) {
        context.knowledgeBaseDataStore.edit { prefs ->
            prefs[cachedOnlineKey] = online
            prefs[cachedLanDirectKey] = lanDirect
            prefs[cachedPendingKey] = pendingReviews
            prefs[cachedRunningJobsKey] = runningJobs
            prefs[cachedHasSyncedKey] = true
        }
    }

    suspend fun getCustomLanUrl(): String =
        context.knowledgeBaseDataStore.data.first()[customLanUrlKey].orEmpty().trim()

    suspend fun setCustomLanUrl(url: String) {
        context.knowledgeBaseDataStore.edit { prefs ->
            val cleaned = url.trim().trimEnd('/')
            if (cleaned.isEmpty()) prefs.remove(customLanUrlKey)
            else prefs[customLanUrlKey] = cleaned
        }
    }

    suspend fun loadConversations(): Pair<String?, List<KbConversation>> {
        val prefs = context.knowledgeBaseDataStore.data.first()
        val raw = prefs[conversationsJsonKey].orEmpty()
        val activeId = prefs[activeConversationIdKey]
        if (raw.isBlank()) return activeId to emptyList()
        val parsed = runCatching { json.decodeFromString<List<KbConversation>>(raw) }.getOrDefault(emptyList())
        return activeId to parsed
    }

    suspend fun saveConversations(activeId: String?, conversations: List<KbConversation>) {
        val encoded = json.encodeToString(conversations)
        context.knowledgeBaseDataStore.edit { prefs ->
            prefs[conversationsJsonKey] = encoded
            if (activeId.isNullOrBlank()) prefs.remove(activeConversationIdKey)
            else prefs[activeConversationIdKey] = activeId
        }
    }

    suspend fun exportBackupPayload(): KbBackupPayload {
        val prefs = context.knowledgeBaseDataStore.data.first()
        val (activeId, list) = loadConversations()
        return KbBackupPayload(
            schemaVersion = 1,
            customLanUrl = prefs[customLanUrlKey].orEmpty(),
            activeConversationId = activeId,
            conversations = list,
        )
    }

    suspend fun importBackupPayload(payload: KbBackupPayload) {
        val (_, existing) = loadConversations()
        val mergedById = linkedMapOf<String, KbConversation>()
        for (item in payload.conversations) {
            mergedById[item.id] = item
        }
        for (item in existing) {
            val prev = mergedById[item.id]
            if (prev == null || item.updatedAtEpochMs > prev.updatedAtEpochMs) {
                mergedById[item.id] = item
            }
        }
        val sorted = mergedById.values.sortedByDescending { it.updatedAtEpochMs }
        val encoded = json.encodeToString(sorted)
        context.knowledgeBaseDataStore.edit { prefs ->
            prefs[conversationsJsonKey] = encoded
            val targetActive = payload.activeConversationId ?: prefs[activeConversationIdKey]
            if (!targetActive.isNullOrBlank()) prefs[activeConversationIdKey] = targetActive
            if (payload.customLanUrl.isNotBlank() && prefs[customLanUrlKey].isNullOrBlank()) {
                prefs[customLanUrlKey] = payload.customLanUrl.trim().trimEnd('/')
            }
        }
    }
}
