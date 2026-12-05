package com.flixvora

import android.app.Activity
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.flixvora.data.*
import com.flixvora.ui.components.*
import com.flixvora.ui.design.CentreEntry
import com.flixvora.ui.design.CentreSheet
import com.flixvora.ui.design.NavEntry
import com.flixvora.ui.design.ShufflerNavBar
import com.flixvora.ui.screens.*
import com.flixvora.ui.state.FlixvoraViewModel
import com.flixvora.ui.theme.BorderHairline
import com.flixvora.ui.theme.FlixvoraTheme
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.ui.theme.TextSecondary

private enum class AppOverlay { NONE, SEARCH, HISTORY, REWARDS, SETTINGS, SHORTS, SPORTS, INBOX, BROWSE, RANK, LEAGUES, OFFERS, DIAGNOSTICS }

@Composable
fun FlixvoraApp(
    deepLinkTitleId: String? = null,
    deepLinkRoute: String? = null,
    deepLinkSeq: Int = 0,
    onEnterPictureInPicture: () -> Unit = {},
    viewModel: FlixvoraViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var lastBackPress by remember { mutableStateOf(0L) }
    // Remembered across configuration changes: rotating while Settings or Shorts
    // was open used to drop the user back on Home.
    var overlay by rememberSaveable { mutableStateOf(AppOverlay.NONE) }
    var centreOpen by remember { mutableStateOf(false) }

    // System back pops one layer (player, detail, filters, tab) before exiting.
    BackHandler {
        if (centreOpen) {
            centreOpen = false
        } else if (overlay != AppOverlay.NONE) {
            overlay = AppOverlay.NONE
            viewModel.updateSearchQuery("")
        } else if (!viewModel.handleBack()) {
            val now = System.currentTimeMillis()
            if (now - lastBackPress < 2000L) {
                (context as? Activity)?.finish()
            } else {
                lastBackPress = now
                Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // The sequence makes a repeated link (same widget row tapped twice) fire again.
    LaunchedEffect(deepLinkTitleId, deepLinkSeq) {
        if (!deepLinkTitleId.isNullOrBlank()) {
            viewModel.openDeepLinkedTitle(deepLinkTitleId)
        }
    }

    LaunchedEffect(deepLinkRoute, deepLinkSeq) {
        when {
            deepLinkRoute == null -> Unit
            deepLinkRoute == "shorts" -> {
                overlay = AppOverlay.SHORTS
                viewModel.loadShorts()
            }
            deepLinkRoute == "sports" -> {
                overlay = AppOverlay.SPORTS
                viewModel.loadSports()
            }
            deepLinkRoute == "inbox" -> {
                overlay = AppOverlay.INBOX
                viewModel.loadInbox(force = true)
            }
            deepLinkRoute == "live" -> viewModel.selectTab(MainNavTab.LIVE_TV)
            deepLinkRoute.startsWith("browse:") -> {
                val parts = deepLinkRoute.split(":")
                val tab = parts.getOrNull(1)?.toIntOrNull() ?: 4
                val label = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Music"
                viewModel.openBrowse(tab, label)
            }
        }
    }

    LaunchedEffect(uiState.toastMessage) {
        val msg = uiState.toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearToast()
        }
    }

    FlixvoraTheme(accentTheme = uiState.accentTheme) {
        val accent = LocalAccentTheme.current

        Scaffold(
            containerColor = accent.canvas,
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = accent.surface,
                        contentColor = Color.White,
                        actionColor = accent.primary
                    )
                }
            },
            bottomBar = {
                if (!uiState.isTvMode && uiState.selectedDetail == null && uiState.activePlayerSession == null) {
                    Column {
                        uiState.miniPlayerSession?.let { mini ->
                            PersistentMiniPlayerBar(
                                session = mini,
                                isPlaying = uiState.miniPlayerPlaying,
                                onTogglePlay = { viewModel.toggleMiniPlayerPlay() },
                                onExpand = { viewModel.expandMiniPlayer() },
                                onClose = { viewModel.closeMiniPlayer() }
                            )
                        }
                        ShufflerNavBar(
                            entries = listOf(
                                NavEntry("Home", Icons.Filled.Home),
                                NavEntry("Live TV", Icons.Filled.LiveTv),
                                NavEntry("Watchlist", Icons.Filled.Bookmark),
                                NavEntry("Me", Icons.Filled.Person)
                            ),
                            selected = when (uiState.activeTab) {
                                MainNavTab.HOME -> 0
                                MainNavTab.LIVE_TV -> 1
                                MainNavTab.WATCHLIST -> 2
                                MainNavTab.ME -> 3
                                else -> 0
                            },
                            onSelect = { index ->
                                viewModel.selectTab(
                                    when (index) {
                                        0 -> MainNavTab.HOME
                                        1 -> MainNavTab.LIVE_TV
                                        2 -> MainNavTab.WATCHLIST
                                        else -> MainNavTab.ME
                                    }
                                )
                            },
                            onCentre = { centreOpen = true }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accent.canvas)
                    .padding(innerPadding)
            ) {
                when {
                    overlay == AppOverlay.SEARCH -> FlixSearchScreen(
                        uiState = uiState,
                        onQueryChange = { viewModel.updateSearchQuery(it) },
                        onSearchSubmit = { viewModel.recordSearch(it) },
                        onClearRecent = { viewModel.clearRecentSearches() },
                        onLoadMore = { viewModel.loadMoreSearch() },
                        onRefresh = { viewModel.refresh() },
                        onOpenTitle = { id ->
                            uiState.liveCatalog.firstOrNull { it.id == id }?.let { viewModel.openDetail(it) }
                            overlay = AppOverlay.NONE
                            viewModel.updateSearchQuery("")
                        },
                        onBack = {
                            overlay = AppOverlay.NONE
                            viewModel.updateSearchQuery("")
                        }
                    )

                    overlay == AppOverlay.HISTORY -> FlixHistoryScreen(
                        uiState = uiState,
                        onOpenSubject = { subjectId ->
                            uiState.liveCatalog.firstOrNull { it.id == subjectId }?.let { viewModel.openDetail(it) }
                            overlay = AppOverlay.NONE
                        },
                        onRemove = { viewModel.removeHistoryEntry(it) },
                        onClearAll = { viewModel.clearHistory() },
                        onBrowse = {
                            overlay = AppOverlay.NONE
                            viewModel.selectTab(MainNavTab.HOME)
                        },
                        onBack = { overlay = AppOverlay.NONE }
                    )

                    overlay == AppOverlay.SETTINGS -> FlixSettingsScreen(
                        uiState = uiState,
                        onBack = { overlay = AppOverlay.NONE },
                        onAutoplayChange = { viewModel.setAutoplayNext(it) },
                        onDataSaverChange = { viewModel.setDataSaver(it) },
                        onSubtitleSizeChange = { viewModel.setSubtitleSize(it) },
                        onSubtitleLanguageChange = { viewModel.setSubtitleLanguage(it) },
                        onStreamQualityChange = { viewModel.setStreamQuality(it) },
                        onDownloadQualityChange = { viewModel.setDownloadQuality(it) },
                        onWifiOnlyChange = { viewModel.updateStorageWifiOnly(it) },
                        onAutoDeleteChange = { viewModel.updateAutoDeleteWatched(it) },
                        onBackgroundAudioChange = { viewModel.toggleBackgroundAudio() },
                        onTvModeChange = { viewModel.toggleTvMode() },
                        onAccentTheme = { viewModel.setAccentTheme(it) },
                        onProfileSwitch = { viewModel.switchProfile(it) },
                        onSetPin = { current, next -> viewModel.setParentalPin(current, next) },
                        onRemovePin = { viewModel.removeParentalPin(it) },
                        onClearCache = { viewModel.clearAllCache() },
                        onRefreshCache = { viewModel.refreshCacheSize() },
                        onCheckUpdates = { viewModel.checkForUpdates(isManual = true) },
                        onNotificationsChange = { viewModel.setNotificationsEnabled(it) },
                        onLanguageChange = { viewModel.setAppLanguage(it) },
                        onClearHistory = { viewModel.clearHistory() },
                        onClearDownloads = { viewModel.clearDownloads() },
                        onClearSearchHistory = { viewModel.clearRecentSearches() },
                        onCountryChange = { viewModel.setCountry(it) }
                    )

                    overlay == AppOverlay.SHORTS -> FlixShortsScreen(
                        clips = uiState.safeShorts,
                        isLoading = uiState.shortsLoading,
                        error = uiState.shortsError,
                        onRetry = { viewModel.loadShorts(force = true) },
                        onClose = { overlay = AppOverlay.NONE },
                        onOpenTitle = { id ->
                            uiState.liveCatalog.firstOrNull { it.id == id }?.let { viewModel.openDetail(it) }
                            overlay = AppOverlay.NONE
                        },
                        commentsByTitle = uiState.commentsByTitle,
                        onLoadComments = { viewModel.loadCommentsFor(it) },
                        onSendComment = { titleId, text -> viewModel.addComment(titleId, text, false) }
                    )

                    overlay == AppOverlay.SPORTS -> FlixSportsScreen(
                        matches = uiState.sportsMatches,
                        news = uiState.sportsNews,
                        isLoading = uiState.sportsLoading,
                        error = uiState.sportsError,
                        onBack = { overlay = AppOverlay.NONE },
                        onRetry = { viewModel.loadSports(force = true) },
                        onPlayMatch = { viewModel.playSportMatch(it) },
                        onOpenLeagues = {
                            overlay = AppOverlay.LEAGUES
                            viewModel.loadSports()
                        },
                        matchDetails = uiState.matchDetails,
                        onOpenMatchDetail = { viewModel.loadMatchDetail(it) },
                        onOpenNews = { item ->
                            val url = item.detailUrl
                            if (url.isNullOrBlank()) {
                                viewModel.showToast("This story has no link")
                            } else {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure { viewModel.showToast("No browser available") }
                            }
                        }
                    )

                    overlay == AppOverlay.RANK -> FlixRankScreen(
                        categories = uiState.rankCategories,
                        items = uiState.safeRankItems,
                        selectedType = uiState.rankCategoryType,
                        isLoading = uiState.rankLoading,
                        error = uiState.rankError,
                        onBack = { overlay = AppOverlay.NONE },
                        onRetry = { viewModel.loadRank(force = true) },
                        onSelectCategory = { viewModel.selectRankCategory(it) },
                        onOpenTitle = { item ->
                            viewModel.openDetail(item)
                            overlay = AppOverlay.NONE
                        }
                    )

                    overlay == AppOverlay.DIAGNOSTICS -> FlixDiagnosticsScreen(
                        rows = uiState.diagnostics,
                        running = uiState.diagnosticsRunning,
                        onBack = { overlay = AppOverlay.NONE },
                        onRun = { viewModel.runDiagnostics() }
                    )

                    overlay == AppOverlay.OFFERS -> FlixOffersScreen(
                        promotions = uiState.promotions,
                        isLoading = uiState.promotionsLoading,
                        error = uiState.promotionsError,
                        vipStatus = uiState.vipStatus,
                        onBack = { overlay = AppOverlay.NONE },
                        onRetry = { viewModel.loadPromotions(force = true) }
                    )

                    overlay == AppOverlay.LEAGUES -> FlixLeaguesScreen(
                        matches = uiState.sportsMatches,
                        isLoading = uiState.sportsLoading,
                        error = uiState.sportsError,
                        onBack = { overlay = AppOverlay.SPORTS },
                        onRetry = { viewModel.loadSports(force = true) },
                        onPlayMatch = { match ->
                            viewModel.playSportMatch(match)
                            overlay = AppOverlay.NONE
                        }
                    )

                    uiState.browseTabId != null -> FlixBrowseScreen(
                        title = uiState.browseTitle,
                        items = uiState.safeBrowseItems,
                        isLoading = uiState.browseLoading,
                        hasMore = uiState.browseHasMore,
                        error = uiState.browseError,
                        onBack = { viewModel.closeBrowse() },
                        onRetry = { uiState.browseTabId?.let { viewModel.openBrowse(it, uiState.browseTitle) } },
                        onLoadMore = { viewModel.loadMoreBrowse() },
                        onOpenDetail = { viewModel.openDetail(it) }
                    )

                    overlay == AppOverlay.INBOX -> FlixNotificationsScreen(
                        items = uiState.inbox,
                        isLoading = uiState.inboxLoading,
                        error = uiState.inboxError,
                        onBack = {
                            overlay = AppOverlay.NONE
                            viewModel.markInboxRead()
                        },
                        onRetry = { viewModel.loadInbox(force = true) },
                        onOpen = { item ->
                            val url = item.linkUrl
                            if (!url.isNullOrBlank()) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }.onFailure { viewModel.showToast("No browser available") }
                            }
                            viewModel.markInboxRead()
                        }
                    )

                    overlay == AppOverlay.REWARDS -> FlixRewardsScreen(
                        uiState = uiState,
                        onBack = { overlay = AppOverlay.NONE }
                    )

                    uiState.isTvMode -> {
                        TvLeanbackScreen(
                            catalog = uiState.safeCatalog,
                            channels = uiState.displayChannels,
                            onPlayTitle = { item -> viewModel.playTitle(item) },
                            onWatchChannel = { ch -> viewModel.playChannel(ch) },
                            onExitTvMode = { viewModel.toggleTvMode() }
                        )
                    }

                    uiState.selectedDetail != null -> {
                        val detail = uiState.selectedDetail!!
                        FlixDetailScreen(
                            title = detail,
                            inWatchlist = uiState.watchlist.contains(detail.id),
                            comments = uiState.commentsByTitle[detail.id].orEmpty(),
                            staff = uiState.staffByTitle[detail.id].orEmpty(),
                            onOpenStaff = { viewModel.loadStaffFor(it) },
                            seasonInfo = uiState.seasonInfoByTitle[detail.id].orEmpty(),
                            onOpenSeasonInfo = { viewModel.loadSeasonInfo(it) },
                            shareUrl = viewModel.buildDeepLinkUrl(detail.id),
                            onBack = { viewModel.closeDetail() },
                            recommendations = uiState.safeDetailRecommendations,
                            downloadQualities = uiState.detailQualities,
                            downloadTiers = uiState.detailTiers,
                            episodeDownloadRows = uiState.episodeDownloadRows,
                            onRequestDownloadQualities = {
                                viewModel.loadDownloadQualities(detail)
                                val season = detail.seasons.firstOrNull()
                                if (season != null) {
                                    viewModel.loadEpisodeDownloadOptions(detail, season.seasonNumber)
                                }
                            },
                            onRequestEpisodeOptions = { seasonNumber ->
                                viewModel.loadEpisodeDownloadOptions(detail, seasonNumber)
                            },
                            downloadAudioLanguages = detail.audioTracks.map { it.language }.distinct(),
                            downloadSubtitleLanguages = uiState.detailSubtitleLanguages,
                            playbackSubtitleLanguage = uiState.subtitleLanguage,
                            onOpenRecommendation = { viewModel.openDetail(it) },
                            onPlay = { viewModel.playTitle(detail) },
                            onPlayEpisode = { seasonNum, ep -> viewModel.playEpisode(detail, seasonNum, ep) },
                            onDownloadQuality = { qualityLabel, sizeMb ->
                                viewModel.enqueueDownload(detail, qualityLabel, sizeMb)
                            },
                            onDownloadEpisode = { seasonNum, ep ->
                                viewModel.enqueueEpisodeDownload(detail, seasonNum, ep)
                            },
                            onDownloadRequest = { request ->
                                viewModel.enqueueDownload(detail, request)
                            },
                            onToggleWatchlist = { viewModel.toggleWatchlist(detail.id) },
                            onOpenWatchParty = { viewModel.openWatchParty(detail) },
                            onOpenSources = { viewModel.setStreamResolverOpen(true) },
                            onPostComment = { body, spoiler -> viewModel.addComment(detail.id, body, spoiler) },
                            onNotify = { viewModel.showToast(it) }
                        )
                    }

                    else -> {
                        AnimatedContent(
                            targetState = uiState.activeTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "MainTabTransition"
                        ) { tab ->
                            when (tab) {
                                MainNavTab.HOME -> FlixHomeScreen(
                                    uiState = uiState,
                                    onRefresh = { viewModel.refresh() },
                                    onSearchChange = { viewModel.updateSearchQuery(it) },
                                    onSelectCategory = { viewModel.setCategory(it) },
                                    onPlayTitle = { item -> viewModel.playTitle(item) },
                                    onOpenDetail = { viewModel.openDetail(it) },
                                    onOpenSearch = { overlay = AppOverlay.SEARCH },
                                    onOpenProfile = { viewModel.selectTab(MainNavTab.ME) },
                                    unreadCount = uiState.unreadCount,
                                    onOpenInbox = {
                                        overlay = AppOverlay.INBOX
                                        viewModel.loadInbox(force = true)
                                    },
                                    onOpenShorts = {
                                        overlay = AppOverlay.SHORTS
                                        viewModel.loadShorts()
                                    },
                                    onOpenSports = {
                                        overlay = AppOverlay.SPORTS
                                        viewModel.loadSports()
                                    },
                                    onOpenBrowse = { tabId, label -> viewModel.openBrowse(tabId, label) },
                                    onRetryCategory = { viewModel.retryCategory() }
                                )

                                MainNavTab.LIVE_TV -> LiveTvScreen(
                                    channels = uiState.displayChannels,
                                    backgroundAudioEnabled = uiState.backgroundAudioEnabled,
                                    onWatchChannel = { ch -> viewModel.playChannel(ch) },
                                    onPlayAudioCommentary = { ch -> viewModel.playChannel(ch) },
                                    countries = uiState.tvCountries,
                                    selectedCountryCode = uiState.tvCountryCode,
                                    countryLoading = uiState.tvCountryLoading,
                                    onSelectCountry = { viewModel.selectTvCountry(it) },
                                    error = uiState.liveTvError,
                                    onRetry = { viewModel.refreshLiveTv() },
                                    onSelectChannel = { viewModel.loadChannelGuide(it.id) },
                                    guideLoadingIds = uiState.guideLoadingIds,
                                    hasMoreChannels = uiState.liveHasMore,
                                    loadingMoreChannels = uiState.liveLoadingMore,
                                    onLoadMoreChannels = { viewModel.loadMoreLiveTv() },
                                    onRefreshGuide = { ch -> viewModel.loadChannelGuide(ch.id, force = true) }
                                )

                                MainNavTab.WATCHLIST -> FlixWatchlistScreen(
                                    uiState = uiState,
                                    onOpenDetail = { viewModel.openDetail(it) },
                                    onRemoveWatchlist = { viewModel.toggleWatchlist(it) },
                                    onClearAll = { viewModel.clearWatchlist() },
                                    onBrowse = { viewModel.selectTab(MainNavTab.HOME) }
                                )

                                MainNavTab.DOWNLOADS -> FlixDownloadsScreen(
                                    uiState = uiState,
                                    onToggleTaskStatus = { viewModel.toggleDownloadStatus(it) },
                                    onRemoveTask = { viewModel.removeDownload(it) },
                                    onClearAll = { viewModel.clearDownloads() },
                                    onPlayTask = { viewModel.playDownloaded(it) },
                                    onBrowse = { viewModel.selectTab(MainNavTab.HOME) }
                                )

                                MainNavTab.ME -> FlixMeScreen(
                                    uiState = uiState,
                                    onSwitchProfile = { viewModel.requestProfileSwitch(it) },
                                    onSelectTheme = { viewModel.setAccentTheme(it) },
                                    onToggleBackgroundAudio = { viewModel.toggleBackgroundAudio() },
                                    onToggleWifiOnly = { viewModel.updateStorageWifiOnly(it) },
                                    onToggleAutoDelete = { viewModel.updateAutoDeleteWatched(it) },
                                    onClearTempCache = { viewModel.clearTempMediaCacheOnly() },
                                    onClearDownloads = { viewModel.clearDownloads() },
                                    onCheckUpdates = { viewModel.checkForUpdates(isManual = true) },
                                    onDownloadUpdate = { viewModel.downloadUpdate() },
                                    onOpenDownloads = { viewModel.selectTab(MainNavTab.DOWNLOADS) },
                                    onOpenHistory = { overlay = AppOverlay.HISTORY },
                                    onOpenRewards = { overlay = AppOverlay.REWARDS },
                                    onOpenSearch = { overlay = AppOverlay.SEARCH },
                                    onOpenSettings = { overlay = AppOverlay.SETTINGS },
                                    onOpenRank = {
                                        overlay = AppOverlay.RANK
                                        viewModel.loadRank()
                                    },
                                    onOpenOffers = {
                                        overlay = AppOverlay.OFFERS
                                        viewModel.loadVipStatus()
                                        viewModel.loadPromotions()
                                    },
                                    onRefreshVip = { viewModel.loadVipStatus(force = true) },
                                    onOpenDiagnostics = {
                                        overlay = AppOverlay.DIAGNOSTICS
                                        viewModel.runDiagnostics()
                                    }
                                )
                            }
                        }
                    }
                }

                CentreSheet(
                    visible = centreOpen,
                    entries = listOf(
                        CentreEntry("search", "Search", Icons.Filled.Search),
                        CentreEntry("downloads", "Downloads", Icons.Filled.Download),
                        CentreEntry("shorts", "Shorts", Icons.Filled.PlayCircle),
                        CentreEntry("sports", "Sports", Icons.Filled.SportsSoccer),
                        CentreEntry("rank", "Rankings", Icons.Filled.Leaderboard),
                        CentreEntry("inbox", "Inbox", Icons.Filled.Notifications),
                        CentreEntry("history", "History", Icons.Filled.History),
                        CentreEntry("offers", "Offers", Icons.Filled.LocalOffer),
                        CentreEntry("settings", "Settings", Icons.Filled.Settings)
                    ),
                    onDismiss = { centreOpen = false },
                    onPick = { key ->
                        centreOpen = false
                        when (key) {
                            "search" -> overlay = AppOverlay.SEARCH
                            "downloads" -> viewModel.selectTab(MainNavTab.DOWNLOADS)
                            "shorts" -> {
                                overlay = AppOverlay.SHORTS
                                viewModel.loadShorts()
                            }
                            "sports" -> {
                                overlay = AppOverlay.SPORTS
                                viewModel.loadSports()
                            }
                            "rank" -> {
                                overlay = AppOverlay.RANK
                                viewModel.loadRank()
                            }
                            "inbox" -> {
                                overlay = AppOverlay.INBOX
                                viewModel.loadInbox(force = true)
                            }
                            "history" -> overlay = AppOverlay.HISTORY
                            "offers" -> {
                                overlay = AppOverlay.OFFERS
                                viewModel.loadVipStatus()
                                viewModel.loadPromotions()
                            }
                            "settings" -> overlay = AppOverlay.SETTINGS
                        }
                    }
                )
            }
        }

        // Fullscreen ExoPlayer Overlay
        uiState.activePlayerSession?.let { session ->
            FlixPlayerOverlay(
                session = session,
                title = uiState.playerTitle?.takeIf { it.id == session.subjectId }
                    ?: uiState.liveCatalog.firstOrNull { it.id == session.subjectId },
                resumeMs = viewModel.resumeMsFor(session),
                sources = uiState.streamSources,
                activeSourceId = uiState.activeSourceId,
                autoplayEnabled = uiState.autoplayNext,
                subtitleSizeSp = uiState.subtitleSizeSp,
                preferredSubtitleLanguage = uiState.subtitleLanguage,
                // The tier of the source currently selected. The player pins its adaptive
                // selector to this height, so picking 1080p really decodes 1080p.
                preferredVideoHeight = uiState.streamSources
                    .firstOrNull { it.id == uiState.activeSourceId }
                    ?.quality
                    ?.let { com.flixvora.core.DownloadQualityPolicy.heightOf(it) }
                    ?: 0,
                onClose = { viewModel.closePlayer() },
                onEnterPip = onEnterPictureInPicture,
                onNotify = { viewModel.showToast(it) },
                onPlayerError = { viewModel.playNextStreamSource() },
                onProgress = { position, duration -> viewModel.saveProgress(session, position, duration) },
                onPlayEpisode = { season, episode ->
                    viewModel.playNextEpisode(session, season, episode)
                },
                onMinimizeToAudio = { viewModel.minimizeToBackgroundAudio() },
                onDownload = if (session.isLive || session.streamUrl.startsWith("file:")) {
                    null
                } else {
                    { viewModel.downloadActiveSession() }
                },
                onSelectSource = { viewModel.selectStreamSource(it) },
                onAutoplayChange = { viewModel.setAutoplayNext(it) },
                onPlayPreviousTrack = { viewModel.playPreviousMusicTrack() },
                onPlayNextTrack = { viewModel.playNextMusicTrack() },
                castActive = uiState.castActive,
                onCastProgress = { position, duration -> viewModel.onCastProgress(position, duration) },
                onCastSetPlaying = { playing -> viewModel.setCastPlaying(playing) },
                onStopCast = { viewModel.stopCasting() },
                queuePosition = uiState.musicQueueIndex,
                queueSize = uiState.safeMusicQueue.size
            )
        }

        // Multi-Source Backup Stream Resolver Modal
        if (uiState.showStreamResolver) {
            val activeTitle = uiState.activePlayerSession?.title ?: uiState.selectedDetail?.title ?: "Stream sources"
            val activeTmdb = uiState.activePlayerSession?.tmdbId ?: uiState.selectedDetail?.tmdbId ?: 0
            StreamResolverSheet(
                mediaTitle = activeTitle,
                tmdbId = activeTmdb,
                sources = uiState.streamSources,
                activeSourceId = uiState.activeSourceId,
                onSelectSource = { viewModel.selectStreamSource(it) },
                onSimulateFailover = { viewModel.simulateStreamFailover() },
                onClose = { viewModel.setStreamResolverOpen(false) }
            )
        }

        // Parental PIN Lock Dialog
        if (uiState.showPinDialogFor != null) {
            PinLockDialog(
                onVerify = { pin ->
                    // Verification is async (PBKDF2); the dialog stays composed while
                    // uiState.showPinDialogFor is set, so clearing the field is safe.
                    if (uiState.pendingRestrictedPlay != null) viewModel.verifyPinForPlayback(pin)
                    else viewModel.verifyPinAndUnlock(pin)
                    true
                },
                onDismiss = { viewModel.dismissPinDialog() }
            )
        }

        // Watch Party Modal
        uiState.showWatchPartyFor?.let { title ->
            WatchPartyDialog(
                title = title,
                onStartWatchParty = {
                    viewModel.openWatchParty(null)
                    viewModel.playTitle(title)
                },
                onDismiss = { viewModel.openWatchParty(null) }
            )
        }
    }
}

private fun MainNavTab.labelRes(): Int = when (this) {
    MainNavTab.HOME -> R.string.nav_home
    MainNavTab.LIVE_TV -> R.string.nav_live_tv
    MainNavTab.WATCHLIST -> R.string.nav_watchlist
    MainNavTab.DOWNLOADS -> R.string.nav_downloads
    MainNavTab.ME -> R.string.nav_me
}
