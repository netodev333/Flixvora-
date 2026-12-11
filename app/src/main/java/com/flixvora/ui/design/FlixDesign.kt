package com.flixvora.ui.design

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.ui.theme.LocalFlixPalette

/**
 * Design tokens for the Flixvora interface system.
 * Mirrors spec/design-tokens.json; do not hard-code these values elsewhere.
 */
object FlixColor {
    val brand50 = Color(0xFFE8FBF0)
    val brand100 = Color(0xFFD6F7E3)
    val brand200 = Color(0xFFA0EBB4)
    val brand300 = Color(0xFF73DE93)
    val brand400 = Color(0xFF4BE891)
    val brand500 = Color(0xFF38E07B)
    val brand600 = Color(0xFF00913F)
    val brand700 = Color(0xFF006B32)
    val brand800 = Color(0xFF004522)
    val brand900 = Color(0xFF001F10)

    val mint = Color(0xFF26D6C5)
    val lime = Color(0xFF2FF58B)
    val gradStart = Color(0xFF1CB7FF)
    val gradEnd = Color(0xFF2FF58B)

    // Neutral surfaces follow the theme, so a monochrome or OLED theme reaches every screen.
    val bg: Color @Composable @ReadOnlyComposable get() = LocalFlixPalette.current.bg
    val card: Color @Composable @ReadOnlyComposable get() = LocalFlixPalette.current.card
    val raised: Color @Composable @ReadOnlyComposable get() = LocalFlixPalette.current.raised
    val scrim = Color(0xCC000000)

    val textPrimary: Color @Composable @ReadOnlyComposable get() = LocalFlixPalette.current.textPrimary
    val textSecondary: Color @Composable @ReadOnlyComposable get() = LocalFlixPalette.current.textSecondary
    val textTertiary: Color @Composable @ReadOnlyComposable get() = LocalFlixPalette.current.textTertiary
    val onBrand: Color @Composable @ReadOnlyComposable get() = LocalAccentTheme.current.onPrimary

    /** Fill of a selected tab, segment or chip; always inverted against the canvas. */
    val selected: Color @Composable @ReadOnlyComposable get() = LocalFlixPalette.current.selectedFill
    val onSelected: Color @Composable @ReadOnlyComposable get() = LocalFlixPalette.current.onSelected

    val border: Color @Composable @ReadOnlyComposable get() = LocalFlixPalette.current.border
    val warning = Color(0xFFF59E0B)
    val error = Color(0xFFF87171)
    val info = Color(0xFF38BDF8)
}

object FlixDimen {
    val s1 = 4.dp
    val s2 = 8.dp
    val s3 = 12.dp
    val s4 = 16.dp
    val s5 = 20.dp
    val s6 = 24.dp
    val s8 = 32.dp
    val s12 = 48.dp

    val screenPadding = 16.dp
    val sectionGap = 24.dp
    val rowGap = 8.dp
    val cardGap = 8.dp
    val navHeight = 72.dp
    val topBar = 56.dp
    val minTouch = 48.dp

    val radiusXs = 6.dp
    val radiusSm = 14.dp
    val radiusMd = 16.dp
    val radiusLg = 20.dp
    val radiusXl = 28.dp
    val pill = 999.dp

    val posterWidth = 116.dp
    val landscapeWidth = 208.dp
    val posterAspect = 2f / 3f
    val landscapeAspect = 16f / 9f

    /** Breathing room below the last row of a scrolling overlay. */
    val overlayBreathing = 96.dp

    /**
     * Bottom padding for an overlay list. The nav bar floats over every screen, so its measured
     * height has to be added on top of the breathing room or the last row sits under the bar.
     * A docked bar reports 0.dp and nothing moves.
     */
    fun overlayBottom(barSpace: Dp): Dp = overlayBreathing + barSpace
}

object FlixType {
    val displayLg = 57.sp
    val displayMd = 45.sp
    val displaySm = 36.sp
    val titleLg = 24.sp
    val titleMd = 20.sp
    val titleSm = 16.sp
    val bodyLg = 16.sp
    val bodyMd = 14.sp
    val bodySm = 12.sp
    val caption = 11.sp
    val micro = 10.sp
}

object FlixMotion {
    const val instant = 100
    const val fast = 150
    const val normal = 200
    const val screen = 300
    const val shimmer = 1200
    const val heroAdvanceMs = 6000L

    /**
     * Press feedback and card settles: one visible overshoot, then rest. Tuned to settle in about
     * a third of a second — the earlier 0.42 damping wobbled for over a second, which read as lag
     * rather than bounce.
     */
    val bouncySpring = spring<Float>(dampingRatio = 0.6f, stiffness = 700f)

    /** Same overshoot with a shorter tail, for small elements that must not wobble long. */
    val bouncySnap = spring<Float>(dampingRatio = 0.72f, stiffness = 950f)

    /** Screen entrance: barely an overshoot, done before the eye notices the transform. */
    val screenEnter = spring<Float>(dampingRatio = 0.9f, stiffness = 900f)
}
