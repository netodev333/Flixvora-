package com.flixvora.core

/**
 * Decides the screen orientation the player should hold.
 *
 * The player used to inherit whatever the phone was doing, so a 16:9 film in a portrait hand
 * was letterboxed into a ~600 px band — the "reel size" complaint. A landscape stream now forces
 * landscape; a vertical stream (a phone-shot clip, a vertical short) stays portrait, and only the
 * shorts surface is always reel-portrait.
 */
enum class PlayerOrientation {
    PORTRAIT,
    LANDSCAPE,
}

object PlayerOrientationPolicy {

    /**
     * @param videoWidth reported video width, 0 until the first frame is decoded.
     * @param videoHeight reported video height, 0 until the first frame is decoded.
     * @param audioOnly the audio surface has no picture to fill a landscape screen with.
     * @param reelSurface the shorts/reels surface: always portrait, never rotated.
     */
    fun orientation(
        videoWidth: Int,
        videoHeight: Int,
        audioOnly: Boolean = false,
        reelSurface: Boolean = false,
    ): PlayerOrientation = when {
        reelSurface -> PlayerOrientation.PORTRAIT
        audioOnly -> PlayerOrientation.PORTRAIT
        videoWidth <= 0 || videoHeight <= 0 -> PlayerOrientation.LANDSCAPE
        // Square-ish and taller content reads as a vertical clip; anything wider plays landscape.
        videoHeight >= videoWidth -> PlayerOrientation.PORTRAIT
        else -> PlayerOrientation.LANDSCAPE
    }

    /** True when a stream should be cropped to fill instead of letterboxed by default. */
    fun defaultFillToScreen(videoWidth: Int, videoHeight: Int): Boolean =
        videoWidth > 0 && videoHeight > 0 && videoWidth >= videoHeight

    /**
     * Player resize modes in the order the UI cycles through them. Values mirror
     * `AspectRatioFrameLayout.RESIZE_MODE_*` so the Compose layer stays free of media3 imports.
     */
    const val RESIZE_FIT = 0
    const val RESIZE_FILL = 4
    const val RESIZE_ZOOM = 3

    fun nextResizeMode(current: Int): Int = when (current) {
        RESIZE_FIT -> RESIZE_FILL
        RESIZE_FILL -> RESIZE_ZOOM
        else -> RESIZE_FIT
    }

    fun resizeModeLabel(mode: Int): String = when (mode) {
        RESIZE_FILL -> "Stretch"
        RESIZE_ZOOM -> "Crop"
        else -> "Fit"
    }
}
