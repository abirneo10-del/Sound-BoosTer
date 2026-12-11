package com.example.audio

import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothHeadset
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.example.model.ConnectedAudioDevice
import com.example.model.OutputMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

data class HardwareAudioSnapshot(
    val activeDevice: ConnectedAudioDevice = ConnectedAudioDevice.BUILTIN_SPEAKER,
    val connectedDevices: List<ConnectedAudioDevice> = listOf(ConnectedAudioDevice.BUILTIN_SPEAKER),
    val isMediaPlaying: Boolean = false,
    val mediaVolumeRatio: Float = 0.7f
)

/**
 * Monitors real Android audio output routing via AudioDeviceCallback, Bluetooth connection
 * broadcasts, and AudioPlaybackConfiguration to auto-detect wired headphones, USB DACs,
 * Bluetooth headsets, TWS earbuds, and phone speaker state.
 */
class AudioDeviceMonitor(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _snapshot = MutableStateFlow(readCurrentSnapshot())
    val snapshot: StateFlow<HardwareAudioSnapshot> = _snapshot.asStateFlow()

    private var started = false

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshSnapshot()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshSnapshot()
        }
    }

    private val playbackCallback = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                refreshSnapshot(configs)
            }
        }
    } else {
        null
    }

    private val hardwareReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshSnapshot()
        }
    }

    fun start() {
        if (started) return
        started = true
        audioManager.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playbackCallback != null) {
            audioManager.registerAudioPlaybackCallback(playbackCallback, mainHandler)
        }
        val filter = IntentFilter().apply {
            addAction(AudioManager.ACTION_HEADSET_PLUG)
            addAction(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothHeadset.ACTION_CONNECTION_STATE_CHANGED)
            addAction("android.media.VOLUME_CHANGED_ACTION")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(hardwareReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            appContext.registerReceiver(hardwareReceiver, filter)
        }
        refreshSnapshot()
    }

    fun stop() {
        if (!started) return
        started = false
        audioManager.unregisterAudioDeviceCallback(audioDeviceCallback)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && playbackCallback != null) {
            audioManager.unregisterAudioPlaybackCallback(playbackCallback)
        }
        runCatching { appContext.unregisterReceiver(hardwareReceiver) }
    }

    fun refreshSnapshot(playbackConfigs: List<AudioPlaybackConfiguration>? = null) {
        _snapshot.value = readCurrentSnapshot(playbackConfigs)
    }

    private fun readCurrentSnapshot(
        playbackConfigs: List<AudioPlaybackConfiguration>? = null
    ): HardwareAudioSnapshot {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val mapped = outputs.mapNotNull { info -> mapDeviceInfo(info) }
            .distinctBy { it.deviceId }

        val devicesList = if (mapped.any { it.outputMode == OutputMode.SPEAKER }) {
            mapped
        } else {
            mapped + ConnectedAudioDevice.BUILTIN_SPEAKER
        }

        // Routing priority: TWS/Bluetooth > Wired/USB > Phone Speaker
        val activeDevice = devicesList.firstOrNull { it.outputMode == OutputMode.TWS_BLUETOOTH }
            ?: devicesList.firstOrNull { it.outputMode == OutputMode.WIRED_HEADPHONE }
            ?: devicesList.firstOrNull { it.outputMode == OutputMode.SPEAKER }
            ?: ConnectedAudioDevice.BUILTIN_SPEAKER

        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        val volumeRatio = curVol.toFloat() / maxVol.toFloat()

        val activeConfigsCount = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (playbackConfigs ?: audioManager.activePlaybackConfigurations).size
        } else {
            0
        }
        val isPlaying = audioManager.isMusicActive || activeConfigsCount > 0

        return HardwareAudioSnapshot(
            activeDevice = activeDevice,
            connectedDevices = devicesList.sortedByDescending {
                when (it.outputMode) {
                    OutputMode.TWS_BLUETOOTH -> 3
                    OutputMode.WIRED_HEADPHONE -> 2
                    OutputMode.SPEAKER -> 1
                }
            },
            isMediaPlaying = isPlaying,
            mediaVolumeRatio = volumeRatio
        )
    }

    private fun mapDeviceInfo(info: AudioDeviceInfo): ConnectedAudioDevice? {
        val rawName = info.productName?.toString()?.trim().orEmpty()
        val type = info.type

        return when {
            isBluetoothOutputType(type) -> {
                val friendlyName = rawName.takeIf { it.isNotBlank() && !it.equals(Build.MODEL, true) }
                    ?: "Bluetooth / TWS Audio"
                val keySlug = friendlyName.lowercase(Locale.US)
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { "default" }
                ConnectedAudioDevice(
                    deviceId = "bt:$keySlug",
                    displayName = friendlyName,
                    outputMode = OutputMode.TWS_BLUETOOTH,
                    isHardwareDetected = true
                )
            }

            isWiredOutputType(type) -> {
                val isUsb = type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                    type == AudioDeviceInfo.TYPE_USB_DEVICE
                val friendlyName = when {
                    isUsb && rawName.isNotBlank() && !rawName.equals(Build.MODEL, true) -> rawName
                    isUsb -> "USB-C Headphones / DAC"
                    else -> "Wired Headphones"
                }
                val keySlug = friendlyName.lowercase(Locale.US)
                    .replace(Regex("[^a-z0-9]+"), "_")
                    .trim('_')
                    .ifBlank { "jack" }
                ConnectedAudioDevice(
                    deviceId = if (isUsb) "usb:$keySlug" else "wired:jack",
                    displayName = friendlyName,
                    outputMode = OutputMode.WIRED_HEADPHONE,
                    isHardwareDetected = true
                )
            }

            type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> {
                ConnectedAudioDevice.BUILTIN_SPEAKER
            }

            else -> null
        }
    }

    private fun isBluetoothOutputType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
            type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
            type == AudioDeviceInfo.TYPE_BLE_HEADSET
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            (type == AudioDeviceInfo.TYPE_BLE_SPEAKER || type == AudioDeviceInfo.TYPE_BLE_BROADCAST)
        ) {
            return true
        }
        return false
    }

    private fun isWiredOutputType(type: Int): Boolean {
        if (type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
            type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
            type == AudioDeviceInfo.TYPE_USB_DEVICE
        ) {
            return true
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            type == AudioDeviceInfo.TYPE_USB_HEADSET
        ) {
            return true
        }
        return false
    }
}
