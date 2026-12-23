package com.flixvora.ui.theme

import androidx.compose.ui.graphics.Color

// 60% Pitch Cinema Canvas
val BgObsidian = Color(0xFF0A0B0F)
val BgSurface = Color(0xFF14161D)
val BgElevated = Color(0xFF1C1F2A)
val BgGlassScrim = Color(0xE60A0B0F)

// 30% Hairlines & Dividers
val BorderHairline = Color(0x14FFFFFF)
val BorderSubtle = Color(0xFF252834)

// Typography Ramp
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFF9CA3AF)
val TextTertiary = Color(0xFF6B7280)

// Semantic Feedback
val RatingGold = Color(0xFFFBBF24)
val LiveCrimson = Color(0xFFEF4444)

// Monochrome Accent Palettes
enum class FlixvoraAccentTheme(
    val id: String,
    val label: String,
    val canvas: Color,
    val surface: Color,
    val primary: Color,
    val bright: Color,
    val onPrimary: Color,
    /** Built on pure black: the canvas goes #000000 and every surface is a grey lift. */
    val mono: Boolean = true,
) {
    MONO_VOID(
        id = "mono-void",
        label = "Void",
        canvas = Color(0xFF000000),
        surface = Color(0xFF0A0A0A),
        primary = Color(0xFFFFFFFF),
        bright = Color(0xFFE8E8E8),
        onPrimary = Color(0xFF000000),
    ),
    MONO_PLATINUM(
        id = "mono-platinum",
        label = "Platinum",
        canvas = Color(0xFF000000),
        surface = Color(0xFF101214),
        primary = Color(0xFFF1F5F9),
        bright = Color(0xFFFFFFFF),
        onPrimary = Color(0xFF000000),
    ),
    MONO_SILVER(
        id = "mono-silver",
        label = "Silver",
        canvas = Color(0xFF000000),
        surface = Color(0xFF111317),
        primary = Color(0xFFE2E8F0),
        bright = Color(0xFFF8FAFC),
        onPrimary = Color(0xFF000000),
    ),
    MONO_GRAPHITE(
        id = "mono-graphite",
        label = "Graphite",
        canvas = Color(0xFF000000),
        surface = Color(0xFF121212),
        primary = Color(0xFFD4D4D4),
        bright = Color(0xFFF5F5F5),
        onPrimary = Color(0xFF000000),
    ),
    MONO_STONE(
        id = "mono-stone",
        label = "Stone",
        canvas = Color(0xFF000000),
        surface = Color(0xFF141210),
        primary = Color(0xFFD6D3D1),
        bright = Color(0xFFF5F5F4),
        onPrimary = Color(0xFF000000),
    ),
    MONO_OBSIDIAN(
        id = "mono-obsidian",
        label = "Obsidian",
        canvas = Color(0xFF000000),
        surface = Color(0xFF0D1017),
        primary = Color(0xFFCBD5E1),
        bright = Color(0xFFF1F5F9),
        onPrimary = Color(0xFF000000),
    ),
    MONO_ASH(
        id = "mono-ash",
        label = "Ash",
        canvas = Color(0xFF000000),
        surface = Color(0xFF141416),
        primary = Color(0xFFA1A1AA),
        bright = Color(0xFFE4E4E7),
        onPrimary = Color(0xFF000000),
    ),
    MONO_SMOKE(
        id = "mono-smoke",
        label = "Smoke",
        canvas = Color(0xFF000000),
        surface = Color(0xFF12141A),
        primary = Color(0xFF9CA3AF),
        bright = Color(0xFFE5E7EB),
        onPrimary = Color(0xFF000000),
    ),
    MONO_TITANIUM(
        id = "mono-titanium",
        label = "Titanium",
        canvas = Color(0xFF000000),
        surface = Color(0xFF0F131A),
        primary = Color(0xFF94A3B8),
        bright = Color(0xFFCBD5E1),
        onPrimary = Color(0xFF000000),
    ),
    MONO_PEWTER(
        id = "mono-pewter",
        label = "Pewter",
        canvas = Color(0xFF000000),
        surface = Color(0xFF18181B),
        primary = Color(0xFF71717A),
        bright = Color(0xFFD4D4D8),
        onPrimary = Color(0xFFFFFFFF),
    ),
}

// ─────────────────────────────────────────────────────────────────────────────
// Compatibility Aliases for legacy screens
// ─────────────────────────────────────────────────────────────────────────────
val FlixPurple = Color(0xFF1DD171)
val FlixPurpleDark = Color(0xFF15A859)
val FlixPurpleLight = Color(0xFF38E586)
val FlixNeonPink = Color(0xFF89FF5B)
val FlixNeonBlue = Color(0xFF06B6D4)
val FlixNeonGreen = Color(0xFF1DD171)
val FlixOrange = Color(0xFFF59E0B)
val FlixRed = Color(0xFFEF4444)

val BgDeep = Color(0xFF07080B)
val BgDark = Color(0xFF07080B)
val BgCard = Color(0xFF101218)
val BgCardHover = Color(0xFF171A23)
val BgOverlay = Color(0xE607080B)

val BorderBrand = Color(0xFF1DD171)
val BorderGlass = Color(0x14FFFFFF)

val ObsidianDark = BgObsidian
val ObsidianCard = BgSurface
val SurfaceBase = BgObsidian
val SurfaceRaised = BgSurface
val SurfaceOverlay = BgElevated
val SurfaceHover = BgElevated
val OutlineSubtle = BorderHairline
val OutlineStrong = Color(0xFF2E2E36)

val BrandPurple = FlixPurple
val BrandPurpleDark = FlixPurpleDark
val BrandPurpleLight = FlixPurpleLight
val BrandGreen = Color(0xFF1DD171)
val BrandGreenLight = Color(0xFF34D399)
val BrandGreenDark = Color(0xFF059669)
val BrandGreenInk = Color(0xFF06170E)
val BrandBlue = FlixNeonBlue

val PlasmaRed = FlixPurple
val PlasmaEmber = FlixNeonPink
val PlasmaGold = FlixOrange
val PlasmaViolet = FlixPurple
val PlasmaCyan = FlixNeonBlue

val CinematicRed = FlixPurple
val AccentPrimary = FlixPurple
val AccentDeep = FlixPurpleDark
val AccentGlow = FlixPurpleLight
val AccentEmber = FlixNeonPink
val AccentGold = FlixOrange
val CrimsonRed = FlixRed
val AccentAmber = FlixOrange

val TextDisabled = Color(0xFF334155)
val TextOnAccent = Color(0xFF051A0D)

val SuccessGreen = FlixNeonGreen
val WarningAmber = FlixOrange
val ErrorRed = FlixRed

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)
val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)
