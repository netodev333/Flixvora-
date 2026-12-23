package com.flixvora.ui.player

import org.junit.Assert.assertEquals
import org.junit.Test

/** The two player surfaces must not fight over the phone's orientation. */
class PlayerModeTest {

    @Test
    fun `the stage never turns the phone`() {
        assertEquals(
            PlayerOrientationChoice.UNSPECIFIED,
            PlayerModePolicy.orientationFor(PlayerMode.STAGE, videoWidth = 1920, videoHeight = 1080),
        )
        assertEquals(
            PlayerOrientationChoice.UNSPECIFIED,
            PlayerModePolicy.orientationFor(PlayerMode.STAGE, videoWidth = 0, videoHeight = 0),
        )
    }

    @Test
    fun `fullscreen follows the stream shape`() {
        assertEquals(
            PlayerOrientationChoice.LANDSCAPE,
            PlayerModePolicy.orientationFor(PlayerMode.FULLSCREEN, videoWidth = 1920, videoHeight = 1080),
        )
        assertEquals(
            PlayerOrientationChoice.PORTRAIT,
            PlayerModePolicy.orientationFor(PlayerMode.FULLSCREEN, videoWidth = 1080, videoHeight = 1920),
        )
        // Nothing measured yet: a film is the common case, so start landscape.
        assertEquals(
            PlayerOrientationChoice.LANDSCAPE,
            PlayerModePolicy.orientationFor(PlayerMode.FULLSCREEN, videoWidth = 0, videoHeight = 0),
        )
    }

    @Test
    fun `the toggle is its own inverse`() {
        assertEquals(PlayerMode.FULLSCREEN, PlayerModePolicy.next(PlayerMode.STAGE))
        assertEquals(PlayerMode.STAGE, PlayerModePolicy.next(PlayerMode.FULLSCREEN))
        assertEquals(
            PlayerMode.STAGE,
            PlayerModePolicy.next(PlayerModePolicy.next(PlayerMode.STAGE)),
        )
    }

    @Test
    fun `labels name the surface the viewer is looking at`() {
        assertEquals("Stage", PlayerModePolicy.label(PlayerMode.STAGE))
        assertEquals("Fullscreen", PlayerModePolicy.label(PlayerMode.FULLSCREEN))
    }

    @Test
    fun `speed labels keep one decimal`() {
        assertEquals("1.0", formatPlayerSpeed(1f))
        assertEquals("0.5", formatPlayerSpeed(0.5f))
        assertEquals("1.25", formatPlayerSpeed(1.25f))
        assertEquals("2.0", formatPlayerSpeed(2f))
    }
}
