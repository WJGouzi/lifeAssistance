package com.lifeassistance.core.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

enum class HeadsetType(val label: String) {
    WIRED("有线耳机"),
    USB("USB-C 耳机"),
    BLUETOOTH("蓝牙耳机"),
}

sealed interface HeadsetState {
    data object Disconnected : HeadsetState
    data class Connected(
        val deviceName: String,
        val type: HeadsetType,
    ) : HeadsetState
}

/**
 * Monitors wired, USB-C, and Bluetooth audio output devices in real time.
 * Powers both the pre-training headset gate and mid-training disconnect protection.
 */
@Singleton
class HeadsetMonitor @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val _state = MutableStateFlow(queryCurrentHeadset())
    val state: StateFlow<HeadsetState> = _state.asStateFlow()

    private val callback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refresh()
        }
    }

    init {
        audioManager.registerAudioDeviceCallback(callback, null)
    }

    fun refresh(): HeadsetState {
        val current = queryCurrentHeadset()
        _state.value = current
        return current
    }

    private fun queryCurrentHeadset(): HeadsetState {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        for (device in outputs) {
            val type = mapHeadsetType(device.type) ?: continue
            val name = device.productName?.toString()?.takeIf { it.isNotBlank() } ?: type.label
            return HeadsetState.Connected(deviceName = name, type = type)
        }
        return HeadsetState.Disconnected
    }

    private fun mapHeadsetType(deviceType: Int): HeadsetType? = when (deviceType) {
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        -> HeadsetType.WIRED

        AudioDeviceInfo.TYPE_USB_HEADSET,
        -> HeadsetType.USB

        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        -> HeadsetType.BLUETOOTH

        else -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                (deviceType == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                    deviceType == AudioDeviceInfo.TYPE_BLE_SPEAKER)
            ) {
                HeadsetType.BLUETOOTH
            } else {
                null
            }
        }
    }
}
