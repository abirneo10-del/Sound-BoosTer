package com.example.model

enum class OutputMode(
    val label: String,
    val shortLabel: String,
    val maxSafeGainDb: Float,
    val maxCautionGainDb: Float,
    val limiterThresholdDb: Float
) {
    SPEAKER(
        label = "Phone Speaker",
        shortLabel = "Speaker",
        maxSafeGainDb = 8.5f,
        maxCautionGainDb = 12.5f,
        limiterThresholdDb = -1.8f
    ),
    WIRED_HEADPHONE(
        label = "Wired Headphone",
        shortLabel = "Wired",
        maxSafeGainDb = 10.5f,
        maxCautionGainDb = 15.0f,
        limiterThresholdDb = -1.2f
    ),
    TWS_BLUETOOTH(
        label = "TWS / Bluetooth",
        shortLabel = "TWS / BT",
        maxSafeGainDb = 10.5f,
        maxCautionGainDb = 14.5f,
        limiterThresholdDb = -1.2f
    )
}

enum class AudioPreset(
    val label: String,
    val subtitle: String,
    val shortTag: String
) {
    NORMAL(
        label = "Normal",
        subtitle = "Transparent clean boost with balanced headroom",
        shortTag = "FLAT"
    ),
    VOICE_CLARITY(
        label = "Voice / Clarity",
        subtitle = "Focused vocal presence with low-end rumble trim",
        shortTag = "VOCAL"
    ),
    HEADPHONES_TWS(
        label = "Headphones / TWS",
        subtitle = "Ear-canal contour & crisp spatial detail",
        shortTag = "IEM"
    ),
    BASS_VOCAL_BALANCE(
        label = "Bass & Vocal Balance",
        subtitle = "Controlled punchy lows paired with clear mids",
        shortTag = "BASS+"
    )
}

enum class EngineStatus(val label: String) {
    STANDBY("Engine Standby"),
    ACTIVE_DYNAMICS("DynamicsProcessing DSP"),
    ACTIVE_LEGACY_ENHANCER("LoudnessEnhancer DSP"),
    HARDWARE_FALLBACK("Session Safe Fallback")
}

data class ConnectedAudioDevice(
    val deviceId: String,
    val displayName: String,
    val outputMode: OutputMode,
    val isHardwareDetected: Boolean
) {
    companion object {
        val BUILTIN_SPEAKER = ConnectedAudioDevice(
            deviceId = "speaker:builtin",
            displayName = "Phone Speaker",
            outputMode = OutputMode.SPEAKER,
            isHardwareDetected = true
        )
    }
}

data class DeviceAudioProfile(
    val deviceId: String,
    val deviceName: String,
    val outputMode: OutputMode,
    val boostPercent: Int,
    val cautionModeUnlocked: Boolean,
    val preset: AudioPreset,
    val noiseReductionEnabled: Boolean,
    val autoApplyEnabled: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    companion object {
        const val SAFE_BOOST_MAX = 40
        const val CAUTION_BOOST_MAX = 60
        const val DEFAULT_SAFE_BOOST = 20

        fun defaultFor(device: ConnectedAudioDevice): DeviceAudioProfile {
            val defaultPreset = when (device.outputMode) {
                OutputMode.SPEAKER -> AudioPreset.VOICE_CLARITY
                OutputMode.WIRED_HEADPHONE -> AudioPreset.HEADPHONES_TWS
                OutputMode.TWS_BLUETOOTH -> AudioPreset.HEADPHONES_TWS
            }
            val defaultBoost = when (device.outputMode) {
                OutputMode.SPEAKER -> 20
                OutputMode.WIRED_HEADPHONE -> 25
                OutputMode.TWS_BLUETOOTH -> 25
            }
            return DeviceAudioProfile(
                deviceId = device.deviceId,
                deviceName = device.displayName,
                outputMode = device.outputMode,
                boostPercent = defaultBoost,
                cautionModeUnlocked = false,
                preset = defaultPreset,
                noiseReductionEnabled = true,
                autoApplyEnabled = true
            )
        }
    }
}

data class DspMeterState(
    val inputLevelDb: Float = -48f,
    val outputPeakDb: Float = -48f,
    val gainReductionDb: Float = 0f,
    val headroomDb: Float = 48f,
    val isMediaPlaying: Boolean = false,
    val isTestTonePlaying: Boolean = false,
    val limiterEngaged: Boolean = false,
    val engineStatus: EngineStatus = EngineStatus.STANDBY
)
