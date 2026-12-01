package com.flixvora.core

/**
 * The player hides its controls three seconds after the last interaction, which also
 * hides every control from a screen reader. With accessibility on they stay put.
 */
object PlayerControls {

    fun visible(controlsVisible: Boolean, isPlaying: Boolean, accessibilityOn: Boolean): Boolean =
        controlsVisible || !isPlaying || accessibilityOn

    fun autoHide(isPlaying: Boolean, accessibilityOn: Boolean): Boolean =
        isPlaying && !accessibilityOn
}
