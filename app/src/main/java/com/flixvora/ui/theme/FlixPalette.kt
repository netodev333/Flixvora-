package com.flixvora.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp

/**
 * The surfaces every screen draws on. Accent colours come from [FlixvoraAccentTheme]; these are the
 * neutrals, and they are the part a monochrome or OLED theme changes.
 */
@Immutable
data class FlixPalette(
    val bg: Color,
    val card: Color,
    val raised: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    /** Fill of a selected tab, segment or chip. Always inverted against the canvas. */
    val selectedFill: Color,
    val onSelected: Color,
    val oled: Boolean,
)

private val Ink = Color(0xFF0A0A0A)

private val ColourPalette = FlixPalette(
    bg = Color(0xFF0B0D0C),
    card = Color(0xFF16191B),
    raised = Color(0xFF1F2427),
    border = Color(0xFF2A3033),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFF9AA3A9),
    textTertiary = Color(0xFF6B7378),
    selectedFill = Color(0xFFFFFFFF),
    onSelected = Ink,
    oled = false,
)

/** Pure black canvas with surfaces lifted in even grey steps, the way an OLED panel wants them. */
private val OledPalette = FlixPalette(
    bg = Color(0xFF000000),
    card = Color(0xFF0B0B0B),
    raised = Color(0xFF171717),
    border = Color(0xFF262626),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFA1A1A1),
    textTertiary = Color(0xFF737373),
    selectedFill = Color(0xFFFFFFFF),
    onSelected = Ink,
    oled = true,
)

val LocalFlixPalette = staticCompositionLocalOf { ColourPalette }

/**
 * @param forceOled true when the user asked for pure black on top of a colour theme: the neutrals go
 * black but the accent stays theirs.
 */
fun FlixvoraAccentTheme.palette(forceOled: Boolean = false): FlixPalette {
    val oled = forceOled || mono
    if (!oled) {
        return ColourPalette.copy(bg = canvas, card = surface, raised = lerp(surface, Color.White, 0.06f))
    }
    if (mono) return OledPalette
    // Colour accent on a black canvas: keep the theme's own hue in the lifted surfaces.
    return OledPalette.copy(
        card = lerp(Color.Black, primary, 0.06f),
        raised = lerp(Color.Black, primary, 0.11f),
        border = lerp(Color.Black, primary, 0.22f),
    )
}
