package com.flixvora.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.flixvora.data.AppUpdateState
import com.flixvora.ui.components.FlixUpdateGate
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.FlixvoraTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The full-screen prompt is the only place an update can be answered, so both answers have to be
 * on it, and a forced update has to leave exactly one.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class FlixUpdateGateTest {

    @get:Rule val compose = createComposeRule()

    private var updateNow = 0
    private var later = 0
    private var uninstall = 0

    private fun show(update: AppUpdateState) {
        updateNow = 0
        later = 0
        uninstall = 0
        compose.setContent {
            FlixvoraTheme(accentTheme = FlixvoraAccentTheme.EMERALD_NEON) {
                Box(Modifier.fillMaxSize().background(FlixColor.bg)) {
                    FlixUpdateGate(
                        update = update,
                        onUpdateNow = { updateNow++ },
                        onLater = { later++ },
                        onUninstall = { uninstall++ },
                    )
                }
            }
        }
    }

    private fun available() = AppUpdateState(
        currentVersion = "15.14",
        latestVersion = "15.15",
        isUpdateAvailable = true,
        latestVersionCode = 114,
        sizeBytes = 8_073_000L,
        notes = "Poster gradients in the player, and settings that open one box at a time.",
    )

    @Test
    fun `an available update offers both answers`() {
        show(available())
        compose.onNodeWithText("v15.14", substring = true).assertIsDisplayed()
        compose.onNodeWithText("v15.15", substring = true).assertIsDisplayed()
        compose.onNodeWithText("What's new").assertIsDisplayed()
        compose.onNodeWithText("Update now").assertIsDisplayed()
        compose.onNodeWithText("Later").assertIsDisplayed()
    }

    @Test
    fun `update now starts the download`() {
        show(available())
        compose.onNodeWithText("Update now").performClick()
        assertEquals(1, updateNow)
    }

    @Test
    fun `later is reported so the version can be silenced`() {
        show(available())
        compose.onNodeWithText("Later").performClick()
        assertEquals(1, later)
    }

    @Test
    fun `a forced update leaves no way out`() {
        show(available().copy(forceUpdate = true))
        compose.onNodeWithText("UPDATE REQUIRED").assertIsDisplayed()
        compose.onNodeWithText("Later").assertDoesNotExist()
        compose.onNodeWithText("Update now").assertIsDisplayed()
    }

    @Test
    fun `progress replaces the button while downloading`() {
        show(available().copy(isDownloading = true, downloadProgress = 42))
        compose.onNodeWithText("Downloading 42%").assertIsDisplayed()
        compose.onNodeWithText("Downloading 42%").performClick()
        assertEquals("a running download must not restart", 0, updateNow)
    }

    @Test
    fun `a verified apk offers install instead of a second download`() {
        show(available().copy(readyToInstall = true))
        compose.onNodeWithText("Install now").assertIsDisplayed()
        compose.onNodeWithText("Install now").performClick()
        assertEquals(1, updateNow)
    }

    @Test
    fun `a signature clash routes to the uninstall path`() {
        show(available().copy(signatureConflict = true))
        compose.onNodeWithText("Uninstall and update").performClick()
        assertEquals(1, uninstall)
        assertEquals(0, updateNow)
    }
}
