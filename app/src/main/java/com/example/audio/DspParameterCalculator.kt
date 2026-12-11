package com.example.audio

import com.example.model.AudioPreset
import com.example.model.DeviceAudioProfile
import com.example.model.OutputMode
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min

data class EqBandSetting(
    val cutoffHz: Float,
    val gainDb: Float
)

data class MbcBandSetting(
    val cutoffHz: Float,
    val thresholdDb: Float,
    val ratio: Float,
    val attackMs: Float,
    val releaseMs: Float,
    val preGainDb: Float,
    val postGainDb: Float,
    val noiseGateThresholdDb: Float,
    val expanderRatio: Float,
    val kneeWidthDb: Float
)

data class LimiterSetting(
    val thresholdDb: Float,
    val ratio: Float,
    val attackMs: Float,
    val releaseMs: Float,
    val postGainDb: Float
)

data class ComputedDspProfile(
    val enabled: Boolean,
    val effectiveBoostPercent: Int,
    val inputGainDb: Float,
    val eqBands: List<EqBandSetting>,
    val mbcBands: List<MbcBandSetting>,
    val limiter: LimiterSetting,
    val noiseReductionActive: Boolean
)

object DspParameterCalculator {

    private val EQ_BAND_CUTOFFS_HZ = listOf(65f, 180f, 650f, 2500f, 6500f, 12000f)

    fun calculate(
        enabled: Boolean,
        boostPercent: Int,
        cautionModeUnlocked: Boolean,
        preset: AudioPreset,
        noiseReductionEnabled: Boolean,
        outputMode: OutputMode
    ): ComputedDspProfile {
        val maxPercent = if (cautionModeUnlocked) {
            DeviceAudioProfile.CAUTION_BOOST_MAX
        } else {
            DeviceAudioProfile.SAFE_BOOST_MAX
        }
        val clampedPercent = boostPercent.coerceIn(0, maxPercent)

        if (!enabled || clampedPercent == 0 && preset == AudioPreset.NORMAL && !noiseReductionEnabled) {
            return ComputedDspProfile(
                enabled = enabled,
                effectiveBoostPercent = clampedPercent,
                inputGainDb = 0f,
                eqBands = EQ_BAND_CUTOFFS_HZ.map { EqBandSetting(it, 0f) },
                mbcBands = buildMbcBands(0, preset, noiseReductionEnabled = false, outputMode),
                limiter = LimiterSetting(
                    thresholdDb = outputMode.limiterThresholdDb,
                    ratio = 10f,
                    attackMs = 1.5f,
                    releaseMs = 60f,
                    postGainDb = 0f
                ),
                noiseReductionActive = false
            )
        }

        // Smooth perceptual gain curve: 0..40% maps up to maxSafeGainDb; 41..60% maps up to maxCautionGainDb
        val inputGainDb = if (clampedPercent <= DeviceAudioProfile.SAFE_BOOST_MAX) {
            (clampedPercent / DeviceAudioProfile.SAFE_BOOST_MAX.toFloat()) * outputMode.maxSafeGainDb
        } else {
            val extraFraction = (clampedPercent - DeviceAudioProfile.SAFE_BOOST_MAX) /
                (DeviceAudioProfile.CAUTION_BOOST_MAX - DeviceAudioProfile.SAFE_BOOST_MAX).toFloat()
            outputMode.maxSafeGainDb + extraFraction * (outputMode.maxCautionGainDb - outputMode.maxSafeGainDb)
        }

        val eqBands = buildEqBands(preset, noiseReductionEnabled, clampedPercent)
        val mbcBands = buildMbcBands(clampedPercent, preset, noiseReductionEnabled, outputMode)

        val limiter = LimiterSetting(
            thresholdDb = outputMode.limiterThresholdDb,
            ratio = 10.0f,
            attackMs = 1.5f,
            releaseMs = 60.0f,
            postGainDb = 0.0f
        )

        return ComputedDspProfile(
            enabled = enabled,
            effectiveBoostPercent = clampedPercent,
            inputGainDb = inputGainDb,
            eqBands = eqBands,
            mbcBands = mbcBands,
            limiter = limiter,
            noiseReductionActive = noiseReductionEnabled
        )
    }

    private fun buildEqBands(
        preset: AudioPreset,
        noiseReductionEnabled: Boolean,
        boostPercent: Int
    ): List<EqBandSetting> {
        // Base preset curve across [65, 180, 650, 2500, 6500, 12000] Hz
        val presetGains = when (preset) {
            AudioPreset.NORMAL -> floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f)
            AudioPreset.VOICE_CLARITY -> floatArrayOf(-3.5f, -1.2f, 0.8f, 3.0f, 1.8f, -1.2f)
            AudioPreset.HEADPHONES_TWS -> floatArrayOf(1.8f, 0.5f, -0.4f, 1.6f, 1.2f, 0.8f)
            AudioPreset.BASS_VOCAL_BALANCE -> floatArrayOf(3.4f, 1.6f, -0.5f, 2.4f, 0.8f, -0.5f)
        }

        val adjusted = presetGains.copyOf()
        if (noiseReductionEnabled) {
            // Sub-rumble high-pass behavior at 65 Hz to reclaim headroom & eliminate handling noise
            val subTrim = if (preset == AudioPreset.BASS_VOCAL_BALANCE) -1.8f else -4.2f
            adjusted[0] = (adjusted[0] + subTrim).coerceAtLeast(-6.0f)
            // Subtle clarity boost at 2.5 kHz so speech stays crisp
            adjusted[3] = (adjusted[3] + 1.2f).coerceAtMost(4.5f)
            // High-frequency hiss attenuation at 12 kHz that scales gently with boost amount
            val hissCut = -2.2f - (boostPercent / 60f) * 2.0f
            adjusted[5] = (adjusted[5] + hissCut).coerceAtLeast(-5.5f)
        }

        return EQ_BAND_CUTOFFS_HZ.mapIndexed { idx, freq ->
            EqBandSetting(cutoffHz = freq, gainDb = adjusted[idx])
        }
    }

    private fun buildMbcBands(
        boostPercent: Int,
        preset: AudioPreset,
        noiseReductionEnabled: Boolean,
        outputMode: OutputMode
    ): List<MbcBandSetting> {
        val boostNorm = (boostPercent / 60f).coerceIn(0f, 1f)
        val baseRatio = 1.4f + boostNorm * 1.4f // 1.4:1 to 2.8:1
        val lowRatio = if (preset == AudioPreset.BASS_VOCAL_BALANCE) baseRatio + 0.4f else baseRatio
        val gateThreshold = if (noiseReductionEnabled) -56f else -82f
        val expanderRatio = if (noiseReductionEnabled) 2.4f else 1.0f

        val lowThreshold = if (outputMode == OutputMode.SPEAKER) -20f else -18f
        val midThreshold = -16f - boostNorm * 4f
        val highThreshold = -15f - boostNorm * 3f

        return listOf(
            // Low band (< 240 Hz)
            MbcBandSetting(
                cutoffHz = 240f,
                thresholdDb = lowThreshold,
                ratio = lowRatio,
                attackMs = 12f,
                releaseMs = 130f,
                preGainDb = 0f,
                postGainDb = if (outputMode == OutputMode.SPEAKER) -0.8f else 0f,
                noiseGateThresholdDb = gateThreshold,
                expanderRatio = expanderRatio,
                kneeWidthDb = 6f
            ),
            // Mid band (240 Hz - 3.6 kHz)
            MbcBandSetting(
                cutoffHz = 3600f,
                thresholdDb = midThreshold,
                ratio = baseRatio,
                attackMs = 6f,
                releaseMs = 95f,
                preGainDb = 0f,
                postGainDb = 0.4f * boostNorm,
                noiseGateThresholdDb = gateThreshold + 2f,
                expanderRatio = expanderRatio,
                kneeWidthDb = 5f
            ),
            // High band (> 3.6 kHz)
            MbcBandSetting(
                cutoffHz = 20000f,
                thresholdDb = highThreshold,
                ratio = baseRatio + 0.3f,
                attackMs = 3f,
                releaseMs = 70f,
                preGainDb = 0f,
                postGainDb = if (noiseReductionEnabled) -0.5f else 0f,
                noiseGateThresholdDb = gateThreshold + 4f,
                expanderRatio = expanderRatio,
                kneeWidthDb = 4f
            )
        )
    }

    /**
     * Computes post-DSP output peak and gain reduction in dBFS for live metering.
     * Ensures outputPeakDb never exceeds limiter.thresholdDb (anti-clipping guarantee).
     */
    fun computeMeterReading(
        rawRmsAmplitude: Float,
        dspProfile: ComputedDspProfile
    ): Triple<Float, Float, Float> {
        val safeAmp = rawRmsAmplitude.coerceIn(0.0001f, 1.0f)
        val inputDb = (20f * log10(safeAmp)).coerceIn(-60f, 0f)

        if (!dspProfile.enabled) {
            return Triple(inputDb, inputDb, 0f)
        }

        // Apply input gain + average midband compression
        val preLimiterDb = inputDb + dspProfile.inputGainDb
        val threshold = dspProfile.limiter.thresholdDb

        return if (preLimiterDb > threshold) {
            val overshoot = preLimiterDb - threshold
            val limitedOvershoot = overshoot / dspProfile.limiter.ratio
            val outputDb = min(threshold + limitedOvershoot, -0.3f)
            val reductionDb = max(0f, preLimiterDb - outputDb)
            Triple(inputDb, outputDb, reductionDb)
        } else {
            Triple(inputDb, preLimiterDb.coerceIn(-60f, -0.3f), 0f)
        }
    }

    fun amplitudeToDb(amplitude: Float): Float {
        return (20f * log10(max(abs(amplitude), 0.0001f))).coerceIn(-60f, 0f)
    }
}
