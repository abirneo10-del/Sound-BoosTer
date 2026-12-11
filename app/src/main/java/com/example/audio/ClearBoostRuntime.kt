package com.example.audio

import android.content.Context
import com.example.data.DeviceProfileRepository
import com.example.model.AudioPreset
import com.example.model.ConnectedAudioDevice
import com.example.model.DeviceAudioProfile
import com.example.model.EngineStatus
import com.example.model.OutputMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Shared runtime coordinator keeping DSP state, device-awareness auto-apply,
 * DataStore persistence, and AudioBoostService notification actions synchronized.
 */
class ClearBoostRuntime private constructor(context: Context) {

    private val appContext = context.applicationContext
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    val repository = DeviceProfileRepository(appContext)
    val deviceMonitor = AudioDeviceMonitor(appContext)
    val dspEngine = AndroidDspEngine()
    val calibrationPlayer = CalibrationAudioPlayer(scope) { sessionId ->
        dspEngine.attachTestSession(sessionId)
    }

    private val _manualOutputOverride = MutableStateFlow<OutputMode?>(null)
    val manualOutputOverride: StateFlow<OutputMode?> = _manualOutputOverride.asStateFlow()

    private val _engineStatus = MutableStateFlow(EngineStatus.STANDBY)
    val engineStatus: StateFlow<EngineStatus> = _engineStatus.asStateFlow()

    private val _autoAppliedBanner = MutableStateFlow<String?>(null)
    val autoAppliedBanner: StateFlow<String?> = _autoAppliedBanner.asStateFlow()

    private val _currentComputedProfile = MutableStateFlow(
        DspParameterCalculator.calculate(
            enabled = false,
            boostPercent = DeviceAudioProfile.DEFAULT_SAFE_BOOST,
            cautionModeUnlocked = false,
            preset = AudioPreset.NORMAL,
            noiseReductionEnabled = true,
            outputMode = OutputMode.SPEAKER
        )
    )
    val currentComputedProfile: StateFlow<ComputedDspProfile> = _currentComputedProfile.asStateFlow()

    private var lastHandledDeviceId: String? = null

    init {
        deviceMonitor.start()

        scope.launch {
            combine(
                deviceMonitor.snapshot,
                repository.stateFlow,
                _manualOutputOverride
            ) { hardware, stored, manualOverride ->
                Triple(hardware, stored, manualOverride)
            }.collect { (hardware, stored, manualOverride) ->
                val detectedDevice = hardware.activeDevice

                // Handle automatic device-change detection & per-device profile auto-apply
                if (detectedDevice.deviceId != lastHandledDeviceId) {
                    val previousDeviceId = lastHandledDeviceId
                    lastHandledDeviceId = detectedDevice.deviceId

                    // Clear manual override when physical hardware changes
                    if (previousDeviceId != null && manualOverride != null) {
                        _manualOutputOverride.value = null
                    }

                    val existingProfile = stored.profiles[detectedDevice.deviceId]
                    if (existingProfile == null) {
                        val initialProfile = DeviceAudioProfile.defaultFor(detectedDevice)
                        repository.saveProfile(initialProfile)
                        if (previousDeviceId != null) {
                            _autoAppliedBanner.value =
                                "New device profile saved for ${detectedDevice.displayName}"
                        }
                    } else if (existingProfile.autoApplyEnabled && previousDeviceId != null) {
                        _autoAppliedBanner.value =
                            "Auto-applied ${existingProfile.deviceName}: +${existingProfile.boostPercent}% · ${existingProfile.preset.label}"
                    }
                    repository.setLastActiveDeviceId(detectedDevice.deviceId)
                }

                val activeProfile = resolveEffectiveProfile(
                    detectedDevice = detectedDevice,
                    manualOverride = _manualOutputOverride.value,
                    storedProfiles = stored.profiles
                )

                val computed = DspParameterCalculator.calculate(
                    enabled = stored.boostEnabled,
                    boostPercent = activeProfile.boostPercent,
                    cautionModeUnlocked = activeProfile.cautionModeUnlocked,
                    preset = activeProfile.preset,
                    noiseReductionEnabled = activeProfile.noiseReductionEnabled,
                    outputMode = activeProfile.outputMode
                )
                _currentComputedProfile.value = computed
                _engineStatus.value = dspEngine.applyProfile(computed)
            }
        }
    }

    fun resolveEffectiveProfile(
        detectedDevice: ConnectedAudioDevice,
        manualOverride: OutputMode?,
        storedProfiles: Map<String, DeviceAudioProfile>
    ): DeviceAudioProfile {
        if (manualOverride != null && manualOverride != detectedDevice.outputMode) {
            val modeProfileKey = virtualDeviceIdForMode(manualOverride)
            return storedProfiles[modeProfileKey] ?: DeviceAudioProfile.defaultFor(
                ConnectedAudioDevice(
                    deviceId = modeProfileKey,
                    displayName = manualOverride.label,
                    outputMode = manualOverride,
                    isHardwareDetected = false
                )
            )
        }
        return storedProfiles[detectedDevice.deviceId]
            ?: DeviceAudioProfile.defaultFor(detectedDevice)
    }

    fun setManualOutputOverride(mode: OutputMode?) {
        val hardwareMode = deviceMonitor.snapshot.value.activeDevice.outputMode
        _manualOutputOverride.value = if (mode == hardwareMode) null else mode
    }

    fun dismissAutoAppliedBanner() {
        _autoAppliedBanner.value = null
    }

    suspend fun toggleBoost(enabled: Boolean) {
        repository.setBoostEnabled(enabled)
        if (enabled) {
            AudioBoostService.startOrUpdate(appContext)
        } else {
            AudioBoostService.stop(appContext)
        }
    }

    suspend fun resetToSafe() {
        val stored = repository.stateFlow.first()
        val detected = deviceMonitor.snapshot.value.activeDevice
        val current = resolveEffectiveProfile(detected, _manualOutputOverride.value, stored.profiles)
        val safeProfile = current.copy(
            boostPercent = DeviceAudioProfile.DEFAULT_SAFE_BOOST,
            cautionModeUnlocked = false,
            preset = AudioPreset.NORMAL,
            noiseReductionEnabled = true
        )
        repository.saveProfile(safeProfile)
        if (stored.boostEnabled) {
            AudioBoostService.startOrUpdate(appContext)
        }
    }

    companion object {
        @Volatile
        private var instance: ClearBoostRuntime? = null

        fun getInstance(context: Context): ClearBoostRuntime {
            return instance ?: synchronized(this) {
                instance ?: ClearBoostRuntime(context).also { instance = it }
            }
        }

        fun virtualDeviceIdForMode(mode: OutputMode): String = when (mode) {
            OutputMode.SPEAKER -> ConnectedAudioDevice.BUILTIN_SPEAKER.deviceId
            OutputMode.WIRED_HEADPHONE -> "wired:jack"
            OutputMode.TWS_BLUETOOTH -> "bt:default"
        }
    }
}
