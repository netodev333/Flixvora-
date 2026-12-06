package com.flixvora.ui.design

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * True while a scrolling catalogue tab is on screen. Bars then float over the content so titles
 * slide underneath the glass. Every other screen — Settings, its sub-screens, search, detail — keeps
 * solid bars: there is nothing behind them to show through, and a see-through bar over a settings
 * list only makes the text harder to read.
 */
val LocalTransparentBars = compositionLocalOf { false }

/**
 * Height of the bottom bar currently on screen, so a scrolling list can pad its last item past it
 * instead of hiding it under the floating nav bar. Zero whenever the bar reserves its own space.
 */
val LocalBottomBarSpace = compositionLocalOf { 0.dp }
