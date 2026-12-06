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
    val sizeMb: Float = 0.29f,
    val isBuiltIn: Boolean = false,
    val isDownloaded: Boolean = false,
    val previewLine: String = "",
)

@Serializable
data class VoiceManifest(
    val version: Int = 4,
    val packs: List<VoicePack> = emptyList(),
)

data class ManifestStatus(
    val online: Boolean = true,
    val sourceLabel: String = "GitHub · manifest v4",
    val count: Int = 8,
)

@Singleton
class VoicePackRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val keySelectedVoiceId = stringPreferencesKey("selected_voice_pack_id_v4")
    private val keyDownloadedIds = stringSetPreferencesKey("downloaded_voice_pack_ids_v4")

    private val json = Json { ignoreUnknownKeys = true }
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val rawBase = "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/assets-src/voice-packs"
    private val cdnBase = "https://cdn.jsdelivr.net/gh/WJGouzi/lifeAssistance@main/assets-src/voice-packs"

    private val manifestMirrors = listOf(
        "$rawBase/manifest.json",
        "$cdnBase/manifest.json",
    )

    // 100% ALL-FEMALE v4 interactive persona voice packs
    private val defaultPacks = listOf(
        VoicePack(
            id = "yujie_v4",
            emoji = "💋",
            name = "御姐风",
            title = "御姐风 · 成熟磁性",
            styleTag = "酷飒掌控女声 · 角色专属交互",
            description = "289 KB · 酷飒掌控女声 · 角色专属交互",
            sampleUrl = "$rawBase/packs/yujie_v4/preview.mp3",
            downloadUrl = "$rawBase/packs/yujie_v4.zip",
            isBuiltIn = true,
            isDownloaded = true,
        ),
        VoicePack(
            id = "chunyu_v4",
            emoji = "🌸",
            name = "纯欲风",
            title = "纯欲风 · 温柔贴耳",
            styleTag = "轻柔挑逗女声 · 角色专属交互",
            description = "307 KB · 轻柔挑逗女声 · 角色专属交互",
            sampleUrl = "$rawBase/packs/chunyu_v4/preview.mp3",
            downloadUrl = "$rawBase/packs/chunyu_v4.zip",
        ),
        VoicePack(
            id = "energetic_f_v4",
            emoji = "🔥",
            name = "活力女私教",
            title = "活力女私教 · 清亮元气",
            styleTag = "热血元气女声 · 角色专属交互",
            description = "272 KB · 热血元气女声 · 角色专属交互",
            sampleUrl = "$rawBase/packs/energetic_f_v4/preview.mp3",
            downloadUrl = "$rawBase/packs/energetic_f_v4.zip",
        ),
        VoicePack(
            id = "midnight_v4",
            emoji = "🌙",
            name = "深夜助眠风",
            title = "深夜助眠风 · 气声低语",
            styleTag = "舒缓治愈女声 · 角色专属交互",
            description = "411 KB · 舒缓治愈女声 · 角色专属交互",
            sampleUrl = "$rawBase/packs/midnight_v4/preview.mp3",
            downloadUrl = "$rawBase/packs/midnight_v4.zip",
        ),
        VoicePack(
            id = "taiwan_soft_v4",
            emoji = "🧋",
            name = "软糯台腔",
            title = "软糯台腔 · 甜美陪伴",
            styleTag = "甜美夸夸女声 · 角色专属交互",
            description = "299 KB · 甜美夸夸女声 · 角色专属交互",
            sampleUrl = "$rawBase/packs/taiwan_soft_v4/preview.mp3",
            downloadUrl = "$rawBase/packs/taiwan_soft_v4.zip",
        ),
        VoicePack(
            id = "cantonese_v4",
            emoji = "🌿",
            name = "温柔粤语",
            title = "温柔粤语 · 港风私教",
            styleTag = "温柔粤语女声 · 角色专属交互",
            description = "277 KB · 温柔粤语女声 · 角色专属交互",
            sampleUrl = "$rawBase/packs/cantonese_v4/preview.mp3",
            downloadUrl = "$rawBase/packs/cantonese_v4.zip",
        ),
        VoicePack(
            id = "hk_sunny_v4",
            emoji = "✨",
            name = "港风甜系",
            title = "港风甜系 · 轻快陪伴",
            styleTag = "清甜港风女声 · 角色专属交互",
            description = "305 KB · 清甜港风女声 · 角色专属交互",
            sampleUrl = "$rawBase/packs/hk_sunny_v4/preview.mp3",
            downloadUrl = "$rawBase/packs/hk_sunny_v4.zip",
        ),
        VoicePack(
            id = "shaanxi_warm_v4",
            emoji = "🎀",
            name = "邻家学姐",
            title = "邻家学姐 · 亲切自然",
            styleTag = "知心学姐女声 · 角色专属交互",
            description = "312 KB · 知心学姐女声 · 角色专属交互",
            sampleUrl = "$rawBase/packs/shaanxi_warm_v4/preview.mp3",
            downloadUrl = "$rawBase/packs/shaanxi_warm_v4.zip",
        ),
    )

    init {
        // Remove any legacy v1/v2/v3 extracted packs so old male audio can never be played
        val root = File(context.filesDir, "voice_packs")
        root.listFiles()?.forEach { dir ->
            if (!dir.name.endsWith("_v4") && !dir.name.startsWith("local_")) {
                dir.deleteRecursively()
            }
        }
    }

    private val _rawPacks = MutableStateFlow(defaultPacks)
    private val _manifestStatus = MutableStateFlow(
        ManifestStatus(online = true, sourceLabel = "GitHub · manifest v4", count = defaultPacks.size)
    )
    val manifestStatus: StateFlow<ManifestStatus> = _manifestStatus.asStateFlow()

    val downloadedIds: Flow<Set<String>> = context.voiceDataStore.data.map { prefs ->
        prefs[keyDownloadedIds] ?: setOf("yujie_v4")
    }

    val packs: Flow<List<VoicePack>> = combine(_rawPacks, downloadedIds) { list, downloaded ->
        list.map { pack ->
            val dir = File(context.filesDir, "voice_packs/${pack.id}")
            val hasFiles = dir.exists() && (dir.listFiles()?.isNotEmpty() == true)
            pack.copy(isDownloaded = pack.isBuiltIn || hasFiles || pack.id in downloaded)
        }
    }

    val selectedVoiceId: Flow<String> = context.voiceDataStore.data.map { prefs ->
        val id = prefs[keySelectedVoiceId] ?: "yujie_v4"
        if (_rawPacks.value.any { it.id == id }) id else "yujie_v4"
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
            url.replace(rawBase, cdnBase),
            url.replace(cdnBase, rawBase),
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
                val current = (prefs[keyDownloadedIds] ?: setOf("yujie_v4")).toMutableSet()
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
                val current = (prefs[keyDownloadedIds] ?: setOf("yujie_v4")).toMutableSet()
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
                    .url("$url?t=${System.currentTimeMillis()}")
                    .header("Cache-Control", "no-cache")
                    .get()
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) error("HTTP ${response.code}")
                    val body = response.body?.string().orEmpty()
                    json.decodeFromString<VoiceManifest>(body)
                }
            }.getOrNull()

            if (fetched != null && fetched.version >= 4 && fetched.packs.isNotEmpty()) {
                val customLocals = _rawPacks.value.filter { it.id.startsWith("local_") }
                _rawPacks.value = fetched.packs + customLocals
                val source = if (url.contains("jsdelivr")) "GitHub CDN · manifest v4" else "GitHub · manifest v4"
                val status = ManifestStatus(online = true, sourceLabel = source, count = fetched.packs.size)
                _manifestStatus.value = status
                return@withContext Result.success(status)
            }
        }

        val fallback = ManifestStatus(
            online = false,
            sourceLabel = "本地内置女声清单（v4）",
            count = _rawPacks.value.size,
        )
        _manifestStatus.value = fallback
        Result.success(fallback)
    }
}
