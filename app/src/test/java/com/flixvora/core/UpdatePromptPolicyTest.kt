package com.flixvora.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdatePromptPolicyTest {

    private fun show(
        available: Boolean = true,
        latest: String? = "15.15",
        force: Boolean = false,
        skipped: String? = null,
        playerOpen: Boolean = false,
    ) = UpdatePromptPolicy.shouldShow(available, latest, force, skipped, playerOpen)

    @Test
    fun `a new build interrupts at once`() {
        assertTrue(show())
    }

    @Test
    fun `nothing to update means no screen`() {
        assertFalse(show(available = false))
        assertFalse(show(latest = null))
        assertFalse(show(latest = "  "))
    }

    @Test
    fun `later silences that version only`() {
        assertFalse(show(skipped = "15.15"))
        assertTrue("a newer build must ask again", show(latest = "15.16", skipped = "15.15"))
    }

    @Test
    fun `a forced update ignores later`() {
        assertTrue(show(force = true, skipped = "15.15"))
    }

    @Test
    fun `a film in progress is not cut in half`() {
        assertFalse(show(playerOpen = true))
        assertTrue("forced updates still wait for the player to close", show(force = true, playerOpen = true))
    }
}
