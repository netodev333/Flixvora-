package com.flixvora

import android.app.Activity
import android.os.SystemClock
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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
import com.flixvora.core.AppOverlay
import com.flixvora.core.BackGate
import com.flixvora.core.AppScreen
import com.flixvora.core.ScreenStack
import com.flixvora.core.UpdatePromptPolicy
import com.flixvora.data.*
import com.flixvora.ui.components.*
import com.flixvora.ui.design.CentreEntry
import com.flixvora.ui.design.liquidGlass
import com.flixvora.ui.design.rememberLiquidGlass
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.LocalFlixHaze
import com.flixvora.ui.design.rememberFlixHazeState
import com.flixvora.ui.design.glassPanel
import com.flixvora.ui.design.CentreSheet
import com.flixvora.ui.design.FlixMotion
import com.flixvora.ui.design.bouncyEnter
import com.flixvora.ui.design.NavEntry
import com.flixvora.ui.design.ShufflerNavBar
import com.flixvora.ui.player.PlayerMode
import com.flixvora.ui.screens.*
import com.flixvora.ui.state.FlixvoraViewModel
import com.flixvora.ui.theme.BorderHairline
import com.flixvora.ui.theme.FlixvoraTheme
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.ui.theme.TextSecondary

@Composable
fun FlixvoraApp(
    deepLinkTitleId: String? = null,
    deepLinkRoute: String? = null,
    deepLinkSeq: Int = 0,
    onEnterPictureInPicture: () -> Unit = {},
    isInPictureInPicture: Boolean = false,
    viewModel: FlixvoraViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val EXIT_WINDOW_MS = 2_000L
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    var lastBackPress by remember { mutableStateOf(0L) }
    // The overlay lives in the ViewModel: it survives rotation with the rest of the navigation
    // state, and back can pop it in the same order it is drawn.
    val overlay = uiState.overlay
    var centreOpen by remember { mutableStateOf(false) }
    // Scroll positions, filter chips and pager offsets of every screen that has been visited.
    // Without it, leaving a screen to open a title and coming back rebuilt it from scratch.
    val screenStateHolder = rememberSaveableStateHolder()

    // System back pops one layer (player, detail, filters, tab) before exiting. A single gesture
    // is never allowed to pop a screen and then count as the "press again to exit" press.
    var lastPopAt by remember { mutableStateOf(0L) }
    BackHandler {
        val now = SystemClock.uptimeMillis()
        if (BackGate.isRepeat(now, lastPopAt)) return@BackHandler
        if (centreOpen) {
            centreOpen = false
            lastPopAt = now
        } else if (viewModel.handleBack()) {
            lastPopAt = now
        } else if (now - lastBackPress < EXIT_WINDOW_MS) {
            (context as? Activity)?.finish()
        } else {
            lastBackPress = now
            Toast.makeText(context, "Press back again to exit", Toast.LENGTH_SHORT).show()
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
            deepLinkRoute == "inbox" -> {
                viewModel.openOverlay(AppOverlay.INBOX)
                viewModel.loadInbox(force = true)
            }
            deepLinkRoute == "downloads" -> viewModel.selectTab(MainNavTab.DOWNLOADS)
            deepLinkRoute == "watchlist" -> viewModel.openOverlay(AppOverlay.WATCHLIST)
            deepLinkRoute.startsWith("browse:") -> {
                val parts = deepLinkRoute.split(":")
                val tab = parts.getOrNull(1)?.toIntOrNull() ?: 1
                val label = parts.getOrNull(2)?.takeIf { it.isNotBlank() } ?: "Movies"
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

    FlixvoraTheme(
        accentTheme = uiState.accentTheme,
        oledBlack = uiState.oledBlack,
        glassBars = uiState.barGradient,
    ) {
        val accent = LocalAccentTheme.current
        // The catalogue tabs let their feed run under the bars; every other screen keeps the bars
        // solid and reserves their space, because nothing scrolls behind them there.
        val haze = rememberFlixHazeState()
        // Measured height of the stage frame; the page under it starts exactly below it.
        var stageHeight by remember { mutableStateOf(0.dp) }
        LaunchedEffect(uiState.activePlayerSession == null) {
            if (uiState.activePlayerSession == null) stageHeight = 0.dp
        }
        val barsFloat = uiState.overlay == AppOverlay.NONE &&
            uiState.selectedDetail == null &&
            uiState.browseTabId == null &&
            uiState.activePlayerSession == null
        val navGlass = rememberLiquidGlass(enabled = uiState.barGradient)
        val snackbarGlass = rememberLiquidGlass(enabled = uiState.barGradient)
        var bottomBarSpace by remember { mutableStateOf(0.dp) }
        val density = LocalDensity.current.density

        Scaffold(
            containerColor = accent.canvas,
            // The screens clear the bars themselves. The window is edge to edge, so posters, the
            // feed and every list run under the status bar and under the navigation bar instead of
            // stopping at a black strip; the bars stay visible over them.
            contentWindowInsets = WindowInsets.systemBars.only(WindowInsetsSides.Horizontal),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = Color.Transparent,
                        contentColor = Color.White,
                        actionColor = accent.primary,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                            .then(
                                if (uiState.barGradient) {
                                    Modifier.liquidGlass(
                                        snackbarGlass,
                                        RoundedCornerShape(FlixDimen.radiusMd),
                                        FlixDimen.radiusMd,
                                    )
                                } else {
                                    Modifier.glassPanel(
                                        shape = RoundedCornerShape(FlixDimen.radiusMd),
                                        elevation = 16,
                                    )
                                }
                            ),
                    )
                }
            },
            bottomBar = {
                CompositionLocalProvider(
                    LocalFlixHaze provides if (barsFloat) haze else null,
                ) {
                    if (uiState.selectedDetail == null && uiState.activePlayerSession == null) {
                        Column(
                            Modifier.onSizeChanged { bottomBarSpace = (it.height / density).dp }
                        ) {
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
                                    NavEntry("Movies", Icons.Filled.Movie),
                                    NavEntry("Downloads", Icons.Filled.Download),
                                    NavEntry("Me", Icons.Filled.Person)
                                ),
                                selected = when (uiState.activeTab) {
                                    MainNavTab.HOME -> 0
                                    MainNavTab.DOWNLOADS -> 1
                                    MainNavTab.ME -> 2
                                },
                                onSelect = { index ->
                                    // selectTab takes the overlay down with it. The bar stays on
                                    // screen over Settings, so a tap here used to change a tab nobody
                                    // could see and only show up after backing out of Settings.
                                    viewModel.selectTab(
                                        when (index) {
                                            0 -> MainNavTab.HOME
                                            1 -> MainNavTab.DOWNLOADS
                                            else -> MainNavTab.ME
                                        }
                                    )
                                },
                                glass = navGlass.takeIf { uiState.barGradient },
                                onCentre = { centreOpen = true }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            // One resolver decides what is on screen, so the draw order and the back order can
            // never disagree. The key keeps each screen's own saved state (scroll, chips) alive
            // while another screen is drawn over it.
            val screen = ScreenStack.resolve(
                overlay = overlay,
                detailOpen = uiState.selectedDetail != null,
                browseOpen = uiState.browseTabId != null,
            )
            // The three tabs share one slot here and get a provider each inside the transition,
            // so switching tabs keeps animating while every tab keeps its own scroll.
            val stateKey: Any = when (screen) {
                AppScreen.DETAIL -> "detail:${uiState.selectedDetail?.id}"
                AppScreen.BROWSE -> "browse:${uiState.browseTabId}"
                AppScreen.TABS -> "tabs"
                else -> screen.name
            }
            // One bouncy entrance per screen: overlays, detail, browse and each tab replay it.
            val screenKey: Any =
                if (screen == AppScreen.TABS) "tab:${uiState.activeTab.name}" else stateKey
            CompositionLocalProvider(
                LocalFlixHaze provides if (barsFloat) haze else null,
                LocalBottomBarSpace provides if (barsFloat) bottomBarSpace else 0.dp,
            ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(accent.canvas)
                    .padding(
                        start = innerPadding.calculateStartPadding(LocalLayoutDirection.current),
                        end = innerPadding.calculateEndPadding(LocalLayoutDirection.current),
                    )
                    .bouncyEnter(screenKey)
            ) {
                screenStateHolder.SaveableStateProvider(stateKey) {
                    when (screen) {
                        AppScreen.SEARCH -> FlixSearchScreen(
                            uiState = uiState,
                            onQueryChange = { viewModel.updateSearchQuery(it) },
                            onSearchSubmit = { viewModel.recordSearch(it) },
                            onClearRecent = { viewModel.clearRecentSearches() },
                            onLoadMore = { viewModel.loadMoreSearch() },
                            onRefresh = { viewModel.refresh() },
                            onOpenTitle = { id ->
                                // The search stays underneath: back from the title returns to
                                // these results instead of the home feed.
                                viewModel.openDetailById(id)
                            },
                            onBack = { viewModel.closeOverlay() }
                        )

                        AppScreen.HISTORY -> FlixHistoryScreen(
                            uiState = uiState,
                            onOpenSubject = { subjectId -> viewModel.openDetailById(subjectId) },
                            onRemove = { viewModel.removeHistoryEntry(it) },
                            onClearAll = { viewModel.clearHistory() },
                            onBrowse = {
                                viewModel.closeOverlay()
                                viewModel.selectTab(MainNavTab.HOME)
                            },
                            onBack = { viewModel.closeOverlay() }
                        )

                        AppScreen.SETTINGS -> FlixSettingsScreen(
                            uiState = uiState,
                            onBack = { viewModel.closeOverlay() },
                            onAutoplayChange = { viewModel.setAutoplayNext(it) },
                            onPlayerGradientChange = { viewModel.setPlayerGradient(it) },
                            onBarGradientChange = { viewModel.setBarGradient(it) },
                            onDataSaverChange = { viewModel.setDataSaver(it) },
                            onSubtitleSizeChange = { viewModel.setSubtitleSize(it) },
                            onSubtitleLanguageChange = { viewModel.setSubtitleLanguage(it) },
                            onStreamQualityChange = { viewModel.setStreamQuality(it) },
                            onDownloadQualityChange = { viewModel.setDownloadQuality(it) },
                            onWifiOnlyChange = { viewModel.updateStorageWifiOnly(it) },
                            onAutoDeleteChange = { viewModel.updateAutoDeleteWatched(it) },
                            onBackgroundAudioChange = { viewModel.toggleBackgroundAudio() },
                            onAccentTheme = { viewModel.setAccentTheme(it) },
                            onOledBlackChange = { viewModel.setOledBlack(it) },
                            onProfileSwitch = { viewModel.switchProfile(it) },
                            onSetPin = { current, next -> viewModel.setParentalPin(current, next) },
                            onRemovePin = { viewModel.removeParentalPin(it) },
                            onClearCache = { viewModel.clearAllCache() },
                            onRefreshCache = { viewModel.refreshCacheSize() },
                            onCheckUpdates = { viewModel.checkForUpdates(isManual = true) },
                            onDownloadUpdate = { viewModel.downloadUpdate() },
                            onNotificationsChange = { viewModel.setNotificationsEnabled(it) },
                            onLanguageChange = { viewModel.setAppLanguage(it) },
                            onClearHistory = { viewModel.clearHistory() },
                            onClearDownloads = { viewModel.clearDownloads() },
                            onClearSearchHistory = { viewModel.clearRecentSearches() },
                            onCountryChange = { viewModel.setCountry(it) },
                            onSoundEnabledChange = { viewModel.setSoundEnabled(it) },
                            onSfxVolumeChange = { viewModel.setSfxVolume(it) },
                            onRespectSilentChange = { viewModel.setRespectSilent(it) },
                            onHapticsEnabledChange = { viewModel.setHapticsEnabled(it) },
                        onHapticStrengthChange = { viewModel.setHapticStrength(it) },
                            onSfxGroupChange = { group, enabled -> viewModel.setSfxGroupEnabled(group, enabled) },
                            onPreviewSfx = { viewModel.previewSfx(it) }
                        )



                        AppScreen.RANK -> FlixRankScreen(
                            categories = uiState.rankCategories,
                            items = uiState.safeRankItems,
                            selectedType = uiState.rankCategoryType,
                            isLoading = uiState.rankLoading,
                            isLoadingMore = uiState.rankLoadingMore,
                            hasMore = uiState.rankHasMore,
                            error = uiState.rankError,
                            onBack = { viewModel.closeOverlay() },
                            onRetry = { viewModel.loadRank(force = true) },
                            onLoadMore = { viewModel.loadMoreRank() },
                            onSelectCategory = { viewModel.selectRankCategory(it) },
                            onOpenTitle = { item -> viewModel.openDetail(item) }
                        )

                        AppScreen.DIAGNOSTICS -> FlixDiagnosticsScreen(
                            rows = uiState.diagnostics,
                            running = uiState.diagnosticsRunning,
                            onBack = { viewModel.closeOverlay() },
                            onRun = { viewModel.runDiagnostics() }
                        )

                        AppScreen.INBOX -> FlixNotificationsScreen(
                            items = uiState.inbox,
                            isLoading = uiState.inboxLoading,
                            isLoadingMore = uiState.inboxLoadingMore,
                            hasMore = uiState.inboxHasMore,
                            error = uiState.inboxError,
                            onBack = {
                                viewModel.closeOverlay()
                                viewModel.markInboxRead()
                            },
                            onRetry = { viewModel.loadInbox(force = true) },
                            onLoadMore = { viewModel.loadMoreInbox() },
                            onRead = { viewModel.markInboxRead() },
                            onOpen = { item ->
                                val url = item.linkUrl
                                if (com.flixvora.core.ExternalLinkPolicy.isSafe(url)) {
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

                        AppScreen.WATCHLIST -> FlixWatchlistScreen(
                            uiState = uiState,
                            onOpenDetail = { viewModel.openDetail(it) },
                            onRemoveWatchlist = { viewModel.toggleWatchlist(it) },
                            onClearAll = { viewModel.clearWatchlist() },
                            onBrowse = { viewModel.closeOverlay() }
                        )

                        AppScreen.DETAIL -> uiState.selectedDetail?.let { detail ->
                            FlixDetailScreen(
                                title = detail,
                                minimalPlayer = uiState.playerMode == PlayerMode.STAGE && stageHeight > 0.dp,
                                topSpace = if (uiState.playerMode == PlayerMode.STAGE) stageHeight else 0.dp,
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
                                onRequestDownloadQualitiesFor = { language ->
                                    viewModel.loadDownloadQualities(detail, language)
                                },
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

                        AppScreen.BROWSE -> FlixBrowseScreen(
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
                        AppScreen.TABS -> {
                            AnimatedContent(
                                targetState = uiState.activeTab,
                                // Fade plus a short lift: the slot already plays bouncyEnter, so the
                                // slide stays small (a 30th of the height) and the two never fight.
                                transitionSpec = {
                                    (
                                        fadeIn(tween(FlixMotion.fast)) +
                                            slideInVertically(tween(FlixMotion.normal)) { it / 30 }
                                        ) togetherWith fadeOut(tween(FlixMotion.instant))
                                },
                                label = "MainTabTransition"
                            ) { tab ->
                                screenStateHolder.SaveableStateProvider("tab:${tab.name}") {
                                    when (tab) {
                                        MainNavTab.HOME -> FlixHomeScreen(
                                            uiState = uiState,
                                            onRefresh = { viewModel.refresh() },
                                            onSearchChange = { viewModel.updateSearchQuery(it) },
                                            onSelectCategory = { viewModel.setCategory(it) },
                                            onPlayTitle = { item -> viewModel.playTitle(item) },
                                            onOpenDetail = { viewModel.openDetail(it) },
                                            onOpenSearch = { viewModel.openOverlay(AppOverlay.SEARCH) },
                                            onOpenProfile = { viewModel.selectTab(MainNavTab.ME) },
                                            onOpenBrowse = { tabId, label -> viewModel.openBrowse(tabId, label) },
                                            onRetryCategory = { viewModel.retryCategory() },
                                            onLoadMoreCategory = { viewModel.loadMoreCategory() },
                                            onLoadMoreHome = { viewModel.loadMoreHome() }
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
                                            onUninstallForUpdate = { viewModel.requestUninstallForSignatureChange() },
                                            onOpenDownloads = { viewModel.selectTab(MainNavTab.DOWNLOADS) },
                                            onOpenHistory = { viewModel.openOverlay(AppOverlay.HISTORY) },
                                            onOpenSearch = { viewModel.openOverlay(AppOverlay.SEARCH) },
                                            onOpenSettings = { viewModel.openOverlay(AppOverlay.SETTINGS) },
                                            onOpenRank = {
                                                viewModel.openOverlay(AppOverlay.RANK)
                                                viewModel.loadRank()
                                            },
                                            onOpenDiagnostics = {
                                                viewModel.openOverlay(AppOverlay.DIAGNOSTICS)
                                                viewModel.runDiagnostics()
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                CentreSheet(
                    visible = centreOpen,
                    entries = listOf(
                        CentreEntry("search", "Search", Icons.Filled.Search),
                        CentreEntry("downloads", "Downloads", Icons.Filled.Download),
                        CentreEntry("watchlist", "My list", Icons.Filled.Bookmark),
                        CentreEntry("history", "History", Icons.Filled.History),
                        CentreEntry("settings", "Settings", Icons.Filled.Settings)
                    ),
                    onDismiss = { centreOpen = false },
                    onPick = { key ->
                        centreOpen = false
                        when (key) {
                            "search" -> viewModel.openOverlay(AppOverlay.SEARCH)
                            "downloads" -> viewModel.selectTab(MainNavTab.DOWNLOADS)
                            "watchlist" -> viewModel.openOverlay(AppOverlay.WATCHLIST)
                            "history" -> viewModel.openOverlay(AppOverlay.HISTORY)
                            "settings" -> viewModel.openOverlay(AppOverlay.SETTINGS)
                        }
                    }
                )
            }
        }

        // Player layer. The stage is a picture at the top of the window, edge to edge, with the
        // page it was opened from readable and touchable underneath; fullscreen covers everything.
        uiState.activePlayerSession?.let { session ->
            Box(
                // Edge to edge in both modes: the stage picture fills the strip behind the status
                // bar instead of leaving the page's artwork showing there.
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
            FlixPlayerOverlay(
                session = session,
                // The detail page holds the loaded episode list; the feed row often does not, and
                // without it the player has no next/previous episode to show.
                title = sequenceOf(uiState.selectedDetail, uiState.playerTitle)
                    .filterNotNull()
                    .firstOrNull { it.id == session.subjectId && it.seasons.isNotEmpty() }
                    ?: uiState.playerTitle?.takeIf { it.id == session.subjectId }
                    ?: uiState.selectedDetail?.takeIf { it.id == session.subjectId }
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
                ambientGradient = uiState.playerGradient,
                mode = uiState.playerMode,
                onStageHeightChange = { stageHeight = it },
                inPip = isInPictureInPicture,
                onModeChange = { viewModel.setPlayerMode(it) },
                onAmbientChange = { viewModel.setPlayerGradient(it) },
                onSubtitleSizeChange = { viewModel.setSubtitleSize(it) },
                onClose = { viewModel.closePlayer() },
                onEnterPip = onEnterPictureInPicture,
                onNotify = { viewModel.showToast(it) },
                onPlayerError = { viewModel.playNextStreamSource() },
                onProgress = { position, duration -> viewModel.saveProgress(session, position, duration) },
                onPlayEpisode = { season, episode ->
                    viewModel.playNextEpisode(session, season, episode)
                },
                onMinimizeToAudio = { viewModel.minimizeToBackgroundAudio() },
                onSelectAudioLanguage = { track -> viewModel.switchAudioLanguage(track) },
                onDownload = if (session.isLive || session.streamUrl.startsWith("file:")) {
                    null
                } else {
                    { viewModel.downloadActiveSession() }
                },
                onSelectSource = { viewModel.selectStreamSource(it) },
                onAutoplayChange = { viewModel.setAutoplayNext(it) },
                castActive = uiState.castActive,
                onCastProgress = { position, duration -> viewModel.onCastProgress(position, duration) },
                onCastSetPlaying = { playing -> viewModel.setCastPlaying(playing) },
                onStopCast = { viewModel.stopCasting() }
            )
            }
        }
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

        // Adult-mode PIN. With no PIN stored yet the same dialog becomes the setup form,
        // because Adult mode is never reachable without a lock.
        if (uiState.showPinDialogFor != null) {
            if (uiState.pinSetupRequired) {
                PinSetupDialog(
                    onConfirm = { pin -> viewModel.createPinAndUnlockAdult(pin) },
                    busy = uiState.pinBusy,
                    onDismiss = { viewModel.dismissPinDialog() },
                )
            } else {
                PinLockDialog(
                    error = uiState.pinError,
                    onVerify = { pin ->
                        if (uiState.pendingRestrictedPlay != null) viewModel.verifyPinForPlayback(pin)
                        else viewModel.verifyPinAndUnlock(pin)
                    },
                    onTyped = { viewModel.clearPinError() },
                    busy = uiState.pinBusy,
                    lockSeconds = uiState.pinLockSeconds,
                    onDismiss = { viewModel.dismissPinDialog() }
                )
            }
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

        // First launch only, and drawn after the Scaffold so it covers the nav bar: Home keeps
        // loading behind it, so the catalogue is already warm when the user taps through.
        if (!uiState.introSeen) {
            FlixIntroScreen(onFinish = { viewModel.completeIntro() })
        }

        // An update found while the app is open takes the whole screen, not a banner. A forced
        // update waits for the player to close so it never cuts a film in half.
        val update = uiState.update
        val updateGate = UpdatePromptPolicy.shouldShow(
            isUpdateAvailable = update.isUpdateAvailable,
            latestVersion = update.latestVersion,
            forceUpdate = update.forceUpdate,
            skippedVersion = uiState.skippedUpdateVersion,
            latestVersionCode = update.latestVersionCode,
            skippedVersionCode = uiState.skippedUpdateVersionCode,
            playerOpen = uiState.activePlayerSession != null,
        )
        if (updateGate) {
            FlixUpdateGate(
                update = update,
                onUpdateNow = { viewModel.downloadUpdate() },
                onLater = { update.latestVersion?.let { viewModel.skipUpdate(it, update.latestVersionCode) } },
                onUninstall = { viewModel.requestUninstallForSignatureChange() },
            )
        }
    }
}
