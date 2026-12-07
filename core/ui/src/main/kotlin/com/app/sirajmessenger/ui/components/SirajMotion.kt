package com.app.sirajmessenger.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.app.sirajmessenger.ui.theme.LocalSirajPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object SirajMotion {
    /** Fast, crisp deceleration curve for high-frequency interactions (tabs, sheets, chips). */
    val EaseOut = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)

    /** Spatial navigation curve for forward/back screen glides. */
    val NavCurve = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)

    const val TAB_ENTER_MS = 160
    const val TAB_EXIT_MS = 120
    const val PUSH_ENTER_MS = 280
    const val PUSH_EXIT_MS = 240
}

/**
 * Tactile spring press scale (GPU-only transform, critically damped, zero layout reflow).
 */
fun Modifier.sirajPressScale(
    pressedScale: Float = 0.96f,
    onClick: (() -> Unit)? = null,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "sirajPressScale",
    )
    this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .then(
            if (onClick != null) {
                Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
            } else {
                Modifier
            },
        )
}

/**
 * Telegram-Inspired 60fps Shimmering Particle Spoiler Veil:
 * Masks ||spoiler|| text with drifting luminous starlight dust; tapping bursts it open with haptic feedback.
 */
@Composable
fun SpoilerParticleVeil(
    secretText: String,
    textColor: Color,
    particleColor: Color,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var revealed by remember(secretText) { mutableStateOf(false) }
    val veilAlpha by animateFloatAsState(
        targetValue = if (revealed) 0f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 420f),
        label = "spoilerVeilAlpha",
    )
    val infinite = rememberInfiniteTransition(label = "spoilerDust")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "spoilerPhase",
    )

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                revealed = !revealed
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            },
    ) {
        Text(
            text = secretText,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor,
            modifier = Modifier
                .padding(horizontal = 4.dp, vertical = 2.dp)
                .alpha(if (revealed) 1f else 0.04f),
        )
        if (veilAlpha > 0.02f) {
            Canvas(
                modifier = Modifier
                    .matchParentSize()
                    .alpha(veilAlpha),
            ) {
                drawRect(color = particleColor.copy(alpha = 0.16f))
                val count = 34
                for (i in 0 until count) {
                    val fx = ((i * 37 % 100) / 100f) * size.width
                    val fy = ((i * 53 % 100) / 100f) * size.height
                    val dx = cos(phase + i * 0.7f) * 4.5f
                    val dy = sin(phase * 1.3f + i * 1.1f) * 3.5f
                    val twinkle = 0.35f + 0.65f * ((sin(phase * 2f + i) + 1f) / 2f)
                    drawCircle(
                        color = particleColor.copy(alpha = twinkle),
                        radius = (1.6f + (i % 3) * 0.85f),
                        center = Offset((fx + dx).coerceIn(2f, size.width - 2f), (fy + dy).coerceIn(2f, size.height - 2f)),
                    )
                }
            }
        }
    }
}

/**
 * 60fps Tactical LAN Discovery Sonar Radar:
 * Sweeps concentric emerald/amber rings and plots live nearby Wi-Fi LAN peers.
 */
@Composable
fun LiveLanSonarRadarCanvas(
    peerCount: Int,
    modifier: Modifier = Modifier,
) {
    val palette = LocalSirajPalette.current
    val infinite = rememberInfiniteTransition(label = "lanRadar")
    val sweepDeg by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(3200, easing = LinearEasing), RepeatMode.Restart),
        label = "radarSweep",
    )
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "radarPulse",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(142.dp),
    ) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val maxR = (size.minDimension / 2f) - 10.dp.toPx()

        // Concentric radar rings
        listOf(0.35f, 0.68f, 1f).forEach { ratio ->
            drawCircle(
                color = palette.mint.copy(alpha = 0.22f),
                radius = maxR * ratio,
                center = Offset(cx, cy),
                style = Stroke(width = 1.4.dp.toPx()),
            )
        }
        // Expanding ping wave
        drawCircle(
            color = palette.mint.copy(alpha = (1f - pulse) * 0.38f),
            radius = maxR * pulse,
            center = Offset(cx, cy),
            style = Stroke(width = 2.dp.toPx()),
        )
        // Rotating sonar sweep line
        val rad = sweepDeg * PI / 180.0
        val ex = cx + (cos(rad) * maxR).toFloat()
        val ey = cy + (sin(rad) * maxR).toFloat()
        drawLine(
            brush = Brush.linearGradient(
                colors = listOf(palette.mint.copy(alpha = 0.1f), palette.mint),
                start = Offset(cx, cy),
                end = Offset(ex, ey),
            ),
            start = Offset(cx, cy),
            end = Offset(ex, ey),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round,
        )
        // Center local node
        drawCircle(color = palette.primary, radius = 6.dp.toPx(), center = Offset(cx, cy))
        drawCircle(color = palette.primary.copy(alpha = 0.3f), radius = 12.dp.toPx(), center = Offset(cx, cy))

        // Discovered peer blips plotted radially
        val shown = peerCount.coerceIn(0, 8)
        for (i in 0 until shown) {
            val angle = (i * (360.0 / shown.coerceAtLeast(1)) + 35.0) * PI / 180.0
            val dist = maxR * (0.48f + (i % 3) * 0.16f)
            val px = cx + (cos(angle) * dist).toFloat()
            val py = cy + (sin(angle) * dist).toFloat()
            drawCircle(color = palette.mint.copy(alpha = 0.32f), radius = 11.dp.toPx(), center = Offset(px, py))
            drawCircle(color = palette.mint, radius = 5.dp.toPx(), center = Offset(px, py))
        }
    }
}

/**
 * Calm Breathing Voice Halo for Audio/Video Calls (60fps GPU Canvas).
 */
@Composable
fun CallVoiceHaloCanvas(
    active: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val palette = LocalSirajPalette.current
    val infinite = rememberInfiniteTransition(label = "callHalo")
    val wave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2200, easing = LinearEasing), RepeatMode.Restart),
        label = "callWave",
    )

    Box(modifier = modifier.size(164.dp), contentAlignment = Alignment.Center) {
        if (active) {
            Canvas(modifier = Modifier.size(164.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val baseR = 54.dp.toPx()
                val spread = 26.dp.toPx()
                listOf(wave, (wave + 0.5f) % 1f).forEach { w ->
                    drawCircle(
                        color = palette.primary.copy(alpha = (1f - w) * 0.36f),
                        radius = baseR + spread * w,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.2.dp.toPx()),
                    )
                }
            }
        }
        content()
    }
}
