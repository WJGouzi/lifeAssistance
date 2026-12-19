package com.lifeassistance.feature.shouldercare

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.SoundPool
import com.lifeassistance.core.audio.BeatTone
import com.lifeassistance.core.audio.TrainingBeatTonePlayer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap

/**
 * Plays pre-loaded shoulder-care beat tones and role voice cues with minimal latency.
 */
class ShoulderCareAudioPlayer(private val context: Context) {
    private val tones = TrainingBeatTonePlayer()
    private val playerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val voiceAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private val loadLock = Any()
    private val pendingLoads = mutableMapOf<Int, CompletableDeferred<Boolean>>()
    private val loadedSounds = ConcurrentHashMap<String, Int>()
    private val durationsMs = ConcurrentHashMap<String, Long>()

    private val soundPool = SoundPool.Builder()
        .setMaxStreams(2)
        .setAudioAttributes(voiceAttributes)
        .build()
        .apply {
            setOnLoadCompleteListener { _, sampleId, status ->
                val deferred = synchronized(loadLock) { pendingLoads.remove(sampleId) }
                deferred?.complete(status == 0)
            }
        }

    private var activeStreamId = 0
    private var fallbackPlayer: MediaPlayer? = null
    private var fallbackJob: Job? = null
    private var cueJob: Job? = null
    private var voiceVolume = 1f
    private var generation = 0
    @Volatile private var released = false

    fun toneForCue(toneCue: String?): BeatTone? = when (toneCue) {
        "count" -> BeatTone.COUNTDOWN
        "up" -> BeatTone.CONTRACT
        "down" -> BeatTone.RELAX
        "change" -> BeatTone.REST_OR_COMPLETE
        else -> null
    }

    suspend fun prepare(roleId: String, voiceCues: Collection<String>) {
        if (released) return
        withContext(Dispatchers.IO) {
            synchronized(loadLock) {
                if (released) return@withContext
                tones.prepare()
            }
            for (cue in voiceCues) {
                if (released || cue.isBlank()) continue
                val path = voiceAssetPath(roleId, cue)
                if (!durationsMs.containsKey(path)) {
                    extractDurationMs(path)?.let { durationsMs[path] = it }
                }
                if (!loadedSounds.containsKey(path)) {
                    loadSound(path)
                }
            }
        }
    }

    fun voiceDurationMs(roleId: String, voiceCue: String?): Long {
        if (voiceCue.isNullOrBlank()) return 0L
        return durationsMs[voiceAssetPath(roleId, voiceCue)] ?: DEFAULT_VOICE_DURATION_MS
    }

    fun playTone(tone: BeatTone) {
        if (released) return
        tones.play(tone)
    }

    fun playVoice(roleId: String, voiceCue: String?) {
        if (released || voiceCue.isNullOrBlank()) return
        val token = ++generation
        stopVoiceOnly()
        val path = voiceAssetPath(roleId, voiceCue)
        val soundId = loadedSounds[path]
        if (soundId != null) {
            val stream = soundPool.play(soundId, voiceVolume, voiceVolume, 1, 0, 1f)
            if (stream != 0) {
                activeStreamId = stream
                return
            }
        }
        playVoiceFallback(path, token)
    }

    fun playCue(roleId: String, toneCue: String?, voiceCue: String?) {
        if (released) return
        stop()
        val token = generation
        val tone = toneForCue(toneCue)
        cueJob = playerScope.launch {
            if (tone != null) {
                playTone(tone)
                delay(tone.durationMs + ShoulderCareCatalog.Timing.TONE_TO_VOICE_GAP_MS)
            }
            if (token == generation && !released && !voiceCue.isNullOrBlank()) {
                playVoice(roleId, voiceCue)
            }
        }
    }

    fun setVolume(volume: Float) {
        voiceVolume = volume
        tones.setVolume(volume)
        if (activeStreamId != 0) {
            runCatching { soundPool.setVolume(activeStreamId, volume, volume) }
        }
        fallbackPlayer?.let { mp ->
            runCatching { mp.setVolume(volume, volume) }
        }
    }

    fun stop() {
        generation++
        cueJob?.cancel()
        cueJob = null
        tones.stop()
        stopVoiceOnly()
    }

    fun release() {
        if (released) return
        released = true
        stop()
        playerScope.cancel()
        synchronized(loadLock) {
            pendingLoads.values.forEach { it.complete(false) }
            pendingLoads.clear()
        }
        tones.release()
        runCatching { soundPool.release() }
        loadedSounds.clear()
    }

    private fun stopVoiceOnly() {
        fallbackJob?.cancel()
        fallbackJob = null
        if (activeStreamId != 0) {
            runCatching { soundPool.stop(activeStreamId) }
            activeStreamId = 0
        }
        fallbackPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        fallbackPlayer = null
    }

    private fun voiceAssetPath(roleId: String, voiceCue: String): String =
        "shoulder-care/audio/${roleId}_$voiceCue.mp3"

    private fun extractDurationMs(path: String): Long? = runCatching {
        val retriever = MediaMetadataRetriever()
        try {
            context.assets.openFd(path).use { afd ->
                retriever.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            }
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } finally {
            retriever.release()
        }
    }.getOrNull()

    private suspend fun loadSound(path: String) {
        val afd = runCatching { context.assets.openFd(path) }.getOrNull() ?: return
        val deferred = CompletableDeferred<Boolean>()
        val soundId = try {
            synchronized(loadLock) {
                if (released) return
                val id = soundPool.load(afd, 1)
                if (id > 0) pendingLoads[id] = deferred
                id
            }
        } finally {
            runCatching { afd.close() }
        }
        if (soundId <= 0) return
        val ok = withTimeoutOrNull(1_500L) { deferred.await() } == true
        if (ok && !released) {
            loadedSounds[path] = soundId
        } else {
            synchronized(loadLock) { pendingLoads.remove(soundId) }
        }
    }

    private fun playVoiceFallback(path: String, token: Int) {
        fallbackJob = playerScope.launch {
            val mp = withContext(Dispatchers.IO) {
                val afd = runCatching { context.assets.openFd(path) }.getOrNull() ?: return@withContext null
                val player = MediaPlayer()
                runCatching {
                    player.setAudioAttributes(voiceAttributes)
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    player.prepare()
                    player
                }.getOrElse {
                    runCatching { player.release() }
                    null
                }.also {
                    runCatching { afd.close() }
                }
            } ?: return@launch
            if (token != generation || released) {
                runCatching { mp.release() }
                return@launch
            }
            mp.setOnCompletionListener {
                runCatching { mp.release() }
                if (fallbackPlayer === mp) fallbackPlayer = null
            }
            mp.setOnErrorListener { _, _, _ ->
                runCatching { mp.release() }
                if (fallbackPlayer === mp) fallbackPlayer = null
                true
            }
            mp.setVolume(voiceVolume, voiceVolume)
            fallbackPlayer = mp
            mp.start()
        }
    }

    private companion object {
        const val DEFAULT_VOICE_DURATION_MS = 1_200L
    }
}
