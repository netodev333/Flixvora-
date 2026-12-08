package com.flixvora.ui.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.Sfx

/**
 * The app's press feedback: the surface shrinks under the finger and springs back with one
 * visible overshoot. The ripple is kept so both cues agree.
 *
 * The click sound and the light haptic live here because this modifier is what almost every
 * tappable surface in the app uses: one call site covers cards, chips, rows and icon buttons.
 * A surface that owns its feedback (a tab tick, a save that is announced once the write lands)
 * passes its own [sound]/[haptic], or null for neither, so one touch never makes two sounds.
 */
@Composable
fun Modifier.bounceClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    sound: Sfx? = Sfx.TAP,
    haptic: FlixHaptic? = FlixHaptic.LIGHT,
    onClick: () -> Unit,
): Modifier {
    val feedback = LocalFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) pressedScale else 1f,
        animationSpec = FlixMotion.bouncySpring,
        label = "bounceScale",
    )
    // Only the pressed surface gets a layer. Giving every card, chip and row in a grid its own
    // RenderNode for a bounce it is not playing cost more than the bounce itself.
    val bounce = if (scale == 1f) {
        Modifier
    } else {
        Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
    }
    return this
        .then(bounce)
        .clickable(
            interactionSource = interaction,
            indication = LocalIndication.current,
            enabled = enabled,
            onClick = {
                sound?.let { feedback.play(it) }
                haptic?.let { feedback.haptic(it) }
                onClick()
            },
        )
}

/**
 * Bouncy entrance for a whole screen. [key] identifies the screen, so navigating between screens
 * replays the animation while recompositions of the same screen do not.
 */
@Composable
fun Modifier.bouncyEnter(key: Any, initialScale: Float = 0.97f): Modifier {
    var shown by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else initialScale,
        animationSpec = FlixMotion.screenEnter,
        label = "enterScale",
    )
    // Scale only: fading a whole screen forces an offscreen buffer every frame, and the content
    // already has its own entrance animations.
    return graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Scale used by selected chips and nav icons: the active one sits slightly larger. Returned as a
 * [State] so callers can read it inside `graphicsLayer`, which animates without recomposing.
 */
@Composable
fun bouncySelectedScale(selected: Boolean, selectedScale: Float = 1.06f): State<Float> =
    animateFloatAsState(
        targetValue = if (selected) selectedScale else 1f,
        animationSpec = FlixMotion.bouncySnap,
        label = "selectedScale",
    )
