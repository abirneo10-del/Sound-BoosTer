package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.DeviceProfileRepository
import com.example.model.AudioPreset
import com.example.model.ConnectedAudioDevice
import com.example.model.DeviceAudioProfile
import com.example.model.OutputMode
import com.example.ui.SoundBoosterScreen
import com.example.ui.theme.ClearBoostTheme
import com.example.viewmodel.SoundBoosterUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `read string from context matches ClearBoost`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("ClearBoost", appName)
    }

    @Test
    fun `device profiles JSON round trip preserves per-device boost and preset`() {
        val twsProfile = DeviceAudioProfile(
            deviceId = "bt:sony_wh1000xm5",
            deviceName = "WH-1000XM5",
            outputMode = OutputMode.TWS_BLUETOOTH,
            boostPercent = 34,
            cautionModeUnlocked = false,
            preset = AudioPreset.BASS_VOCAL_BALANCE,
            noiseReductionEnabled = true,
            autoApplyEnabled = true
        )
        val json = DeviceProfileRepository.serializeProfiles(listOf(twsProfile))
        val parsed = DeviceProfileRepository.parseProfiles(json)
        val restored = parsed["bt:sony_wh1000xm5"]
        assertEquals(34, restored?.boostPercent)
        assertEquals(AudioPreset.BASS_VOCAL_BALANCE, restored?.preset)
        assertEquals(OutputMode.TWS_BLUETOOTH, restored?.outputMode)
        assertTrue(restored?.autoApplyEnabled == true)
    }

    @Test
    fun `main screen renders key controls and toggles boost`() {
        var toggledState = false
        val fakeDevice = ConnectedAudioDevice(
            deviceId = "bt:pixel_buds_pro",
            displayName = "Pixel Buds Pro",
            outputMode = OutputMode.TWS_BLUETOOTH,
            isHardwareDetected = true
        )
        val state = SoundBoosterUiState(
            boostEnabled = false,
            activeDevice = fakeDevice,
            activeProfile = DeviceAudioProfile.defaultFor(fakeDevice),
            effectiveOutputMode = OutputMode.TWS_BLUETOOTH
        )

        composeTestRule.setContent {
            ClearBoostTheme {
                SoundBoosterScreen(
                    uiState = state,
                    needsBluetoothPermission = false,
                    onRequestBluetoothPermission = {},
                    onToggleBoost = { toggledState = it },
                    onBoostPercentChanged = {},
                    onCautionModeChanged = {},
                    onPresetSelected = {},
                    onNoiseReductionChanged = {},
                    onOutputModeSelected = {},
                    onResetSafe = {},
                    onToggleTestAudio = {},
                    onToggleDeviceAutoApply = { _, _ -> },
                    onApplySavedProfile = {},
                    onDeleteSavedProfile = {},
                    onDismissAutoAppliedBanner = {}
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("master_boost_toggle").assertIsDisplayed()
        composeTestRule.onNodeWithTag("gain_control_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("peak_meter_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("preset_selector").assertIsDisplayed()

        composeTestRule.onNodeWithTag("master_boost_toggle").performClick()
        assertTrue(toggledState)
    }
}
