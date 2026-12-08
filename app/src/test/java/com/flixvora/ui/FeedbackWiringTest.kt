package com.flixvora.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.RecordingFeedback
import com.flixvora.core.sfx.Sfx
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.ProfileType
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixPosterCard
import com.flixvora.ui.design.NavEntry
import com.flixvora.ui.design.ShufflerNavBar
import com.flixvora.ui.screens.FlixDetailScreen
import com.flixvora.ui.screens.FlixSettingsScreen
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.FlixvoraTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Drives real composables with real gestures and asserts what the user would hear. The engine
 * itself is swapped for a [RecordingFeedback], so these tests fail if a tap stops producing a
 * sound, if a screen plays two sounds for one touch, or if the settings switches go silent.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class FeedbackWiringTest {

    @get:Rule val compose = createComposeRule()

    private val feedback = RecordingFeedback()

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            FlixvoraTheme(accentTheme = FlixvoraAccentTheme.EMERALD_NEON) {
                CompositionLocalProvider(LocalFeedback provides feedback) {
                    Box(Modifier.fillMaxSize().background(FlixColor.bg)) { content() }
                }
            }
        }
    }

    private fun title(id: String) = MediaTitle(
        id = id,
        tmdbId = id.hashCode(),
        title = "Title $id",
        editorialTagline = "A story worth staying up for",
        category = MediaCategory.MOVIE,
        year = 2024,
        duration = "2h 13m",
        rating = "7.4",
        ageRating = "16+",
        quality = "4K",
        genres = listOf("Horror"),
        ottProvider = "Netflix",
        synopsis = "A gothic tale.",
        posterUrl = "",
        backdropUrl = "",
    )

    @Test
    fun `a poster card plays the tap and one light haptic`() {
        var clicks = 0
        show {
            FlixPosterCard(item = title("t1"), onClick = { clicks++ })
        }
        compose.onAllNodesWithContentDescription("Title t1").onFirst().performClick()
        assertEquals(1, clicks)
        assertEquals(listOf(Sfx.TAP), feedback.sounds)
        assertEquals(listOf(FlixHaptic.LIGHT), feedback.haptics)
    }

    @Test
    fun `a nav tab plays the tab tick instead of the tap`() {
        var selected = -1
        show {
            ShufflerNavBar(
                entries = listOf(
                    NavEntry("Movies", Icons.Filled.Home),
                    NavEntry("Downloads", Icons.Filled.Download),
                    NavEntry("Me", Icons.Filled.Person),
                ),
                selected = 0,
                onSelect = { selected = it },
                onCentre = {},
            )
        }
        compose.onAllNodesWithContentDescription("Me").onFirst().performClick()
        assertEquals(2, selected)
        assertEquals(listOf(Sfx.TAB_TICK), feedback.sounds)
        assertEquals(listOf(FlixHaptic.SELECTION), feedback.haptics)
    }

    @Test
    fun `the play button starts playback with the play clip, not a tap`() {
        show {
            FlixDetailScreen(
                title = title("t1"),
                inWatchlist = false,
                comments = emptyList(),
                staff = emptyList(),
                onOpenStaff = {},
                seasonInfo = emptyList(),
                onOpenSeasonInfo = {},
                shareUrl = "",
                onBack = {},
                recommendations = emptyList(),
                downloadQualities = listOf("1080p"),
                onRequestDownloadQualities = {},
                onOpenRecommendation = {},
                onPlay = {},
                onPlayEpisode = { _, _ -> },
                onDownloadQuality = { _, _ -> },
                onDownloadEpisode = { _, _ -> },
                onToggleWatchlist = {},
                onOpenWatchParty = {},
                onOpenSources = {},
                onPostComment = { _, _ -> },
                onNotify = {},
            )
        }
        compose.onNodeWithText("Play").performClick()
        assertEquals(listOf(Sfx.PLAY_START), feedback.sounds)
    }

    @Test
    fun `adding to my list is silent here because the write reports it`() {
        // The bell comes from the ViewModel once the row is actually in the database; a click
        // sound on top would be a second, wrong answer to the same touch.
        show {
            FlixDetailScreen(
                title = title("t1"),
                inWatchlist = false,
                comments = emptyList(),
                staff = emptyList(),
                onOpenStaff = {},
                seasonInfo = emptyList(),
                onOpenSeasonInfo = {},
                shareUrl = "",
                onBack = {},
                recommendations = emptyList(),
                downloadQualities = listOf("1080p"),
                onRequestDownloadQualities = {},
                onOpenRecommendation = {},
                onPlay = {},
                onPlayEpisode = { _, _ -> },
                onDownloadQuality = { _, _ -> },
                onDownloadEpisode = { _, _ -> },
                onToggleWatchlist = {},
                onOpenWatchParty = {},
                onOpenSources = {},
                onPostComment = { _, _ -> },
                onNotify = {},
            )
        }
        compose.onAllNodesWithContentDescription("My list").onFirst().performClick()
        assertTrue("expected no sound, got ${feedback.sounds}", feedback.sounds.isEmpty())
    }

    @Test
    fun `a settings switch plays the toggle and the group row is reachable`() {
        var sound = true
        var groupToggles = 0
        show {
            FlixSettingsScreen(
                uiState = FlixvoraUiState(activeProfile = ProfileType.SAFE),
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
                onSoundEnabledChange = { sound = it },
                onSfxGroupChange = { _, _ -> groupToggles++ },
            )
        }
        val list = compose.onAllNodes(hasScrollAction()).onFirst()
        // Settings opens one box at a time; the sound controls live inside their own box.
        list.performScrollToNode(hasText("Sound and haptics"))
        compose.onNodeWithText("Sound and haptics").performClick()
        // Opening a box is a tap of its own; the assertions below are about the switch inside it.
        feedback.clear()
        list.performScrollToNode(hasText("Sound effects"))
        compose.onNodeWithText("Sound effects").performClick()
        assertEquals(false, sound)
        assertEquals(listOf(Sfx.TOGGLE), feedback.sounds)
        assertEquals(listOf(FlixHaptic.LIGHT), feedback.haptics)

        feedback.clear()
        list.performScrollToNode(hasText("Scroll and swipe"))
        compose.onNodeWithText("Scroll and swipe").performClick()
        assertEquals(1, groupToggles)
        assertEquals(listOf(Sfx.TOGGLE), feedback.sounds)
    }
}
