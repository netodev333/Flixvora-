package com.flixvora.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.ui.screens.FlixDetailScreen
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.FlixvoraTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The stage frame is the picture, so the page under it must not repeat what the frame already
 * does. These pin the split: header art, Play, Add to My list, Sources and the source chips are
 * the page's own, and every one of them used to show up under the frame - the header even showed
 * up cut in half at the frame's bottom edge.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class DetailMinimalPlayerTest {

    @get:Rule
    val compose = createComposeRule()

    private val title = MediaTitle(
        id = "t1",
        tmdbId = 1,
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
        synopsis = "A quiet night goes wrong.",
        posterUrl = "",
        backdropUrl = "",
    )

    private fun show(minimalPlayer: Boolean, topSpace: Int = 0) {
        compose.setContent {
            FlixvoraTheme(accentTheme = FlixvoraAccentTheme.MONO_VOID) {
                FlixDetailScreen(
                    title = title,
                    minimalPlayer = minimalPlayer,
                    topSpace = topSpace.dp,
                    inWatchlist = false,
                    comments = emptyList(),
                    shareUrl = "",
                    onBack = {},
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
        }
    }

    @Test
    fun minimalPlayerDropsThePagesOwnActions() {
        show(minimalPlayer = true, topSpace = 200)

        compose.onNodeWithText("Play").assertDoesNotExist()
        compose.onNodeWithText("Add to My list").assertDoesNotExist()
        compose.onNodeWithText("Sources").assertDoesNotExist()
        compose.onNodeWithText("Direct").assertDoesNotExist()
        compose.onNodeWithText("Torrent").assertDoesNotExist()
        compose.onNodeWithText("CloudStream").assertDoesNotExist()

        compose.onNodeWithText("My list").assertExists()
        compose.onNodeWithText("Download").assertExists()
        compose.onNodeWithText("Party").assertExists()
        compose.onNodeWithText("Watch").assertExists()
    }

    @Test
    fun fullPageKeepsThemWhenTheFrameIsClosed() {
        show(minimalPlayer = false)

        compose.onNodeWithText("Play").assertExists()
        compose.onNodeWithText("Add to My list").assertExists()
        compose.onNodeWithText("Sources").assertExists()
        compose.onNodeWithText("Direct").assertExists()
        compose.onNodeWithText("My list").assertExists()
    }
}
