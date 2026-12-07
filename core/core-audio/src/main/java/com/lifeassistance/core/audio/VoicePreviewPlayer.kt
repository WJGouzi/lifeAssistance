package com.lifeassistance.core.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
    RELAX("relax.mp3"),
    RELAX_2("relax_2.mp3", "relax.mp3"),
    RELAX_3("relax_3.mp3", "relax.mp3"),
    RELAX_SHORT("relax_short.mp3", "relax.mp3"),
    FORCE_LOCATION("force_location.mp3", "anti_comp.mp3"),
    BURST_INTRO("burst_intro.mp3", "quick_contract.mp3"),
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
    REST_READY("rest_ready.mp3", "countdown_3.mp3"),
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
    private val playbackToken = AtomicInteger(0)
    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var scheduledJob: Job? = null
    private val durationCache = ConcurrentHashMap<String, Long>()

    @Volatile
    private var isSpeakingNow: Boolean = false

    @Volatile
    private var currentSpeechEndAtMs: Long = 0L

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

    fun playCue(cue: VoiceCue, voicePackId: String = "yujie_v5") {
        scheduledJob?.cancel()
        val token = playbackToken.incrementAndGet()
        stopInternal()
        startCueInternal(cue, voicePackId, token, onDone = null)
    }

    /**
     * P1 core action cue playback with smooth transition after a beat tone:
     * 1. If a previous clip is still finishing, softly fades it out over ~100ms instead of a harsh cut.
     * 2. Waits [leadInDelayMs] (default 135ms) so the exact-timestamp beat tone finishes cleanly
     *    before the human voice begins (zero clash / zero beat stealing).
     */
    fun playActionCue(
        cue: VoiceCue,
        voicePackId: String = "yujie_v5",
        leadInDelayMs: Long = 135L,
    ) {
        scheduledJob?.cancel()
        val token = playbackToken.incrementAndGet()
        val prevPlayer = detachActivePlayerForFade()
        scheduledJob = playerScope.launch {
            if (prevPlayer != null) {
                fadeOutAndRelease(prevPlayer, durationMs = 100L)
            }
            val remainingLead = if (prevPlayer != null) (leadInDelayMs - 100L).coerceAtLeast(0L) else leadInDelayMs
            if (remainingLead > 0L) {
                delay(remainingLead)
            }
            if (token != playbackToken.get()) return@launch
            startCueInternal(cue, voicePackId, token, onDone = null)
        }
    }

    /**
     * P2 companion/coaching cue playback with Duration-Budget Guard:
     * - Never interrupts an active P1 action cue; waits for it to finish + [breathGapMs].
     * - Checks the real MP3 duration via [getCueDurationMs] against remaining phase time.
     * - Only plays if the clip can finish cleanly with at least [safetyMarginMs] to spare before
     *   the next phase transition; otherwise skips silently so speech is NEVER cut off mid-sentence.
     */
    fun enqueueCompanionCueIfFits(
        cue: VoiceCue,
        voicePackId: String = "yujie_v5",
        remainingPhaseMsProvider: () -> Long,
        breathGapMs: Long = 260L,
        safetyMarginMs: Long = 600L,
    ) {
        val anchorToken = playbackToken.get()
        playerScope.launch {
            // Wait until current P1 cue completes (if any), aborting if a newer P1 cue superseded it
            while (isSpeakingNow && anchorToken == playbackToken.get()) {
                delay(50L)
            }
            if (anchorToken != playbackToken.get()) return@launch
            if (breathGapMs > 0L) {
                delay(breathGapMs)
            }
            if (anchorToken != playbackToken.get()) return@launch

            val durationMs = withContext(Dispatchers.IO) { getCueDurationMs(cue, voicePackId) }
            if (anchorToken != playbackToken.get()) return@launch

            val remainingMs = remainingPhaseMsProvider()
            if (durationMs <= 0L || remainingMs < durationMs + safetyMarginMs) {
                return@launch
            }
            val token = playbackToken.incrementAndGet()
            startCueInternal(cue, voicePackId, token, onDone = null)
        }
    }

    /**
     * Returns the exact duration in milliseconds of [cue] in [voicePackId] (cached in memory).
     */
    fun getCueDurationMs(cue: VoiceCue, voicePackId: String = "yujie_v5"): Long {
        val cacheKey = "$voicePackId/${cue.fileName}"
        durationCache[cacheKey]?.let { return it }

        val fileNames = listOfNotNull(cue.fileName, cue.fallbackFileName).distinct()
        val packDir = File(context.filesDir, "voice_packs/$voicePackId")
        val retriever = MediaMetadataRetriever()
        val measured = try {
            var foundMs = 0L
            for (name in fileNames) {
                val localFile = File(packDir, name)
                if (localFile.exists() && localFile.length() > 0) {
                    retriever.setDataSource(localFile.absolutePath)
                    foundMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    if (foundMs > 0L) break
                }
            }
            if (foundMs <= 0L) {
                val assetCandidates = fileNames.map { "voice_packs/$voicePackId/$it" } +
                    fileNames.map { "voice_packs/yujie_v5/$it" }
                for (assetPath in assetCandidates) {
                    val ok = runCatching {
                        context.assets.openFd(assetPath).use { afd ->
                            retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                            foundMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                        }
                        foundMs > 0L
                    }.getOrDefault(false)
                    if (ok) break
                }
            }
            foundMs
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }

        if (measured > 0L) {
            durationCache[cacheKey] = measured
        }
        return measured
    }

    private suspend fun fadeOutAndRelease(mp: MediaPlayer, durationMs: Long) {
        val steps = 4
        val stepDelay = (durationMs / steps).coerceAtLeast(15L)
        for (i in 1..steps) {
            val vol = (1f - i.toFloat() / steps).coerceAtLeast(0f)
            runCatching { mp.setVolume(vol, vol) }
            delay(stepDelay)
        }
        runCatching {
            mp.stop()
            mp.release()
        }
    }

    @Synchronized
    private fun detachActivePlayerForFade(): MediaPlayer? {
        val mp = mediaPlayer
        mediaPlayer = null
        isSpeakingNow = false
        return if (mp != null && runCatching { mp.isPlaying }.getOrDefault(false)) {
            mp
        } else {
            runCatching { mp?.release() }
            null
        }
    }

    /**
     * Plays a cue and suspends until playback finishes (plus an optional natural pause gap),
     * preventing overlapping speech between opening guidance and 3-2-1 countdown.
     */
    suspend fun playCueAndWait(
        cue: VoiceCue,
        voicePackId: String = "yujie_v5",
        extraGapMs: Long = 280L,
        maxWaitMs: Long = 9_000L,
    ) {
        val token = playbackToken.incrementAndGet()
        withContext(Dispatchers.Main) {
            stopInternal()
        }
        withTimeoutOrNull(maxWaitMs) {
            suspendCancellableCoroutine { cont ->
                var resumed = false
                fun finishOnce() {
                    if (!resumed && cont.isActive) {
                        resumed = true
                        cont.resume(Unit)
                    }
                }
                cont.invokeOnCancellation {
                    if (token == playbackToken.get()) {
                        stopInternal()
                    }
                }
                val started = startCueInternal(cue, voicePackId, token, onDone = { finishOnce() })
                if (!started) {
                    finishOnce()
                }
            }
        }
        if (extraGapMs > 0L && token == playbackToken.get()) {
            delay(extraGapMs)
        }
    }

    private fun startCueInternal(
        cue: VoiceCue,
        voicePackId: String,
        token: Int,
        onDone: (() -> Unit)?,
    ): Boolean {
        val fileNames = listOfNotNull(cue.fileName, cue.fallbackFileName).distinct()
        val packDir = File(context.filesDir, "voice_packs/$voicePackId")
        for (name in fileNames) {
            val localFile = File(packDir, name)
            if (localFile.exists() && localFile.length() > 0) {
                if (playFile(localFile, token, onDone)) return true
            }
        }
        for (name in fileNames) {
            if (playAsset("voice_packs/$voicePackId/$name", token, onDone)) return true
        }
        for (name in fileNames) {
            if (playAsset("voice_packs/yujie_v5/$name", token, onDone)) return true
        }
        return false
    }

    suspend fun playOnlinePreview(pack: VoicePack): Result<Unit> {
        val token = playbackToken.incrementAndGet()
        withContext(Dispatchers.Main) { stopInternal() }

        val localFile = File(File(context.filesDir, "voice_packs/${pack.id}"), VoiceCue.PREVIEW.fileName)
        if (localFile.exists() && localFile.length() > 0) {
            withContext(Dispatchers.Main) { playFile(localFile, token, null) }
            return Result.success(Unit)
        }

        // Always check bundled APK assets first so preview NEVER fails with HTTP 404!
        val assetOk = withContext(Dispatchers.Main) {
            playAsset("voice_packs/${pack.id}/${VoiceCue.PREVIEW.fileName}", token, null)
        }
        if (assetOk) return Result.success(Unit)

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
                    withContext(Dispatchers.Main) { playFile(previewFile, token, null) }
                }
            }
        }
    }

    @Synchronized
    private fun playFile(file: File, token: Int, onDone: (() -> Unit)?): Boolean {
        if (token != playbackToken.get()) return false
        stopInternal()
        return runCatching {
            mediaPlayer = MediaPlayer().apply {
                setAudioAttributes(audioAttributes)
                setDataSource(file.absolutePath)
                setOnCompletionListener { mp ->
                    mp.release()
                    if (mediaPlayer === mp) {
                        mediaPlayer = null
                        isSpeakingNow = false
                    }
                    onDone?.invoke()
                }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    if (mediaPlayer === mp) {
                        mediaPlayer = null
                        isSpeakingNow = false
                    }
                    onDone?.invoke()
                    true
                }
                prepare()
                if (token == playbackToken.get()) {
                    isSpeakingNow = true
                    currentSpeechEndAtMs = System.currentTimeMillis() + duration.coerceAtLeast(0)
                    start()
                } else {
                    release()
                    isSpeakingNow = false
                    onDone?.invoke()
                }
            }
            true
        }.getOrDefault(false)
    }

    @Synchronized
    private fun playAsset(assetPath: String, token: Int, onDone: (() -> Unit)?): Boolean {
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
                    if (mediaPlayer === mp) {
                        mediaPlayer = null
                        isSpeakingNow = false
                    }
                    onDone?.invoke()
                }
                setOnErrorListener { mp, _, _ ->
                    mp.release()
                    if (mediaPlayer === mp) {
                        mediaPlayer = null
                        isSpeakingNow = false
                    }
                    onDone?.invoke()
                    true
                }
                prepare()
                if (token == playbackToken.get()) {
                    isSpeakingNow = true
                    currentSpeechEndAtMs = System.currentTimeMillis() + duration.coerceAtLeast(0)
                    start()
                } else {
                    release()
                    isSpeakingNow = false
                    onDone?.invoke()
                }
            }
            true
        }.getOrDefault(false)
    }

    fun stop() {
        scheduledJob?.cancel()
        playbackToken.incrementAndGet()
        stopInternal()
    }

    @Synchronized
    private fun stopInternal() {
        isSpeakingNow = false
        runCatching {
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }
}
