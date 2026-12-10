package com.flixvora.ui.player

import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.doubleClick
import com.flixvora.data.EpisodeItem
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.PlayerSession
import com.flixvora.data.SeasonItem
import com.flixvora.ui.components.FlixPlayerOverlay
import com.flixvora.ui.theme.FlixvoraTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The chrome rules a viewer notices immediately: the picture's own tap shows and hides the
 * controls, a series keeps its episode skip pair on screen, and the PiP window carries none of it.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class PlayerChromeTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val session = PlayerSession(
        title = "Pool Night",
        subtitle = "Hindi · 2026",
        backdropUrl = "",
        durationSeconds = 1_500,
        tmdbId = 7,
        audioTracks = emptyList(),
        streamUrl = "",
        subjectId = "7",
        season = 1,
        episode = 2,
    )

    private val series = MediaTitle(
        id = "7",
        tmdbId = 7,
        title = "Pool Night",
        editorialTagline = "",
        category = MediaCategory.ANIME,
        year = 2026,
        duration = "26m",
        rating = "8.1",
        ageRating = "16+",
        quality = "1080p",
        genres = listOf("Mystery"),
        ottProvider = "Flixvora",
        synopsis = "",
        posterUrl = "",
        backdropUrl = "",
        seasons = listOf(
            SeasonItem(
                seasonNumber = 1,
                label = "Season 1",
                episodes = listOf(
                    EpisodeItem(1, "One", "26m", "", 0),
                    EpisodeItem(2, "Two", "26m", "", 0),
                    EpisodeItem(3, "Three", "26m", "", 0),
                ),
            ),
        ),
    )

    /**
     * Auto-advance off: the chrome hides itself three seconds after it appears, and a test clock
     * that runs free would have it gone before the first assertion.
     */
    private fun show(
        inPip: Boolean = false,
        title: MediaTitle? = series,
        onPlayEpisode: (Int, EpisodeItem) -> Unit = { _, _ -> },
    ) {
        // A screen reader pins the chrome on screen by design; pin it off so a tap can hide it.
        val manager = androidx.test.core.app.ApplicationProvider
            .getApplicationContext<android.content.Context>()
            .getSystemService(android.view.accessibility.AccessibilityManager::class.java)
        org.robolectric.Shadows.shadowOf(manager).setEnabled(false)
        compose.mainClock.autoAdvance = false
        compose.setContent {
            FlixvoraTheme {
                Box(
                    Modifier.fillMaxSize().background(Color(0xFF101014)),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    FlixPlayerOverlay(
                        session = session,
                        title = title,
                        mode = PlayerMode.STAGE,
                        inPip = inPip,
                        onClose = {},
                        onEnterPip = {},
                        onNotify = {},
                        onPlayEpisode = onPlayEpisode,
                    )
                }
            }
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
    }

    /** Lets the tap/double-tap timeouts resolve without reaching the auto-hide window. */
    private fun settle() = compose.mainClock.advanceTimeBy(400)

    @Test
    fun seriesKeepsBothSkipButtonsOnScreen() {
        show()

        compose.onNodeWithContentDescription("Previous episode").assertExists()
        compose.onNodeWithContentDescription("Next episode").assertExists()
    }

    @Test
    fun theEpisodePairStepsToTheNeighbouringEpisodes() {
        val calls = mutableListOf<Pair<Int, Int>>()
        show(onPlayEpisode = { season, episode -> calls += season to episode.number })

        // The session sits on S1E2 of a three-episode season.
        compose.onNodeWithContentDescription("Next episode").performClick()
        compose.onNodeWithContentDescription("Previous episode").performClick()

        assertEquals(listOf(1 to 3, 1 to 1), calls)
    }

    @Test
    fun aMovieHasNoSkipButtons() {
        show(title = series.copy(seasons = emptyList()))

        compose.onNodeWithContentDescription("Previous episode").assertDoesNotExist()
        compose.onNodeWithContentDescription("Next episode").assertDoesNotExist()
    }

    // The picture's own tap is the one gesture Robolectric cannot drive: the touch is routed into
    // the PlayerView interop layer instead of the Compose layer above it. The rule it relies on is
    // pinned in PlayerControlsTest (`a tap can hide the controls while paused`).

    @Test
    fun pipDrawsNoControlsAtAll() {
        show(inPip = true)

        compose.onNodeWithText("Pool Night").assertDoesNotExist()
        compose.onNodeWithContentDescription("Previous episode").assertDoesNotExist()
        compose.onNodeWithContentDescription("Next episode").assertDoesNotExist()
    }

    @Test
    fun doubleTapOnTheMiddleOfThePictureDoesNotThrow() {
        show()
        compose.onRoot().performTouchInput { doubleClick(Offset(width * 0.5f, height * 0.12f)) }
        settle()
        compose.onNodeWithText("Pool Night").assertExists()
    }
}
