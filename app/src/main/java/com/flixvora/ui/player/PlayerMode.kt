package com.flixvora.ui.player

/**
 * The two ways the player is shown.
 *
 * [STAGE] is the portrait player: the picture sits in a 16:9 frame just under the status bar with
 * the page it was opened from still readable below it. [FULLSCREEN] is the immersive landscape
 * surface. Both are the same player instance, so switching never reloads the stream.
 */
enum class PlayerMode { STAGE, FULLSCREEN }

object PlayerModePolicy {

    /** A stream wider than it is tall plays landscape; a vertical clip keeps the phone upright. */
    fun orientationFor(
        mode: PlayerMode,
        videoWidth: Int,
        videoHeight: Int,
    ): PlayerOrientationChoice = when {
        mode == PlayerMode.STAGE -> PlayerOrientationChoice.UNSPECIFIED
        videoWidth <= 0 || videoHeight <= 0 -> PlayerOrientationChoice.LANDSCAPE
        videoHeight >= videoWidth -> PlayerOrientationChoice.PORTRAIT
        else -> PlayerOrientationChoice.LANDSCAPE
    }

    /** Fullscreen leaves no room for the page behind it, so the picture fills the screen. */
    fun fillInStage(mode: PlayerMode): Boolean = mode == PlayerMode.STAGE

    fun label(mode: PlayerMode): String = when (mode) {
        PlayerMode.STAGE -> "Stage"
        PlayerMode.FULLSCREEN -> "Fullscreen"
    }

    fun next(mode: PlayerMode): PlayerMode = when (mode) {
        PlayerMode.STAGE -> PlayerMode.FULLSCREEN
        PlayerMode.FULLSCREEN -> PlayerMode.STAGE
    }
}

enum class PlayerOrientationChoice { PORTRAIT, LANDSCAPE, UNSPECIFIED }
