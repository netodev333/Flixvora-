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
 * Liquid glass bar: content behind is really blurred and shows through like frosted glass with a
 * strong gradient border and inner sheen for depth.
 *
 * Works with or without haze. When [state] is provided, real backdrop blur is applied. When null,
 * strong gradient layers simulate the glass look. The tint is very light so content behind shines
 * through clearly. Bright gradient hairline border and multi-layer inner sheen give the liquid-glass
 * highlight and depth.
 *
 * Below Android 12 haze falls back to a near-opaque tint so the bar is never see-through on older
 * devices.
 */
@Composable
fun Modifier.flixLiquidGlass(
    state: HazeState? = null,
    shape: Shape,
): Modifier {
    val bg = FlixColor.bg
    var modifier: Modifier = this
        .clip(shape)
        // Strong transparent base tint — lets content show through while giving the glass read
        .background(
            Brush.linearGradient(
                colors = listOf(
                    bg.copy(alpha = 0.50f),
                    bg.copy(alpha = 0.35f),
                    bg.copy(alpha = 0.50f),
                ),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        )
        // Inner sheen for liquid-glass depth
        .background(
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.20f),
                    Color.Transparent,
                    Color.Black.copy(alpha = 0.18f),
                ),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        )
        // Bright gradient hairline border: strong highlight along top edge
        .border(
            width = 2.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.85f),
                    Color.White.copy(alpha = 0.35f),
                    Color.White.copy(alpha = 0.85f),
                ),
                start = Offset.Zero,
                end = Offset.Infinite,
            ),
            shape = shape,
        )
        // Diagonal sheen for extra glass depth
        .background(
            Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.06f),
                    Color.Transparent,
                ),
                start = Offset(x = -0.3f, y = -0.3f),
                end = Offset(x = 1.3f, y = 1.3f),
            )
        )

    // Apply real backdrop blur when haze state is available (bonus effect)
    if (state != null) {
        modifier = modifier.hazeEffect(state) {
            style = HazeStyle(
                backgroundColor = Color.Transparent,
                tints = listOf(
                    HazeTint(Color.White.copy(alpha = 0.05f)),
                    HazeTint(bg.copy(alpha = 0.10f)),
                ),
                blurRadius = 80.dp,
                noiseFactor = 0.05f,
                fallbackTint = HazeTint(bg.copy(alpha = 0.75f)),
            )
            alpha = 1f
        }
    }

    return modifier
}
