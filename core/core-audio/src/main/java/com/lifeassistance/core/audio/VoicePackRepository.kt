package com.lifeassistance.core.audio

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

private val Context.voiceDataStore: DataStore<Preferences> by preferencesDataStore(name = "voice_pack_prefs")

@Serializable
data class VoicePack(
    val id: String,
    val name: String,
    val styleTag: String,
    val description: String,
    val sampleUrl: String? = null,
    val downloadUrl: String? = null,
    val sizeMb: Float = 0f,
    val isBuiltIn: Boolean = false,
    val isDownloaded: Boolean = false,
)

@Serializable
data class VoiceManifest(
    val version: Int = 1,
    val packs: List<VoicePack> = emptyList(),
)

/**
 * Shared system-level natural voice pack repository (used by System Settings Voice Hub
 * and all pluggable tools).
 */
@Singleton
class VoicePackRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keySelectedVoiceId = stringPreferencesKey("selected_voice_pack_id")
    private val keyManifestUrl = stringPreferencesKey("voice_manifest_url")

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient()

    private val defaultPacks = listOf(
        VoicePack(
            id = "builtin_coach",
            name = "默认离线私教",
            styleTag = "内置离线",
            description = "清晰沉稳、零延迟离线节拍语音，开箱即用",
            isBuiltIn = true,
            isDownloaded = true,
        ),
        VoicePack(
            id = "yujie_v1",
            name = "御姐风",
            styleTag = "在线推荐",
            description = "低沉磁性、节奏笃定，自带掌控感引导",
            sizeMb = 6.8f,
        ),
        VoicePack(
            id = "chunyu_v1",
            name = "纯欲风",
            styleTag = "在线热门",
            description = "温柔轻语、贴耳呼吸节奏，放松感拉满",
            sizeMb = 7.2f,
        ),
        VoicePack(
            id = "energetic_v1",
            name = "活力私教风",
            styleTag = "在线推荐",
            description = "元气鼓励式口令，适合 30 天挑战与爆发组",
            sizeMb = 6.4f,
        ),
        VoicePack(
            id = "midnight_v1",
            name = "深夜助眠风",
            styleTag = "在线舒缓",
            description = "极轻气声与慢节奏呼吸呼应，适合睡前放松",
            sizeMb = 5.9f,
        ),
    )

    private val _packs = MutableStateFlow(defaultPacks)
    val packs: StateFlow<List<VoicePack>> = _packs.asStateFlow()

    val selectedVoiceId: Flow<String> = context.voiceDataStore.data.map { prefs ->
        prefs[keySelectedVoiceId] ?: "builtin_coach"
    }

    val manifestUrl: Flow<String> = context.voiceDataStore.data.map { prefs ->
        prefs[keyManifestUrl]
            ?: "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/assets-src/voice-packs/manifest.json"
    }

    suspend fun selectVoicePack(packId: String) {
        context.voiceDataStore.edit { it[keySelectedVoiceId] = packId }
    }

    suspend fun refreshManifest(url: String): Result<List<VoicePack>> = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                val manifest = json.decodeFromString<VoiceManifest>(body)
                val merged = (listOf(defaultPacks.first()) + manifest.packs).distinctBy { it.id }
                _packs.value = merged
                merged
            }
        }
    }
}
