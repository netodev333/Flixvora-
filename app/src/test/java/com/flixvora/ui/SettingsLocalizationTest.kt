package com.flixvora.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.screens.FlixSettingsScreen
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.FlixvoraTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The language switch lives on this screen, so it is the one that has to actually change when the
 * user picks Hindi. Before the strings were extracted, the page stayed English under a Hindi
 * picker.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "hi-w390dp-h844dp-xxhdpi")
class SettingsLocalizationTest {

    @get:Rule val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            FlixvoraTheme(accentTheme = FlixvoraAccentTheme.EMERALD_NEON) {
                Box(Modifier.fillMaxSize().background(FlixColor.bg)) { content() }
            }
        }
    }

    private fun settings() {
        show {
            FlixSettingsScreen(
                uiState = FlixvoraUiState(),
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
    fun the_section_boxes_are_in_hindi() {
        settings()
        compose.onNodeWithText("प्लेबैक").assertExists()
        compose.onAllNodesWithText("Autoplay, background audio, quality").assertCountEquals(0)
    }

    @Test
    fun the_bar_title_is_in_hindi() {
        settings()
        compose.onAllNodesWithText("सेटिंग्स").assertCountEquals(2) // bar title and grid header
        compose.onNodeWithText("प्रबंधित करें").assertExists()
    }
}
