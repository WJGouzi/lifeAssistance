package com.lifeassistance.feature.shouldercare

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer

/**
 * Plays offline shoulder-care tone and role voice MP3 sequences from module assets.
 */
class ShoulderCareAudioPlayer(private val context: Context) {
    private var currentPlayer: MediaPlayer? = null
    private var generation = 0

    fun playSequence(assetPaths: List<String>) {
        stop()
        if (assetPaths.isEmpty()) return
        val token = ++generation
        playAt(assetPaths, 0, token)
    }

    fun playCue(roleId: String, toneCue: String?, voiceCue: String?) {
        val list = buildList {
            if (!toneCue.isNullOrBlank()) add("shoulder-care/audio/tone_$toneCue.mp3")
            if (!voiceCue.isNullOrBlank()) add("shoulder-care/audio/${roleId}_$voiceCue.mp3")
        }
        playSequence(list)
    }

    private fun playAt(paths: List<String>, index: Int, token: Int) {
        if (token != generation || index >= paths.size) return
        val afd = runCatching { context.assets.openFd(paths[index]) }.getOrNull()
        if (afd == null) {
            playAt(paths, index + 1, token)
            return
        }
        val mp = MediaPlayer()
        runCatching {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            mp.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
            afd.close()
            mp.setOnCompletionListener {
                runCatching { mp.release() }
                if (currentPlayer === mp) currentPlayer = null
                playAt(paths, index + 1, token)
            }
            mp.setOnErrorListener { _, _, _ ->
                runCatching { mp.release() }
                if (currentPlayer === mp) currentPlayer = null
                playAt(paths, index + 1, token)
                true
            }
            mp.prepare()
            if (token != generation) {
                mp.release()
                return
            }
            currentPlayer = mp
            mp.start()
        }.onFailure {
            runCatching { afd.close() }
            runCatching { mp.release() }
            playAt(paths, index + 1, token)
        }
    }

    fun stop() {
        generation++
        currentPlayer?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        currentPlayer = null
    }
}
