package com.flixvora.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer

/**
 * The app's press feedback: the surface shrinks under the finger and springs back with one
 * visible overshoot. The ripple is kept so both cues agree.
 */
@Composable
fun Modifier.bounceClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    onClick: () -> Unit,
): Modifier {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = FlixMotion.bouncySpring,
        label = "bounceScale",
    )
    return this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .clickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * Bouncy entrance for a whole screen. [key] identifies the screen, so navigating between screens
 * replays the animation while recompositions of the same screen do not.
 */
@Composable
fun Modifier.bouncyEnter(key: Any, initialScale: Float = 0.94f): Modifier {
    var shown by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else initialScale,
        animationSpec = FlixMotion.bouncySpring,
        label = "enterScale",
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(FlixMotion.fast),
        label = "enterAlpha",
    )
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
        this.alpha = alpha
    }
}

/** Scale used by selected chips and nav icons: the active one sits slightly larger. */
@Composable
fun bouncySelectedScale(selected: Boolean, selectedScale: Float = 1.06f): Float {
    val scale by animateFloatAsState(
        targetValue = if (selected) selectedScale else 1f,
        animationSpec = FlixMotion.bouncySnap,
        label = "selectedScale",
    )
    return scale
}
