package com.lifeassistance.core.security

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.securityDataStore: DataStore<Preferences> by preferencesDataStore(name = "security_prefs")

data class PrivacySettings(
    val lockedToolIds: Set<String> = setOf("pc_trainer"),
    val maskNotificationText: Boolean = true,
    val maskHomeOverview: Boolean = false,
)

@Singleton
class PrivacyPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyLockedTools = stringSetPreferencesKey("locked_tool_ids")
    private val keyMaskNotification = booleanPreferencesKey("mask_notification_text")
    private val keyMaskHomeOverview = booleanPreferencesKey("mask_home_overview")

    val settings: Flow<PrivacySettings> = context.securityDataStore.data.map { prefs ->
        PrivacySettings(
            lockedToolIds = prefs[keyLockedTools] ?: setOf("pc_trainer"),
            maskNotificationText = prefs[keyMaskNotification] ?: true,
            maskHomeOverview = prefs[keyMaskHomeOverview] ?: false,
        )
    }

    suspend fun setToolLocked(toolId: String, locked: Boolean) {
        context.securityDataStore.edit { prefs ->
            val current = (prefs[keyLockedTools] ?: setOf("pc_trainer")).toMutableSet()
            if (locked) current.add(toolId) else current.remove(toolId)
            prefs[keyLockedTools] = current
        }
    }

    suspend fun setMaskNotificationText(enabled: Boolean) {
        context.securityDataStore.edit { it[keyMaskNotification] = enabled }
    }

    suspend fun setMaskHomeOverview(enabled: Boolean) {
        context.securityDataStore.edit { it[keyMaskHomeOverview] = enabled }
    }
}
