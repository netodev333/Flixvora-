package com.flixvora.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tv
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.flixvora.ui.components.PinLockPanel
import com.flixvora.ui.design.CentreEntry
import com.flixvora.ui.design.CentreSheet
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.screens.FlixSettingsScreen
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.state.HistoryRow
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
 * The deep-test report's UI findings, driven through real composition: a wrong PIN has to say so,
 * one history row reads "1 entry", and the menu sheet's second row must be reachable.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class BugFixesUiTest {

    @get:Rule val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            FlixvoraTheme(accentTheme = FlixvoraAccentTheme.EMERALD_NEON) {
                Box(Modifier.fillMaxSize().background(FlixColor.bg)) { content() }
            }
        }
    }

    private fun settings(state: FlixvoraUiState) {
        show {
            FlixSettingsScreen(
                uiState = state,
                onBack = {},
                onAutoplayChange = {},
                onDataSaverChange = {},
                onSubtitleSizeChange = {},
                onSubtitleLanguageChange = {},
                onStreamQualityChange = {},
                onDownloadQualityChange = {},
                onWifiOnlyChange = {},
                onAutoDeleteChange = {},
                onBackgroundAudioChange = {},
                onAccentTheme = {},
                onProfileSwitch = {},
                onSetPin = { _, _ -> },
                onRemovePin = {},
                onClearCache = {},
                onRefreshCache = {},
                onCheckUpdates = {},
                onClearHistory = {},
                onClearDownloads = {},
            )
        }
    }

    @Test
    fun `a rejected pin shows the error the view model reported`() {
        show {
            PinLockPanel(
                error = true,
                onVerify = {},
                onDismiss = {},
            )
        }
        compose.onNodeWithText("Incorrect PIN. Try again.").assertIsDisplayed()
    }

    @Test
    fun `typing again clears the error`() {
        var typed = 0
        show {
            PinLockPanel(
                error = true,
                onVerify = {},
                onTyped = { typed++ },
                onDismiss = {},
            )
        }
        compose.onAllNodes(hasSetTextAction()).onFirst().performTextInput("1234")
        assertEquals(1, typed)
    }

    @Test
    fun `a locked keypad says so instead of blaming the pin`() {
        // The backoff runs on the clock, so the test clock is frozen at the moment of rejection.
        compose.mainClock.autoAdvance = false
        show {
            PinLockPanel(
                error = true,
                lockSeconds = 30,
                onVerify = {},
                onDismiss = {},
            )
        }
        compose.onNodeWithText("Too many attempts", substring = true).assertExists()
        compose.onAllNodesWithText("Incorrect PIN", substring = true).assertCountEquals(0)
    }

    @Test
    fun `the lock message counts down and then the wrong pin message returns`() {
        compose.mainClock.autoAdvance = false
        show {
            PinLockPanel(
                error = true,
                lockSeconds = 3,
                onVerify = {},
                onDismiss = {},
            )
        }
        compose.onNodeWithText("Too many attempts", substring = true).assertExists()
        compose.mainClock.advanceTimeBy(3_500)
        compose.onAllNodesWithText("Too many attempts", substring = true).assertCountEquals(0)
        compose.onNodeWithText("Incorrect PIN. Try again.").assertExists()
    }

    @Test
    fun `the unlock button waits while the pin is checked`() {
        show {
            PinLockPanel(
                error = false,
                busy = true,
                onVerify = {},
                onDismiss = {},
            )
        }
        compose.onNodeWithTag("pin_submit").assertIsNotEnabled()
    }

    @Test
    fun `one history row reads as a single entry`() {
        settings(
            FlixvoraUiState(
                historyRows = listOf(
                    HistoryRow(
                        id = "h1",
                        subjectId = "1",
                        title = "Nosferatu",
                        posterUrl = "",
                        isTvShow = false,
                        season = 0,
                        episode = 0,
                        percent = 8,
                        watchedMs = 600_000L,
                        totalMs = 7_200_000L,
                        updatedAt = 0L,
                    )
                )
            )
        )
        compose.onAllNodes(hasScrollAction()).onFirst().performScrollToNode(hasText("Privacy and data"))
        compose.onNodeWithText("Privacy and data").performClick()
        compose.onNodeWithText("1 entry", substring = true).assertIsDisplayed()
        compose.onAllNodesWithText("1 entries", substring = true).assertCountEquals(0)
    }

    @Test
    fun `every menu sheet row is on screen`() {
        val entries = listOf(
            CentreEntry("home", "Home", Icons.Filled.Home),
            CentreEntry("movies", "Movies", Icons.Filled.Movie),
            CentreEntry("series", "Series", Icons.Filled.Tv),
            CentreEntry("anime", "Anime", Icons.Filled.AutoAwesome),
            CentreEntry("downloads", "Downloads", Icons.Filled.Download),
            CentreEntry("settings", "Settings", Icons.Filled.Settings),
        )
        var picked = ""
        show {
            CentreSheet(
                visible = true,
                entries = entries,
                onDismiss = {},
                onPick = { picked = it },
            )
        }
        entries.forEach { entry ->
            compose.onNodeWithText(entry.label).assertIsDisplayed()
        }
        compose.onNodeWithText("Settings").performClick()
        assertEquals("settings", picked)
    }
}
