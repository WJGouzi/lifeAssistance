package com.lifeassistance.core.backup

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

private val Context.backupDataStore: DataStore<Preferences> by preferencesDataStore(name = "backup_prefs")

/**
 * UGREEN NAS WebDAV configuration.
 * Per PRD V1.0.0: NAS sync UI is hidden by default and only becomes active once [isConfigured] is true.
 */
data class NasConfig(
    val webDavUrl: String = "",
    val username: String = "",
    val password: String = "",
    val verified: Boolean = false,
    val lastSyncEpochMs: Long? = null,
) {
    val isConfigured: Boolean
        get() = verified && webDavUrl.isNotBlank()
}

@Singleton
class NasConfigRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keyUrl = stringPreferencesKey("nas_webdav_url")
    private val keyUser = stringPreferencesKey("nas_username")
    private val keyPass = stringPreferencesKey("nas_password")
    private val keyVerified = booleanPreferencesKey("nas_verified")
    private val keyLastSync = longPreferencesKey("nas_last_sync_ms")

    private val httpClient = OkHttpClient()

    val config: Flow<NasConfig> = context.backupDataStore.data.map { prefs ->
        NasConfig(
            webDavUrl = prefs[keyUrl].orEmpty(),
            username = prefs[keyUser].orEmpty(),
            password = prefs[keyPass].orEmpty(),
            verified = prefs[keyVerified] ?: false,
            lastSyncEpochMs = prefs[keyLastSync],
        )
    }

    suspend fun verifyAndSave(
        webDavUrl: String,
        username: String,
        password: String,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val normalizedUrl = webDavUrl.trim()
        if (!normalizedUrl.startsWith("http://") && !normalizedUrl.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("WebDAV 地址需以 http:// 或 https:// 开头"))
        }

        runCatching {
            val requestBuilder = Request.Builder()
                .url(normalizedUrl)
                .method("OPTIONS", null)
            if (username.isNotBlank()) {
                requestBuilder.header("Authorization", Credentials.basic(username, password))
            }
            httpClient.newCall(requestBuilder.build()).execute().use { response ->
                if (!response.isSuccessful && response.code != 207) {
                    error("WebDAV 连接验证失败 (HTTP ${response.code})")
                }
            }
            context.backupDataStore.edit { prefs ->
                prefs[keyUrl] = normalizedUrl
                prefs[keyUser] = username.trim()
                prefs[keyPass] = password
                prefs[keyVerified] = true
            }
            Unit
        }
    }

    suspend fun clearConfig() {
        context.backupDataStore.edit { it.clear() }
    }
}
