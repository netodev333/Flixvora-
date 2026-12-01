package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PlayerOrientationPolicyTest {

    @Test
    fun `widescreen video goes landscape`() {
        assertEquals(
            PlayerOrientation.LANDSCAPE,
            PlayerOrientationPolicy.orientation(1920, 1080),
        )
    }

    @Test
    fun `unknown size starts landscape so the first frame is not letterboxed`() {
        assertEquals(
            PlayerOrientation.LANDSCAPE,
            PlayerOrientationPolicy.orientation(0, 0),
        )
    }

    @Test
    fun `vertical video keeps portrait`() {
        assertEquals(
            PlayerOrientation.PORTRAIT,
            PlayerOrientationPolicy.orientation(720, 1280),
        )
        assertEquals(
            PlayerOrientation.PORTRAIT,
            PlayerOrientationPolicy.orientation(1080, 1080),
        )
    }

    @Test
    fun `audio surface stays portrait`() {
        assertEquals(
            PlayerOrientation.PORTRAIT,
            PlayerOrientationPolicy.orientation(1920, 1080, audioOnly = true),
        )
    }

    @Test
    fun `reels are always portrait`() {
        assertEquals(
            PlayerOrientation.PORTRAIT,
            PlayerOrientationPolicy.orientation(1920, 1080, reelSurface = true),
        )
    }

    @Test
    fun `resize modes cycle fit fill zoom`() {
        val fit = PlayerOrientationPolicy.RESIZE_FIT
        val fill = PlayerOrientationPolicy.nextResizeMode(fit)
        val zoom = PlayerOrientationPolicy.nextResizeMode(fill)
        assertEquals(PlayerOrientationPolicy.RESIZE_FILL, fill)
        assertEquals(PlayerOrientationPolicy.RESIZE_ZOOM, zoom)
        assertEquals(fit, PlayerOrientationPolicy.nextResizeMode(zoom))
        assertEquals("Fit", PlayerOrientationPolicy.resizeModeLabel(fit))
        assertEquals("Crop", PlayerOrientationPolicy.resizeModeLabel(zoom))
    }
}
