package com.example.ui.components

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmberCaution
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.CyanSafe
import com.example.ui.theme.GlassFillBottom
import com.example.ui.theme.GlassFillTop
import com.example.ui.theme.GlassSpecularBright
import com.example.ui.theme.GlassSpecularRim
import com.example.ui.theme.GlassSpecularSoft
import com.example.ui.theme.GlassTintedBase
import com.example.ui.theme.SkyDetail
import com.example.ui.theme.StudioObsidian
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Animated fluid ambient light field behind the ClearBoost studio console so
 * translucent Liquid Glass cards catch living specular reflections and color refraction.
 */
@Composable
fun LiquidGlassBackdrop(
    boostEnabled: Boolean,
    cautionActive: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "liquidBackdrop")
    val drift by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbDrift"
    )

    val primaryOrbColor by animateColorAsState(
        targetValue = when {
            !boostEnabled -> SkyDetail.copy(alpha = 0.16f)
            cautionActive -> AmberCaution.copy(alpha = 0.28f)
            else -> CyanSafe.copy(alpha = 0.28f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "primaryOrbColor"
    )
    val secondaryOrbColor by animateColorAsState(
        targetValue = when {
            !boostEnabled -> CyanSafe.copy(alpha = 0.10f)
            cautionActive -> Color(0xFFFB7185).copy(alpha = 0.18f)
            else -> SkyDetail.copy(alpha = 0.22f)
        },
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "secondaryOrbColor"
    )

    val blurModifier = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(56.dp)
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(StudioObsidian)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(blurModifier)
        ) {
            val w = size.width
            val h = size.height

            val orb1Center = Offset(
                x = w * (0.22f + 0.08f * cos(drift)),
                y = h * (0.15f + 0.05f * sin(drift))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryOrbColor, Color.Transparent),
                    center = orb1Center,
                    radius = w * 0.65f
                ),
                center = orb1Center,
                radius = w * 0.65f
            )

            val orb2Center = Offset(
                x = w * (0.82f + 0.07f * sin(drift * 0.8f)),
                y = h * (0.44f + 0.06f * cos(drift * 0.8f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(secondaryOrbColor, Color.Transparent),
                    center = orb2Center,
                    radius = w * 0.58f
                ),
                center = orb2Center,
                radius = w * 0.58f
            )

            val orb3Center = Offset(
                x = w * (0.30f + 0.09f * sin(drift + 1.4f)),
                y = h * (0.82f + 0.05f * cos(drift + 1.4f))
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(primaryOrbColor.copy(alpha = primaryOrbColor.alpha * 0.7f), Color.Transparent),
                    center = orb3Center,
                    radius = w * 0.55f
                ),
                center = orb3Center,
                radius = w * 0.55f
            )

            val ribbonPath = Path().apply {
                moveTo(0f, h * 0.30f)
                cubicTo(
                    w * 0.35f, h * (0.22f + 0.04f * sin(drift)),
                    w * 0.65f, h * (0.38f + 0.04f * cos(drift)),
                    w, h * 0.26f
                )
            }
            drawPath(
                path = ribbonPath,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        primaryOrbColor.copy(alpha = 0.20f),
                        secondaryOrbColor.copy(alpha = 0.22f),
                        Color.Transparent
                    )
                ),
                style = Stroke(width = 48.dp.toPx())
            )
        }
    }
}

/**
 * Interactive Touch & Glow modifier:
 * - Tracks live touch coordinates without consuming child gestures (sliders/switches/clicks stay responsive)
 * - Emits a finger-following luminous radial spotlight + expanding shockwave ring
 * - Adds subtle tactile spring scale depression when pressed
 */
fun Modifier.touchAndGlow(
    glowColor: Color = CyanGlow,
    cornerRadius: Dp = 18.dp,
    enablePressScale: Boolean = true,
    glowIntensity: Float = 0.36f
): Modifier = composed {
    val scope = rememberCoroutineScope()
    var touchPoint by remember { mutableStateOf<Offset?>(null) }
    var isPressed by remember { mutableStateOf(false) }

    val glowAlpha by animateFloatAsState(
        targetValue = if (isPressed) 1f else 0f,
        animationSpec = if (isPressed) {
            spring(stiffness = Spring.StiffnessHigh)
        } else {
            tween(durationMillis = 420, easing = FastOutSlowInEasing)
        },
        label = "touchGlowAlpha"
    )
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed && enablePressScale) 0.985f else 1f,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "touchPressScale"
    )
    val pulseRadius = remember { Animatable(0f) }
    val pulseAlpha = remember { Animatable(0f) }

    this
        .graphicsLayer {
            scaleX = pressScale
            scaleY = pressScale
        }
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val activeChange = event.changes.firstOrNull { it.pressed }
                    if (activeChange != null) {
                        val wasPressed = isPressed
                        touchPoint = activeChange.position
                        isPressed = true
                        if (!wasPressed) {
                            scope.launch {
                                pulseRadius.snapTo(0.08f)
                                pulseAlpha.snapTo(0.65f)
                                launch {
                                    pulseRadius.animateTo(
                                        targetValue = 1.0f,
                                        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                                    )
                                }
                                launch {
                                    pulseAlpha.animateTo(
                                        targetValue = 0f,
                                        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing)
                                    )
                                }
                            }
                        }
                    } else {
                        isPressed = false
                    }
                }
            }
        }
        .drawWithContent {
            drawContent()
            val point = touchPoint
            if (point != null && (glowAlpha > 0.01f || pulseAlpha.value > 0.01f)) {
                val radiusPx = cornerRadius.toPx()
                val maxDim = max(size.width, size.height).coerceAtLeast(1f)

                // Finger-following luminous glow spotlight
                if (glowAlpha > 0.01f) {
                    val spotlightRadius = maxDim * 0.58f
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.24f * glowAlpha),
                                glowColor.copy(alpha = glowIntensity * glowAlpha),
                                glowColor.copy(alpha = 0.08f * glowAlpha),
                                Color.Transparent
                            ),
                            center = point,
                            radius = spotlightRadius
                        ),
                        cornerRadius = CornerRadius(radiusPx, radiusPx)
                    )
                    // Specular rim flare while touched
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowColor.copy(alpha = 0.72f * glowAlpha),
                                Color.Transparent
                            ),
                            center = point,
                            radius = spotlightRadius * 0.85f
                        ),
                        cornerRadius = CornerRadius(radiusPx, radiusPx),
                        style = Stroke(width = 1.6.dp.toPx())
                    )
                }

                // Expanding shockwave ring on touch down
                if (pulseAlpha.value > 0.01f) {
                    val ringRadius = (maxDim * 0.65f) * pulseRadius.value
                    drawCircle(
                        color = glowColor.copy(alpha = pulseAlpha.value * 0.45f),
                        radius = ringRadius,
                        center = point,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }
}

/**
 * Multi-layered Liquid Glass surface with built-in Touch & Glow tracking.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(22.dp),
    cornerRadius: Dp = 22.dp,
    accentTint: Color? = null,
    accentStrength: Float = 0.14f,
    enableTouchGlow: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val animatedTintAlpha by animateFloatAsState(
        targetValue = if (accentTint != null) accentStrength else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "glassTintAlpha"
    )

    val borderBrush = remember(accentTint, animatedTintAlpha) {
        val topLeft = if (accentTint != null) {
            accentTint.copy(alpha = (0.48f + animatedTintAlpha).coerceAtMost(0.85f))
        } else {
            GlassSpecularBright
        }
        val bottomRight = if (accentTint != null) {
            accentTint.copy(alpha = 0.28f)
        } else {
            GlassSpecularRim
        }
        Brush.linearGradient(
            colors = listOf(
                topLeft,
                GlassSpecularSoft,
                Color.White.copy(alpha = 0.06f),
                bottomRight
            )
        )
    }

    val clickableModifier = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = accentTint ?: CyanGlow),
            onClick = onClick
        )
    } else {
        Modifier
    }

    val touchGlowModifier = if (enableTouchGlow) {
        Modifier.touchAndGlow(
            glowColor = accentTint ?: CyanGlow,
            cornerRadius = cornerRadius,
            enablePressScale = onClick != null,
            glowIntensity = 0.30f
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(GlassTintedBase)
            .then(
                if (accentTint != null) {
                    Modifier.background(
                        Brush.radialGradient(
                            colors = listOf(
                                accentTint.copy(alpha = animatedTintAlpha),
                                Color.Transparent
                            ),
                            radius = 650f
                        )
                    )
                } else {
                    Modifier
                }
            )
            .drawBehind {
                val radiusPx = cornerRadius.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(GlassFillTop, GlassFillBottom)
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.16f),
                            Color.White.copy(alpha = 0.03f),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.32f
                    ),
                    cornerRadius = CornerRadius(radiusPx, radiusPx)
                )
            }
            .border(
                border = BorderStroke(1.2.dp, borderBrush),
                shape = shape
            )
            .then(touchGlowModifier)
            .then(clickableModifier),
        content = content
    )
}

/**
 * Compact Liquid Glass pill/chip container with responsive Touch & Glow optics.
 */
@Composable
fun LiquidGlassPill(
    modifier: Modifier = Modifier,
    selected: Boolean = false,
    accentColor: Color = CyanSafe,
    cornerRadius: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val fillColors = if (selected) {
        listOf(
            accentColor.copy(alpha = 0.30f),
            accentColor.copy(alpha = 0.11f)
        )
    } else {
        listOf(
            Color.White.copy(alpha = 0.12f),
            Color.White.copy(alpha = 0.04f)
        )
    }
    val borderBrush = Brush.linearGradient(
        colors = if (selected) {
            listOf(
                accentColor.copy(alpha = 0.85f),
                Color.White.copy(alpha = 0.35f),
                accentColor.copy(alpha = 0.55f)
            )
        } else {
            listOf(
                Color.White.copy(alpha = 0.28f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.18f)
            )
        }
    )

    val clickableModifier = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = ripple(color = accentColor),
            onClick = onClick
        )
    } else {
        Modifier
    }

    val touchGlowModifier = if (onClick != null) {
        Modifier.touchAndGlow(
            glowColor = accentColor,
            cornerRadius = cornerRadius,
            enablePressScale = true,
            glowIntensity = 0.42f
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0x8A121B2B))
            .background(Brush.verticalGradient(fillColors))
            .border(width = 1.dp, brush = borderBrush, shape = shape)
            .then(touchGlowModifier)
            .then(clickableModifier),
        content = content
    )
}
