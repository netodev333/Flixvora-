package com.flixvora.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Controls that hide on their own leave a screen reader user with nothing to focus.
 */
class PlayerControlsTest {

    @Test
    fun `a tap can hide the controls while paused`() {
        assertFalse(PlayerControls.visible(controlsVisible = false, isPlaying = false, accessibilityOn = false))
        assertTrue(PlayerControls.visible(controlsVisible = true, isPlaying = false, accessibilityOn = false))
    }

    @Test
    fun `controls stay when accessibility is on`() {
        assertTrue(PlayerControls.visible(controlsVisible = false, isPlaying = true, accessibilityOn = true))
        assertFalse(PlayerControls.autoHide(isPlaying = true, accessibilityOn = true))
    }

    @Test
    fun `controls hide during normal playback`() {
        assertFalse(PlayerControls.visible(controlsVisible = false, isPlaying = true, accessibilityOn = false))
        assertTrue(PlayerControls.autoHide(isPlaying = true, accessibilityOn = false))
        assertFalse(PlayerControls.autoHide(isPlaying = false, accessibilityOn = false))
    }

    @Test
    fun `a visible control layer is never overridden`() {
        assertTrue(PlayerControls.visible(controlsVisible = true, isPlaying = true, accessibilityOn = false))
    }
}
