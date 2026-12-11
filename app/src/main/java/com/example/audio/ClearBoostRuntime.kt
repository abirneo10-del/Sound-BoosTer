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
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Shared runtime coordinator keeping DSP state, device-awareness auto-apply,
 * debounced DataStore persistence, and AudioBoostService notification actions synchronized.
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

    private val _previewProfileId = MutableStateFlow<String?>(null)
    val previewProfileId: StateFlow<String?> = _previewProfileId.asStateFlow()

    // Instant in-memory slider boost state so dragging feels 0-latency without disk I/O jank
    private val _liveBoostOverride = MutableStateFlow<Pair<String, Int>?>(null)
    val liveBoostOverride: StateFlow<Pair<String, Int>?> = _liveBoostOverride.asStateFlow()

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
    private var suppressedAutoApplyDeviceId: String? = null
    private var sliderPersistJob: Job? = null

    init {
        deviceMonitor.start()

        scope.launch {
            combine(
                combine(
                    deviceMonitor.snapshot,
                    repository.stateFlow,
                    _manualOutputOverride
                ) { hardware, stored, manualOverride ->
                    Triple(hardware, stored, manualOverride)
                },
                _previewProfileId,
                _liveBoostOverride
            ) { (hardware, stored, manualOverride), previewId, liveBoost ->
                val detectedDevice = hardware.activeDevice

                // Handle automatic device-change detection & per-device profile auto-apply
                if (detectedDevice.deviceId != lastHandledDeviceId) {
                    val previousDeviceId = lastHandledDeviceId
                    lastHandledDeviceId = detectedDevice.deviceId
                    _liveBoostOverride.value = null

                    if (previousDeviceId != null) {
                        _manualOutputOverride.value = null
                        _previewProfileId.value = null
                    }

                    val existingProfile = stored.profiles[detectedDevice.deviceId]
                    if (existingProfile == null) {
                        suppressedAutoApplyDeviceId = null
                        val initialProfile = DeviceAudioProfile.defaultFor(detectedDevice)
                        repository.saveProfile(initialProfile)
                        if (previousDeviceId != null) {
                            _autoAppliedBanner.value =
                                "New device profile saved for ${detectedDevice.displayName}"
                        }
                    } else if (existingProfile.autoApplyEnabled) {
                        suppressedAutoApplyDeviceId = null
                        if (previousDeviceId != null) {
                            _autoAppliedBanner.value =
                                "Auto-applied ${existingProfile.deviceName}: +${existingProfile.boostPercent}% · ${existingProfile.preset.label}"
                        }
                    } else {
                        suppressedAutoApplyDeviceId = detectedDevice.deviceId
                    }
                    repository.setLastActiveDeviceId(detectedDevice.deviceId)
                }

                val activeProfile = resolveEffectiveProfile(
                    detectedDevice = detectedDevice,
                    manualOverride = _manualOutputOverride.value,
                    previewProfileId = previewId,
                    storedProfiles = stored.profiles,
                    liveBoostOverride = liveBoost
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
            }.collect {}
        }
    }

    fun resolveEffectiveProfile(
        detectedDevice: ConnectedAudioDevice,
        manualOverride: OutputMode?,
        previewProfileId: String? = _previewProfileId.value,
        storedProfiles: Map<String, DeviceAudioProfile>,
        liveBoostOverride: Pair<String, Int>? = _liveBoostOverride.value
    ): DeviceAudioProfile {
        val baseProfile = when {
            previewProfileId != null && storedProfiles[previewProfileId] != null -> {
                storedProfiles.getValue(previewProfileId)
            }
            manualOverride != null && manualOverride != detectedDevice.outputMode -> {
                val modeProfileKey = virtualDeviceIdForMode(manualOverride)
                storedProfiles[modeProfileKey] ?: DeviceAudioProfile.defaultFor(
                    ConnectedAudioDevice(
                        deviceId = modeProfileKey,
                        displayName = manualOverride.label,
                        outputMode = manualOverride,
                        isHardwareDetected = false
                    )
                )
            }
            suppressedAutoApplyDeviceId == detectedDevice.deviceId -> {
                val saved = storedProfiles[detectedDevice.deviceId]
                DeviceAudioProfile.defaultFor(detectedDevice).copy(
                    autoApplyEnabled = saved?.autoApplyEnabled ?: false
                )
            }
            else -> {
                storedProfiles[detectedDevice.deviceId]
                    ?: DeviceAudioProfile.defaultFor(detectedDevice)
            }
        }

        return if (liveBoostOverride != null && liveBoostOverride.first == baseProfile.deviceId) {
            val max = if (baseProfile.cautionModeUnlocked) {
                DeviceAudioProfile.CAUTION_BOOST_MAX
            } else {
                DeviceAudioProfile.SAFE_BOOST_MAX
            }
            baseProfile.copy(boostPercent = liveBoostOverride.second.coerceIn(0, max))
        } else {
            baseProfile
        }
    }

    fun updateBoostLive(profile: DeviceAudioProfile, percent: Int) {
        val max = if (profile.cautionModeUnlocked) {
            DeviceAudioProfile.CAUTION_BOOST_MAX
        } else {
            DeviceAudioProfile.SAFE_BOOST_MAX
        }
        val clamped = percent.coerceIn(0, max)
        suppressedAutoApplyDeviceId = null
        _liveBoostOverride.value = profile.deviceId to clamped

        sliderPersistJob?.cancel()
        sliderPersistJob = scope.launch {
            delay(120L)
            repository.saveProfile(profile.copy(boostPercent = clamped))
            _liveBoostOverride.value = null
        }
    }

    fun setManualOutputOverride(mode: OutputMode?) {
        _previewProfileId.value = null
        val hardwareMode = deviceMonitor.snapshot.value.activeDevice.outputMode
        _manualOutputOverride.value = if (mode == hardwareMode) null else mode
    }

    fun previewSavedProfile(profile: DeviceAudioProfile) {
        val detectedId = deviceMonitor.snapshot.value.activeDevice.deviceId
        if (profile.deviceId == detectedId) {
            suppressedAutoApplyDeviceId = null
            _manualOutputOverride.value = null
            _previewProfileId.value = null
        } else {
            _manualOutputOverride.value = profile.outputMode
            _previewProfileId.value = profile.deviceId
        }
    }

    fun clearSuppressionIfMatching(deviceId: String) {
        if (suppressedAutoApplyDeviceId == deviceId) {
            suppressedAutoApplyDeviceId = null
        }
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
        sliderPersistJob?.cancel()
        _liveBoostOverride.value = null
        val stored = repository.stateFlow.first()
        val detected = deviceMonitor.snapshot.value.activeDevice
        val current = resolveEffectiveProfile(
            detectedDevice = detected,
            manualOverride = _manualOutputOverride.value,
            previewProfileId = _previewProfileId.value,
            storedProfiles = stored.profiles,
            liveBoostOverride = null
        )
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
