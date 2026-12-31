package com.lifeassistance.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.SystemClock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Multi-variant persona-specific voice cues (v5) for natural, non-repetitive,
 * workout-phase-aware coaching with graceful fallback for custom local packs.
 */
enum class VoiceCue(val fileName: String, val fallbackFileName: String? = null) {
    PREVIEW("preview.mp3"),
    SESSION_START("session_start.mp3"),
    COUNTDOWN_3("countdown_3.mp3"),
    COUNTDOWN_2("countdown_2.mp3"),
    COUNTDOWN_1("countdown_1.mp3"),
    CONTRACT("contract.mp3"),
    CONTRACT_2("contract_2.mp3", "contract.mp3"),
    CONTRACT_3("contract_3.mp3", "contract.mp3"),
    QUICK_CONTRACT("quick_contract.mp3"),
    QUICK_CONTRACT_2("quick_contract_2.mp3", "quick_contract.mp3"),
    INHALE("inhale.mp3"),
    RELAX("relax.mp3"),
    RELAX_2("relax_2.mp3", "relax.mp3"),
    RELAX_3("relax_3.mp3", "relax.mp3"),
    RELAX_SHORT("relax_short.mp3", "relax.mp3"),
    FORCE_LOCATION("force_location.mp3", "anti_comp.mp3"),
    BURST_INTRO("burst_intro.mp3"),
    HOLD_EARLY_1("hold_early_1.mp3", "hold_mid.mp3"),
    HOLD_EARLY_2("hold_early_2.mp3", "hold_early_1.mp3"),
    HOLD_LATE_1("hold_late_1.mp3", "hold_mid.mp3"),
    HOLD_LATE_2("hold_late_2.mp3", "hold_late_1.mp3"),
    ANTI_COMP("anti_comp.mp3"),
    ANTI_COMP_2("anti_comp_2.mp3", "anti_comp.mp3"),
    HALFWAY("halfway.mp3"),
    LAST_REP("last_rep.mp3"),
    LONG_HOLD_START("long_hold_start.mp3"),
    REST("rest.mp3"),
    REST_2("rest_2.mp3", "rest.mp3"),
    REST_CHAT_1("rest_chat_1.mp3", "rest.mp3"),
    REST_CHAT_2("rest_chat_2.mp3", "rest_2.mp3"),
    REST_CHAT_3("rest_chat_3.mp3", "rest_chat_1.mp3"),
    REST_READY("rest_ready.mp3"),
    CONTRACT_SOFT_1("contract_soft_1.mp3", "contract.mp3"),
    RELAX_SOFT_1("relax_soft_1.mp3", "relax.mp3"),
    HOLD_EXTRA_1("hold_extra_1.mp3", "hold_early_1.mp3"),
    HOLD_EXTRA_2("hold_extra_2.mp3", "hold_late_1.mp3"),
    RELAX_EXTRA_1("relax_extra_1.mp3", "anti_comp.mp3"),
    COMPLETE("complete.mp3"),
}

/**
 * Plays real neural human voice MP3 audio files with instant 0ms cut-off when switching previews,
 * sequential completion awaiting (prevents intro greeting / countdown overlap), and token guarding.
 */
@Singleton
class VoicePreviewPlayer @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private var mediaPlayer: MediaPlayer? = null
    private var isPlayingTrainingCue = false
    private var trainingVolume = 1f
    private val playbackToken = AtomicInteger(0)
    private val trainingReserved = MutableStateFlow(false)
    val trainingAudioReserved = trainingReserved.asStateFlow()
    private data class TimedCue(val source: String, val durationMs: Long)

    private val timedCues = ConcurrentHashMap<Pair<String, VoiceCue>, TimedCue>()
    private val preparedTrainingPlayers = mutableMapOf<String, MediaPlayer>()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val audioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    init {
        // Purge any legacy v1/v2/v3/v4 preview caches so old scripts never leak through
        val cacheDir = File(context.cacheDir, "voice_previews")
        cacheDir.listFiles()?.forEach { file ->
            if (!file.name.startsWith("v5_")) file.delete()
        }
    }

    @Synchronized
    fun setTrainingAudioReserved(reserved: Boolean) {
        if (trainingReserved.value == reserved) return
        trainingReserved.value = reserved
        if (reserved) stop()
    }

    @Synchronized
    fun stopPreview() {
        if (!trainingReserved.value) stop()
    }

    @Synchronized
    fun playCue(cue: VoiceCue, voicePackId: String = "yujie_v5") {
        if (trainingReserved.value) return
        val token = playbackToken.incrementAndGet()
        stopInternal()
        cueSources(cue, voicePackId).any { playSource(it, token) }
    }

    suspend fun prepareTrainingCues(voicePackId: String, cues: List<VoiceCue>) {
        withContext(Dispatchers.IO) {
            for (cue in cues) {
                ensureActive()
                val clip = findTimedCue(cue, voicePackId) ?: continue
                val player = preparePlayer(clip.source) ?: continue
                synchronized(this@VoicePreviewPlayer) {
                    preparedTrainingPlayers.put(clip.source, player)?.release()
                }
            }
        }
    }

    @Synchronized
    fun releasePreparedTrainingCues() {
        preparedTrainingPlayers.values.forEach { it.release() }
        preparedTrainingPlayers.clear()
    }

    /** Plays one training line within its reserved window, including player preparation time. */
    suspend fun playTrainingCue(
        cue: VoiceCue,
        voicePackId: String,
        deadlineMs: Long,
        requestFocus: (Long) -> Boolean,
    ): Boolean {
        val clip = timedCues[voicePackId to cue]
            ?: withContext(Dispatchers.IO) { findTimedCue(cue, voicePackId) }
            ?: return false
        val startBy = deadlineMs - clip.durationMs - 35
        val now = SystemClock.elapsedRealtime()
        if (now > startBy || !requestFocus(clip.durationMs)) return false
        val token = playbackToken.incrementAndGet()
        return withTimeoutOrNull(deadlineMs - now) {
            suspendCancellableCoroutine { continuation ->
                continuation.invokeOnCancellation {
                    if (token == playbackToken.get()) stop()
                }
                val started = playSource(clip.source, token, startBy) { completed ->
                    if (continuation.isActive) continuation.resume(completed)
                }
                if (!started && continuation.isActive) continuation.resume(false)
            }
        } ?: false
    }

    private fun cueSources(cue: VoiceCue, voicePackId: String): List<String> {
        val names = listOfNotNull(cue.fileName, cue.fallbackFileName).distinct()
        val installed = File(context.filesDir, "voice_packs/$voicePackId")
        // APK audio is authoritative for bundled IDs, even when an older ZIP was extracted before an update.
        return (names.map { "voice_packs/$voicePackId/$it" } +
            names.map { File(installed, it).absolutePath } +
            names.map { "voice_packs/yujie_v5/$it" }).distinct()
    }

    private fun findTimedCue(cue: VoiceCue, voicePackId: String): TimedCue? {
        val cacheKey = voicePackId to cue
        timedCues[cacheKey]?.let { return it }
        for (source in cueSources(cue, voicePackId)) {
            val duration = runCatching {
                val retriever = MediaMetadataRetriever()
                try {
                    if (source.startsWith('/')) {
                        retriever.setDataSource(source)
                    } else {
                        context.assets.openFd(source).use { asset ->
                            retriever.setDataSource(asset.fileDescriptor, asset.startOffset, asset.length)
                        }
                    }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
                } finally {
                    retriever.release()
                }
            }.getOrNull()
            if (duration != null && duration > 0) {
                return TimedCue(source, duration).also { timedCues[cacheKey] = it }
            }
        }
        return null
    }

    suspend fun playOnlinePreview(pack: VoicePack): Result<Unit> {
        val token = withContext(Dispatchers.Main.immediate) { beginPreview() }
            ?: return Result.failure(IllegalStateException("训练语音优先，训练结束后可试听"))

        val asset = "voice_packs/${pack.id}/${VoiceCue.PREVIEW.fileName}"
        if (withContext(Dispatchers.Main) { playSource(asset, token) }) return Result.success(Unit)

        val localFile = File(File(context.filesDir, "voice_packs/${pack.id}"), VoiceCue.PREVIEW.fileName)
        if (localFile.isFile && withContext(Dispatchers.Main) { playSource(localFile.absolutePath, token) }) {
            return Result.success(Unit)
        }

        if (pack.styleMode == VoiceStyleMode.FLIRT.id) {
            return Result.failure(IllegalStateException("该角色暂未内置音频，可从底部导入本地 ZIP"))
        }

        val url = pack.sampleUrl ?: return Result.failure(IllegalStateException("无在线样音地址"))
        return withContext(Dispatchers.IO) {
            runCatching {
                val cacheDir = File(context.cacheDir, "voice_previews").apply { mkdirs() }
                val previewFile = File(cacheDir, "v5_${pack.id}_preview.mp3")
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
                    withContext(Dispatchers.Main) { playSource(previewFile.absolutePath, token) }
                }
            }
        }
    }

    @Synchronized
    private fun beginPreview(): Int? {
        if (trainingReserved.value) return null
        stopInternal()
        return playbackToken.incrementAndGet()
    }

    @Synchronized
    private fun playSource(
        source: String,
        token: Int,
        startBy: Long = Long.MAX_VALUE,
        onTrainingCueDone: ((Boolean) -> Unit)? = null,
    ): Boolean {
        if (token != playbackToken.get() || SystemClock.elapsedRealtime() > startBy) return false
        val prepared = if (onTrainingCueDone != null) preparedTrainingPlayers.remove(source) else null
        val player = prepared ?: preparePlayer(source) ?: return false
        if (token != playbackToken.get() || SystemClock.elapsedRealtime() > startBy) {
            player.release()
            return false
        }
        return runCatching {
            val reusableSource = source.takeIf { prepared != null }
            player.setOnCompletionListener { finishPlayer(it, true, reusableSource, onTrainingCueDone) }
            player.setOnErrorListener { failed, _, _ ->
                finishPlayer(failed, false, null, onTrainingCueDone)
                true
            }
            stopInternal()
            isPlayingTrainingCue = onTrainingCueDone != null
            if (isPlayingTrainingCue) player.setVolume(trainingVolume, trainingVolume)
            mediaPlayer = player
            player.start()
            true
        }.getOrElse {
            if (mediaPlayer === player) mediaPlayer = null
            runCatching { player.release() }
            false
        }
    }

    private fun preparePlayer(source: String): MediaPlayer? {
        val player = MediaPlayer()
        return runCatching {
            player.setAudioAttributes(audioAttributes)
            if (source.startsWith('/')) {
                player.setDataSource(source)
            } else {
                context.assets.openFd(source).use { asset ->
                    player.setDataSource(asset.fileDescriptor, asset.startOffset, asset.length)
                }
            }
            player.prepare()
            player
        }.getOrElse {
            runCatching { player.release() }
            null
        }
    }

    @Synchronized
    private fun finishPlayer(
        player: MediaPlayer,
        completed: Boolean,
        reusableSource: String?,
        onDone: ((Boolean) -> Unit)?,
    ) {
        if (mediaPlayer === player) {
            mediaPlayer = null
            if (reusableSource != null) {
                player.setOnCompletionListener(null)
                player.setOnErrorListener(null)
                preparedTrainingPlayers[reusableSource] = player
            } else {
                player.release()
            }
            onDone?.invoke(completed)
        }
    }

    fun stop() {
        playbackToken.incrementAndGet()
        stopInternal()
    }

    @Synchronized
    fun setTrainingVolume(volume: Float) {
        trainingVolume = volume
        if (isPlayingTrainingCue) mediaPlayer?.let { runCatching { it.setVolume(volume, volume) } }
    }

    @Synchronized
    private fun stopInternal() {
        mediaPlayer?.let { player ->
            runCatching { player.stop() }
            runCatching { player.release() }
        }
        mediaPlayer = null
    }
}
