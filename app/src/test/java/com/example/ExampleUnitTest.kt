package com.example

import com.example.audio.DspParameterCalculator
import com.example.model.AudioPreset
import com.example.model.ConnectedAudioDevice
import com.example.model.DeviceAudioProfile
import com.example.model.OutputMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `safe mode clamps boost at 40 percent`() {
        val profile = DspParameterCalculator.calculate(
            enabled = true,
            boostPercent = 58,
            cautionModeUnlocked = false,
            preset = AudioPreset.NORMAL,
            noiseReductionEnabled = true,
            outputMode = OutputMode.TWS_BLUETOOTH
        )
        assertEquals(40, profile.effectiveBoostPercent)
        assertEquals(OutputMode.TWS_BLUETOOTH.maxSafeGainDb, profile.inputGainDb, 0.01f)
    }

    @Test
    fun `caution mode unlocks up to 60 percent`() {
        val profile = DspParameterCalculator.calculate(
            enabled = true,
            boostPercent = 60,
            cautionModeUnlocked = true,
            preset = AudioPreset.HEADPHONES_TWS,
            noiseReductionEnabled = true,
            outputMode = OutputMode.WIRED_HEADPHONE
        )
        assertEquals(60, profile.effectiveBoostPercent)
        assertEquals(OutputMode.WIRED_HEADPHONE.maxCautionGainDb, profile.inputGainDb, 0.01f)
    }

    @Test
    fun `brickwall limiter prevents output peak from clipping at high boost`() {
        val profile = DspParameterCalculator.calculate(
            enabled = true,
            boostPercent = 60,
            cautionModeUnlocked = true,
            preset = AudioPreset.BASS_VOCAL_BALANCE,
            noiseReductionEnabled = true,
            outputMode = OutputMode.SPEAKER
        )
        val (_, outputPeakDb, gainReductionDb) =
            DspParameterCalculator.computeMeterReading(rawRmsAmplitude = 0.85f, dspProfile = profile)

        assertTrue("Output peak $outputPeakDb must remain below 0 dBFS", outputPeakDb < 0f)
        assertTrue("Limiter should engage with positive gain reduction", gainReductionDb > 0f)
    }

    @Test
    fun `noise reduction applies sub-rumble trim, hiss cut, and noise gate`() {
        val withNoiseControl = DspParameterCalculator.calculate(
            enabled = true,
            boostPercent = 30,
            cautionModeUnlocked = false,
            preset = AudioPreset.NORMAL,
            noiseReductionEnabled = true,
            outputMode = OutputMode.WIRED_HEADPHONE
        )
        val withoutNoiseControl = DspParameterCalculator.calculate(
            enabled = true,
            boostPercent = 30,
            cautionModeUnlocked = false,
            preset = AudioPreset.NORMAL,
            noiseReductionEnabled = false,
            outputMode = OutputMode.WIRED_HEADPHONE
        )

        assertTrue(withNoiseControl.eqBands.first().gainDb < withoutNoiseControl.eqBands.first().gainDb)
        assertTrue(withNoiseControl.eqBands.last().gainDb < withoutNoiseControl.eqBands.last().gainDb)
        assertTrue(
            withNoiseControl.mbcBands.first().noiseGateThresholdDb >
                withoutNoiseControl.mbcBands.first().noiseGateThresholdDb
        )
    }

    @Test
    fun `device default profiles match output hardware`() {
        val tws = ConnectedAudioDevice("bt:pixel_buds", "Pixel Buds Pro", OutputMode.TWS_BLUETOOTH, true)
        val profile = DeviceAudioProfile.defaultFor(tws)
        assertEquals(AudioPreset.HEADPHONES_TWS, profile.preset)
        assertTrue(profile.autoApplyEnabled)
    }
}
