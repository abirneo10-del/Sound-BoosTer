package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.ClearBoostRuntime
import com.example.audio.ComputedDspProfile
import com.example.audio.DspParameterCalculator
import com.example.model.AudioPreset
import com.example.model.ConnectedAudioDevice
import com.example.model.DeviceAudioProfile
import com.example.model.DspMeterState
import com.example.model.EngineStatus
import com.example.model.OutputMode
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

data class SoundBoosterUiState(
    val boostEnabled: Boolean = false,
    val activeDevice: ConnectedAudioDevice = ConnectedAudioDevice.BUILTIN_SPEAKER,
    val connectedDevices: List<ConnectedAudioDevice> = listOf(ConnectedAudioDevice.BUILTIN_SPEAKER),
    val effectiveOutputMode: OutputMode = OutputMode.SPEAKER,
    val isManualModeOverride: Boolean = false,
    val activeProfile: DeviceAudioProfile = DeviceAudioProfile.defaultFor(ConnectedAudioDevice.BUILTIN_SPEAKER),
    val savedProfiles: List<DeviceAudioProfile> = emptyList(),
    val computedDsp: ComputedDspProfile = DspParameterCalculator.calculate(
        enabled = false,
        boostPercent = 20,
        cautionModeUnlocked = false,
        preset = AudioPreset.NORMAL,
        noiseReductionEnabled = true,
        outputMode = OutputMode.SPEAKER
    ),
    val meterState: DspMeterState = DspMeterState(),
    val autoAppliedBanner: String? = null,
    val mediaVolumeRatio: Float = 0.7f
)

class SoundBoosterViewModel(application: Application) : AndroidViewModel(application) {

    private val runtime = ClearBoostRuntime.getInstance(application)
    private val meterFlow = MutableStateFlow(DspMeterState())

    private data class CoreSnapshot(
        val hardware: com.example.audio.HardwareAudioSnapshot,
        val stored: com.example.data.StoredAppState,
        val manualOverride: OutputMode?
    )

    val uiState: StateFlow<SoundBoosterUiState> = combine(
        combine(
            runtime.deviceMonitor.snapshot,
            runtime.repository.stateFlow,
            runtime.manualOutputOverride
        ) { hardware, stored, manualOverride ->
            CoreSnapshot(hardware, stored, manualOverride)
        },
        runtime.currentComputedProfile,
        runtime.autoAppliedBanner,
        meterFlow
    ) { core, computed, banner, meter ->
        val activeProfile = runtime.resolveEffectiveProfile(
            detectedDevice = core.hardware.activeDevice,
            manualOverride = core.manualOverride,
            storedProfiles = core.stored.profiles
        )

        SoundBoosterUiState(
            boostEnabled = core.stored.boostEnabled,
            activeDevice = core.hardware.activeDevice,
            connectedDevices = core.hardware.connectedDevices,
            effectiveOutputMode = activeProfile.outputMode,
            isManualModeOverride = core.manualOverride != null,
            activeProfile = activeProfile,
            savedProfiles = core.stored.profiles.values.sortedByDescending { it.updatedAtMillis },
            computedDsp = computed,
            meterState = meter,
            autoAppliedBanner = banner,
            mediaVolumeRatio = core.hardware.mediaVolumeRatio
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SoundBoosterUiState()
    )

    init {
        startMeterLoop()
    }

    private fun startMeterLoop() {
        viewModelScope.launch {
            var phase = 0.0
            while (isActive) {
                val hardware = runtime.deviceMonitor.snapshot.value
                val testPlaying = runtime.calibrationPlayer.isPlaying.value
                val computed = runtime.currentComputedProfile.value
                val status = runtime.engineStatus.value

                val rawAmplitude = when {
                    testPlaying -> {
                        runtime.calibrationPlayer.rawRmsAmplitude.value.coerceAtLeast(0.08f)
                    }
                    hardware.isMediaPlaying -> {
                        // Derive realistic envelope modulated by current media volume ratio
                        phase += 0.35
                        val dynamicSwing = 0.62f + 0.25f * abs(sin(phase)).toFloat()
                        (hardware.mediaVolumeRatio * 0.48f * dynamicSwing).coerceIn(0.04f, 0.72f)
                    }
                    else -> {
                        // Subtle idle noise floor check (lower when Hiss Reduction is active)
                        if (computed.noiseReductionActive) 0.0025f else 0.006f
                    }
                }

                val (inputDb, outputPeakDb, gainReductionDb) =
                    DspParameterCalculator.computeMeterReading(rawAmplitude, computed)

                val limiterThreshold = computed.limiter.thresholdDb
                val limiterEngaged = computed.enabled && gainReductionDb > 0.15f
                val headroomDb = (0f - outputPeakDb).coerceAtLeast(0f)

                meterFlow.value = DspMeterState(
                    inputLevelDb = inputDb,
                    outputPeakDb = outputPeakDb,
                    gainReductionDb = gainReductionDb,
                    headroomDb = headroomDb,
                    isMediaPlaying = hardware.isMediaPlaying,
                    isTestTonePlaying = testPlaying,
                    limiterEngaged = limiterEngaged,
                    engineStatus = status
                )
                delay(65L)
                phase = (phase + 0.12) % (2 * PI)
            }
        }
    }

    fun onToggleBoost(enabled: Boolean) {
        viewModelScope.launch {
            runtime.toggleBoost(enabled)
        }
    }

    fun onBoostPercentChanged(percent: Int) {
        viewModelScope.launch {
            val current = uiState.value.activeProfile
            val max = if (current.cautionModeUnlocked) {
                DeviceAudioProfile.CAUTION_BOOST_MAX
            } else {
                DeviceAudioProfile.SAFE_BOOST_MAX
            }
            val updated = current.copy(boostPercent = percent.coerceIn(0, max))
            runtime.repository.saveProfile(updated)
        }
    }

    fun onCautionModeChanged(unlocked: Boolean) {
        viewModelScope.launch {
            val current = uiState.value.activeProfile
            val clampedBoost = if (!unlocked) {
                current.boostPercent.coerceAtMost(DeviceAudioProfile.SAFE_BOOST_MAX)
            } else {
                current.boostPercent
            }
            val updated = current.copy(
                cautionModeUnlocked = unlocked,
                boostPercent = clampedBoost
            )
            runtime.repository.saveProfile(updated)
        }
    }

    fun onPresetSelected(preset: AudioPreset) {
        viewModelScope.launch {
            val current = uiState.value.activeProfile
            runtime.repository.saveProfile(current.copy(preset = preset))
        }
    }

    fun onNoiseReductionChanged(enabled: Boolean) {
        viewModelScope.launch {
            val current = uiState.value.activeProfile
            runtime.repository.saveProfile(current.copy(noiseReductionEnabled = enabled))
        }
    }

    fun onOutputModeSelected(mode: OutputMode) {
        runtime.setManualOutputOverride(mode)
    }

    fun onResetSafe() {
        viewModelScope.launch {
            runtime.resetToSafe()
        }
    }

    fun onToggleTestAudio() {
        runtime.calibrationPlayer.toggle()
    }

    fun onToggleDeviceAutoApply(deviceId: String, enabled: Boolean) {
        viewModelScope.launch {
            val stored = runtime.repository.stateFlow.first()
            val target = stored.profiles[deviceId] ?: return@launch
            runtime.repository.saveProfile(target.copy(autoApplyEnabled = enabled))
        }
    }

    fun onApplySavedProfile(profile: DeviceAudioProfile) {
        viewModelScope.launch {
            runtime.setManualOutputOverride(profile.outputMode)
            val targetId = ClearBoostRuntime.virtualDeviceIdForMode(profile.outputMode)
            val hardwareDevice = runtime.deviceMonitor.snapshot.value.activeDevice
            val saveTarget = if (hardwareDevice.deviceId == profile.deviceId) {
                profile
            } else {
                profile.copy(deviceId = targetId)
            }
            runtime.repository.saveProfile(saveTarget)
        }
    }

    fun onDeleteSavedProfile(deviceId: String) {
        viewModelScope.launch {
            runtime.repository.deleteProfile(deviceId)
        }
    }

    fun onDismissAutoAppliedBanner() {
        runtime.dismissAutoAppliedBanner()
    }

    fun onRefreshHardwareDevices() {
        runtime.deviceMonitor.refreshSnapshot()
    }

    override fun onCleared() {
        runtime.calibrationPlayer.stop()
        super.onCleared()
    }
}
