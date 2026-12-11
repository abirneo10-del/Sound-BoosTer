package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.BluetoothAudio
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.audio.ComputedDspProfile
import com.example.audio.DspParameterCalculator
import com.example.model.AudioPreset
import com.example.model.ConnectedAudioDevice
import com.example.model.DeviceAudioProfile
import com.example.model.DspMeterState
import com.example.model.EngineStatus
import com.example.model.OutputMode
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.AmberCautionContainer
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanSafe
import com.example.ui.theme.CyanSafeDim
import com.example.ui.theme.EmeraldClean
import com.example.ui.theme.GlassSpecularBright
import com.example.ui.theme.SkyDetail
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioSurfaceElevated
import com.example.ui.theme.StudioSurfaceHighlight
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun StudioHeaderBar(
    engineStatus: EngineStatus,
    boostEnabled: Boolean,
    savedDeviceCount: Int,
    onResetSafe: () -> Unit,
    onOpenDevices: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                LiquidGlassPill(
                    selected = boostEnabled,
                    accentColor = CyanSafe,
                    cornerRadius = 9.dp
                ) {
                    Text(
                        text = if (boostEnabled) "LIVE DSP" else "STANDBY",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (boostEnabled) CyanGlow else TextSecondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = engineStatus.label,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidGlassPill(
                onClick = onOpenDevices,
                accentColor = CyanSafe,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_devices_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Devices,
                        contentDescription = "Saved audio devices",
                        modifier = Modifier.size(16.dp),
                        tint = CyanGlow
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = savedDeviceCount.toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = TextPrimary
                    )
                }
            }

            LiquidGlassPill(
                onClick = onResetSafe,
                accentColor = AmberCaution,
                cornerRadius = 14.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("reset_safe_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.RestartAlt,
                        contentDescription = stringResource(R.string.reset_safe),
                        modifier = Modifier.size(16.dp),
                        tint = AmberCaution
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Safe",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun MasterBoostHeroCard(
    boostEnabled: Boolean,
    activeProfile: DeviceAudioProfile,
    computedDsp: ComputedDspProfile,
    onToggleBoost: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val isCautionBoost = activeProfile.boostPercent > DeviceAudioProfile.SAFE_BOOST_MAX
    val accentColor by animateColorAsState(
        targetValue = when {
            !boostEnabled -> SkyDetail.copy(alpha = 0.7f)
            isCautionBoost -> AmberCaution
            else -> CyanSafe
        },
        label = "masterAccentColor"
    )

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        accentTint = if (boostEnabled) accentColor else null,
        accentStrength = if (boostEnabled) 0.22f else 0.06f
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(if (boostEnabled) accentColor else TextMuted)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (boostEnabled) {
                            stringResource(R.string.boost_active)
                        } else {
                            stringResource(R.string.boost_bypassed)
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (boostEnabled) accentColor else TextSecondary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = "+${activeProfile.boostPercent}%",
                        style = MaterialTheme.typography.displayLarge,
                        color = if (boostEnabled) TextPrimary else TextSecondary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = String.format(Locale.US, "+%.1f dB", computedDsp.inputGainDb),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (boostEnabled) accentColor else TextMuted,
                        modifier = Modifier.padding(bottom = 10.dp)
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = "${activeProfile.deviceName} · ${activeProfile.preset.label}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Refractive Liquid Glass Power Orb with Touch & Glow Halo
            val orbBorderBrush = Brush.linearGradient(
                colors = if (boostEnabled) {
                    listOf(Color.White.copy(alpha = 0.9f), accentColor, accentColor.copy(alpha = 0.5f))
                } else {
                    listOf(GlassSpecularBright, Color.White.copy(alpha = 0.14f), GlassSpecularBright)
                }
            )
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .drawBehind {
                        if (boostEnabled) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        accentColor.copy(alpha = 0.42f),
                                        accentColor.copy(alpha = 0.12f),
                                        Color.Transparent
                                    )
                                ),
                                radius = size.minDimension * 0.62f
                            )
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(78.dp)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(
                            if (boostEnabled) {
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.42f),
                                        accentColor,
                                        accentColor.copy(alpha = 0.72f)
                                    ),
                                    center = Offset(28f, 24f),
                                    radius = 95f
                                )
                            } else {
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.18f),
                                        Color(0x88131B2B)
                                    )
                                )
                            }
                        )
                        .border(BorderStroke(1.5.dp, orbBorderBrush), CircleShape)
                        .touchAndGlow(
                            glowColor = if (boostEnabled) Color.White else accentColor,
                            cornerRadius = 39.dp,
                            enablePressScale = true,
                            glowIntensity = 0.55f
                        )
                        .clickable { onToggleBoost(!boostEnabled) }
                        .testTag("master_boost_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PowerSettingsNew,
                        contentDescription = if (boostEnabled) {
                            stringResource(R.string.boost_toggle_on)
                        } else {
                            stringResource(R.string.boost_toggle_off)
                        },
                        modifier = Modifier.size(34.dp),
                        tint = if (boostEnabled) StudioObsidian else TextPrimary
                    )
                }
            }
        }
    }
}

@Composable
fun GainControlCard(
    boostPercent: Int,
    cautionModeUnlocked: Boolean,
    outputMode: OutputMode,
    onBoostChange: (Int) -> Unit,
    onCautionModeChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val maxRange = if (cautionModeUnlocked) {
        DeviceAudioProfile.CAUTION_BOOST_MAX
    } else {
        DeviceAudioProfile.SAFE_BOOST_MAX
    }
    val inCautionZone = boostPercent > DeviceAudioProfile.SAFE_BOOST_MAX
    val sliderColor = if (inCautionZone) AmberCaution else CyanSafe

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("gain_control_card"),
        accentTint = if (inCautionZone) AmberCaution else null,
        accentStrength = 0.14f
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.VolumeUp,
                        contentDescription = null,
                        tint = sliderColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Clean Gain Boost",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                LiquidGlassPill(
                    selected = true,
                    accentColor = if (inCautionZone) AmberCaution else CyanSafe,
                    cornerRadius = 9.dp
                ) {
                    Text(
                        text = if (inCautionZone) "CAUTION 41–60%" else "SAFE 0–40%",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (inCautionZone) AmberCaution else CyanGlow,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val sliderProgress = (boostPercent / maxRange.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .touchAndGlow(
                        glowColor = sliderColor,
                        cornerRadius = 16.dp,
                        enablePressScale = false,
                        glowIntensity = 0.38f
                    )
                    .drawBehind {
                        if (sliderProgress > 0.02f) {
                            val glowX = (size.width * sliderProgress).coerceIn(16.dp.toPx(), size.width - 16.dp.toPx())
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        sliderColor.copy(alpha = 0.30f),
                                        Color.Transparent
                                    ),
                                    center = Offset(glowX, size.height / 2f),
                                    radius = 48.dp.toPx()
                                ),
                                center = Offset(glowX, size.height / 2f),
                                radius = 48.dp.toPx()
                            )
                        }
                    }
                    .padding(horizontal = 4.dp)
            ) {
                Slider(
                    value = boostPercent.toFloat(),
                    onValueChange = { onBoostChange(it.roundToInt()) },
                    valueRange = 0f..maxRange.toFloat(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("boost_slider"),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = sliderColor,
                        inactiveTrackColor = Color.White.copy(alpha = 0.12f)
                    )
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "0% Flat",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
                Text(
                    text = "Limiter ${outputMode.limiterThresholdDb} dBFS",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = "+$maxRange% Max",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (cautionModeUnlocked) AmberCaution else CyanSafe
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val quickSteps = if (cautionModeUnlocked) {
                    listOf(0, 20, 40, 55)
                } else {
                    listOf(0, 15, 25, 40)
                }
                quickSteps.forEach { step ->
                    val selected = boostPercent == step
                    val stepAccent = if (step > DeviceAudioProfile.SAFE_BOOST_MAX) {
                        AmberCaution
                    } else {
                        CyanSafe
                    }
                    LiquidGlassPill(
                        onClick = { onBoostChange(step) },
                        selected = selected,
                        accentColor = stepAccent,
                        cornerRadius = 12.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_boost_$step")
                    ) {
                        Box(
                            modifier = Modifier.matchParentSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+$step%",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) stepAccent else TextSecondary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            LiquidGlassPill(
                onClick = { onCautionModeChange(!cautionModeUnlocked) },
                selected = cautionModeUnlocked,
                accentColor = AmberCaution,
                cornerRadius = 14.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.caution_mode_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (cautionModeUnlocked) AmberCaution else TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.caution_mode_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = cautionModeUnlocked,
                        onCheckedChange = onCautionModeChange,
                        modifier = Modifier.testTag("caution_mode_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = StudioObsidian,
                            checkedTrackColor = AmberCaution,
                            uncheckedThumbColor = TextSecondary,
                            uncheckedTrackColor = StudioSurfaceHighlight
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun PeakMeterCard(
    meterState: DspMeterState,
    boostEnabled: Boolean,
    onToggleTestAudio: () -> Unit,
    modifier: Modifier = Modifier
) {
    val normalizedPeak = ((meterState.outputPeakDb + 48f) / 48f).coerceIn(0f, 1f)
    val animatedLevel by animateFloatAsState(
        targetValue = normalizedPeak,
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "peakMeterLevel"
    )

    var peakHold by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(normalizedPeak) {
        if (normalizedPeak >= peakHold) {
            peakHold = normalizedPeak
        } else {
            peakHold = (peakHold - 0.025f).coerceAtLeast(normalizedPeak)
        }
    }

    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("peak_meter_card"),
        accentTint = if (meterState.limiterEngaged) AmberCaution else CyanSafe,
        accentStrength = if (boostEnabled) 0.10f else 0.03f
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.GraphicEq,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.meter_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }

                LiquidGlassPill(
                    selected = boostEnabled,
                    accentColor = if (meterState.limiterEngaged) AmberCaution else EmeraldClean,
                    cornerRadius = 9.dp
                ) {
                    Text(
                        text = when {
                            !boostEnabled -> "BYPASS"
                            meterState.limiterEngaged -> String.format(
                                Locale.US,
                                "LIMIT -%.1f dB",
                                meterState.gainReductionDb
                            )
                            else -> "0 CLIP · CLEAN"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            !boostEnabled -> TextMuted
                            meterState.limiterEngaged -> AmberCaution
                            else -> EmeraldClean
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Frosted Glass Well enclosing Segmented LED Peak Meter
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x70050910))
                    .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 7.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(22.dp)
                ) {
                    val segments = 28
                    val gap = 3.5.dp.toPx()
                    val segWidth = (size.width - gap * (segments - 1)) / segments
                    val segHeight = size.height

                    for (i in 0 until segments) {
                        val threshold = (i + 1) / segments.toFloat()
                        val isLit = animatedLevel >= threshold - 0.02f
                        val isPeakHold = kotlin.math.abs(peakHold - threshold) < (1f / segments) &&
                            peakHold > 0.05f

                        val baseColor = when {
                            i >= segments - 3 -> CoralAlert
                            i >= segments - 8 -> AmberCaution
                            else -> CyanGlow
                        }

                        val color = when {
                            isLit -> baseColor
                            isPeakHold -> Color.White.copy(alpha = 0.9f)
                            else -> Color.White.copy(alpha = 0.08f)
                        }

                        drawRoundRect(
                            color = color,
                            topLeft = Offset(x = i * (segWidth + gap), y = 0f),
                            size = Size(width = segWidth, height = segHeight),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = String.format(Locale.US, "OUT %.1f dBFS", meterState.outputPeakDb),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Text(
                    text = String.format(Locale.US, "HEADROOM %.1f dB", meterState.headroomDb),
                    style = MaterialTheme.typography.labelSmall,
                    color = CyanGlow
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        meterState.isTestTonePlaying -> "Calibration signal playing"
                        meterState.isMediaPlaying -> "Media stream detected"
                        else -> "Idle noise floor monitored"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.weight(1f)
                )

                LiquidGlassPill(
                    onClick = onToggleTestAudio,
                    selected = meterState.isTestTonePlaying,
                    accentColor = if (meterState.isTestTonePlaying) AmberCaution else CyanSafe,
                    cornerRadius = 12.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("test_audio_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (meterState.isTestTonePlaying) {
                                Icons.Rounded.Stop
                            } else {
                                Icons.Rounded.PlayArrow
                            },
                            contentDescription = null,
                            tint = if (meterState.isTestTonePlaying) AmberCaution else CyanGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (meterState.isTestTonePlaying) {
                                stringResource(R.string.test_audio_stop)
                            } else {
                                stringResource(R.string.test_audio_start)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (meterState.isTestTonePlaying) AmberCaution else TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OutputDeviceCard(
    activeDevice: ConnectedAudioDevice,
    effectiveOutputMode: OutputMode,
    isManualModeOverride: Boolean,
    needsBluetoothPermission: Boolean,
    onRequestBluetoothPermission: () -> Unit,
    onSelectOutputMode: (OutputMode) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("output_mode_card"),
        accentTint = SkyDetail,
        accentStrength = 0.08f
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.output_mode_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = activeDevice.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                LiquidGlassPill(
                    selected = !isManualModeOverride,
                    accentColor = if (isManualModeOverride) AmberCaution else CyanSafe,
                    cornerRadius = 9.dp
                ) {
                    Text(
                        text = if (isManualModeOverride) "MANUAL PREVIEW" else "AUTO-PROFILE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isManualModeOverride) AmberCaution else CyanGlow,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            if (needsBluetoothPermission) {
                Spacer(modifier = Modifier.height(10.dp))
                LiquidGlassPill(
                    onClick = onRequestBluetoothPermission,
                    selected = true,
                    accentColor = CyanSafe,
                    cornerRadius = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("grant_bluetooth_permission_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.BluetoothAudio,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Allow Bluetooth device names for per-TWS auto-profiles",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutputMode.entries.forEach { mode ->
                    val selected = effectiveOutputMode == mode
                    val icon = when (mode) {
                        OutputMode.SPEAKER -> Icons.Rounded.Speaker
                        OutputMode.WIRED_HEADPHONE -> Icons.Rounded.Headphones
                        OutputMode.TWS_BLUETOOTH -> Icons.Rounded.BluetoothAudio
                    }
                    LiquidGlassPill(
                        onClick = { onSelectOutputMode(mode) },
                        selected = selected,
                        accentColor = CyanSafe,
                        cornerRadius = 14.dp,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("output_mode_${mode.name.lowercase(Locale.US)}")
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .matchParentSize()
                                .padding(horizontal = 4.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = mode.label,
                                tint = if (selected) CyanGlow else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = mode.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) TextPrimary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun NoiseReductionCard(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("noise_reduction_card"),
        accentTint = if (enabled) SkyDetail else null,
        accentStrength = 0.14f,
        onClick = { onToggle(!enabled) }
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Tune,
                        contentDescription = null,
                        tint = if (enabled) SkyDetail else TextMuted,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.noise_reduction_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = stringResource(R.string.noise_reduction_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Switch(
                    checked = enabled,
                    onCheckedChange = onToggle,
                    modifier = Modifier.testTag("noise_reduction_switch"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = StudioObsidian,
                        checkedTrackColor = SkyDetail,
                        uncheckedThumbColor = TextSecondary,
                        uncheckedTrackColor = StudioSurfaceHighlight
                    )
                )
            }

            if (enabled) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterBadge("65Hz HPF")
                    FilterBadge("-56dB Gate")
                    FilterBadge("11.5kHz De-Hiss")
                }
            }
        }
    }
}

@Composable
private fun FilterBadge(text: String) {
    LiquidGlassPill(
        selected = true,
        accentColor = SkyDetail,
        cornerRadius = 7.dp
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = SkyDetail,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun PresetSelectorCard(
    selectedPreset: AudioPreset,
    noiseReductionEnabled: Boolean,
    boostPercent: Int,
    cautionModeUnlocked: Boolean,
    outputMode: OutputMode,
    onSelectPreset: (AudioPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("preset_selector")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Headphones,
                    contentDescription = null,
                    tint = CyanGlow,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.preset_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val rows = AudioPreset.entries.chunked(2)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowPresets.forEach { preset ->
                            val isSelected = preset == selectedPreset
                            val previewDsp = remember(
                                preset,
                                noiseReductionEnabled,
                                boostPercent,
                                cautionModeUnlocked,
                                outputMode
                            ) {
                                DspParameterCalculator.calculate(
                                    enabled = true,
                                    boostPercent = boostPercent,
                                    cautionModeUnlocked = cautionModeUnlocked,
                                    preset = preset,
                                    noiseReductionEnabled = noiseReductionEnabled,
                                    outputMode = outputMode
                                )
                            }

                            LiquidGlassPill(
                                onClick = { onSelectPreset(preset) },
                                selected = isSelected,
                                accentColor = CyanSafe,
                                cornerRadius = 16.dp,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("preset_${preset.name.lowercase(Locale.US)}")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = preset.shortTag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) CyanGlow else TextMuted
                                        )
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = CyanGlow,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))

                                    MiniEqCurve(
                                        gains = previewDsp.eqBands.map { it.gainDb },
                                        lineColor = if (isSelected) CyanGlow else TextSecondary,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(22.dp)
                                    )

                                    Spacer(modifier = Modifier.height(6.dp))

                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniEqCurve(
    gains: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val midY = size.height / 2f
        drawLine(
            color = Color.White.copy(alpha = 0.14f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )
        if (gains.size < 2) return@Canvas
        val path = Path()
        val stepX = size.width / (gains.size - 1)
        gains.forEachIndexed { idx, gainDb ->
            val norm = (gainDb / 6.0f).coerceIn(-1f, 1f)
            val x = idx * stepX
            val y = midY - norm * (size.height * 0.42f)
            if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
fun SafetyNoticeCard(
    cautionActive: Boolean,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("safety_notice_card"),
        accentTint = if (cautionActive) AmberCaution else CyanSafe,
        accentStrength = if (cautionActive) 0.18f else 0.06f
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = if (cautionActive) {
                    Icons.Rounded.WarningAmber
                } else {
                    Icons.Rounded.Shield
                },
                contentDescription = null,
                tint = if (cautionActive) AmberCaution else CyanGlow,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = stringResource(R.string.safety_notice_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (cautionActive) AmberCaution else TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (cautionActive) {
                        stringResource(R.string.caution_warning_body)
                    } else {
                        stringResource(R.string.safety_notice_body)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        }
    }
}
