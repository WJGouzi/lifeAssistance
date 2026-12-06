package com.lifeassistance.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 14 persona-specific interactive voice cues for realistic guided coaching.
 */
enum class VoiceCue(val fileName: String) {
    PREVIEW("preview.mp3"),
    SESSION_START("session_start.mp3"),
    COUNTDOWN_3("countdown_3.mp3"),
    COUNTDOWN_2("countdown_2.mp3"),
    COUNTDOWN_1("countdown_1.mp3"),
    CONTRACT("contract.mp3"),
    QUICK_CONTRACT("quick_contract.mp3"),
    RELAX("relax.mp3"),
    HOLD_MID("hold_mid.mp3"),
    ANTI_COMP("anti_comp.mp3"),
    HALFWAY("halfway.mp3"),
    LAST_REP("last_rep.mp3"),
    LONG_HOLD_START("long_hold_start.mp3"),
    REST("rest.mp3"),
    COMPLETE("complete.mp3"),
}

/**
 * Plays real neural human voice MP3 audio files with instant 0ms cut-off when switching previews
 * and generation token guarding against concurrent network race conditions.
 */
@Singleton
class VoicePreviewPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var mediaPlayer: MediaPlayer? = null
    private val playbackToken = AtomicInteger(0)

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    init {
        // Purge any legacy v1/v2 preview caches so old voices can never leak through
        val cacheDir = File(context.cacheDir, "voice_previews")
        cacheDir.listFiles()?.forEach { file ->
            if (!file.name.startsWith("v4_")) file.delete()
        }
    }

    fun playCue(cue: VoiceCue, voicePackId: String = "yujie_v4") {
        val token = playbackToken.incrementAndGet()
        stopInternal()

        val localFile = File(File(context.filesDir, "voice_packs/$voicePackId"), cue.fileName)
        if (localFile.exists() && localFile.length() > 0) {
            playFile(localFile, token)
            return
        }

        if (playAsset("voice_packs/$voicePackId/${cue.fileName}", token)) return
        playAsset("voice_packs/yujie_v4/${cue.fileName}", token)
    }

    suspend fun playOnlinePreview(pack: VoicePack): Result<Unit> {
        // IMMEDIATELY stop previous voice at 0ms BEFORE any async IO!
        val token = playbackToken.incrementAndGet()
        withContext(Dispatchers.Main) { stopInternal() }

        val localFile = File(File(context.filesDir, "voice_packs/${pack.id}"), VoiceCue.PREVIEW.fileName)
        if (localFile.exists() && localFile.length() > 0) {
            withContext(Dispatchers.Main) { playFile(localFile, token) }
            return Result.success(Unit)
        }

        if (pack.isBuiltIn) {
            val ok = withContext(Dispatchers.Main) {
                playAsset("voice_packs/${pack.id}/${VoiceCue.PREVIEW.fileName}", token)
            }
            if (ok) return Result.success(Unit)
        }

        val url = pack.sampleUrl ?: return Result.failure(IllegalStateException("无在线样音地址"))
        return withContext(Dispatchers.IO) {
            runCatching {
                val cacheDir = File(context.cacheDir, "voice_previews").apply { mkdirs() }
                val previewFile = File(cacheDir, "v4_${pack.id}_preview.mp3")
                if (!previewFile.exists() || previewFile.length() == 0L) {
                    val urlsToTry = listOf(
                        url,
                        url.replace(
                            "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/",
                            "https://cdn.jsdelivr.net/gh/WJGouzi/lifeAssistance@main/",
                        ),
                    ).distinct()
                    var downloaded = false
                    for (candidate in urlsToTry) {
                        if (token != playbackToken.get()) return@runCatching
                        val ok = runCatching {
                            httpClient.newCall(Request.Builder().url(candidate).get().build()).execute().use { resp ->
                                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                                val bytes = resp.body?.bytes() ?: error("Empty body")
                                previewFile.writeBytes(bytes)
                            }
                            true
                        }.getOrDefault(false)
                        if (ok) {
                            downloaded = true
                            break
                        }
                    }
                    if (!downloaded) error("试听音频拉取失败，请检查网络")
                }
                if (token == playbackToken.get()) {
                    withContext(Dispatchers.Main) { playFile(previewFile, token) }
                }
            }
        }
    }

    @Synchronized
    private fun playFile(file: File, token: Int) {
        if (token != playbackToken.get()) return
        stopInternal()
        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(audioAttributes)
                setDataSource(file.absolutePath)
                setOnCompletionListener { mp ->
                    mp.release()
                    if (mediaPlayer === mp) mediaPlayer = null
                }
                prepare()
                if (token == playbackToken.get()) {
                    start()
                } else {
                    release()
                }
            }
        }
    }

    @Synchronized
    private fun playAsset(assetPath: String, token: Int): Boolean {
        if (token != playbackToken.get()) return false
        return runCatching {
            val afd = context.assets.openFd(assetPath)
            stopInternal()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(audioAttributes)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnCompletionListener { mp ->
                    mp.release()
                    if (mediaPlayer === mp) mediaPlayer = null
                }
                prepare()
                if (token == playbackToken.get()) {
                    start()
                } else {
                    release()
                }
            }
            true
        }.getOrDefault(false)
    }

    fun stop() {
        playbackToken.incrementAndGet()
        stopInternal()
    }

    @Synchronized
    private fun stopInternal() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }
}
