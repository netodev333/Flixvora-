package com.flixvora.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.assertIsDisplayed
import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.FlixvoraTheme
import com.flixvora.ui.screens.FlixBrowseScreen
import com.flixvora.ui.screens.FlixDiagnosticsScreen
import com.flixvora.ui.screens.FlixDownloadsScreen
import com.flixvora.ui.screens.FlixHistoryScreen
import com.flixvora.ui.screens.FlixHomeScreen
import com.flixvora.ui.screens.FlixIntroScreen
import com.flixvora.ui.screens.FlixNotificationsScreen
import com.flixvora.ui.screens.FlixRankScreen
import com.flixvora.ui.screens.FlixSearchScreen
import com.flixvora.ui.screens.FlixWatchlistScreen
import com.flixvora.ui.state.FlixvoraUiState
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every screen in the states the gallery never shot: nothing loaded, a failed load, an empty list.
 * A screen that only looks right when the network answered is a screen that breaks on a train.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class DeepSweepTest {

    @get:Rule val compose = createComposeRule()

    private fun capture(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            FlixvoraTheme(accentTheme = FlixvoraAccentTheme.MONO_VOID) {
                Box(Modifier.fillMaxSize().background(FlixColor.bg)) { content() }
            }
        }
        compose.onRoot().captureRoboImage("build/screens/deep-$name.png")
    }

    private fun home(state: FlixvoraUiState) = @Composable {
        FlixHomeScreen(
            uiState = state,
            onRefresh = {},
            onSearchChange = {},
            onSelectCategory = {},
            onPlayTitle = {},
            onOpenDetail = {},
        )
    }

    @Test
    fun homeLoading() = capture("home-loading", home(FlixvoraUiState(isLoading = true)))

    @Test
    fun homeError() = capture(
        "home-error",
        home(FlixvoraUiState(loadError = "Could not reach the catalogue. Check the connection.")),
    )

    @Test
    fun homeEmpty() = capture("home-empty", home(FlixvoraUiState()))

    @Test
    fun watchlistEmpty() = capture("watchlist-empty") {
        FlixWatchlistScreen(
            uiState = FlixvoraUiState(),
            onOpenDetail = {},
            onRemoveWatchlist = {},
            onClearAll = {},
            onBrowse = {},
        )
    }

    @Test
    fun downloadsEmpty() = capture("downloads-empty") {
        FlixDownloadsScreen(
            uiState = FlixvoraUiState(),
            onToggleTaskStatus = {},
            onRemoveTask = {},
            onClearAll = {},
            onPlayTask = {},
            onBrowse = {},
        )
    }

    @Test
    fun downloadsEveryStatus() = capture("downloads-statuses") {
        FlixDownloadsScreen(
            uiState = FlixvoraUiState(downloads = listOf(
                task("d1", DownloadStatus.DOWNLOADING, 42, null),
                task("d2", DownloadStatus.PAUSED, 18, null),
                task("d3", DownloadStatus.FAILED, 61, "Disk full"),
                task("d4", DownloadStatus.COMPLETED, 100, null),
            )),
            onToggleTaskStatus = {},
            onRemoveTask = {},
            onClearAll = {},
            onPlayTask = {},
            onBrowse = {},
        )
    }

    @Test
    fun historyEmpty() = capture("history-empty") {
        FlixHistoryScreen(
            uiState = FlixvoraUiState(),
            onOpenSubject = {},
            onRemove = {},
            onClearAll = {},
            onBrowse = {},
            onBack = {},
        )
    }

    @Test
    fun searchIdle() = capture("search-idle") {
        FlixSearchScreen(
            uiState = FlixvoraUiState(recentSearches = listOf("love", "anime")),
            onQueryChange = {},
            onOpenTitle = {},
            onBack = {},
        )
    }

    @Test
    fun searchNoResults() = capture("search-no-results") {
        FlixSearchScreen(
            uiState = FlixvoraUiState(searchQuery = "zzzzqqq", searchResults = emptyList()),
            onQueryChange = {},
            onOpenTitle = {},
            onBack = {},
        )
    }

    @Test
    fun searchInProgress() = capture("search-progress") {
        FlixSearchScreen(
            uiState = FlixvoraUiState(
                searchQuery = "kaiju",
                searchResults = emptyList(),
                searchInProgress = true,
            ),
            onQueryChange = {},
            onOpenTitle = {},
            onBack = {},
        )
    }

    @Test
    fun browseEmpty() = capture("browse-empty") {
        FlixBrowseScreen(
            title = "Movies",
            items = emptyList(),
            isLoading = false,
            hasMore = false,
            onBack = {},
            onRetry = {},
            onLoadMore = {},
            onOpenDetail = {},
        )
    }

    @Test
    fun browseLoading() = capture("browse-loading") {
        FlixBrowseScreen(
            title = "Anime",
            items = emptyList(),
            isLoading = true,
            hasMore = false,
            onBack = {},
            onRetry = {},
            onLoadMore = {},
            onOpenDetail = {},
        )
    }

    @Test
    fun inboxEmpty() = capture("inbox-empty") {
        FlixNotificationsScreen(
            items = emptyList(),
            isLoading = false,
            error = null,
            onBack = {},
            onRetry = {},
            onOpen = {},
        )
    }

    @Test
    fun inboxError() {
        compose.setContent {
            FlixvoraTheme(accentTheme = FlixvoraAccentTheme.MONO_VOID) {
                FlixNotificationsScreen(
                    items = emptyList(),
                    isLoading = false,
                    error = "Inbox unavailable",
                    onBack = {},
                    onRetry = {},
                    onOpen = {},
                )
            }
        }
        compose.onNodeWithText("Inbox unavailable").assertIsDisplayed()
        compose.onRoot().captureRoboImage("build/screens/deep-inbox-error.png")
    }

    @Test
    fun rankEmpty() = capture("rank-empty") {
        FlixRankScreen(
            categories = listOf(com.flixvora.data.model.RankingCategory("Trending", "trending")),
            items = emptyList(),
            selectedType = "trending",
            isLoading = false,
            error = null,
            onBack = {},
            onRetry = {},
            onSelectCategory = {},
            onOpenTitle = {},
        )
    }

    @Test
    fun rankError() = capture("rank-error") {
        FlixRankScreen(
            categories = listOf(com.flixvora.data.model.RankingCategory("Trending", "trending")),
            items = emptyList(),
            selectedType = "trending",
            isLoading = false,
            error = "Ranking service down",
            onBack = {},
            onRetry = {},
            onSelectCategory = {},
            onOpenTitle = {},
        )
    }

    @Test
    fun intro() = capture("intro") { FlixIntroScreen(onFinish = {}) }

    @Test
    fun diagnosticsRunning() = capture("diagnostics-running") {
        FlixDiagnosticsScreen(
            rows = listOf(
                com.flixvora.data.DiagnosticRow("Catalogue", "12 titles", true),
                com.flixvora.data.DiagnosticRow("Streams", "2 of 9 unreachable", false),
                com.flixvora.data.DiagnosticRow("Downloads", "Storage full", false),
            ),
            running = true,
            onBack = {},
            onRun = {},
        )
    }

    private fun task(
        id: String,
        status: DownloadStatus,
        progress: Int,
        error: String?,
    ) = DownloadTask(
        id = id,
        titleId = "t1",
        title = "Frieren: Beyond Journey's End",
        subtitle = "S1 E3 · 1080p",
        posterUrl = "",
        sizeMb = 820,
        progress = progress,
        quality = "1080p",
        status = status,
        chunks = emptyList(),
        failureReason = error,
    )
}
