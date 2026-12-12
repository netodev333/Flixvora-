package com.flixvora.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource

/**
 * The blur source while a catalogue tab is on screen, null everywhere else.
 *
 * Bars read this: non-null means the tab's content scrolls behind them and they frost it, null means
 * they stay solid. Settings, search, history and detail never provide it, so those bars never blur.
 */
val LocalFlixHaze = staticCompositionLocalOf<HazeState?> { null }

/**
 * Height of the bottom bar on screen, so a list can pad its last item past the bar that floats over
 * it. Zero whenever the bar reserves its own space instead.
 */
val LocalBottomBarSpace = staticCompositionLocalOf { 0.dp }

@Composable
fun rememberFlixHazeState(): HazeState = remember { HazeState() }

/** Marks a scrolling area as the content the bars blur. */
fun Modifier.flixBlurSource(state: HazeState): Modifier = hazeSource(state)

/**
 * Frosted bar: the content behind it is really blurred, then tinted so labels stay readable.
 *
 * Below Android 12 there is no blur available, and haze falls back to [fallbackTint] — a near-opaque
 * fill, never a see-through bar.
 */
@Composable
fun Modifier.flixFrosted(
    state: HazeState,
    shape: Shape,
    blurRadius: Dp = 22.dp,
): Modifier {
    val bg = FlixColor.bg
    return this
    .clip(shape)
    .hazeEffect(state) {
        style = HazeStyle(
            backgroundColor = Color.Transparent,
            tints = listOf(HazeTint(bg.copy(alpha = 0.66f))),
            blurRadius = blurRadius,
            noiseFactor = 0.02f,
            fallbackTint = HazeTint(bg.copy(alpha = 0.95f)),
        )
        alpha = 1f
    }
    .border(1.dp, Color.White.copy(alpha = 0.14f), shape)
}

/**
 * Liquid glass bar: content behind is really blurred and shows through like frosted glass.
 *
 * Strong, visible liquid glass effect — ported so the blur actually works:
 *
 * 1. [hazeEffect] is applied RIGHT AFTER [clip] (before any backgrounds), exactly like [flixFrosted],
 *    so it captures the window content behind the element and blurs it first.
 * 2. Translucent WHITE base tint (glassmorphism standard on dark mode) so content behind shines
 *    through but looks like real glass.
 * 3. A bright white gradient hairline border with strong highlight along the top edge.
 * 4. Inner sheen gradients for liquid-glass depth — bright rim, specular glow.
 * 5. Real backdrop blur via haze when [state] is provided (bonus effect on top of the visuals).
 *
 * Works with or without haze — the gradient layers guarantee a visible glass look even when the
 * window capture isn't available.
 *
 * Below Android 12 haze falls back to a near-opaque tint so the bar is never see-through.
 */
@Composable
fun Modifier.flixLiquidGlass(
    state: HazeState? = null,
    shape: Shape,
    active: Boolean = false,
): Modifier {
    val bg = FlixColor.bg
    var modifier: Modifier = this
        .clip(shape)

    // Apply haze blur FIRST — before backgrounds — so it captures the window content behind
    // the element, exactly like flixFrosted does.
    if (state != null) {
        modifier = modifier.hazeEffect(state) {
            style = HazeStyle(
                backgroundColor = Color.Transparent,
                tints = listOf(
                    HazeTint(Color.White.copy(alpha = 0.10f)),
                    HazeTint(Color.White.copy(alpha = 0.20f)),
                ),
                blurRadius = 80.dp,
                noiseFactor = 0.05f,
                fallbackTint = HazeTint(Color.White.copy(alpha = 0.60f)),
            )
            alpha = 1f
        }
    }

    // Base tint: translucent WHITE — glassmorphism standard on dark mode.
    // Stronger when active so the selected tab clearly reads as glass.
    val baseAlpha = if (active) 0.55f else 0.30f
    modifier = modifier
        .background(
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = baseAlpha),
                    Color.White.copy(alpha = baseAlpha * 0.8f),
                    Color.White.copy(alpha = baseAlpha),
                ),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        )
        // Inner sheen: bright white top rim — stronger when active.
        .background(
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (active) 0.50f else 0.35f),
                    Color.Transparent,
                    Color.Transparent,
                ),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        )
        // Bright hairline border: strong white highlight along top edge.
        .border(
            width = if (active) 3.0.dp else 2.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 1.0f),
                    Color.White.copy(alpha = 0.60f),
                    Color.White.copy(alpha = 1.0f),
                ),
                start = Offset.Zero,
                end = Offset.Infinite,
            ),
            shape = shape,
        )
        // Diagonal specular sheen for glass depth.
        .background(
            Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.25f),
                    Color.Transparent,
                ),
                start = Offset(x = -0.5f, y = -0.5f),
                end = Offset(x = 1.5f, y = 1.5f),
            )
        )
        // Inner bottom shadow for frosted depth.
        .background(
            Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.25f),
                ),
                start = Offset(x = 0f, y = 0.7f),
                end = Offset(x = 0f, y = 1f),
            )
        )

    // Selected item gets an accent glow tint overlay.
    if (active) {
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    Color(0xFF00913F).copy(alpha = 0.15f),
                    Color(0xFF00913F).copy(alpha = 0.08f),
                    Color(0xFF00913F).copy(alpha = 0.15f),
                ),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        )
    }

    return modifier
}
