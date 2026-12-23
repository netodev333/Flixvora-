package com.flixvora.core

/**
 * The player hides its controls three seconds after the last interaction, which also
 * hides every control from a screen reader. With accessibility on they stay put.
 */
object PlayerControls {

    /**
     * A tap is the only thing that decides: while paused the chrome used to stay up for good, so
     * the second tap on a paused picture did nothing. Pausing still shows the chrome - the overlay
     * sets [controlsVisible] when playback stops - but a tap can always take it away again.
     */
    fun visible(controlsVisible: Boolean, isPlaying: Boolean, accessibilityOn: Boolean): Boolean =
        controlsVisible || accessibilityOn

    fun autoHide(isPlaying: Boolean, accessibilityOn: Boolean): Boolean =
        isPlaying && !accessibilityOn
}
