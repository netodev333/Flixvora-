package com.flixvora.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.flixvora.data.AppNotification
import com.flixvora.data.DownloadChunk
import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import com.flixvora.data.EpgSlot
import com.flixvora.data.LiveChannel
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.ShortClip
import com.flixvora.data.model.MatchTeam
import com.flixvora.data.model.Promotion
import com.flixvora.data.model.RankingCategory
import com.flixvora.data.model.SportMatch
import com.flixvora.data.model.SportNewsItem
import com.flixvora.data.model.TvCountry
import com.flixvora.data.model.VipStatus
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.screens.FlixBrowseScreen
import com.flixvora.ui.screens.FlixLeaguesScreen
import com.flixvora.ui.screens.FlixOffersScreen
import com.flixvora.ui.screens.FlixRankScreen
import com.flixvora.ui.screens.FlixRewardsScreen
import com.flixvora.ui.screens.FlixShortsScreen
import com.flixvora.ui.screens.FlixSportsScreen
import com.flixvora.ui.screens.LiveTvScreen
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

  private fun capture(name: String, content: @Composable () -> Unit) {
    compose.setContent {
      FlixvoraTheme(accentTheme = FlixvoraAccentTheme.EMERALD_NEON) {
        Box(Modifier.fillMaxSize().background(FlixColor.bg)) { content() }
      }
    }
    compose.onRoot().captureRoboImage("build/screens/$name.png")
  }

  @Test
  fun home() = capture("01-home") {
    FlixHomeScreen(
      uiState = state(),
      onRefresh = {},
      onSearchChange = {},
      onSelectCategory = {},
      onPlayTitle = {},
      onOpenDetail = {},
      unreadCount = 3,
    )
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
      onTvModeChange = {},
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
      title = "Music",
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
  fun liveTv() = capture("11-livetv") {
    LiveTvScreen(
      channels = liveChannels(),
      backgroundAudioEnabled = true,
      onWatchChannel = {},
      onPlayAudioCommentary = {},
      countries = listOf(
        TvCountry("IN", "India", "\uD83C\uDDEE\uD83C\uDDF3"),
        TvCountry("US", "United States", "\uD83C\uDDFA\uD83C\uDDF8"),
        TvCountry("GB", "United Kingdom", "\uD83C\uDDEC\uD83C\uDDE7"),
      ),
      selectedCountryCode = "IN",
    )
  }

  @Test
  fun rewards() = capture("12-rewards") {
    FlixRewardsScreen(uiState = state(), onBack = {})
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

  @Test
  fun leagues() = capture("14-leagues") {
    FlixLeaguesScreen(
      matches = sportMatches(),
      isLoading = false,
      error = null,
      onBack = {},
      onRetry = {},
      onPlayMatch = {},
    )
  }

  @Test
  fun offers() = capture("15-offers") {
    FlixOffersScreen(
      promotions = listOf(
        Promotion(
          id = "p1",
          title = "Annual VIP · 2 months free",
          subtitle = "Full catalogue, 4K streams and offline downloads",
          price = "\u20B91,499",
          badge = "Best value",
          endsAt = "31 Dec",
        ),
        Promotion(
          id = "p2",
          title = "Monthly VIP",
          subtitle = "Cancel anytime",
          price = "\u20B9149",
          badge = "Popular",
          endsAt = "",
        ),
      ),
      isLoading = false,
      error = null,
      vipStatus = VipStatus(isMember = true, level = "Gold", points = "1,240", expiresAt = "12 Dec"),
      onBack = {},
      onRetry = {},
    )
  }

  @Test
  fun sports() = capture("16-sports") {
    FlixSportsScreen(
      matches = sportMatches(),
      news = listOf(
        SportNewsItem(id = "n1", title = "Late winner settles the derby", summary = "A 93rd minute strike decided a tense night."),
        SportNewsItem(id = "n2", title = "Injury list grows before the final", summary = "Two starters are doubtful for Sunday."),
      ),
      isLoading = false,
      error = null,
      onBack = {},
      onRetry = {},
      onPlayMatch = {},
      onOpenNews = {},
    )
  }

  @Test
  fun shorts() = capture("17-shorts") {
    FlixShortsScreen(
      clips = listOf(
        ShortClip(
          id = "s1",
          title = "The scene everyone is talking about",
          author = "flixvora",
          authorAvatar = "",
          coverUrl = "",
          streamUrl = "",
          likeCount = 12400,
          commentCount = 320,
          shareCount = 88,
          subjectId = "t1",
        ),
        ShortClip(
          id = "s2",
          title = "Behind the scenes on set",
          author = "studio",
          authorAvatar = "",
          coverUrl = "",
          streamUrl = "",
          likeCount = 5400,
          commentCount = 91,
          shareCount = 12,
          subjectId = "",
        ),
      ),
      isLoading = false,
      error = null,
      onRetry = {},
      onClose = {},
      onOpenTitle = {},
    )
  }

  private fun liveChannels() = listOf(
    LiveChannel(
      id = "c1",
      number = "101",
      name = "Flixvora Sports HD",
      category = "Sports",
      currentProgram = "Premier League · Matchday 14",
      nextProgram = "Post-match analysis",
      timeWindow = "19:30 – 21:30",
      streamFormat = "1080p",
      progressPercent = 46,
      previewUrl = "",
      epgSlots = listOf(
        EpgSlot("19:30 – 20:15", "First half", true),
        EpgSlot("20:15 – 21:30", "Second half", false),
      ),
    ),
    LiveChannel(
      id = "c2",
      number = "102",
      name = "Flixvora Movies",
      category = "Movies",
      currentProgram = "Nosferatu",
      nextProgram = "Dune: Part Two",
      timeWindow = "20:00 – 22:10",
      streamFormat = "4K",
      progressPercent = 22,
      previewUrl = "",
      epgSlots = emptyList(),
    ),
  )

  private fun sportMatches() = listOf(
    SportMatch(
      id = "m1",
      team1 = MatchTeam("Arsenal", ""),
      team2 = MatchTeam("Chelsea", ""),
      league = "Premier League",
      status = "live",
      timeDesc = "68'",
      startTime = "19:30",
    ),
    SportMatch(
      id = "m2",
      team1 = MatchTeam("Real Madrid", ""),
      team2 = MatchTeam("Barcelona", ""),
      league = "La Liga",
      status = "upcoming",
      timeDesc = "22:00",
      startTime = "22:00",
    ),
  )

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
      vipStatus = VipStatus(isMember = true, level = "Gold", points = "1,240", expiresAt = "12 Dec"),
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
