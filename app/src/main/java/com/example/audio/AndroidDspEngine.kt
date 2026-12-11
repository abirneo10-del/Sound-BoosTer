package com.example.audio

import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import com.example.model.EngineStatus
import kotlin.math.roundToInt

/**
 * Manages real Android native audio effects on the global output mix (session 0)
 * and optionally on an in-app AudioTrack calibration session.
 *
 * Uses DynamicsProcessing (API 28+) for full Pre-EQ, 3-Band MBC + Noise Gate, and Brickwall Limiter.
 * Falls back cleanly to LoudnessEnhancer + Equalizer on API 24-27 or restricted audio HALs.
 */
class AndroidDspEngine {

    companion object {
        private const val TAG = "AndroidDspEngine"
        private const val GLOBAL_OUTPUT_MIX_SESSION = 0
        private const val PRIORITY = 0
    }

    private var globalDynamics: DynamicsProcessing? = null
    private var testDynamics: DynamicsProcessing? = null
    private var globalLoudness: LoudnessEnhancer? = null
    private var globalEqualizer: Equalizer? = null

    private var currentTestSessionId: Int = -1
    private var lastAppliedProfile: ComputedDspProfile? = null

    var engineStatus: EngineStatus = EngineStatus.STANDBY
        private set

    fun applyProfile(profile: ComputedDspProfile): EngineStatus {
        lastAppliedProfile = profile

        if (!profile.enabled) {
            disableEffects()
            engineStatus = EngineStatus.STANDBY
            return engineStatus
        }

        val status = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val globalOk = applyDynamicsToSession(GLOBAL_OUTPUT_MIX_SESSION, isTestSession = false, profile)
            if (currentTestSessionId > 0) {
                applyDynamicsToSession(currentTestSessionId, isTestSession = true, profile)
            }
            if (globalOk) {
                EngineStatus.ACTIVE_DYNAMICS
            } else {
                // Try LoudnessEnhancer fallback on session 0 if DynamicsProcessing session 0 is blocked
                if (applyLegacyEnhancer(GLOBAL_OUTPUT_MIX_SESSION, profile)) {
                    EngineStatus.ACTIVE_LEGACY_ENHANCER
                } else {
                    EngineStatus.HARDWARE_FALLBACK
                }
            }
        } else {
            if (applyLegacyEnhancer(GLOBAL_OUTPUT_MIX_SESSION, profile)) {
                EngineStatus.ACTIVE_LEGACY_ENHANCER
            } else {
                EngineStatus.HARDWARE_FALLBACK
            }
        }

        engineStatus = status
        return status
    }

    fun attachTestSession(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == currentTestSessionId) return
        releaseTestSession()
        currentTestSessionId = audioSessionId
        lastAppliedProfile?.let { profile ->
            if (profile.enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                applyDynamicsToSession(audioSessionId, isTestSession = true, profile)
            }
        }
    }

    fun releaseTestSession() {
        currentTestSessionId = -1
        runCatching { testDynamics?.release() }
        testDynamics = null
    }

    private fun disableEffects() {
        runCatching { globalDynamics?.enabled = false }
        runCatching { testDynamics?.enabled = false }
        runCatching { globalLoudness?.enabled = false }
        runCatching { globalEqualizer?.enabled = false }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun applyDynamicsToSession(
        sessionId: Int,
        isTestSession: Boolean,
        profile: ComputedDspProfile
    ): Boolean {
        return try {
            val existing = if (isTestSession) testDynamics else globalDynamics
            val dp = existing ?: createDynamicsProcessing(sessionId, profile).also { created ->
                if (isTestSession) {
                    testDynamics = created
                } else {
                    globalDynamics = created
                }
            }

            dp.setInputGainAllChannelsTo(profile.inputGainDb)

            val preEq = DynamicsProcessing.Eq(true, true, profile.eqBands.size)
            profile.eqBands.forEachIndexed { index, setting ->
                preEq.getBand(index).apply {
                    isEnabled = true
                    cutoffFrequency = setting.cutoffHz
                    gain = setting.gainDb
                }
            }
            dp.setPreEqAllChannelsTo(preEq)

            val mbc = DynamicsProcessing.Mbc(true, true, profile.mbcBands.size)
            profile.mbcBands.forEachIndexed { index, setting ->
                mbc.getBand(index).apply {
                    isEnabled = true
                    cutoffFrequency = setting.cutoffHz
                    threshold = setting.thresholdDb
                    ratio = setting.ratio
                    attackTime = setting.attackMs
                    releaseTime = setting.releaseMs
                    preGain = setting.preGainDb
                    postGain = setting.postGainDb
                    noiseGateThreshold = setting.noiseGateThresholdDb
                    expanderRatio = setting.expanderRatio
                    kneeWidth = setting.kneeWidthDb
                }
            }
            dp.setMbcAllChannelsTo(mbc)

            val limiter = DynamicsProcessing.Limiter(
                true,
                true,
                0,
                profile.limiter.attackMs,
                profile.limiter.releaseMs,
                profile.limiter.ratio,
                profile.limiter.thresholdDb,
                profile.limiter.postGainDb
            )
            dp.setLimiterAllChannelsTo(limiter)
            dp.enabled = profile.enabled
            true
        } catch (t: Throwable) {
            Log.w(TAG, "DynamicsProcessing unavailable on session $sessionId: ${t.message}")
            if (isTestSession) {
                runCatching { testDynamics?.release() }
                testDynamics = null
            } else {
                runCatching { globalDynamics?.release() }
                globalDynamics = null
            }
            false
        }
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createDynamicsProcessing(
        sessionId: Int,
        profile: ComputedDspProfile
    ): DynamicsProcessing {
        val builder = DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            2,
            true,
            profile.eqBands.size,
            true,
            profile.mbcBands.size,
            false,
            0,
            true
        )
        return DynamicsProcessing(PRIORITY, sessionId, builder.build())
    }

    private fun applyLegacyEnhancer(sessionId: Int, profile: ComputedDspProfile): Boolean {
        return try {
            val enhancer = globalLoudness ?: LoudnessEnhancer(sessionId).also {
                globalLoudness = it
            }
            // LoudnessEnhancer uses millibels (1 dB = 100 mB), capped for safety without limiter
            val safeTargetMb = (profile.inputGainDb * 85f).roundToInt().coerceIn(0, 1200)
            enhancer.setTargetGain(safeTargetMb)
            enhancer.enabled = profile.enabled

            // Apply coarse EQ shaping on API < 28 if supported
            runCatching {
                val eq = globalEqualizer ?: Equalizer(PRIORITY, sessionId).also {
                    globalEqualizer = it
                }
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                for (band in 0 until numBands) {
                    val centerHz = eq.getCenterFreq(band.toShort()) / 1000f
                    val closest = profile.eqBands.minByOrNull { kotlin.math.abs(it.cutoffHz - centerHz) }
                    val gainMb = ((closest?.gainDb ?: 0f) * 100f).roundToInt().coerceIn(minMb, maxMb)
                    eq.setBandLevel(band.toShort(), gainMb.toShort())
                }
                eq.enabled = profile.enabled
            }
            true
        } catch (t: Throwable) {
            Log.w(TAG, "LoudnessEnhancer unavailable on session $sessionId: ${t.message}")
            runCatching { globalLoudness?.release() }
            globalLoudness = null
            false
        }
    }

    fun release() {
        releaseTestSession()
        runCatching { globalDynamics?.release() }
        globalDynamics = null
        runCatching { globalLoudness?.release() }
        globalLoudness = null
        runCatching { globalEqualizer?.release() }
        globalEqualizer = null
        engineStatus = EngineStatus.STANDBY
    }
}
