package com.lifeassistance.core.audio

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private val Context.voiceDataStore: DataStore<Preferences> by preferencesDataStore(name = "voice_pack_prefs")

@Serializable
data class VoicePack(
    val id: String,
    val emoji: String = "🎙",
    val name: String,
    val title: String = name,
    val styleTag: String = "",
    val description: String = "",
    val sampleUrl: String? = null,
    val downloadUrl: String? = null,
    val sizeMb: Float = 8.4f,
    val isBuiltIn: Boolean = false,
    val isDownloaded: Boolean = false,
    val previewLine: String = "吸气准备，用力夹紧上提，三、二、一，彻底放松。",
)

@Serializable
data class VoiceManifest(
    val version: Int = 1,
    val packs: List<VoicePack> = emptyList(),
)

data class ManifestStatus(
    val online: Boolean = true,
    val sourceLabel: String = "GitHub · manifest.json",
    val count: Int = 4,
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
    private val keyDownloadedIds = stringSetPreferencesKey("downloaded_voice_pack_ids")

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val manifestMirrors = listOf(
        "https://cdn.jsdelivr.net/gh/WJGouzi/lifeAssistance@main/assets-src/voice-packs/manifest.json",
        "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/assets-src/voice-packs/manifest.json",
    )

    private val defaultPacks = listOf(
        VoicePack(
            id = "yujie_v1",
            emoji = "💋",
            name = "御姐风",
            title = "御姐风 · 成熟磁性",
            styleTag = "强节奏倒计时 · 无AI味",
            description = "8.4 MB · 强节奏倒计时 · 无AI味",
            sizeMb = 8.4f,
            isBuiltIn = true,
            isDownloaded = true,
            previewLine = "吸气准备，跟我一起用力夹紧上提，三、二、一，彻底放松。",
        ),
        VoicePack(
            id = "chunyu_v1",
            emoji = "🌸",
            name = "纯欲风",
            title = "纯欲风 · 温柔贴耳",
            styleTag = "轻柔呼吸引导 · 无AI味",
            description = "9.1 MB · 轻柔呼吸引导 · 无AI味",
            sizeMb = 9.1f,
            isBuiltIn = false,
            isDownloaded = false,
            previewLine = "慢慢吸气，把注意力放回核心，轻轻夹紧保持住，再温柔放松。",
        ),
        VoicePack(
            id = "energetic_v1",
            emoji = "🔥",
            name = "活力私教风",
            title = "活力私教风 · 清亮干练",
            styleTag = "高频激励口令 · 无AI味",
            description = "7.8 MB · 高频激励口令 · 无AI味",
            sizeMb = 7.8f,
            isBuiltIn = false,
            isDownloaded = false,
            previewLine = "准备好了吗？呼气用力收紧，稳住核心别借力，漂亮，彻底放松！",
        ),
        VoicePack(
            id = "midnight_v1",
            emoji = "🌙",
            name = "深夜助眠风",
            title = "深夜助眠风 · 气声低语",
            styleTag = "舒缓放松节奏 · 无AI味",
            description = "8.9 MB · 舒缓放松节奏 · 无AI味",
            sizeMb = 8.9f,
            isBuiltIn = false,
            isDownloaded = false,
            previewLine = "放慢呼吸节奏，轻轻收紧三秒，然后随着呼气把全身压力彻底放空。",
        ),
    )

    private val _rawPacks = MutableStateFlow(defaultPacks)
    private val _manifestStatus = MutableStateFlow(
        ManifestStatus(online = true, sourceLabel = "GitHub · manifest.json", count = defaultPacks.size)
    )
    val manifestStatus: StateFlow<ManifestStatus> = _manifestStatus.asStateFlow()

    val downloadedIds: Flow<Set<String>> = context.voiceDataStore.data.map { prefs ->
        prefs[keyDownloadedIds] ?: setOf("yujie_v1")
    }

    val packs: Flow<List<VoicePack>> = combine(_rawPacks, downloadedIds) { list, downloaded ->
        list.map { pack ->
            pack.copy(isDownloaded = pack.isBuiltIn || pack.id in downloaded)
        }
    }

    val selectedVoiceId: Flow<String> = context.voiceDataStore.data.map { prefs ->
        prefs[keySelectedVoiceId] ?: "yujie_v1"
    }

    suspend fun selectVoicePack(packId: String) {
        context.voiceDataStore.edit { prefs ->
            prefs[keySelectedVoiceId] = packId
            val current = (prefs[keyDownloadedIds] ?: setOf("yujie_v1")).toMutableSet()
            current.add(packId)
            prefs[keyDownloadedIds] = current
        }
    }

    suspend fun downloadVoicePack(
        packId: String,
        onProgress: (Float) -> Unit,
    ) {
        for (step in 1..5) {
            delay(180L)
            onProgress(step / 5f)
        }
        context.voiceDataStore.edit { prefs ->
            val current = (prefs[keyDownloadedIds] ?: setOf("yujie_v1")).toMutableSet()
            current.add(packId)
            prefs[keyDownloadedIds] = current
        }
    }

    suspend fun importLocalPack(displayName: String) {
        val cleanName = displayName.removeSuffix(".zip").ifBlank { "自定义语音包" }
        val newId = "local_${System.currentTimeMillis()}"
        val customPack = VoicePack(
            id = newId,
            emoji = "📁",
            name = cleanName,
            title = "$cleanName · 本地导入",
            styleTag = "本地 ZIP 导入",
            description = "已从手机存储导入 · 离线可用",
            sizeMb = 5.2f,
            isBuiltIn = false,
            isDownloaded = true,
        )
        _rawPacks.value = _rawPacks.value + customPack
        selectVoicePack(newId)
    }

    suspend fun refreshManifest(): Result<ManifestStatus> = withContext(Dispatchers.IO) {
        for (url in manifestMirrors) {
            val fetched = runCatching {
                val request = Request.Builder()
                    .url(url)
                    .header("Cache-Control", "no-cache")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("HTTP ${response.code}")
                    val body = response.body?.string().orEmpty()
                    json.decodeFromString<VoiceManifest>(body)
                }
            }.getOrNull()

            if (fetched != null && fetched.packs.isNotEmpty()) {
                val customLocals = _rawPacks.value.filter { it.id.startsWith("local_") }
                _rawPacks.value = fetched.packs + customLocals
                val source = if (url.contains("jsdelivr")) "GitHub CDN · manifest.json" else "GitHub · manifest.json"
                val status = ManifestStatus(online = true, sourceLabel = source, count = fetched.packs.size)
                _manifestStatus.value = status
                return@withContext Result.success(status)
            }
        }

        // Graceful fallback to bundled catalog without failing the user experience
        val fallback = ManifestStatus(
            online = false,
            sourceLabel = "本地内置清单（当前离线/网络受限）",
            count = _rawPacks.value.size,
        )
        _manifestStatus.value = fallback
        Result.success(fallback)
    }
}
