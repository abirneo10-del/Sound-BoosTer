package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AudioPreset
import com.example.model.DeviceAudioProfile
import com.example.model.OutputMode
import com.example.ui.components.GainControlCard
import com.example.ui.components.LiquidGlassBackdrop
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.MasterBoostHeroCard
import com.example.ui.components.NoiseReductionCard
import com.example.ui.components.OutputDeviceCard
import com.example.ui.components.PeakMeterCard
import com.example.ui.components.PresetSelectorCard
import com.example.ui.components.SafetyNoticeCard
import com.example.ui.components.SavedDeviceProfilesSheet
import com.example.ui.components.StudioHeaderBar
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanSafe
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.TextPrimary
import com.example.viewmodel.SoundBoosterUiState

@Composable
fun SoundBoosterScreen(
    uiState: SoundBoosterUiState,
    needsBluetoothPermission: Boolean,
    onRequestBluetoothPermission: () -> Unit,
    onToggleBoost: (Boolean) -> Unit,
    onBoostPercentChanged: (Int) -> Unit,
    onCautionModeChanged: (Boolean) -> Unit,
    onPresetSelected: (AudioPreset) -> Unit,
    onNoiseReductionChanged: (Boolean) -> Unit,
    onOutputModeSelected: (OutputMode) -> Unit,
    onResetSafe: () -> Unit,
    onToggleTestAudio: () -> Unit,
    onToggleDeviceAutoApply: (String, Boolean) -> Unit,
    onApplySavedProfile: (DeviceAudioProfile) -> Unit,
    onDeleteSavedProfile: (String) -> Unit,
    onDismissAutoAppliedBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDevicesSheet by remember { mutableStateOf(false) }
    val cautionActive = uiState.boostEnabled &&
        uiState.activeProfile.boostPercent > DeviceAudioProfile.SAFE_BOOST_MAX

    Box(modifier = modifier.fillMaxSize()) {
        // Living fluid refractive ambient light layer beneath translucent glass cards
        LiquidGlassBackdrop(
            boostEnabled = uiState.boostEnabled,
            cautionActive = cautionActive
        )

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0)
        ) { innerPadding ->
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .windowInsetsPadding(WindowInsets.statusBars)
            ) {
                val isWideScreen = maxWidth >= 680.dp
                val scrollState = rememberScrollState()

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = if (isWideScreen) 1080.dp else 600.dp)
                            .fillMaxWidth()
                            .verticalScroll(scrollState)
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StudioHeaderBar(
                            engineStatus = uiState.meterState.engineStatus,
                            boostEnabled = uiState.boostEnabled,
                            savedDeviceCount = uiState.savedProfiles.size,
                            onResetSafe = onResetSafe,
                            onOpenDevices = { showDevicesSheet = true }
                        )

                        AnimatedVisibility(
                            visible = uiState.autoAppliedBanner != null,
                            enter = fadeIn() + slideInVertically { -it / 2 },
                            exit = fadeOut() + slideOutVertically { -it / 2 }
                        ) {
                            uiState.autoAppliedBanner?.let { bannerText ->
                                LiquidGlassCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("auto_applied_banner"),
                                    shape = RoundedCornerShape(14.dp),
                                    cornerRadius = 14.dp,
                                    accentTint = CyanSafe,
                                    accentStrength = 0.22f
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.BluetoothConnected,
                                            contentDescription = null,
                                            tint = CyanGlow,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = bannerText,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(
                                            onClick = onDismissAutoAppliedBanner,
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Dismiss notification",
                                                tint = CyanGlow,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (isWideScreen) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    MasterBoostHeroCard(
                                        boostEnabled = uiState.boostEnabled,
                                        activeProfile = uiState.activeProfile,
                                        computedDsp = uiState.computedDsp,
                                        onToggleBoost = onToggleBoost
                                    )
                                    GainControlCard(
                                        boostPercent = uiState.activeProfile.boostPercent,
                                        cautionModeUnlocked = uiState.activeProfile.cautionModeUnlocked,
                                        outputMode = uiState.effectiveOutputMode,
                                        onBoostChange = onBoostPercentChanged,
                                        onCautionModeChange = onCautionModeChanged
                                    )
                                    PeakMeterCard(
                                        meterState = uiState.meterState,
                                        boostEnabled = uiState.boostEnabled,
                                        onToggleTestAudio = onToggleTestAudio
                                    )
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    OutputDeviceCard(
                                        activeDevice = uiState.activeDevice,
                                        effectiveOutputMode = uiState.effectiveOutputMode,
                                        isManualModeOverride = uiState.isManualModeOverride,
                                        needsBluetoothPermission = needsBluetoothPermission,
                                        onRequestBluetoothPermission = onRequestBluetoothPermission,
                                        onSelectOutputMode = onOutputModeSelected
                                    )
                                    NoiseReductionCard(
                                        enabled = uiState.activeProfile.noiseReductionEnabled,
                                        onToggle = onNoiseReductionChanged
                                    )
                                    PresetSelectorCard(
                                        selectedPreset = uiState.activeProfile.preset,
                                        noiseReductionEnabled = uiState.activeProfile.noiseReductionEnabled,
                                        boostPercent = uiState.activeProfile.boostPercent,
                                        cautionModeUnlocked = uiState.activeProfile.cautionModeUnlocked,
                                        outputMode = uiState.effectiveOutputMode,
                                        onSelectPreset = onPresetSelected
                                    )
                                    SafetyNoticeCard(cautionActive = cautionActive)
                                }
                            }
                        } else {
                            MasterBoostHeroCard(
                                boostEnabled = uiState.boostEnabled,
                                activeProfile = uiState.activeProfile,
                                computedDsp = uiState.computedDsp,
                                onToggleBoost = onToggleBoost
                            )
                            OutputDeviceCard(
                                activeDevice = uiState.activeDevice,
                                effectiveOutputMode = uiState.effectiveOutputMode,
                                isManualModeOverride = uiState.isManualModeOverride,
                                needsBluetoothPermission = needsBluetoothPermission,
                                onRequestBluetoothPermission = onRequestBluetoothPermission,
                                onSelectOutputMode = onOutputModeSelected
                            )
                            GainControlCard(
                                boostPercent = uiState.activeProfile.boostPercent,
                                cautionModeUnlocked = uiState.activeProfile.cautionModeUnlocked,
                                outputMode = uiState.effectiveOutputMode,
                                onBoostChange = onBoostPercentChanged,
                                onCautionModeChange = onCautionModeChanged
                            )
                            PeakMeterCard(
                                meterState = uiState.meterState,
                                boostEnabled = uiState.boostEnabled,
                                onToggleTestAudio = onToggleTestAudio
                            )
                            NoiseReductionCard(
                                enabled = uiState.activeProfile.noiseReductionEnabled,
                                onToggle = onNoiseReductionChanged
                            )
                            PresetSelectorCard(
                                selectedPreset = uiState.activeProfile.preset,
                                noiseReductionEnabled = uiState.activeProfile.noiseReductionEnabled,
                                boostPercent = uiState.activeProfile.boostPercent,
                                cautionModeUnlocked = uiState.activeProfile.cautionModeUnlocked,
                                outputMode = uiState.effectiveOutputMode,
                                onSelectPreset = onPresetSelected
                            )
                            SafetyNoticeCard(cautionActive = cautionActive)
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        }
    }

    if (showDevicesSheet) {
        SavedDeviceProfilesSheet(
            profiles = uiState.savedProfiles,
            activeDeviceId = uiState.activeDevice.deviceId,
            onDismiss = { showDevicesSheet = false },
            onToggleAutoApply = onToggleDeviceAutoApply,
            onApplyProfile = onApplySavedProfile,
            onDeleteProfile = onDeleteSavedProfile
        )
    }
}
