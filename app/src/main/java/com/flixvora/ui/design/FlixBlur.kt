package com.flixvora.ui.design

import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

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
fun rememberFlixHazeState(): HazeState = rememberHazeState(blurEnabled = true)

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
    blurRadius: Dp = 18.dp,
    tintAlpha: Float = 0.24f,
): Modifier {
    val bg = FlixColor.bg
    return this
        .clip(shape)
        .hazeEffect(state) {
            blurEnabled = true
            style = HazeStyle(
                backgroundColor = Color.Transparent,
                tints = listOf(
                    HazeTint(bg.copy(alpha = tintAlpha)),
                    HazeTint(Color.White.copy(alpha = 0.06f)),
                ),
                blurRadius = blurRadius,
                noiseFactor = 0.04f,
                fallbackTint = HazeTint(bg.copy(alpha = 0.90f)),
            )
            alpha = 1f
        }
        .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
}
