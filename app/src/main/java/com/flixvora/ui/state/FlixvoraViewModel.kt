package com.flixvora.ui.state

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.flixvora.notify.FlixNotifier
import com.flixvora.widget.WidgetSnapshots
import com.flixvora.notify.NotificationSyncWorker
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.flixvora.BuildConfig
import com.flixvora.cast.CastController
import com.flixvora.ui.player.PlayerMode
import com.flixvora.core.AutoDeletePolicy
import com.flixvora.core.AppOverlay
import com.flixvora.core.BackLayer
import com.flixvora.core.BackStack
import com.flixvora.core.BrowseTabs
import com.flixvora.core.CategoryErrorCopy
import com.flixvora.core.CategoryFallback
import com.flixvora.core.CategoryFilter
import com.flixvora.core.DownloadMath
import com.flixvora.core.DownloadQualityPolicy
import com.flixvora.core.GenreMatcher
import com.flixvora.core.HistoryGate
import com.flixvora.core.LiveMirrorOrder
import com.flixvora.core.MetaLine
import com.flixvora.core.PinAttemptLimiter
import com.flixvora.core.PinLockout
import com.flixvora.core.PinPolicy
import com.flixvora.core.sfx.DownloadFeedback
import com.flixvora.core.sfx.FlixFeedback
import com.flixvora.core.sfx.HapticStrength
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.Sfx
import com.flixvora.core.sfx.SfxGroup
import com.flixvora.core.sfx.SfxSettings
import com.flixvora.core.PinRules
import com.flixvora.core.ProfileSwitchPolicy
import com.flixvora.core.ProfileVisibility
import com.flixvora.core.RenditionOptions
import com.flixvora.core.SearchIntent
import com.flixvora.core.SearchRelevance
import com.flixvora.core.CatalogPool
import com.flixvora.core.SearchPaging
import com.flixvora.core.UpstreamErrorPolicy
import com.flixvora.data.AppUpdateState
import com.flixvora.data.AppVersion
import com.flixvora.data.CatalogRail
import com.flixvora.data.AppNotification
import com.flixvora.data.model.TvCountry
import com.flixvora.data.model.RankingCategory
import com.flixvora.data.model.SportMatch
import com.flixvora.data.model.SportNewsItem
import com.flixvora.data.CommentItem
import com.flixvora.data.ComingSoonRelease
import com.flixvora.data.Countries
import com.flixvora.playback.BackgroundAudio
import com.flixvora.core.ContentPolicy
import com.flixvora.data.DataBridge
import com.flixvora.data.DiagnosticRow
import com.flixvora.data.EpgSlot
import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import com.flixvora.data.EpisodeItem
import com.flixvora.data.LiveChannel
import com.flixvora.data.MainNavTab
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.model.MovieSubject
import com.flixvora.data.PlayerSession
import com.flixvora.data.ProfileType
import com.flixvora.data.SmartStorageConfig
import com.flixvora.data.StreamSource
import com.flixvora.data.local.FavoriteEntity
import com.flixvora.data.local.MovieDatabase
import com.flixvora.data.model.CommentItem as ApiComment
import com.flixvora.data.model.StreamItem
import com.flixvora.data.network.MovieBoxRetrofitClient
import com.flixvora.data.network.PlaylistProbe
import com.flixvora.data.network.StreamUrlPolicy
import com.flixvora.data.preferences.PreferencesManager
import com.flixvora.data.repository.MovieRepository
import com.flixvora.download.DownloadService
import com.flixvora.download.DownloadStatus as RealDownloadStatus
import com.flixvora.download.DownloadTask as RealDownloadTask
import com.flixvora.ui.theme.FlixvoraAccentTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class HistoryProgress(val percent: Int, val label: String? = null)

data class HistoryRow(
    val id: String,
    val subjectId: String,
    val title: String,
    val posterUrl: String,
    val isTvShow: Boolean,
    val season: Int,
    val episode: Int,
    val percent: Int,
    val watchedMs: Long,
    val totalMs: Long,
    val updatedAt: Long
)

data class FlixvoraUiState(
    val activeTab: MainNavTab = MainNavTab.HOME,
    /** Live ambient light sampled from the picture. */
    val playerGradient: Boolean = true,
    /** Stage (portrait frame inside the page) or the immersive landscape surface. */
    val playerMode: PlayerMode = PlayerMode.STAGE,
    /** Poster light behind the category chips and the bottom bar. */
    val barGradient: Boolean = true,
    /** Version the user sent away with "Later"; the prompt returns only for a newer build. */
    val skippedUpdateVersion: String? = null,
    /** The full-screen layer drawn over the tabs, owned here so back and draw agree. */
    val overlay: AppOverlay = AppOverlay.NONE,
    val selectedCategory: String = "Trending",
    val selectedGenre: String = "Trending",
    val selectedOtt: String = "All",
    val selectedMoodId: String? = null,
    val searchQuery: String = "",
    val activeProfile: ProfileType = ProfileType.SAFE,
    val hasParentalPin: Boolean = false,
    val showPinDialogFor: ProfileType? = null,
    /** True while [showPinDialogFor] means "create the first PIN", not "enter the PIN". */
    val pinSetupRequired: Boolean = false,
    /** A submitted PIN did not match; the dialog shows it inline instead of only a toast. */
    val pinError: Boolean = false,
    /** Seconds left on the wrong-PIN backoff, or null when the keypad is open. */
    val pinLockSeconds: Int? = null,
    /** PBKDF2 runs off the main thread, so the dialog needs a spinner state while it works. */
    val pinBusy: Boolean = false,
    /** Title waiting on the parental PIN before it can play. */
    val pendingRestrictedPlay: MediaTitle? = null,
    val accentTheme: FlixvoraAccentTheme = FlixvoraAccentTheme.MONO_VOID,
    /** Pure black surfaces, on top of the selected theme. */
    val oledBlack: Boolean = false,
    /** Sound and haptics, as the Settings screen shows them. */
    val sfx: SfxSettings = SfxSettings.DEFAULT,
    val autoplayNext: Boolean = true,
    val dataSaver: Boolean = false,
    val subtitleSizeSp: Int = 16,
    val subtitleLanguage: String = "English",
    val defaultStreamQuality: String = "1080p",
    val defaultDownloadQuality: String = "Highest",
    val cacheSizeMb: Int = 0,
    val recentSearches: List<String> = emptyList(),
    val backgroundAudioEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    /** True once the first-launch introduction has been shown and left. */
    val introSeen: Boolean = true,
    val appLanguage: String = "",
    val countryIso: String = "IN",
    val traktConnected: Boolean = false,
    val traktLastSync: String? = null,
    val watchlist: Set<String> = emptySet(),
    val watchlistItems: List<MediaTitle> = emptyList(),
    val remindedReleases: Set<String> = emptySet(),
    val downloads: List<DownloadTask> = emptyList(),
    val networkOnline: Boolean = true,
    val storageConfig: SmartStorageConfig = SmartStorageConfig(),
    val selectedDetail: MediaTitle? = null,
    val activePlayerSession: PlayerSession? = null,
    /** The catalogue entry the active session was started from; keeps the episode sheet and
     *  next-episode autoplay working for titles opened from search, a rail or a deep link. */
    val playerTitle: MediaTitle? = null,
    val miniPlayerSession: PlayerSession? = null,
    val miniPlayerPlaying: Boolean = true,
    val streamSources: List<StreamSource> = emptyList(),
    val activeSourceId: String = "",
    val showStreamResolver: Boolean = false,
    /** A Cast receiver is connected and owns playback. */
    val castActive: Boolean = false,
    val showWatchPartyFor: MediaTitle? = null,
    val liveCatalog: List<MediaTitle> = emptyList(),
    val rails: List<CatalogRail> = emptyList(),
    val rankCategories: List<RankingCategory> = emptyList(),
    val rankItems: List<MediaTitle> = emptyList(),
    val rankLoading: Boolean = false,
    val rankError: String? = null,
    val rankCategoryType: String? = null,
    val inbox: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val inboxLoading: Boolean = false,
    val inboxError: String? = null,
    val browseTabId: Int? = null,
    val browseTitle: String = "",
    val browseItems: List<MediaTitle> = emptyList(),
    val browseLoading: Boolean = false,
    val browsePage: Int = 1,
    val browseHasMore: Boolean = false,
    val browseError: String? = null,
    val liveComingSoon: List<ComingSoonRelease> = emptyList(),
    val commentsByTitle: Map<String, List<CommentItem>> = emptyMap(),
    val detailCommentsLoading: Boolean = false,
    val staffByTitle: Map<String, List<com.flixvora.data.model.CastMember>> = emptyMap(),
    val staffLoadingFor: String? = null,
    val seasonInfoByTitle: Map<String, List<Pair<String, String>>> = emptyMap(),
    val diagnostics: List<DiagnosticRow> = emptyList(),
    val diagnosticsRunning: Boolean = false,
    val categoryItems: List<MediaTitle> = emptyList(),
    val categoryLoading: Boolean = false,
    /** True while the next page of the open category is being fetched. */
    val categoryLoadingMore: Boolean = false,
    /** False once a category page adds nothing new, so the grid stops asking. */
    val categoryHasMore: Boolean = false,
    val categoryPage: Int = 1,
    val categoryError: String? = null,
    /** Extra pages behind the Trending feed, so it scrolls forever like the category tabs. */
    val homeMoreItems: List<MediaTitle> = emptyList(),
    val homeMoreLoading: Boolean = false,
    val homeMoreHasMore: Boolean = false,
    val homeMorePage: Int = 1,
    val appTabs: List<com.flixvora.data.model.AppTab> = emptyList(),
    val detailRecommendations: List<MediaTitle> = emptyList(),
    val detailQualities: List<String> = emptyList(),
    /** Tiers the sheet lists, each with the height and size it really stands for. */
    val detailTiers: List<com.flixvora.data.model.DownloadTier> = emptyList(),
    /** Subtitle languages the opened title publishes, for the download sheet's toggle. */
    val detailSubtitleLanguages: List<String> = emptyList(),
    /** Audio languages the opened title publishes, so the sheet can offer a real choice. */
    val detailDownloadAudioLanguages: List<String> = emptyList(),
    /** Per-episode rows for the open season, each with its own tiers and sizes. */
    val episodeDownloadRows: List<com.flixvora.data.model.EpisodeDownloadRow> = emptyList(),
    /** True while the per-episode tiers are being probed, so the sheet can show progress. */
    val episodeDownloadLoading: Boolean = false,
    val progressByTitle: Map<String, HistoryProgress> = emptyMap(),
    val historyRows: List<HistoryRow> = emptyList(),
    val searchResults: List<MediaTitle> = emptyList(),
    val searchInProgress: Boolean = false,
    val searchPage: Int = 1,
    val searchHasMore: Boolean = false,
    val searchLoadingMore: Boolean = false,
    val isLoading: Boolean = false,
    val loadError: String? = null,
    val update: AppUpdateState = AppUpdateState(currentVersion = BuildConfig.VERSION_NAME),
    val toastMessage: String? = null,
    /**
     * Durable set of ids the catalogue flagged as adult. Lists are filtered when
     * they are read, so a profile switch hides them immediately instead of
     * waiting for the next reload.
     */
    val restrictedTitleIds: Set<String> = emptySet()
) {
    /**
     * Derived lists are cached for the lifetime of this state instance. Every `_uiState.update`
     * builds a new instance, so the cache is invalidated exactly when the state changes — while
     * recomposition, which reads these getters many times per frame, stops re-filtering and
     * re-copying the whole catalogue. Without this, every scroll frame of a grid rebuilt the
     * catalogue list and forced every visible card to recompose.
     */
    private val derived = java.util.concurrent.ConcurrentHashMap<String, Any>()

    private fun <T : Any> cached(key: String, compute: () -> T): T {
        @Suppress("UNCHECKED_CAST")
        return derived.getOrPut(key) { compute() } as T
    }

    private fun titles(rows: List<MediaTitle>): List<MediaTitle> =
        ProfileVisibility.visible(
            rows = rows,
            profile = activeProfile,
            restrictedIds = restrictedTitleIds,
            idOf = { it.id },
            restrictedOf = { it.isRestricted },
            ageRatingOf = { it.ageRating }
        )

    val safeCatalog: List<MediaTitle>
        get() = cached("catalog") {
            titles(liveCatalog).map { item ->
                val progress = progressByTitle[item.id]
                if (progress != null) {
                    item.copy(continueProgress = progress.percent, continueEpisode = progress.label)
                } else item
            }
        }

    /** Rails as the UI must render them: restricted titles removed, empty rails dropped. */
    val safeRails: List<CatalogRail>
        get() = rails.mapNotNull { rail ->
            val items = titles(rail.items)
            if (items.isEmpty()) null else rail.copy(items = items)
        }

    val safeRankItems: List<MediaTitle> get() = cached("rank") { titles(rankItems) }

    val safeBrowseItems: List<MediaTitle> get() = cached("browse") { titles(browseItems) }

    val safeCategoryItems: List<MediaTitle> get() = cached("category") { titles(categoryItems) }

    val safeSearchResults: List<MediaTitle> get() = cached("search") { titles(searchResults) }

    val safeDetailRecommendations: List<MediaTitle> get() = cached("detailRecs") { titles(detailRecommendations) }

    val safeWatchlistItems: List<MediaTitle> get() = cached("watchlist") { titles(watchlistItems) }

    val safeDownloads: List<DownloadTask>
        get() = cached("downloads") {
            ProfileVisibility.visible(
                rows = downloads,
                profile = activeProfile,
                restrictedIds = restrictedTitleIds,
                idOf = { it.titleId.ifBlank { it.id } },
                restrictedOf = { false },
                ageRatingOf = { "" }
            )
        }

    val displayComingSoon: List<ComingSoonRelease>
        get() = liveComingSoon
}

private const val MAX_TRACKED_PROGRESS = 64

class FlixvoraViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = PreferencesManager(application)
    private val database = MovieDatabase.getDatabase(application)
    val repository = MovieRepository(
        MovieBoxRetrofitClient.getApi(prefs),
        database.movieDao(),
        prefs
    )

    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    /** Titles opened from another title, so back walks the trail instead of jumping to the feed. */
    private val detailHistory = ArrayDeque<MediaTitle>()

    /** Tabs visited before this one, so back returns to the tab the user came from. */
    private val tabHistory = ArrayDeque<MainNavTab>()

    private var searchJob: Job? = null
    private var updateJob: Job? = null
    /**
     * Last written position per title, used to skip writes under 10 s of movement. Bounded
     * because a long session touches every title it previews; an evicted title only costs one
     * extra write if it is played again.
     */
    private val lastSavedProgress = object : LinkedHashMap<String, Long>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
            size > MAX_TRACKED_PROGRESS
    }
    private val categoryCache = mutableMapOf<String, List<MediaTitle>>()

    /** Sources ExoPlayer already rejected in the current session. */
    private val failedSourceIds = mutableSetOf<String>()
    private val channelStreamUrls = mutableMapOf<String, String>()

    @Volatile
    private var homeLoaded = false

    /**
     * Titles the catalogue flagged as adult. Persisted, because history, the
     * watchlist and downloads must stay filtered even after a title drops out
     * of the loaded feed.
     */
    private val restrictedIds: MutableSet<String> =
        java.util.Collections.synchronizedSet(prefs.restrictedTitleIds.toMutableSet())

    private val pinLimiter = PinAttemptLimiter()

    /** Snapshots state once so a long row list does not copy the id set per item. */
    private fun idVisibility(): (String) -> Boolean {
        val state = _uiState.value
        val snapshot = restrictedIds.toSet()
        return { id ->
            ProfileVisibility.isVisibleById(id, snapshot, state.activeProfile)
        }
    }

    private fun rememberRestricted(items: List<MediaTitle>) {
        val found = items.filter { it.isRestricted }.map { it.id }
        if (found.isEmpty()) return
        val added = synchronized(restrictedIds) { found.filter { restrictedIds.add(it) } }
        if (added.isEmpty()) return
        val snapshot = restrictedIds.toSet()
        prefs.restrictedTitleIds = snapshot
        // Lists are filtered on read, so the new ids must reach the state too.
        _uiState.update { it.copy(restrictedTitleIds = snapshot) }
    }

    private val _uiState = MutableStateFlow(
        FlixvoraUiState(
            hasParentalPin = prefs.parentalPinHash != null,
            autoplayNext = prefs.autoplayNext,
            playerGradient = prefs.playerGradient,
            playerMode = if (prefs.playerStageMode) PlayerMode.STAGE else PlayerMode.FULLSCREEN,
            barGradient = prefs.barGradient,
            skippedUpdateVersion = prefs.skippedUpdateVersion,
            dataSaver = prefs.dataSaver,
            subtitleSizeSp = prefs.subtitleSizeSp,
            subtitleLanguage = prefs.subtitleLanguage,
            defaultStreamQuality = prefs.defaultStreamQuality,
            defaultDownloadQuality = prefs.defaultDownloadQuality,
            accentTheme = FlixvoraAccentTheme.entries.firstOrNull { it.id == prefs.accentThemeId }
                ?: FlixvoraAccentTheme.MONO_VOID,
            oledBlack = prefs.oledBlack,
            sfx = prefs.sfxSettings,
            // Always start in Safe mode: an unlocked adult profile that survives a restart is
            // not a lock. The PIN is asked again on the next launch.
            activeProfile = ProfileType.SAFE,
            introSeen = prefs.introSeen,
            restrictedTitleIds = prefs.restrictedTitleIds,
            appLanguage = prefs.appLanguage,
            recentSearches = prefs.recentSearches,
            storageConfig = SmartStorageConfig(
                wifiOnly = prefs.storageWifiOnly,
                autoDeleteWatched = prefs.storageAutoDeleteWatched,
            ),
            isLoading = true
        )
    )
    val uiState: StateFlow<FlixvoraUiState> = _uiState.asStateFlow()

    private val castStateListener: (Boolean) -> Unit = { casting ->
        _uiState.update { it.copy(castActive = casting) }
    }

    init {
        FlixFeedback.applySettings(prefs.sfxSettings)
        CastController.addListener(castStateListener)
        observeConnectivity()
        observeWatchlist()
        observeHistory()
        observeDownloads()
        loadHome()
        loadAppTabs()
        refreshUnreadCount()
        pruneUpdateFiles()
        checkForUpdates(isManual = false)
    }

    // ---------------- Real catalogue ----------------

    private data class HomePayload(
        val rails: List<CatalogRail>,
        val trending: List<MediaTitle>
    )

    fun loadHome(force: Boolean = false) {
        if (homeLoaded && !force) return
        _uiState.update { it.copy(isLoading = true, loadError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            try {
                // The proxy binds on a background coroutine. Wait for the port to
                // accept a connection instead of guessing with a fixed delay: the
                // first request used to land on an unbound port on slow cold starts.
                if (!homeLoaded) {
                    val app = getApplication<Application>() as? com.flixvora.FlixvoraApplication
                    app?.awaitServerReady() ?: delay(600)
                }
                if (force) repository.clearFeedCaches()
                // Every rail request swallows its own exception so one dead section
                // cannot blank the home screen; the first few are kept so the empty
                // state can say *why* nothing loaded instead of blaming the network.
                val failures = java.util.Collections.synchronizedList(mutableListOf<Throwable>())
                var rawItemCount = 0
                // One region-blocked tab means every tab is blocked: nine tab calls plus nine
                // category fallbacks used to be replayed in full (~2.5 min of blank rails)
                // against an upstream that had already said no.
                val upstreamBlocked = java.util.concurrent.atomic.AtomicBoolean(false)
                fun noteFailure(e: Throwable) {
                    failures += e
                    // Without this the empty state says "check your connection" for any
                    // cause; the class and message are what identify the real upstream.
                    android.util.Log.w("FlixvoraHome", "rail failed: ${e.javaClass.simpleName}: ${e.message}")
                    if (UpstreamErrorPolicy.isRegionBlock(UpstreamErrorPolicy.statusCode(e), e.message)) {
                        upstreamBlocked.set(true)
                    }
                }
                val payload = coroutineScope {
                    // AniFam has one catalogue; its rows already come from
                    // getAnimeRails(), so asking every MovieBox tab would add
                    // the same sections four times.
                    // Movies, series, anime, Asian dramas, Nollywood. Short dramas, kids, education and
                    // music tabs are out of scope for this app.
                    val tabIds = if (repository.isAniFam) emptyList() else listOf(2, 5, 8, 18, 28)
                    // Nine signed tab calls at once used to trip upstream throttling and made the
                    // whole payload wait for the slowest one. Four in flight keeps the home screen
                    // filling in progressively instead.
                    val gate = Semaphore(4)
                    // A rail that runs out of budget must be recorded as a failure: returning
                    // an empty list made the empty state claim upstream had no titles when the
                    // request had in fact never answered.
                    suspend fun <T> budgeted(ms: Long, label: String, block: suspend () -> T): T? =
                        withTimeoutOrNull(ms) { block() }.also { result ->
                            if (result == null) {
                                android.util.Log.w("FlixvoraHome", "$label rail exceeded ${ms}ms")
                                failures += java.net.SocketTimeoutException("$label rail budget of ${ms}ms expired")
                            }
                        }
                    val tabDeferred = tabIds.map { id ->
                        id to async {
                            gate.withPermit {
                                if (upstreamBlocked.get()) return@withPermit emptyList()
                                try {
                                    budgeted(12_000, "tab_$id") { repository.getTabOperatingModules(id) } ?: emptyList()
                                } catch (e: Exception) {
                                    noteFailure(e)
                                    emptyList()
                                }
                            }
                        }
                    }
                    val trendingDeferred = async {
                        try {
                            budgeted(12_000, "trending") { repository.getTrending(1, 30) } ?: emptyList()
                        } catch (e: Exception) {
                            noteFailure(e)
                            emptyList()
                        }
                    }
                    val animeDeferred = async {
                        try {
                            budgeted(15_000, "anifam") { repository.getAnimeRails() } ?: emptyList()
                        } catch (e: Exception) {
                            noteFailure(e)
                            emptyList()
                        }
                    }
                    val rails = mutableListOf<CatalogRail>()
                    val seenRailKeys = mutableSetOf<String>()

                    fun addRail(id: String, title: String, incoming: List<MediaTitle>) {
                        // Last gate before the grid: no people rails, and no portrait-only cards.
                        if (ContentPolicy.isBlockedRowTitle(title)) return
                        val scoped = incoming.filterNot { ContentPolicy.isOutOfScope(it.title, it.genres) }
                        val items = ContentPolicy.dropPeople(scoped) { t ->
                            ContentPolicy.PersonShape(
                                name = t.title,
                                genres = t.genres,
                                year = t.year.takeIf { it > 0 }?.toString(),
                                rating = t.rating.takeIf { it != "-" && it.isNotBlank() },
                                description = t.synopsis.takeIf { it != "No synopsis available." }.orEmpty(),
                                seasons = t.seasons.size,
                                duration = t.duration.takeIf { it != "-" && it.isNotBlank() }
                            )
                        }
                        if (items.isEmpty()) return
                        // An explicit id that repeats is a real duplicate; a title-only rail that
                        // repeats is a different section and must not be dropped.
                        val key = if (id.isNotBlank()) id else "title_${title.lowercase()}"
                        if (id.isNotBlank() && !seenRailKeys.add(key)) return
                        if (id.isBlank()) {
                            var unique = key
                            var suffix = 2
                            while (!seenRailKeys.add(unique)) unique = "${key}_${suffix++}"
                            rails.add(CatalogRail(unique, title.ifBlank { "More to explore" }, items.distinctBy { it.id }))
                            return
                        }
                        rails.add(CatalogRail(key, title.ifBlank { "More to explore" }, items.distinctBy { it.id }))
                    }

                    suspend fun publishPartial(trending: List<MediaTitle>) {
                        val snapshot = rails.toList()
                        val catalog = snapshot.flatMap { it.items }.distinctBy { it.id }
                        withContext(Dispatchers.Main) {
                            _uiState.update { current ->
                                current.copy(
                                    rails = snapshot,
                                    liveCatalog = if (catalog.isNotEmpty()) catalog else current.liveCatalog,
                                    isLoading = current.isLoading && snapshot.isEmpty()
                                )
                            }
                        }
                    }

                    val trendingSubjects = trendingDeferred.await()
                    rawItemCount += trendingSubjects.size
                    rememberRestricted(trendingSubjects.map { DataBridge.movieSubjectToMediaTitle(it) })
                    val trendingTitles = visibleForProfile(
                        trendingSubjects.map { DataBridge.movieSubjectToMediaTitle(it) }
                    )
                    addRail("trending", "Trending Now", trendingTitles)
                    publishPartial(trendingTitles)

                    val tabSections = tabDeferred.map { (id, deferred) -> id to deferred.await() }
                    for ((tabId, sections) in tabSections) {
                        val before = rails.size
                        if (sections.isEmpty()) {
                            // A blocked catalogue is blocked for every tab; replaying the
                            // category fallback nine times only adds minutes of blank rails.
                            if (upstreamBlocked.get()) continue
                            val fallback = runCatching {
                                budgeted(8_000, "category_$tabId") { repository.getCategoryList(tabId, 1, 50) } ?: emptyList()
                            }.getOrDefault(emptyList())
                            rawItemCount += fallback.size
                            rememberRestricted(fallback.map { DataBridge.movieSubjectToMediaTitle(it) })
                            if (fallback.isNotEmpty()) {
                                val label = when (tabId) {
                                    2 -> "Popular on MovieBox"
                                    5 -> "Top Series"
                                    8 -> "Top Anime"
                                    18 -> "Asian Dramas"
                                    13 -> "Short dramas"
                                    28 -> "Nollywood"
                                    23 -> "Kids"
                                    3 -> "Education"
                                    4 -> "Music"
                                    else -> "Tab $tabId"
                                }
                                addRail(
                                    "tab_$tabId",
                                    label,
                                    visibleForProfile(fallback.map { DataBridge.movieSubjectToMediaTitle(it) })
                                )
                            }
                        } else {
                            rawItemCount += sections.sumOf { it.items.size }
                            sections.forEach { section ->
                                rememberRestricted(section.items.map { DataBridge.movieSubjectToMediaTitle(it) })
                            }
                            sections.forEachIndexed { index, section ->
                                addRail(
                                    "tab_${tabId}_${index}",
                                    section.title,
                                    visibleForProfile(section.items.map { DataBridge.movieSubjectToMediaTitle(it) })
                                )
                            }
                        }
                        if (rails.size != before) publishPartial(trendingTitles)
                    }

                    val animeSections = animeDeferred.await()
                    rawItemCount += animeSections.sumOf { it.items.size }
                    animeSections.forEach { section ->
                        rememberRestricted(section.items.map { DataBridge.movieSubjectToMediaTitle(it) })
                    }
                    animeSections.forEachIndexed { index, section ->
                        addRail(
                            "anifam_$index",
                            section.title,
                            visibleForProfile(section.items.map { DataBridge.movieSubjectToMediaTitle(it) })
                        )
                    }
                    publishPartial(trendingTitles)

                    HomePayload(rails = rails, trending = trendingTitles)
                }

                val catalog = payload.rails.flatMap { it.items }.distinctBy { it.id }
                val comingSoon = payload.trending
                    .filter { it.releaseEpochMs != null && it.releaseEpochMs > System.currentTimeMillis() }
                    .sortedBy { it.releaseEpochMs }
                    .take(6)
                    .map { subject ->
                        ComingSoonRelease(
                            id = "cs_${subject.id}",
                            title = subject.title,
                            categoryLabel = if (subject.category == MediaCategory.SERIES) "SERIES" else "MOVIE",
                            releaseEpochMs = subject.releaseEpochMs!!,
                            quality = subject.quality,
                            tagline = subject.editorialTagline.ifBlank { "Upcoming on Flixvora." },
                            backdropUrl = subject.backdropUrl,
                            genres = subject.genres
                        )
                    }

                withContext(Dispatchers.Main) {
                    _uiState.update { current ->
                        current.copy(
                            liveCatalog = if (catalog.isNotEmpty()) catalog else current.liveCatalog,
                            rails = payload.rails,
                            liveComingSoon = comingSoon,
                            homeMoreItems = emptyList(),
                            homeMorePage = 1,
                            homeMoreLoading = false,
                            homeMoreHasMore = catalog.isNotEmpty(),
                            isLoading = false,
                            loadError = if (catalog.isEmpty()) {
                                UpstreamErrorPolicy.classify(
                                    failures.toList(),
                                    filteredEverythingOut = rawItemCount > 0
                                ).message
                            } else null
                        )
                    }
                }
                homeLoaded = true
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            loadError = UpstreamErrorPolicy.classify(listOf(e)).message
                        )
                    }
                }
            }
        }
    }

    fun refresh() = loadHome(force = true)

    // ---------------- Watchlist / history / downloads ----------------

    private fun observeWatchlist() {
        viewModelScope.launch {
            repository.favorites.collect { favorites ->
                // Stored raw: the state filters on read, so switching back to an
                // unlocked profile restores the row without a refetch.
                val items = favorites.map { favorite ->
                    MediaTitle(
                        id = favorite.id,
                        tmdbId = favorite.id.filter { it.isDigit() }.takeLast(9).toIntOrNull() ?: 0,
                        title = favorite.name,
                        editorialTagline = "",
                        category = if (favorite.isTvShow) MediaCategory.SERIES else MediaCategory.MOVIE,
                        year = favorite.year?.toIntOrNull() ?: 0,
                        duration = "-",
                        rating = favorite.rating ?: "-",
                        ageRating = "U/A 13+",
                        quality = "HD",
                        genres = emptyList(),
                        ottProvider = if (favorite.id.startsWith("anifam_")) "AniFam" else "MovieBox",
                        synopsis = "",
                        posterUrl = favorite.poster,
                        backdropUrl = favorite.poster,
                        audioTracks = emptyList()
                    )
                }
                _uiState.update { it.copy(watchlist = favorites.map { f -> f.id }.toSet(), watchlistItems = items) }
            }
        }
    }

    private fun observeHistory() {
        viewModelScope.launch {
            repository.history.collect { history ->
                com.flixvora.widget.ContinueWatchingWidgetProvider.refresh(getApplication())
                val allowed = idVisibility()
                val visibleHistory = history.filter { allowed(it.subjectId) }
                val progress = mutableMapOf<String, HistoryProgress>()
                visibleHistory.forEach { h ->
                    if (h.totalTime > 0) {
                        val percent = ((h.seeTime * 100) / h.totalTime).toInt().coerceIn(0, 100)
                        if (percent in 1..97) {
                            progress[h.subjectId] = HistoryProgress(
                                percent = percent,
                                label = if (h.isTvShow) "S${h.season} · Ep${h.episode}" else null
                            )
                        }
                    }
                }
                val watchedMinutes = (visibleHistory.sumOf { it.seeTime } / 60_000L).toInt()
                val rows = visibleHistory.map { h ->
                    HistoryRow(
                        id = h.id,
                        subjectId = h.subjectId,
                        title = h.name,
                        posterUrl = h.poster,
                        isTvShow = h.isTvShow,
                        season = h.season,
                        episode = h.episode,
                        percent = if (h.totalTime > 0) ((h.seeTime * 100) / h.totalTime).toInt().coerceIn(0, 100) else 0,
                        watchedMs = h.seeTime,
                        totalMs = h.totalTime,
                        updatedAt = h.timestamp
                    )
                }
                _uiState.update {
                    it.copy(
                        progressByTitle = progress,
                        historyRows = rows,
                        storageConfig = it.storageConfig.copy(watchMinutesTotal = watchedMinutes)
                    )
                }
            }
        }
    }

    private fun observeDownloads() {
        viewModelScope.launch {
            // The service emits per chunk. Skipping snapshots that map to the same task list keeps
            // a running download from rebuilding the whole UI state (and every derived list) many
            // times a second, which showed up as scroll jank on Home.
            DownloadService.snapshots.collect { snapshot ->
                val mapped = snapshot.tasks.map { task -> mapDownload(task) }
                val previous = _uiState.value.downloads
                if (mapped == previous) return@collect
                DownloadFeedback.events(previous, mapped).forEach { event ->
                    FlixFeedback.play(event)
                    FlixFeedback.haptic(
                        if (event == Sfx.DOWNLOAD_DONE) FlixHaptic.SUCCESS else FlixHaptic.WARNING
                    )
                }
                _uiState.update { it.copy(downloads = mapped) }
            }
        }
    }

    private fun mapDownload(task: RealDownloadTask): DownloadTask {
        val status = when (task.status) {
            RealDownloadStatus.PAUSED -> DownloadStatus.PAUSED
            RealDownloadStatus.COMPLETED -> DownloadStatus.COMPLETED
            RealDownloadStatus.FAILED -> DownloadStatus.FAILED
            else -> DownloadStatus.DOWNLOADING
        }
        val completed = status == DownloadStatus.COMPLETED
        // HLS reports progress by segment index until the last segment lands, so
        // the byte counters can still be zero; fall back to the service's own
        // percentage instead of showing 0%.
        val totalBytes = if (task.totalBytes > 0) task.totalBytes else task.downloadedBytes
        return DownloadTask(
            id = "dl_${task.id}",
            titleId = task.subjectId,
            title = task.title,
            subtitle = if (completed) containerLabel(task.savedExtension) else if (task.isHls) "HLS stream" else "Direct file",
            posterUrl = task.posterUrl,
            sizeMb = DownloadMath.sizeMb(totalBytes),
            progress = if (completed) 100 else task.progress,
            quality = task.quality.ifBlank { "Auto" },
            status = status,
            chunks = listOf(DownloadMath.singleChunk(totalBytes, task.downloadedBytes, completed)),
            failureReason = task.error?.takeIf { it.isNotBlank() }
        )
    }

    /** Real container of a finished download, as recorded by the downloader. */
    private fun containerLabel(extension: String): String = when (extension.lowercase()) {
        "mp4" -> "MP4"
        "ts" -> "MPEG-TS"
        "mkv" -> "MKV"
        "webm" -> "WebM"
        else -> ""
    }

    // ---------------- Navigation / filters ----------------

    fun selectTab(tab: MainNavTab) {
        val current = _uiState.value.activeTab
        if (tab != current) {
            tabHistory.addLast(current)
            while (tabHistory.size > TAB_HISTORY_LIMIT) tabHistory.removeFirst()
        }
        detailHistory.clear()
        switchTab(tab)
    }

    /** Pops the tab the user came from; false when this tab was the first one opened. */
    private fun backToPreviousTab(): Boolean {
        val previous = tabHistory.removeLastOrNull() ?: return false
        detailHistory.clear()
        switchTab(previous)
        return true
    }

    private fun switchTab(tab: MainNavTab) {
        // A tab tap has to take down whatever is drawn over the tabs, or it changes a tab the
        // user cannot see. It does not touch the tab's own data: coming back to Movies must
        // land on the chip and the scroll position that were there, not on a fresh Trending feed.
        _uiState.update {
            it.copy(
                activeTab = tab,
                overlay = AppOverlay.NONE,
                selectedDetail = null,
                browseTabId = null,
                browseItems = emptyList(),
                browsePage = 1,
                browseLoading = false,
                browseHasMore = false
            )
        }
    }

    fun openOverlay(overlay: AppOverlay) {
        _uiState.update { it.copy(overlay = overlay) }
    }

    /** Leaving search drops the query with it, so the next back press cannot reopen it. */
    fun closeOverlay() {
        _uiState.update {
            it.copy(
                overlay = AppOverlay.NONE,
                searchQuery = if (it.overlay == AppOverlay.SEARCH) "" else it.searchQuery
            )
        }
    }

    /**
     * Loads live channels on demand. The Live TV tab used to stay empty
     * forever when the first background attempt failed, because nothing
     * retried it.
     */
    /**
     * Appends the next catalogue page of channels.
     *
     * The initial load caps at six pages so the tab opens fast; this is the only way to reach
     * the rest of a large country lineup.
     */
    /** Fetches the published schedule for one channel, when the region has one. */
    private fun clockLabel(ms: Long): String =
        java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(java.util.Date(ms))

    /**
     * Pings every layer the app depends on so a blank screen can be explained
     * instead of guessed at: proxy, catalogue, category tab, search, live TV.
     * Each row keeps the real detail (row counts or the exception text).
     */
    fun runDiagnostics() {
        if (_uiState.value.diagnosticsRunning) return
        _uiState.update { it.copy(diagnosticsRunning = true, diagnostics = emptyList()) }
        viewModelScope.launch(Dispatchers.IO) {
            val rows = mutableListOf<DiagnosticRow>()

            suspend fun probe(label: String, block: suspend () -> String) {
                rows += try {
                    DiagnosticRow(label = label, detail = block(), ok = true)
                } catch (e: Exception) {
                    val code = (e as? retrofit2.HttpException)?.code()
                    val detail = buildString {
                        if (code != null) append("HTTP ").append(code).append(" · ")
                        append(e.javaClass.simpleName)
                        e.message?.take(160)?.let { append(": ").append(it) }
                    }
                    DiagnosticRow(label = label, detail = detail, ok = false)
                }
            }

            probe("Proxy server") {
                java.net.Socket().use { socket ->
                    socket.connect(java.net.InetSocketAddress("127.0.0.1", 3000), 2000)
                }
                "127.0.0.1:3000 is listening"
            }
            probe("Catalogue (trending)") {
                val n = repository.getTrending(1, 3).size
                if (n == 0) throw IllegalStateException("returned 0 titles") else "$n titles"
            }
            probe("Category tab (Movies)") {
                val n = repository.getCategoryList(1, 1, 5).size
                if (n == 0) throw IllegalStateException("returned 0 titles") else "$n titles"
            }
            probe("Search") {
                val n = repository.search("action", 1).size
                if (n == 0) throw IllegalStateException("returned 0 titles") else "$n hits"
            }
            probe("Playback · movie") {
                val subject = repository.getTrending(1, 5).firstOrNull { !it.isTvShow }
                    ?: repository.getCategoryList(1, 1, 5).firstOrNull()
                    ?: throw IllegalStateException("catalogue returned no titles")
                val info = repository.getPlayInfo(subject.id, 0, 0)
                val playable = info.streamList.count { it.url.isNotBlank() && !StreamUrlPolicy.isDecoyUrl(it.url) }
                val decoys = info.streamList.size - playable
                if (playable == 0) {
                    throw IllegalStateException(
                        "${subject.name}: 0 playable of ${info.streamList.size} streams" +
                            if (decoys > 0) " ($decoys decoy)" else ""
                    )
                }
                "$playable stream(s) for ${subject.name}"
            }
            probe("Playback · series") {
                val subject = repository.getCategoryList(5, 1, 5).firstOrNull { it.isTvShow }
                    ?: repository.getCategoryList(5, 1, 5).firstOrNull()
                    ?: throw IllegalStateException("no series in tab 5")
                val info = repository.getPlayInfo(subject.id, 1, 1)
                val playable = info.streamList.count { it.url.isNotBlank() && !StreamUrlPolicy.isDecoyUrl(it.url) }
                if (playable == 0) {
                    throw IllegalStateException("${subject.name} S1E1: 0 playable of ${info.streamList.size} streams")
                }
                "$playable stream(s) for ${subject.name} S1E1"
            }
            rows += DiagnosticRow(
                label = "Last playback attempt",
                detail = repository.lastPlayError.ifBlank { "no play attempt yet in this session" },
                ok = repository.lastPlayError.isBlank()
            )
            rows += DiagnosticRow(
                label = "App",
                detail = "v${BuildConfig.VERSION_NAME} (code ${BuildConfig.VERSION_CODE}) · ${if (repository.isAniFam) "AniFam" else "MovieBox"} catalogue",
                ok = true
            )

            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(diagnostics = rows, diagnosticsRunning = false) }
            }
        }
    }

    /**
     * Chips filter the Home feed. The old implementation appended the tab list
     * to `liveCatalog`, so picking "Anime" kept the mixed feed on screen and
     * only tacked a few extra rows on the end.
     */
    fun setCategory(category: String) {
        _uiState.update {
            it.copy(
                selectedCategory = category,
                categoryError = null,
                categoryPage = 1,
                categoryHasMore = false,
                categoryLoadingMore = false
            )
        }
        if (category == "Trending") {
            _uiState.update { it.copy(categoryItems = emptyList(), categoryLoading = false) }
            return
        }
        categoryCache[category]?.let { cached ->
            _uiState.update {
                it.copy(
                    categoryItems = visibleForProfile(cached),
                    categoryLoading = false,
                    // A cached first page is only the start: the grid keeps paging from page 2.
                    categoryHasMore = cached.isNotEmpty()
                )
            }
            return
        }
        val tabId = categoryTabId(category)
        _uiState.update { it.copy(categoryItems = emptyList(), categoryLoading = true) }
        viewModelScope.launch(Dispatchers.IO) {
            // The first failure is what the empty grid has to explain: an empty response and a
            // dead connection are different problems for the user.
            var failure: Throwable? = null
            var subjects = runCatching { repository.getCategoryList(tabId, 1, CATEGORY_PAGE_SIZE) }
                .onFailure { failure = it }
                .getOrDefault(emptyList())
            if (subjects.isEmpty()) {
                subjects = runCatching { repository.getTabOperatingSubjects(tabId, 1) }.getOrDefault(emptyList())
            }
            if (subjects.isEmpty() && category == "Anime") {
                subjects = runCatching { repository.getAnimeRails().flatMap { rail -> rail.items } }
                    .getOrDefault(emptyList())
            }
            if (subjects.isEmpty()) {
                val aniFamType = when (category) {
                    "Movies" -> "Movie"
                    "Web Series" -> "TV"
                    else -> null
                }
                if (aniFamType != null) {
                    subjects = runCatching { repository.getAniFamByType(aniFamType, 1) }
                        .getOrDefault(emptyList())
                }
            }
            val hint = CategoryFilter.categoryOf(category)
            val titles = CategoryFilter.apply(
                subjects.map { DataBridge.movieSubjectToMediaTitle(it, hint) }.distinctBy { it.id },
                category,
            )
            if (titles.isNotEmpty()) categoryCache[category] = titles
            // The tab route is region-blocked on some networks, which blanked the chip
            // while the catalogue already in memory could still answer it.
            val resolved = titles.ifEmpty {
                CategoryFallback.pick(_uiState.value.liveCatalog, category)
            }
            withContext(Dispatchers.Main) {