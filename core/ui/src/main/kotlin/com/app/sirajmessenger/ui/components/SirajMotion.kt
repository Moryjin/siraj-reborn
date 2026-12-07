package com.app.sirajmessenger.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer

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
