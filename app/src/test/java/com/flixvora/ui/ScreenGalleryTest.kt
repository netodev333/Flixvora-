package com.flixvora.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.flixvora.ui.design.NavEntry
import com.flixvora.ui.design.flixLiquidGlass
import com.flixvora.ui.design.rememberFlixHazeState
import com.flixvora.ui.design.PillTabs
import com.flixvora.ui.design.ShufflerNavBar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onRoot
import com.flixvora.data.AppNotification
import com.flixvora.data.DownloadChunk
import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.ProfileType
import com.flixvora.data.model.RankingCategory













import dev.chrisbanes.haze.HazeState

import com.flixvora.ui.components.FlixUpdateGate
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.LocalFlixHaze

import com.flixvora.ui.screens.FlixBrowseScreen
import com.flixvora.ui.screens.FlixRankScreen
import com.flixvora.ui.screens.FlixDetailScreen
import com.flixvora.ui.screens.FlixDownloadsScreen
import com.flixvora.ui.screens.FlixHistoryScreen
import com.flixvora.ui.screens.FlixHomeScreen
import com.flixvora.ui.screens.FlixMeScreen
import com.flixvora.ui.screens.FlixNotificationsScreen
import com.flixvora.ui.screens.FlixSearchScreen
import com.flixvora.ui.screens.FlixSettingsScreen
import com.flixvora.ui.screens.FlixWatchlistScreen
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.state.HistoryProgress
import com.flixvora.ui.state.HistoryRow
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.FlixvoraTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-xxhdpi")
class ScreenGalleryTest {

  @get:Rule val compose = createComposeRule()

  /** The gallery shoots the shipped default: the monochrome OLED theme. */
  private val GALLERY_THEME = FlixvoraAccentTheme.MONO_VOID

  private fun capture(name: String, content: @Composable () -> Unit) {
    compose.setContent {
      FlixvoraTheme(accentTheme = GALLERY_THEME) {
        Box(Modifier.fillMaxSize().background(FlixColor.bg)) { content() }
      }
    }
    compose.onRoot().captureRoboImage("build/screens/$name.png")
  }

  /** Same as [capture], but scrolls the first scrollable list to [scrollTo] first. */
  private fun captureScrolled(
    name: String,
    scrollTo: String,
    content: @Composable () -> Unit,
    openBox: String? = null,
  ) {
    compose.setContent {
      FlixvoraTheme(accentTheme = GALLERY_THEME) {
        Box(Modifier.fillMaxSize().background(FlixColor.bg)) { content() }
      }
    }
    val list = compose.onAllNodes(hasScrollAction()).onFirst()
    if (openBox != null) {
      list.performScrollToNode(hasText(openBox))
      compose.onNodeWithText(openBox).performClick()
    }
    list.performScrollToNode(hasText(scrollTo))
    compose.onRoot().captureRoboImage("build/screens/$name.png")
  }

  private fun settingsScreen(state: FlixvoraUiState) = @Composable {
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

  @Test
  fun profileSectionSafe() = captureScrolled(
    "13-profile-safe",
    "Safe mode needs no password. Open Adult (18+) to set a 4-6 digit PIN.",
    settingsScreen(state().copy(activeProfile = ProfileType.SAFE, hasParentalPin = true)),
    openBox = "Profiles and parental lock",
  )

  @Test
  fun profileSectionAdult() = captureScrolled(
    "14-profile-adult",
    "Change PIN",
    settingsScreen(state().copy(activeProfile = ProfileType.ADULT, hasParentalPin = true)),
    openBox = "Profiles and parental lock",
  )

  @Test
  fun home() = capture("01-home") {
    val haze = HazeState()
    CompositionLocalProvider(LocalFlixHaze provides haze) {
      FlixHomeScreen(
        uiState = state(),
        onRefresh = {},
        onSearchChange = {},
        onSelectCategory = {},
        onPlayTitle = {},
        onOpenDetail = {},
      )
    }
  }

  @Test
  fun detail() = capture("02-detail") {
    FlixDetailScreen(
      title = sampleCatalog().first(),
      inWatchlist = true,
      comments = emptyList(),
      staff = emptyList(),
      onOpenStaff = {},
      seasonInfo = emptyList(),
      onOpenSeasonInfo = {},
      shareUrl = "",
      onBack = {},
      recommendations = sampleCatalog().take(4),
      downloadQualities = listOf("4K", "1080p"),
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

  /** The stage frame is up, so the page drops its header art and its own Play/Sources actions. */
  @Test
  fun detailMinimalPlayer() = capture("02b-detail-minimal-player") {
    FlixDetailScreen(
      title = sampleCatalog().first(),
      minimalPlayer = true,
      topSpace = 200.dp,
      inWatchlist = true,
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

  @Test
  fun watchlist() = capture("03-watchlist") {
    FlixWatchlistScreen(
      uiState = state(),
      onOpenDetail = {},
      onRemoveWatchlist = {},
      onClearAll = {},
      onBrowse = {},
    )
  }

  @Test
  fun downloads() = capture("04-downloads") {
    FlixDownloadsScreen(
      uiState = state(),
      onToggleTaskStatus = {},
      onRemoveTask = {},
      onClearAll = {},
      onPlayTask = {},
      onBrowse = {},
    )
  }

  @Test
  fun me() = capture("05-me") {
    FlixMeScreen(
      uiState = state(),
      onSwitchProfile = {},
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

  @Test
  fun updateGate() = capture("15-update-gate") {
    FlixUpdateGate(
      update = com.flixvora.data.AppUpdateState(
        currentVersion = "15.14",
        latestVersion = "15.15",
        isUpdateAvailable = true,
        latestVersionCode = 114,
        sizeBytes = 8_073_000L,
        notes = "Poster light on both edges of the player, a top bar and bottom bar that wear the colours of the title on screen, settings that open one box at a time, and this update screen.",
      ),
      onUpdateNow = {},
      onLater = {},
    )
  }

  @Test
  fun themes() = captureScrolled(
    name = "18-themes",
    scrollTo = "Pure black (OLED)",
    openBox = "Appearance",
    content = {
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
      onClearSearchHistory = {},
    )
    },
  )

  /** The chrome on its own: both bars, so a selection or glass change is visible in one shot. */
  @Test
  fun chrome() = capture("19-chrome") {
    Column(Modifier.fillMaxSize()) {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          Modifier.size(42.dp).clip(CircleShape).background(FlixColor.card),
          contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.PlayArrow, contentDescription = "Profile", tint = FlixColor.textPrimary) }
        PillTabs(
          items = listOf("Trending", "Movies", "Anime", "Web Series"),
          selected = 2,
          onSelect = {},
          modifier = Modifier.weight(1f),
        )
        Box(
          Modifier.size(42.dp).clip(CircleShape).background(FlixColor.card),
          contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Search, contentDescription = "Search", tint = FlixColor.textPrimary) }
      }
      Spacer(Modifier.weight(1f))
      ShufflerNavBar(
        entries = listOf(
          NavEntry("Movies", Icons.Filled.Movie),
          NavEntry("Downloads", Icons.Filled.Download),
          NavEntry("Me", Icons.Filled.Person),
        ),
        selected = 1,
        onSelect = {},
        onCentre = {},
      )
    }
  }

  /** The glass over a loud backdrop: rim, sheen, streak and the blurred poster wall behind. */
  @Test
  fun glass() = capture("20-glass") {
    val navGlass = rememberFlixHazeState()
    val barGlass = rememberFlixHazeState()
    Box(Modifier.fillMaxSize().background(FlixColor.bg)) {
      // A loud backdrop, so the blurred sample under each bar has something to show.
      Box(
        Modifier
          .fillMaxSize()
          .background(
            Brush.linearGradient(
              listOf(Color(0xFFE63946), Color(0xFF1D3557), Color(0xFF2A9D8F), Color(0xFFE9C46A)),
            )
          )
      )
      Column(Modifier.fillMaxSize()) {
      Row(
        Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Box(
          Modifier
            .size(42.dp)
            .then(Modifier.flixLiquidGlass(barGlass, CircleShape)),
          contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.PlayArrow, contentDescription = "Profile", tint = FlixColor.textPrimary) }
        PillTabs(
          items = listOf("Trending", "Movies", "Anime", "Web Series"),
          selected = 1,
          onSelect = {},
          modifier = Modifier.weight(1f),
          haze = barGlass,
        )
        Box(
          Modifier
            .size(42.dp)
            .then(Modifier.flixLiquidGlass(barGlass, CircleShape)),
          contentAlignment = Alignment.Center,
        ) { Icon(Icons.Filled.Search, contentDescription = "Search", tint = FlixColor.textPrimary) }
      }
      Spacer(Modifier.weight(1f))
      ShufflerNavBar(
        entries = listOf(
          NavEntry("Movies", Icons.Filled.Movie),
          NavEntry("Downloads", Icons.Filled.Download),
          NavEntry("Me", Icons.Filled.Person),
        ),
        selected = 0,
        onSelect = {},
        onCentre = {},
        haze = navGlass,
      )
      }
    }
  }

  @Test
  fun settings() = capture("06-settings") {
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
      onClearSearchHistory = {},
    )
  }

  @Test
  fun search() = capture("07-search") {
    FlixSearchScreen(
      uiState = state().copy(searchQuery = "love", searchResults = sampleCatalog().take(6)),
      onQueryChange = {},
      onOpenTitle = {},
      onBack = {},
    )
  }

  @Test
  fun browse() = capture("08-browse") {
    FlixBrowseScreen(
      title = "Movies",
      items = sampleCatalog(),
      isLoading = false,
      hasMore = false,
      onBack = {},
      onRetry = {},
      onLoadMore = {},
      onOpenDetail = {},
    )
  }

  @Test
  fun history() = capture("09-history") {
    FlixHistoryScreen(
      uiState = state(),
      onOpenSubject = {},
      onRemove = {},
      onClearAll = {},
      onBrowse = {},
      onBack = {},
    )
  }

  @Test
  fun notifications() = capture("10-inbox") {
    FlixNotificationsScreen(
      items = inboxItems(),
      isLoading = false,
      error = null,
      onBack = {},
      onRetry = {},
      onOpen = {},
    )
  }

  @Test
  fun rank() = capture("13-rank") {
    FlixRankScreen(
      categories = listOf(
        RankingCategory(name = "Trending", type = "trending"),
        RankingCategory(name = "Movies", type = "movie"),
        RankingCategory(name = "Series", type = "series"),
      ),
      items = sampleCatalog(),
      selectedType = "trending",
      isLoading = false,
      error = null,
      onBack = {},
      onRetry = {},
      onSelectCategory = {},
      onOpenTitle = {},
    )
  }

  private fun state(): FlixvoraUiState {
    val rows = sampleCatalog().take(4).mapIndexed { index, item ->
      HistoryRow(
        id = "h$index",
        subjectId = item.id,
        title = item.title,
        posterUrl = item.posterUrl,
        isTvShow = item.category == MediaCategory.SERIES,
        season = 1,
        episode = index + 1,
        percent = 20 + index * 15,
        watchedMs = 600_000L,
        totalMs = 2_400_000L,
        updatedAt = 1_700_000_000_000L + index,
      )
    }
    return FlixvoraUiState(
      liveCatalog = sampleCatalog(),
      categoryItems = sampleCatalog(),
      searchResults = sampleCatalog(),
      watchlistItems = sampleCatalog().take(5),
      watchlist = sampleCatalog().take(5).map { it.id }.toSet(),
      historyRows = rows,
      downloads = downloadTasks(),
      recentSearches = listOf("love", "action", "anime"),
      inbox = inboxItems(),
      unreadCount = 2,
      progressByTitle = rows.associate { it.subjectId to HistoryProgress(it.percent) }
    )
  }

  private fun downloadTasks() = listOf(
    DownloadTask(
      id = "d1",
      titleId = sampleCatalog()[0].id,
      title = sampleCatalog()[0].title,
      subtitle = "S1 E3 · 1080p",
      posterUrl = "",
      sizeMb = 820,
      progress = 42,
      quality = "1080p",
      status = DownloadStatus.DOWNLOADING,
      chunks = listOf(DownloadChunk(0, 0, 410, 172, false, 12.4f)),
    ),
    DownloadTask(
      id = "d2",
      titleId = sampleCatalog()[1].id,
      title = sampleCatalog()[1].title,
      subtitle = "Movie · 4K",
      posterUrl = "",
      sizeMb = 2400,
      progress = 100,
      quality = "4K",
      status = DownloadStatus.COMPLETED,
      chunks = emptyList(),
    ),
  )

  private fun inboxItems() = listOf(
    AppNotification(
      id = "n1",
      title = "New episode of The Eminence in Shadow",
      body = "Episode 12 is ready to stream.",
      imageUrl = "",
      timeLabel = "2h ago",
      unread = true,
      linkUrl = null,
    ),
    AppNotification(
      id = "n2",
      title = "Your watchlist is trending",
      body = "3 titles in your list are on the chart this week.",
      imageUrl = "",
      timeLabel = "1d ago",
      unread = false,
      linkUrl = null,
    ),
  )

  private fun sampleCatalog() = listOf(
    sample("t1", "Nosferatu", MediaCategory.MOVIE, 2024, "7.1", "Horror", 62),
    sample("t2", "Heart of the Beast", MediaCategory.MOVIE, 2024, "7.2", "Action", 11),
    sample("t3", "Black Clover", MediaCategory.ANIME, 2026, "8.3", "Action", 62),
    sample("t4", "The Apothecary Diaries", MediaCategory.ANIME, 2026, "8.9", "Mystery", 34),
    sample("t5", "Sakamoto Days", MediaCategory.ANIME, 2026, "8.4", "Comedy", null),
    sample("t6", "Firefly Wedding", MediaCategory.SERIES, 2025, "7.9", "Romance", null),
    sample("t7", "Kaiju No. 8", MediaCategory.ANIME, 2025, "8.0", "Action", 25),
    sample("t8", "Terror in Resonance", MediaCategory.ANIME, 2024, "8.2", "Thriller", 48),
    sample("t9", "Aoashi", MediaCategory.ANIME, 2024, "8.1", "Sports", null),
    sample("t10", "The Eminence in Shadow", MediaCategory.ANIME, 2026, "8.1", "Fantasy", 48),
    sample("t11", "Dune: Part Two", MediaCategory.MOVIE, 2024, "8.6", "Sci-Fi", null),
    sample("t12", "Shogun", MediaCategory.SERIES, 2024, "8.7", "Drama", 12),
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
