package com.flixvora.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSpinnerTest {

    @Test
    fun `a quick swap never flashes a spinner`() {
        assertFalse(PlaybackSpinner.shouldShow(buffering = true, error = null, waitedMs = 150))
    }

    @Test
    fun `a real stall shows the spinner`() {
        assertTrue(PlaybackSpinner.shouldShow(buffering = true, error = null, waitedMs = PlaybackSpinner.DELAY_MS))
    }

    @Test
    fun `the spinner clears as soon as playback resumes`() {
        assertFalse(PlaybackSpinner.shouldShow(buffering = false, error = null, waitedMs = 5_000))
    }

    @Test
    fun `an error replaces the spinner`() {
        assertFalse(PlaybackSpinner.shouldShow(buffering = true, error = "Stream unavailable", waitedMs = 5_000))
    }
}
