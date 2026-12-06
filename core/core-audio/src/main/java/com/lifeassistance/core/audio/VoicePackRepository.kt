package com.lifeassistance.core.audio

import android.content.Context
import android.net.Uri
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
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
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream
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
    val sizeMb: Float = 0.25f,
    val isBuiltIn: Boolean = false,
    val isDownloaded: Boolean = false,
    val previewLine: String = "吸气准备，用力夹紧上提，三、二、一，彻底放松。",
)

@Serializable
data class VoiceManifest(
    val version: Int = 2,
    val packs: List<VoicePack> = emptyList(),
)

data class ManifestStatus(
    val online: Boolean = true,
    val sourceLabel: String = "GitHub CDN · manifest.json",
    val count: Int = 8,
)

@Singleton
class VoicePackRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keySelectedVoiceId = stringPreferencesKey("selected_voice_pack_id")
    private val keyDownloadedIds = stringSetPreferencesKey("downloaded_voice_pack_ids")

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val cdnBase = "https://cdn.jsdelivr.net/gh/WJGouzi/lifeAssistance@e0940b2/assets-src/voice-packs"

    private val manifestMirrors = listOf(
        "$cdnBase/manifest.json",
        "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/assets-src/voice-packs/manifest.json",
    )

    private val defaultPacks = listOf(
        VoicePack(
            id = "yujie_v1",
            emoji = "💋",
            name = "御姐风",
            title = "御姐风 · 成熟磁性",
            styleTag = "强节奏倒计时 · 真人神经音色",
            description = "内置离线 · 强节奏倒计时 · 真人神经音色",
            sampleUrl = "$cdnBase/packs/yujie_v1/preview.mp3",
            downloadUrl = "$cdnBase/packs/yujie_v1.zip",
            isBuiltIn = true,
            isDownloaded = true,
        ),
        VoicePack(
            id = "chunyu_v1",
            emoji = "🌸",
            name = "纯欲风",
            title = "纯欲风 · 温柔贴耳",
            styleTag = "轻柔呼吸引导 · 真人神经音色",
            description = "轻柔呼吸引导 · 真人神经音色",
            sampleUrl = "$cdnBase/packs/chunyu_v1/preview.mp3",
            downloadUrl = "$cdnBase/packs/chunyu_v1.zip",
        ),
        VoicePack(
            id = "energetic_v1",
            emoji = "🔥",
            name = "活力私教风",
            title = "活力私教风 · 清亮干练",
            styleTag = "高频激励口令 · 真人神经音色",
            description = "高频激励口令 · 真人神经音色",
            sampleUrl = "$cdnBase/packs/energetic_v1/preview.mp3",
            downloadUrl = "$cdnBase/packs/energetic_v1.zip",
        ),
        VoicePack(
            id = "midnight_v1",
            emoji = "🌙",
            name = "深夜助眠风",
            title = "深夜助眠风 · 气声低语",
            styleTag = "舒缓放松节奏 · 真人神经音色",
            description = "舒缓放松节奏 · 真人神经音色",
            sampleUrl = "$cdnBase/packs/midnight_v1/preview.mp3",
            downloadUrl = "$cdnBase/packs/midnight_v1.zip",
        ),
        VoicePack(
            id = "coach_male_v1",
            emoji = "💪",
            name = "硬核男私教",
            title = "硬核男私教 · 力量节奏",
            styleTag = "运动爆发口令 · 真人神经音色",
            description = "运动爆发口令 · 真人神经音色",
            sampleUrl = "$cdnBase/packs/coach_male_v1/preview.mp3",
            downloadUrl = "$cdnBase/packs/coach_male_v1.zip",
        ),
        VoicePack(
            id = "taiwan_soft_v1",
            emoji = "🧋",
            name = "软糯台腔",
            title = "软糯台腔 · 甜美陪伴",
            styleTag = "自然亲切陪伴 · 真人神经音色",
            description = "自然亲切陪伴 · 真人神经音色",
            sampleUrl = "$cdnBase/packs/taiwan_soft_v1/preview.mp3",
            downloadUrl = "$cdnBase/packs/taiwan_soft_v1.zip",
        ),
        VoicePack(
            id = "cantonese_v1",
            emoji = "🌿",
            name = "温柔粤语",
            title = "温柔粤语 · 港风私教",
            styleTag = "地道粤语引导 · 真人神经音色",
            description = "地道粤语引导 · 真人神经音色",
            sampleUrl = "$cdnBase/packs/cantonese_v1/preview.mp3",
            downloadUrl = "$cdnBase/packs/cantonese_v1.zip",
        ),
        VoicePack(
            id = "pro_anchor_v1",
            emoji = "🎙️",
            name = "专业播音",
            title = "专业播音 · 沉稳科学",
            styleTag = "清晰标准节拍 · 真人神经音色",
            description = "清晰标准节拍 · 真人神经音色",
            sampleUrl = "$cdnBase/packs/pro_anchor_v1/preview.mp3",
            downloadUrl = "$cdnBase/packs/pro_anchor_v1.zip",
        ),
    )

    private val _rawPacks = MutableStateFlow(defaultPacks)
    private val _manifestStatus = MutableStateFlow(
        ManifestStatus(online = true, sourceLabel = "GitHub CDN · manifest.json", count = defaultPacks.size)
    )
    val manifestStatus: StateFlow<ManifestStatus> = _manifestStatus.asStateFlow()

    val downloadedIds: Flow<Set<String>> = context.voiceDataStore.data.map { prefs ->
        prefs[keyDownloadedIds] ?: setOf("yujie_v1")
    }

    val packs: Flow<List<VoicePack>> = combine(_rawPacks, downloadedIds) { list, downloaded ->
        list.map { pack ->
            val dir = File(context.filesDir, "voice_packs/${pack.id}")
            val hasFiles = dir.exists() && (dir.listFiles()?.isNotEmpty() == true)
            pack.copy(isDownloaded = pack.isBuiltIn || hasFiles || pack.id in downloaded)
        }
    }

    val selectedVoiceId: Flow<String> = context.voiceDataStore.data.map { prefs ->
        prefs[keySelectedVoiceId] ?: "yujie_v1"
    }

    suspend fun selectVoicePack(packId: String) {
        context.voiceDataStore.edit { prefs ->
            prefs[keySelectedVoiceId] = packId
        }
    }

    suspend fun downloadVoicePack(
        pack: VoicePack,
        onProgress: (Float) -> Unit,
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val url = pack.downloadUrl ?: return@withContext Result.failure(IllegalStateException("无下载地址"))
        val urlsToTry = listOf(
            url,
            url.replace(
                "https://cdn.jsdelivr.net/gh/WJGouzi/lifeAssistance@main/",
                "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/",
            ),
        ).distinct()

        runCatching {
            val destDir = File(context.filesDir, "voice_packs/${pack.id}").apply { mkdirs() }
            val tempZip = File(context.cacheDir, "${pack.id}.zip")
            var ok = false

            for (candidate in urlsToTry) {
                ok = runCatching {
                    httpClient.newCall(Request.Builder().url(candidate).get().build()).execute().use { resp ->
                        if (!resp.isSuccessful) error("HTTP ${resp.code}")
                        val body = resp.body ?: error("Empty body")
                        val total = body.contentLength().coerceAtLeast(1L)
                        var copied = 0L
                        body.byteStream().use { input ->
                            tempZip.outputStream().use { output ->
                                val buf = ByteArray(8192)
                                while (true) {
                                    val read = input.read(buf)
                                    if (read == -1) break
                                    output.write(buf, 0, read)
                                    copied += read
                                    onProgress((copied.toFloat() / total.toFloat()).coerceIn(0.05f, 0.9f))
                                }
                            }
                        }
                    }
                    true
                }.getOrDefault(false)
                if (ok) break
            }

            if (!ok) error("语音包下载失败，请检查网络连接")

            // Unzip real MP3 files into destDir
            ZipInputStream(tempZip.inputStream()).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory && entry.name.endsWith(".mp3")) {
                        val outFile = File(destDir, File(entry.name).name)
                        outFile.outputStream().use { zis.copyTo(it) }
                    }
                    zis.closeEntry()
                }
            }
            tempZip.delete()
            onProgress(1f)

            context.voiceDataStore.edit { prefs ->
                val current = (prefs[keyDownloadedIds] ?: setOf("yujie_v1")).toMutableSet()
                current.add(pack.id)
                prefs[keyDownloadedIds] = current
            }
            Unit
        }
    }

    suspend fun importLocalPackZip(uri: Uri, displayName: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = displayName.removeSuffix(".zip").ifBlank { "自定义语音包" }
            val newId = "local_${System.currentTimeMillis()}"
            val destDir = File(context.filesDir, "voice_packs/$newId").apply { mkdirs() }

            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(stream).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (!entry.isDirectory && (entry.name.endsWith(".mp3") || entry.name.endsWith(".wav") || entry.name.endsWith(".ogg"))) {
                            val outFile = File(destDir, File(entry.name).name)
                            outFile.outputStream().use { zis.copyTo(it) }
                        }
                        zis.closeEntry()
                    }
                }
            }

            val customPack = VoicePack(
                id = newId,
                emoji = "📁",
                name = cleanName,
                title = "$cleanName · 本地导入",
                styleTag = "本地 ZIP 导入",
                description = "已从手机存储导入 · 离线可用",
                isBuiltIn = false,
                isDownloaded = true,
            )
            _rawPacks.value = _rawPacks.value + customPack
            context.voiceDataStore.edit { prefs ->
                prefs[keySelectedVoiceId] = newId
                val current = (prefs[keyDownloadedIds] ?: setOf("yujie_v1")).toMutableSet()
                current.add(newId)
                prefs[keyDownloadedIds] = current
            }
            cleanName
        }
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

            if (fetched != null && fetched.version >= 2 && fetched.packs.size >= defaultPacks.size) {
                val customLocals = _rawPacks.value.filter { it.id.startsWith("local_") }
                _rawPacks.value = fetched.packs + customLocals
                val source = if (url.contains("jsdelivr")) "GitHub CDN · manifest v2" else "GitHub · manifest v2"
                val status = ManifestStatus(online = true, sourceLabel = source, count = fetched.packs.size)
                _manifestStatus.value = status
                return@withContext Result.success(status)
            }
        }

        val fallback = ManifestStatus(
            online = false,
            sourceLabel = "本地内置清单（当前离线）",
            count = _rawPacks.value.size,
        )
        _manifestStatus.value = fallback
        Result.success(fallback)
    }
}
