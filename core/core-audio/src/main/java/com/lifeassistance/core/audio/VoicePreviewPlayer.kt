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
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Atomic voice cue keys corresponding to real studio neural MP3 files in each voice pack.
 */
enum class VoiceCue(val fileName: String) {
    PREVIEW("preview.mp3"),
    COUNTDOWN_3("countdown_3.mp3"),
    COUNTDOWN_2("countdown_2.mp3"),
    COUNTDOWN_1("countdown_1.mp3"),
    READY("ready.mp3"),
    CONTRACT("contract.mp3"),
    QUICK_CONTRACT("quick_contract.mp3"),
    HOLD("hold.mp3"),
    RELAX("relax.mp3"),
    REST("rest.mp3"),
    COMPLETE("complete.mp3"),
}

/**
 * Plays real neural human voice MP3 audio files from local cache, bundled APK assets,
 * or remote CDN preview URLs. Zero robotic Android TTS.
 */
@Singleton
class VoicePreviewPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var mediaPlayer: MediaPlayer? = null
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    fun playCue(cue: VoiceCue, voicePackId: String = "yujie_v1") {
        // 1. Try downloaded local cache first
        val localFile = File(File(context.filesDir, "voice_packs/$voicePackId"), cue.fileName)
        if (localFile.exists() && localFile.length() > 0) {
            playFile(localFile)
            return
        }

        // 2. Try bundled APK assets for built-in pack (or fallback to built-in yujie_v1)
        val assetPath = "voice_packs/$voicePackId/${cue.fileName}"
        if (playAsset(assetPath)) return

        playAsset("voice_packs/yujie_v1/${cue.fileName}")
    }

    suspend fun playOnlinePreview(pack: VoicePack): Result<Unit> {
        val localFile = File(File(context.filesDir, "voice_packs/${pack.id}"), VoiceCue.PREVIEW.fileName)
        if (localFile.exists() && localFile.length() > 0) {
            withContext(Dispatchers.Main) { playFile(localFile) }
            return Result.success(Unit)
        }

        if (pack.isBuiltIn) {
            val ok = withContext(Dispatchers.Main) {
                playAsset("voice_packs/${pack.id}/${VoiceCue.PREVIEW.fileName}")
            }
            if (ok) return Result.success(Unit)
        }

        val url = pack.sampleUrl ?: return Result.failure(IllegalStateException("无在线样音地址"))
        return withContext(Dispatchers.IO) {
            runCatching {
                val cacheDir = File(context.cacheDir, "voice_previews").apply { mkdirs() }
                val previewFile = File(cacheDir, "${pack.id}_preview.mp3")
                if (!previewFile.exists() || previewFile.length() == 0L) {
                    val urlsToTry = listOf(
                        url,
                        url.replace(
                            "https://cdn.jsdelivr.net/gh/WJGouzi/lifeAssistance@main/",
                            "https://raw.githubusercontent.com/WJGouzi/lifeAssistance/main/",
                        ),
                    ).distinct()
                    var downloaded = false
                    for (candidate in urlsToTry) {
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
                withContext(Dispatchers.Main) { playFile(previewFile) }
            }
        }
    }

    private fun playFile(file: File) {
        stop()
        runCatching {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(audioAttributes)
                setDataSource(file.absolutePath)
                setOnCompletionListener { mp ->
                    mp.release()
                    if (mediaPlayer === mp) mediaPlayer = null
                }
                prepare()
                start()
            }
        }
    }

    private fun playAsset(assetPath: String): Boolean {
        return runCatching {
            val afd = context.assets.openFd(assetPath)
            stop()
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(audioAttributes)
                setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                afd.close()
                setOnCompletionListener { mp ->
                    mp.release()
                    if (mediaPlayer === mp) mediaPlayer = null
                }
                prepare()
                start()
            }
            true
        }.getOrDefault(false)
    }

    fun stop() {
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }
}
