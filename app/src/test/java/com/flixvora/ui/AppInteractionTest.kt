package com.flixvora.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.screens.FlixDetailScreen
import com.flixvora.ui.screens.FlixDownloadsScreen
import com.flixvora.ui.screens.FlixHomeScreen
import com.flixvora.ui.screens.FlixMeScreen
import com.flixvora.ui.screens.FlixSearchScreen
import com.flixvora.ui.screens.FlixSettingsScreen
import com.flixvora.ui.screens.FlixWatchlistScreen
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
 * Real composition plus real gestures: these catch the class of bug that only shows up when a
 * screen is actually driven (missing state resets, wrong callback ids, crashes on empty lists).
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class AppInteractionTest {

    @get:Rule val compose = createComposeRule()

    /** Settings lists only boxes now; a section has to be opened before its controls exist. */
    private fun openSettingsBox(label: String) {
        val list = compose.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText(label))
        compose.onNodeWithText(label).performClick()
    }

    private fun show(content: @Composable () -> Unit) {
        compose.setContent {
            FlixvoraTheme(accentTheme = FlixvoraAccentTheme.EMERALD_NEON) {
                Box(Modifier.fillMaxSize().background(FlixColor.bg)) { content() }
            }
        }
    }

    @Test
    fun `me screen offers exactly two profiles and adult asks for the pin`() {
        var requested: com.flixvora.data.ProfileType? = null
        show {
            FlixMeScreen(
                uiState = state(),
                onSwitchProfile = { requested = it },
                onSelectTheme = {},
                onToggleBackgroundAudio = {},
                onToggleWifiOnly = {},
                onToggleAutoDelete = {},
                onClearTempCache = {},
                onClearDownloads = {},
                onCheckUpdates = {},
                onDownloadUpdate = {},
                onOpenDownloads = {},
            )
        }
        val list = compose.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Adult (18+)"))
        // The header repeats the active profile name, so match the first of the two.
        compose.onAllNodesWithText("Safe mode").onFirst().assertExists()
        compose.onNodeWithText("Adult (18+)").performClick()
        assertEquals(com.flixvora.data.ProfileType.ADULT, requested)
        compose.onNodeWithText("Kids Safe").assertDoesNotExist()
        compose.onNodeWithText("Main Member").assertDoesNotExist()
    }

    @Test
    fun `appearance offers the monochrome themes and the oled switch`() {
        var picked: FlixvoraAccentTheme? = null
        var oled: Boolean? = null
        show {
            FlixSettingsScreen(
                uiState = state(),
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
                onAccentTheme = { picked = it },
                onOledBlackChange = { oled = it },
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
        openSettingsBox("Appearance")
        compose.onNodeWithText("Void").assertExists()
        compose.onNodeWithText("Graphite").assertExists()
        compose.onNodeWithText("Graphite").performClick()
        assertEquals(FlixvoraAccentTheme.MONO_GRAPHITE, picked)

        compose.onNodeWithText("Pure black (OLED)").performClick()
        assertEquals(true, oled)
    }

    @Test
    fun `safe mode settings show no pin controls`() {
        show {
            FlixSettingsScreen(
                uiState = state().copy(activeProfile = com.flixvora.data.ProfileType.SAFE, hasParentalPin = true),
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
        openSettingsBox("Profiles and parental lock")
        compose.onNodeWithText("Safe mode").assertExists()
        compose.onNodeWithText("Adult (18+)").assertExists()
        compose.onNodeWithText("Set PIN").assertDoesNotExist()
        compose.onNodeWithText("Change PIN").assertDoesNotExist()
    }

    @Test
    fun `adult mode settings expose the pin controls`() {
        show {
            FlixSettingsScreen(
                uiState = state().copy(activeProfile = com.flixvora.data.ProfileType.ADULT, hasParentalPin = true),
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
        openSettingsBox("Profiles and parental lock")
        compose.onNodeWithText("Change PIN").assertExists()
        compose.onNodeWithText("Remove PIN").assertExists()
    }

    @Test
    fun `opening a box hides every other section`() {
        show {
            FlixSettingsScreen(
                uiState = state(),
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
        // The home page is boxes only: no control belongs to it directly.
        compose.onNodeWithText("Autoplay next episode").assertDoesNotExist()
        compose.onNodeWithText("Playback").assertExists()
        openSettingsBox("Playback")
        compose.onNodeWithText("Autoplay next episode").assertExists()
        // Everything else is off the page, and the boxes went with it.
        compose.onNodeWithText("Appearance").assertDoesNotExist()
        compose.onNodeWithText("About").assertDoesNotExist()
    }

    @Test
    fun `me screen toggles fire from the whole row`() {
        var wifi = 0
        var audio = 0
        show {
            FlixMeScreen(
                uiState = state(),
                onSwitchProfile = {},
                onSelectTheme = {},
                onToggleBackgroundAudio = { audio++ },
                onToggleWifiOnly = { wifi++ },
                onToggleAutoDelete = {},
                onClearTempCache = {},
                onClearDownloads = {},
                onCheckUpdates = {},
                onDownloadUpdate = {},
                onOpenDownloads = {},
            )
        }
        val list = compose.onAllNodes(hasScrollAction()).onFirst()
        list.performScrollToNode(hasText("Download over Wi-Fi only"))
        compose.onNodeWithText("Download over Wi-Fi only").performClick()
        list.performScrollToNode(hasText("Background audio"))
        compose.onNodeWithText("Background audio").performClick()
        assertEquals(1, wifi)
        assertEquals(1, audio)
    }

    @Test
    fun `detail play and my list controls report`() {
        var plays = 0
        var toggles = 0
        show {
            FlixDetailScreen(
                // A fresh title, so the primary button reads "Play" instead of "Resume 62%".
                title = catalog.first().copy(continueProgress = null, continueEpisode = null),
                inWatchlist = false,
                comments = emptyList(),
                staff = emptyList(),
                onOpenStaff = {},
                seasonInfo = emptyList(),
                onOpenSeasonInfo = {},
                shareUrl = "",
                onBack = {},
                recommendations = catalog.drop(1),
                downloadQualities = listOf("1080p"),
                onRequestDownloadQualities = {},
                onOpenRecommendation = {},
                onPlay = { plays++ },
                onPlayEpisode = { _, _ -> },
                onDownloadQuality = { _, _ -> },
                onDownloadEpisode = { _, _ -> },
                onToggleWatchlist = { toggles++ },
                onOpenWatchParty = {},
                onOpenSources = {},
                onPostComment = { _, _ -> },
                onNotify = {},
            )
        }
        compose.onNodeWithText("Play").performClick()
        compose.onAllNodesWithContentDescription("My list").onFirst().performClick()
        assertEquals(1, plays)
        assertEquals(1, toggles)
    }

    private val completedTask = DownloadTask(
        id = "d2", titleId = "t2", title = "Heart of the Beast", subtitle = "1080p",
        posterUrl = "", sizeMb = 600, progress = 100, quality = "1080p",
        status = DownloadStatus.COMPLETED, chunks = emptyList(),
    )

    private fun state() = FlixvoraUiState(
        liveCatalog = catalog,
        categoryItems = catalog,
        searchResults = catalog,
        watchlistItems = catalog.take(3),
        watchlist = catalog.take(3).map { it.id }.toSet(),
        downloads = listOf(
            DownloadTask(
                id = "d1", titleId = "t1", title = "Nosferatu", subtitle = "S1 E1 · 1080p",
                posterUrl = "", sizeMb = 800, progress = 42, quality = "1080p",
                status = DownloadStatus.DOWNLOADING,
                chunks = listOf(com.flixvora.data.DownloadChunk(0, 0, 800, 336, false, 9.5f)),
            ),
            DownloadTask(
                id = "d2", titleId = "t2", title = "Heart of the Beast", subtitle = "1080p",
                posterUrl = "", sizeMb = 600, progress = 100, quality = "1080p",
                status = DownloadStatus.COMPLETED,
                chunks = emptyList(),
            ),
        ),
    )

    @Test
    fun `search field forwards what the viewer types`() {
        val typed = StringBuilder()
        show {
            FlixSearchScreen(
                uiState = state(),
                onQueryChange = { typed.append(it) },
                onOpenTitle = {},
                onBack = {},
            )
        }
        compose.onNode(hasSetTextAction()).performTextInput("dune")
        assertEquals("dune", typed.toString())
    }

    @Test
    fun `tapping a poster opens that title`() {
        var opened: String? = null
        show {
            FlixHomeScreen(
                uiState = state(),
                onRefresh = {},
                onSearchChange = {},
                onSelectCategory = {},
                onPlayTitle = {},
                onOpenDetail = { opened = it.id },
            )
        }
        // The hero and the rails both show the same title, so take the first match.
        compose.onAllNodesWithContentDescription(catalog.first().title).onFirst().performClick()
        assertEquals(catalog.first().id, opened)
    }

    @Test
    fun `finished download row plays the offline copy`() {
        val played = mutableListOf<String>()
        show {
            FlixDownloadsScreen(
                uiState = state().copy(downloads = listOf(completedTask)),
                onToggleTaskStatus = {},
                onRemoveTask = {},
                onClearAll = {},
                onPlayTask = { played += it },
                onBrowse = {},
            )
        }
        compose.onNodeWithText("Completed (1)").performClick()
        // The row lives in a SwipeToDismissBox; drive the click through semantics.
        compose.onNodeWithText("Heart of the Beast").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("t2"), played)
    }

    @Test
    fun `pause button on a downloading row toggles that task`() {
        val toggled = mutableListOf<String>()
        show {
            FlixDownloadsScreen(
                uiState = state(),
                onToggleTaskStatus = { toggled += it },
                onRemoveTask = {},
                onClearAll = {},
                onPlayTask = {},
                onBrowse = {},
            )
        }
        compose.onNodeWithContentDescription("Pause").performSemanticsAction(SemanticsActions.OnClick)
        assertEquals(listOf("d1"), toggled)
    }

    @Test
    fun `settings switches report the new value`() {
        val changes = mutableListOf<Boolean>()
        show {
            FlixSettingsScreen(
                uiState = state().copy(autoplayNext = false),
                onBack = {},
                onAutoplayChange = { changes += it },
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
                onClearSearchHistory = {},
            )
        }
        openSettingsBox("Playback")
        compose.onNodeWithText("Autoplay next episode").assertIsDisplayed()
        compose.onNodeWithText("Autoplay next episode").performClick()
        assertEquals(listOf(true), changes)
    }

    @Test
    fun `watchlist remove targets the saved title`() {
        val removed = mutableListOf<String>()
        show {
            FlixWatchlistScreen(
                uiState = state(),
                onOpenDetail = {},
                onRemoveWatchlist = { removed += it },
                onClearAll = {},
                onBrowse = {},
            )
        }
        compose.onAllNodesWithContentDescription("Remove from My list").onFirst().performClick()
        assertTrue(removed.isNotEmpty())
    }

    private val catalog = listOf(
        sample("t1", "Nosferatu", MediaCategory.MOVIE, 2024, "7.1", "Horror", 62),
        sample("t2", "Heart of the Beast", MediaCategory.MOVIE, 2024, "7.2", "Action", 11),
        sample("t3", "Black Clover", MediaCategory.ANIME, 2026, "8.3", "Action", 62),
    )

    private fun sample(
        id: String,
        title: String,
        category: MediaCategory,
        year: Int,
        rating: String,
        genre: String,
        progress: Int?,
    ) = MediaTitle(
        id = id,
        tmdbId = id.hashCode(),
        title = title,
        editorialTagline = "A story worth staying up for",
        category = category,
        year = year,
        duration = "2h 13m",
        rating = rating,
        ageRating = "16+",
        quality = "4K",
        genres = listOf(genre, "Drama"),
        ottProvider = "Netflix",
        synopsis = "A gothic tale of obsession that keeps unfolding long after the credits.",
        posterUrl = "",
        backdropUrl = "",
        continueProgress = progress,
        continueEpisode = progress?.let { "S1 E3" },
    )
}
