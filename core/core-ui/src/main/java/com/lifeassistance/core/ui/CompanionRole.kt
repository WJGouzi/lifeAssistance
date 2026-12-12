package com.lifeassistance.core.ui

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

enum class CompanionRole(
    val id: String,
    val displayName: String,
    val style: String,
    val greeting: String,
    @DrawableRes val avatarRes: Int,
    @RawRes val greetingAudioRes: Int,
) {
    LIN(
        id = "lin",
        displayName = "林舒",
        style = "温和沉稳",
        greeting = "你好，我是林舒。慢一点，咱们稳稳地练。",
        avatarRes = R.drawable.role_lin,
        greetingAudioRes = R.raw.greeting_lin,
    ),
    ZHOU(
        id = "zhou",
        displayName = "周晴",
        style = "明快轻盈",
        greeting = "嗨，我是周晴！准备好了就来，我们一起活动一下。",
        avatarRes = R.drawable.role_zhou,
        greetingAudioRes = R.raw.greeting_zhou,
    ),
    XU(
        id = "xu",
        displayName = "许宁",
        style = "清晰稳健",
        greeting = "你好，我是许宁。跟我的节奏，把每一下做稳。",
        avatarRes = R.drawable.role_xu,
        greetingAudioRes = R.raw.greeting_xu,
    );

    companion object {
        fun fromId(id: String?): CompanionRole = entries.firstOrNull { it.id == id } ?: LIN
    }
}

private val Context.companionRoleDataStore by preferencesDataStore(name = "companion_role_prefs")

@Singleton
class CompanionRoleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private val roleKey = stringPreferencesKey("selected_role_id")

    val role: Flow<CompanionRole> = context.companionRoleDataStore.data.map { prefs ->
        CompanionRole.fromId(prefs[roleKey])
    }

    suspend fun setRole(role: CompanionRole) {
        context.companionRoleDataStore.edit { prefs ->
            prefs[roleKey] = role.id
        }
    }
}

class CompanionGreetingPlayer(private val context: Context) {
    private var player: MediaPlayer? = null

    fun play(role: CompanionRole) {
        stop()
        val afd = runCatching { context.resources.openRawResourceFd(role.greetingAudioRes) }.getOrNull() ?: return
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
            mp.setOnCompletionListener { stop() }
            mp.setOnErrorListener { _, _, _ ->
                stop()
                true
            }
            mp.prepare()
            mp.start()
            player = mp
        }.onFailure {
            runCatching { afd.close() }
            runCatching { mp.release() }
        }
    }

    fun stop() {
        player?.let { mp ->
            runCatching { if (mp.isPlaying) mp.stop() }
            runCatching { mp.release() }
        }
        player = null
    }
}
