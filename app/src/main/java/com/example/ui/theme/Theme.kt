package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ClearBoostDarkScheme = darkColorScheme(
    primary = CyanSafe,
    onPrimary = StudioObsidian,
    primaryContainer = CyanSafeDim,
    onPrimaryContainer = CyanGlow,
    secondary = SkyDetail,
    onSecondary = StudioObsidian,
    secondaryContainer = StudioSurfaceHighlight,
    onSecondaryContainer = TextPrimary,
    tertiary = AmberCaution,
    onTertiary = StudioObsidian,
    tertiaryContainer = AmberCautionContainer,
    onTertiaryContainer = AmberCaution,
    error = CoralAlert,
    onError = StudioObsidian,
    errorContainer = CoralAlertContainer,
    onErrorContainer = CoralAlert,
    background = StudioObsidian,
    onBackground = TextPrimary,
    surface = StudioSurface,
    onSurface = TextPrimary,
    surfaceVariant = StudioSurfaceElevated,
    onSurfaceVariant = TextSecondary,
    outline = StudioBorder,
    outlineVariant = StudioSurfaceHighlight
)

private val ClearBoostShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ClearBoostTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = ClearBoostDarkScheme,
        typography = ClearBoostTypography,
        shapes = ClearBoostShapes,
        content = content
    )
}
