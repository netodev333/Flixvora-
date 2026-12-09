package com.flixvora.ui.state

import androidx.test.core.app.ApplicationProvider
import com.flixvora.ui.player.PlayerMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The player surface is a preference, not a per-open guess. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PlayerModeStateTest {

    private fun viewModel() = FlixvoraViewModel(ApplicationProvider.getApplicationContext())

    @Test
    fun `the player opens as the stage by default`() {
        assertEquals(PlayerMode.STAGE, viewModel().uiState.value.playerMode)
    }

    @Test
    fun `switching to fullscreen updates the state and the preference`() {
        val viewModel = viewModel()
        viewModel.setPlayerMode(PlayerMode.FULLSCREEN)

        assertEquals(PlayerMode.FULLSCREEN, viewModel.uiState.value.playerMode)
        // A fresh view model reads the same preference back: the choice survives a restart.
        assertEquals(PlayerMode.FULLSCREEN, viewModel().uiState.value.playerMode)
    }

    @Test
    fun `ambient light follows the preference`() {
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.playerGradient)

        viewModel.setPlayerGradient(false)
        assertEquals(false, viewModel.uiState.value.playerGradient)
        assertEquals(false, viewModel().uiState.value.playerGradient)
    }
}
