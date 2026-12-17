package com.lifeassistance.feature.knowledgebase

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.knowledgeBaseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "knowledge_base_prefs",
)

data class KnowledgeBaseSummaryCache(
    val online: Boolean = true,
    val pendingReviews: Int = 0,
    val runningJobs: Int = 0,
    val hasSyncedOnce: Boolean = false,
)

@Singleton
class KnowledgeBasePreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val handledClipboardUrlKey = stringPreferencesKey("handled_clipboard_url")
    private val cachedOnlineKey = booleanPreferencesKey("cached_online")
    private val cachedPendingKey = intPreferencesKey("cached_pending_reviews")
    private val cachedRunningJobsKey = intPreferencesKey("cached_running_jobs")
    private val cachedHasSyncedKey = booleanPreferencesKey("cached_has_synced")

    val summaryCache: Flow<KnowledgeBaseSummaryCache> = context.knowledgeBaseDataStore.data.map { prefs ->
        KnowledgeBaseSummaryCache(
            online = prefs[cachedOnlineKey] ?: true,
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

    suspend fun updateSummary(online: Boolean, pendingReviews: Int, runningJobs: Int) {
        context.knowledgeBaseDataStore.edit { prefs ->
            prefs[cachedOnlineKey] = online
            prefs[cachedPendingKey] = pendingReviews
            prefs[cachedRunningJobsKey] = runningJobs
            prefs[cachedHasSyncedKey] = true
        }
    }
}
