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
import com.flixvora.data.model.RankingCategory
import com.flixvora.data.CommentItem
import com.flixvora.data.ComingSoonRelease
import com.flixvora.data.Countries
import com.flixvora.playback.BackgroundAudio
import com.flixvora.core.ContentPolicy
import com.flixvora.data.DataBridge
import com.flixvora.data.DiagnosticRow
import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import com.flixvora.data.EpisodeItem
import com.flixvora.data.MainNavTab
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.model.MessageItem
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
import kotlinx.coroutines.sync.withLock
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
    val skippedUpdateVersionCode: Int = 0,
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
    val pendingRestrictedSeason: Int = 0,
    val pendingRestrictedEpisode: Int = 0,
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
    val rankLoadingMore: Boolean = false,
    val rankHasMore: Boolean = false,
    val rankPage: Int = 1,
    val rankError: String? = null,
    val rankCategoryType: String? = null,
    val inbox: List<AppNotification> = emptyList(),
    val unreadCount: Int = 0,
    val inboxLoading: Boolean = false,
    val inboxLoadingMore: Boolean = false,
    val inboxHasMore: Boolean = false,
    val inboxPage: Int = 1,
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
        ).filter { item ->
            ContentPolicy.isAllowedTitle(item.title, item.genres, item.category.name) &&
                !ContentPolicy.isOutOfScopeId(item.id) &&
                !(item.fallbackStreams.isNotEmpty() &&
                    item.fallbackStreams.all { ContentPolicy.isYouTubeLink(it.url) })
        }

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
    private val downloadIdCounter = java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis())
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

    private val pinLimiter = PinAttemptLimiter(
        initialFailures = prefs.pinFailureCount,
        initialLockedUntil = prefs.pinLockedUntilMs,
    )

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
            countryIso = prefs.localIso.uppercase(),
            backgroundAudioEnabled = prefs.backgroundAudioEnabled,
            remindedReleases = prefs.remindedReleases,
            autoplayNext = prefs.autoplayNext,
            playerGradient = prefs.playerGradient,
            playerMode = if (prefs.playerStageMode) PlayerMode.STAGE else PlayerMode.FULLSCREEN,
            barGradient = prefs.barGradient,
            skippedUpdateVersion = prefs.skippedUpdateVersion,
            skippedUpdateVersionCode = prefs.skippedUpdateVersionCode,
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
                fun noteFailure(e: Throwable) {
                    failures += e
                    // Without this the empty state says "check your connection" for any
                    // cause; the class and message are what identify the real upstream.
                    android.util.Log.w("FlixvoraHome", "rail failed: ${e.javaClass.simpleName}: ${e.message}")
                }
                val payload = coroutineScope {
                    // AniFam has one catalogue; its rows already come from
                    // getAnimeRails(), so asking every MovieBox tab would add
                    // the same sections four times.
                    // Movies, web series and anime only. Every other catalogue tab is out of scope.
                    val tabIds = if (repository.isAniFam) emptyList() else listOf(2, 5, 8)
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
                    val ottDeferred = async {
                        try {
                            budgeted(20_000, "castle") { repository.getCastleRails() } ?: emptyList()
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
                            val fallback = runCatching {
                                budgeted(8_000, "category_$tabId") { repository.getCategoryList(tabId, 1, 50) } ?: emptyList()
                            }.getOrDefault(emptyList())
                            rawItemCount += fallback.size
                            rememberRestricted(fallback.map { DataBridge.movieSubjectToMediaTitle(it) })
                            if (fallback.isNotEmpty()) {
                                val label = when (tabId) {
                                    2 -> "Popular Movies"
                                    5 -> "Top Series"
                                    8 -> "Top Anime"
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

                    val ottSections = ottDeferred.await()
                    rawItemCount += ottSections.sumOf { it.items.size }
                    ottSections.forEach { section ->
                        rememberRestricted(section.items.map { DataBridge.movieSubjectToMediaTitle(it) })
                    }
                    ottSections.forEachIndexed { index, section ->
                        addRail(
                            "castle_$index",
                            section.title,
                            visibleForProfile(section.items.map { DataBridge.movieSubjectToMediaTitle(it) })
                        )
                    }
                    publishPartial(trendingTitles)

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
                com.flixvora.widget.WidgetSnapshots.saveHistory(getApplication(), history)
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
            try {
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
                _uiState.update { it.copy(diagnostics = rows) }
            }
            } finally {
                _uiState.update { it.copy(diagnosticsRunning = false) }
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
            val ott = runCatching {
                repository.getCastleCategoryList(tabId, 1, CATEGORY_PAGE_SIZE)
            }.getOrDefault(emptyList())
            if (ott.isNotEmpty()) subjects = (subjects + ott).distinctBy { it.id }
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
                _uiState.update {
                    if (it.selectedCategory != category) it
                    else it.copy(
                        categoryItems = visibleForProfile(resolved),
                        categoryLoading = false,
                        categoryPage = 1,
                        // The local fallback is a slice of what is already in memory, so there is
                        // no next page to ask the catalogue for.
                        categoryHasMore = titles.isNotEmpty(),
                        categoryError = if (resolved.isEmpty()) {
                            CategoryErrorCopy.message(category, failure)
                        } else null
                    )
                }
            }
        }
    }

    /**
     * Pulls the next page of the open category, so Movies, Anime and Web Series scroll forever
     * instead of stopping at the first 50 titles the tab returned.
     */
    fun loadMoreCategory() {
        val state = _uiState.value
        val category = state.selectedCategory
        if (category == "Trending") return
        if (state.categoryLoading || state.categoryLoadingMore || !state.categoryHasMore) return
        _uiState.update { it.copy(categoryLoadingMore = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val hint = CategoryFilter.categoryOf(category)
            var page = state.categoryPage
            var merged: com.flixvora.core.CategoryPaging.Merged? = null
            var pagesTried = 0
            // A tab mixes kinds of titles, so one page can be entirely titles this chip hides.
            // Walking on until a page contributes something keeps the grid from stopping early.
            while (pagesTried < MAX_PAGES_PER_SCROLL) {
                pagesTried++
                page += 1
                val subjects = runCatching {
                    repository.getCategoryList(categoryTabId(category), page, CATEGORY_PAGE_SIZE)
                }.getOrDefault(emptyList()).let { base ->
                    val ott = runCatching {
                        repository.getCastleCategoryList(categoryTabId(category), page, CATEGORY_PAGE_SIZE)
                    }.getOrDefault(emptyList())
                    (base + ott).distinctBy { it.id }
                }
                if (subjects.isEmpty()) {
                    merged = com.flixvora.core.CategoryPaging.Merged(_uiState.value.categoryItems, 0)
                    break
                }
                val mapped = CategoryFilter.apply(
                    subjects.map { DataBridge.movieSubjectToMediaTitle(it, hint) }.distinctBy { it.id },
                    category,
                )
                rememberRestricted(mapped)
                val visible = visibleForProfile(mapped)
                val step = com.flixvora.core.CategoryPaging.merge(_uiState.value.categoryItems, visible)
                merged = step
                if (step.added > 0) break
            }
            val outcome = merged ?: return@launch
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    if (current.selectedCategory != category) return@update current
                    categoryCache[category] = outcome.items
                    current.copy(
                        categoryItems = outcome.items,
                        categoryPage = page,
                        categoryLoadingMore = false,
                        categoryHasMore = outcome.added > 0
                    )
                }
            }
        }
    }

    /**
     * Next page of the Trending feed. Each step walks on to the next catalogue tab, so the tail
     * stays mixed instead of turning into a second Movies list, and titles already on screen are
     * dropped rather than shown twice.
     */
    fun loadMoreHome() {
        val state = _uiState.value
        if (state.homeMoreLoading || !state.homeMoreHasMore) return
        _uiState.update { it.copy(homeMoreLoading = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val tabs = if (repository.isAniFam) intArrayOf(1) else intArrayOf(2, 5, 8)
            var page = state.homeMorePage
            var merged: com.flixvora.core.CategoryPaging.Merged? = null
            var pagesTried = 0
            while (pagesTried < MAX_PAGES_PER_SCROLL) {
                pagesTried++
                page += 1
                val step = page - 2
                val subjects = runCatching {
                    repository.getCategoryList(
                        tabs[step % tabs.size],
                        step / tabs.size + 2,
                        CATEGORY_PAGE_SIZE,
                    )
                }.getOrDefault(emptyList())
                if (subjects.isEmpty()) {
                    merged = com.flixvora.core.CategoryPaging.Merged(_uiState.value.homeMoreItems, 0)
                    break
                }
                val mapped = subjects.map { DataBridge.movieSubjectToMediaTitle(it) }.distinctBy { it.id }
                rememberRestricted(mapped)
                val known = (_uiState.value.liveCatalog.map { it.id } + _uiState.value.homeMoreItems.map { it.id })
                    .toHashSet()
                val fresh = visibleForProfile(mapped.filterNot { it.id in known })
                val attempt = com.flixvora.core.CategoryPaging.merge(_uiState.value.homeMoreItems, fresh)
                merged = attempt
                if (attempt.added > 0) break
            }
            val outcome = merged ?: return@launch
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    current.copy(
                        homeMoreItems = outcome.items,
                        homeMorePage = page,
                        homeMoreLoading = false,
                        homeMoreHasMore = outcome.added > 0,
                    )
                }
            }
        }
    }

    /** Re-runs the selected chip after a failure. */
    fun retryCategory() {
        val category = _uiState.value.selectedCategory
        if (category == "Trending") return
        categoryCache.remove(category)
        setCategory(category)
    }

    private fun categoryTabId(category: String): Int = BrowseTabs.tabIdFor(category)

    fun setGenre(genre: String) {
        _uiState.update { it.copy(selectedGenre = genre) }
        if (genre == "Trending") return
        viewModelScope.launch(Dispatchers.IO) {
            val subjects = runCatching { repository.getGenreTop(genre) }.getOrDefault(emptyList())
            if (subjects.isNotEmpty()) {
                val titles = subjects.map { DataBridge.movieSubjectToMediaTitle(it) }
                withContext(Dispatchers.Main) {
                    _uiState.update { current ->
                        current.copy(liveCatalog = CatalogPool.merge(current.liveCatalog, titles))
                    }
                }
            }
        }
    }

    fun setOtt(ott: String) {
        _uiState.update { it.copy(selectedOtt = ott) }
    }

    fun toggleMood(moodId: String?) {
        _uiState.update { current ->
            current.copy(selectedMoodId = if (current.selectedMoodId == moodId) null else moodId)
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        if (query.trim().length < 2) {
            _uiState.update {
                it.copy(
                    searchResults = emptyList(),
                    searchInProgress = false,
                    searchPage = 1,
                    searchHasMore = false,
                    // A page in flight for the old query must not leave the flag
                    // set, or "load more" stays disabled for the whole session.
                    searchLoadingMore = false
                )
            }
            return
        }
        searchJob = viewModelScope.launch(Dispatchers.IO) {
            delay(350)
            _uiState.update { it.copy(searchInProgress = true) }
            val cleanQuery = query.trim()
            val subjects = runCatching { repository.search(cleanQuery) }.getOrDefault(emptyList())
            val mapped = mergeGenreHits(cleanQuery, subjects, page = null)
            rememberRestricted(mapped)
            val titles = visibleForProfile(mapped)
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    // A cancelled job can still finish its in-flight call; its results
                    // belong to an older query and must not replace the current list.
                    if (SearchPaging.isStale(current.searchQuery, query)) return@update current
                    current.copy(
                        searchResults = titles,
                        searchInProgress = false,
                        searchPage = 1,
                        searchHasMore = titles.isNotEmpty(),
                        liveCatalog = CatalogPool.merge(current.liveCatalog, titles)
                    )
                }
            }
        }
    }

    /**
     * Adds the genre side of a search.
     *
     * The hint under the box offers *"a genre like Action"*, but both upstream text searches only
     * match titles, so `action` returned the handful of titles with the word in their name. A
     * genre query also asks the genre endpoint and keeps the local titles whose genre matches.
     *
     * @param page null for the first page, otherwise the page the text search just fetched.
     */
    private suspend fun mergeGenreHits(
        query: String,
        textHits: List<MovieSubject>,
        page: Int?
    ): List<MediaTitle> {
        val mapped = textHits.map { DataBridge.movieSubjectToMediaTitle(it) }
        val genre = GenreMatcher.genreOf(query)
        val fromGenreEndpoint = if (genre == null) emptyList() else runCatching {
            repository.getGenreTop(genre, page ?: 1)
        }.getOrDefault(emptyList()).map { DataBridge.movieSubjectToMediaTitle(it) }
        // The loaded catalogue answers offline and covers titles the upstream text search misses.
        val fromLocalCatalogue = _uiState.value.liveCatalog.filter { SearchRelevance.matches(it, query) }
        val ranked = SearchRelevance.rank(
            (mapped + fromGenreEndpoint + fromLocalCatalogue).distinctBy { it.id },
            query
        )
        if (ranked.isNotEmpty()) return ranked
        // "cricket", "songs", "movies" name a topic rather than a title, so nothing matches by
        // name; answer them with the genre or type they ask for instead of an empty screen.
        return relatedByIntent(query, page)
    }

    private suspend fun relatedByIntent(query: String, page: Int?): List<MediaTitle> {
        val hint = SearchIntent.of(query) ?: return emptyList()
        val subjects = mutableListOf<MovieSubject>()
        hint.genreSlug?.let { slug ->
            subjects += runCatching { repository.getGenreTop(slug, page ?: 1) }.getOrDefault(emptyList())
        }
        hint.type?.let { type ->
            subjects += runCatching { repository.getAniFamByType(type, page ?: 1) }.getOrDefault(emptyList())
        }
        return subjects.map { DataBridge.movieSubjectToMediaTitle(it) }.distinctBy { it.id }
    }

    /**
     * Appends the next search page.
     *
     * Exhaustion is decided by "nothing new came back", not by either backend returning empty:
     * the two catalogues paginate independently and the proxy fans a page out to sub-pages.
     */
    fun loadMoreSearch() {
        val state = _uiState.value
        val query = state.searchQuery.trim()
        if (query.length < 2 || state.searchLoadingMore || !state.searchHasMore || state.searchInProgress) return
        _uiState.update { it.copy(searchLoadingMore = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val page = _uiState.value.searchPage + 1
            val subjects = runCatching { repository.search(query, page) }.getOrDefault(emptyList())
            val mapped = mergeGenreHits(query, subjects, page = page)
            // Every page records its restricted ids; page 2 used to be skipped, so
            // those titles came back through history/downloads.
            rememberRestricted(mapped)
            val titles = visibleForProfile(mapped)
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    if (SearchPaging.isStale(current.searchQuery, query)) {
                        // Still clear the flag: the stale response is the only
                        // thing that would ever reset it.
                        return@update current.copy(searchLoadingMore = false)
                    }
                    val (merged, hasMore) = SearchPaging.merge(current.searchResults, titles)
                    current.copy(
                        searchResults = merged,
                        searchPage = page,
                        searchHasMore = hasMore,
                        searchLoadingMore = false,
                        liveCatalog = CatalogPool.merge(current.liveCatalog, titles)
                    )
                }
            }
        }
    }

    // ---------------- Detail ----------------

    fun openDetail(item: MediaTitle) {
        val state = _uiState.value
        // Two gates: the feed's own flags, and the ids remembered from earlier
        // loads (rows built from history/downloads carry no flags).
        val allowed = ProfileVisibility.isVisible(
            state.activeProfile,
            item.isRestricted,
            item.ageRating
        ) && ProfileVisibility.isVisibleById(
            item.id,
            state.restrictedTitleIds,
            state.activeProfile
        )
        if (!allowed) {
            showToast("This title is hidden for the current profile")
            return
        }
        // A recommendation opened from a title replaces it on screen, so the one underneath has to
        // be remembered: back must return to it, one step at a time, not to the feed.
        val open = state.selectedDetail
        if (open != null && open.id != item.id) {
            detailHistory.addLast(open)
            while (detailHistory.size > DETAIL_HISTORY_LIMIT) detailHistory.removeFirst()
        }
        // The browse list stays loaded underneath: the detail screen is drawn above it now, so
        // back returns to the same category page, at the same scroll, instead of the tab root.
        _uiState.update {
            it.copy(
                selectedDetail = item,
                detailRecommendations = emptyList(),
                detailQualities = emptyList(),
                detailTiers = emptyList(),
                detailSubtitleLanguages = emptyList(),
                detailDownloadAudioLanguages = emptyList(),
                episodeDownloadRows = emptyList(),
                episodeDownloadLoading = false,
                // The previous title's comments must not linger while the new load runs.
                detailCommentsLoading = true
            )
        }
        loadDetailExtras(item)
    }

    private fun loadDetailExtras(item: MediaTitle) {
        viewModelScope.launch(Dispatchers.IO) {
            val detail = runCatching { repository.getDetail(item.id) }.getOrNull()
            val loaded = detail?.let { DataBridge.movieSubjectToMediaTitle(it) } ?: item
            // The detail payload usually carries no staff, which left the "Cast: …" row and its
            // sheet unreachable for every title; the cast endpoint is asked for explicitly.
            // AniFam ids resolve to an empty staff response, so only MovieBox ids are asked.
            // The cast rail wants faces, and the detail payload carries names only, so the staff
            // endpoint is asked whenever nothing on the cast has a portrait yet.
            val staff = if (!loaded.id.startsWith("anifam_") &&
                loaded.cast.none { it.avatar.isNotBlank() }
            ) {
                runCatching { repository.getStaffInfo(loaded.id) }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            val updated = if (staff.isEmpty()) loaded
            else loaded.copy(
                cast = staff.map { com.flixvora.data.CastMember(it.name, it.role, it.avatar) }
            )
            val recs = visibleForProfile(
                runCatching { repository.getDetailRec(item.id) }.getOrDefault(emptyList())
                    .map { DataBridge.movieSubjectToMediaTitle(it) }
            )
            val apiComments = runCatching { repository.getComments(item.id) }.getOrDefault(emptyList())
            val comments = apiComments.map { it.toUiComment() }
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    if (current.selectedDetail?.id != item.id) current.copy(detailCommentsLoading = false)
                    else current.copy(
                        selectedDetail = updated,
                        detailRecommendations = recs,
                        commentsByTitle = capCache(current.commentsByTitle + (item.id to comments)),
                        staffByTitle = if (staff.isEmpty()) current.staffByTitle
                        else capCache(current.staffByTitle + (item.id to staff)),
                        detailCommentsLoading = false
                    )
                }
            }
        }
    }

    private val downloadTierCandidates = listOf("1080p", "720p", "480p")

    /**
     * How many episodes of a season are probed for their download tiers.
     *
     * One play-info call per episode is the only way to show a real size per episode per tier. A
     * 100-episode season would mean 100 calls, so the sheet probes the first N and the rest fall
     * back to the title's own tier list.
     */
    private val EPISODE_PROBE_LIMIT = 24
    private val downloadResolveMutex = kotlinx.coroutines.sync.Mutex()
    private val CATEGORY_PAGE_SIZE = 50

    /**
     * Resolves the available qualities for the download sheet on demand.
     *
     * Opening a title used to fire a play-info request for every tap, even when the user never
     * downloaded anything; now only the sheet asks. The offered tiers come from the stream's own
     * master playlist, because the catalogue answers every tier with the same URL.
     */
    fun loadDownloadQualities(item: MediaTitle, audioLanguage: String = "") {
        if (_uiState.value.selectedDetail?.id != item.id) return
        // A dub is a separate catalogue subject, so the ladder (and the file) has to come from
        // play-info asked for that language's resource id.
        val dubResourceId = item.audioTracks.firstOrNull { track ->
            audioLanguage.isNotBlank() && (
                track.language.equals(audioLanguage, ignoreCase = true) ||
                    com.flixvora.core.LanguageCodes.same(track.language, audioLanguage)
                )
        }?.dubResourceId?.takeIf { it.isNotBlank() }
        viewModelScope.launch(Dispatchers.IO) {
            // The catalogue answers ONE stream per play-info call and lists the heights its
            // ladder contains, so the sheet is built from that answer instead of from a probe per
            // guessed tier. That probe is what produced a single 480p row.
            val isSeries = item.category != MediaCategory.MOVIE && item.seasons.isNotEmpty()
            val season = item.seasons.firstOrNull()
            val firstEpisode = season?.episodes?.firstOrNull()

            val probeSeason = if (isSeries) season?.seasonNumber ?: 1 else 0
            val probeEpisode = if (isSeries) firstEpisode?.number ?: 1 else 0
            val probe = runCatching {
                repository.getPlayInfo(
                    subjectId = item.id,
                    season = probeSeason,
                    episode = probeEpisode,
                    resourceId = dubResourceId,
                )
            }.getOrNull() ?: if (dubResourceId == null) {
                item.streamResourceIds.firstOrNull()?.let { rid ->
                    runCatching {
                        repository.getPlayInfo(
                            subjectId = item.id,
                            season = probeSeason,
                            episode = probeEpisode,
                            resourceId = rid,
                        )
                    }.getOrNull()
                }
            } else null

            val stream = probe?.streamList
                ?.firstOrNull { StreamUrlPolicy.isPlayableUrl(it.url) }
                ?: if (dubResourceId == null) {
                    item.fallbackStreams
                        .firstOrNull { StreamUrlPolicy.isPlayableUrl(it.url) }
                        ?.let { StreamItem(quality = it.quality, url = it.url) }
                } else null

            // Real variants from the master, when the URL is an HLS master: those are downloadable
            // as separate URLs and their sizes are known per rendition.
            val masterVariants = stream?.let {
                PlaylistProbe.renditions(it.url, buildHeaders(it.cookie, item))
            }.orEmpty()

            // Every format the source can serve: the master's renditions plus the heights the
            // catalogue advertises. Filtering the master down to muxed-audio variants used to empty
            // the list on streams that carry audio separately, which left the sheet with a single
            // row.
            val heights = (masterVariants.map { it.height } + stream?.heights.orEmpty())
                .filter { it > 0 }
                .distinct()
                .sortedDescending()
                .ifEmpty { listOf(0) }
            val topHeight = heights.first()
            val totalSize = stream?.sizeBytes ?: 0L
            val tiers: List<com.flixvora.data.model.DownloadTier> = heights.map { height ->
                com.flixvora.data.model.DownloadTier(
                    label = if (height > 0) "${height}p" else "Auto",
                    height = height,
                    sizeBytes = estimateSize(totalSize, height, topHeight),
                )
            }

            val subtitleLanguages = probe?.subTitleList.orEmpty()
                .map { it.language.trim() }
                .filter { it.isNotBlank() }
                .distinct()

            val audioLanguages = item.audioTracks.map { it.language }.filter { it.isNotBlank() }.distinct()
            val preferred = DownloadQualityPolicy.apiQuality(prefs.defaultDownloadQuality, prefs.dataSaver)
            val ordered = (tiers.sortedByDescending { it.height })
                .let { list ->
                    val wanted = DownloadQualityPolicy.heightOf(preferred)
                    val closest = list.minByOrNull { kotlin.math.abs(it.height - wanted) }
                    if (closest != null) listOf(closest) + list.filter { it != closest } else list
                }
                .distinctBy { it.height }

            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    if (current.selectedDetail?.id != item.id) current
                    else current.copy(
                        detailTiers = ordered,
                        detailQualities = ordered.map { it.label },
                        detailSubtitleLanguages = subtitleLanguages,
                        detailDownloadAudioLanguages = audioLanguages,
                    )
                }
            }
        }
    }

    /**
     * Scales the catalogue's whole-stream size to one rendition.
     *
     * Bitrate tracks height roughly quadratically for the same content, so the area ratio is the
     * honest approximation available without reading every segment's index. A zero total means the
     * catalogue said nothing, and the row shows no size rather than an invented one.
     */
    private fun estimateSize(totalBytes: Long, height: Int, topHeight: Int): Long =
        com.flixvora.data.model.estimateTierSize(totalBytes, height, topHeight)

    private fun ApiComment.toUiComment(): CommentItem = CommentItem(
        id = id,
        author = userName.ifBlank { "User" },
        timestamp = createTime,
        body = content,
        hasSpoiler = hasSpoiler,
        likes = likeCount
    )

    /**
     * Opens the detail screen for an id that came from a list which only kept the id (search
     * results, history rows). The old code looked the id up in `liveCatalog` alone, so tapping a
     * search hit that was not already on the home feed did nothing at all.
     */
    fun openDetailById(subjectId: String) {
        if (subjectId.isBlank()) return
        val state = _uiState.value
        val known = sequenceOf(
            state.liveCatalog,
            state.categoryItems,
            state.browseItems,
            state.searchResults,
            state.detailRecommendations,
            state.safeRankItems,
        ).flatMap { it.asSequence() }.firstOrNull { it.id == subjectId }
        if (known != null) {
            openDetail(known)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val subject = runCatching { repository.getDetail(subjectId) }.getOrNull()
            if (subject == null) {
                withContext(Dispatchers.Main) { showToast("This title is no longer available") }
                return@launch
            }
            val title = DataBridge.movieSubjectToMediaTitle(subject)
            withContext(Dispatchers.Main) { openDetail(title) }
        }
    }

    /**
     * Leaves the title on screen for the one it was opened from, if any. The remembered title is
     * shown straight away from the cache, then its extras are refreshed in the background.
     */
    fun closeDetail() {
        val previous = detailHistory.removeLastOrNull()
        if (previous == null) {
            _uiState.update { it.copy(selectedDetail = null) }
            return
        }
        _uiState.update {
            it.copy(
                selectedDetail = previous,
                detailRecommendations = it.detailRecommendations,
                detailCommentsLoading = it.commentsByTitle[previous.id] == null,
            )
        }
        loadDetailExtras(previous)
    }

    /**
     * Pops one UI layer for the system back button. Returns false only at the
     * Home root, which lets the caller show the double-tap-to-exit prompt.
     */
    fun handleBack(): Boolean {
        val state = _uiState.value
        val layer = BackStack.topLayer(
            pinDialogOpen = state.showPinDialogFor != null,
            watchPartyOpen = state.showWatchPartyFor != null,
            streamResolverOpen = state.showStreamResolver,
            playerOpen = state.activePlayerSession != null,
            detailOpen = state.selectedDetail != null,
            overlayOpen = state.overlay != AppOverlay.NONE,
            browseOpen = state.browseTabId != null,
            tabIsHome = state.activeTab == MainNavTab.HOME,
            searchActive = state.searchQuery.isNotBlank(),
            homeFiltersActive = state.selectedCategory != "Trending" ||
                state.selectedGenre != "Trending" ||
                state.selectedOtt != "All" ||
                state.selectedMoodId != null
        )
        return when (layer) {
            BackLayer.PIN_DIALOG -> { dismissPinDialog(); true }
            BackLayer.WATCH_PARTY -> { openWatchParty(null); true }
            BackLayer.STREAM_RESOLVER -> { setStreamResolverOpen(false); true }
            BackLayer.PLAYER -> { closePlayer(); true }
            BackLayer.DETAIL -> { closeDetail(); true }
            BackLayer.OVERLAY -> { closeOverlay(); true }
            BackLayer.BROWSE -> { closeBrowse(); true }
            BackLayer.TAB -> {
                if (!backToPreviousTab()) switchTab(MainNavTab.HOME)
                true
            }
            BackLayer.HOME_FILTERS -> { resetHomeFilters(); true }
            BackLayer.ROOT -> false
        }
    }

    fun resetHomeFilters() {
        _uiState.update {
            it.copy(
                searchQuery = "",
                searchResults = emptyList(),
                selectedCategory = "Trending",
                categoryItems = emptyList(),
                categoryLoading = false,
                categoryLoadingMore = false,
                categoryHasMore = false,
                categoryPage = 1,
                categoryError = null,
                selectedGenre = "Trending",
                selectedOtt = "All",
                selectedMoodId = null
            )
        }
    }

    fun openDeepLinkedTitle(titleId: String) {
        val match = _uiState.value.safeCatalog.firstOrNull { it.id == titleId }
        if (match != null) {
            _uiState.update { it.copy(activeTab = MainNavTab.HOME) }
            openDetail(match)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val subject = runCatching { repository.getDetail(titleId) }.getOrNull() ?: return@launch
            val title = DataBridge.movieSubjectToMediaTitle(subject)
            val state = _uiState.value
            // Deep links get the same two gates as openDetail: feed flags plus the
            // ids remembered from earlier loads.
            if (!ProfileVisibility.isVisible(
                    state.activeProfile,
                    title.isRestricted,
                    title.ageRating
                ) || !ProfileVisibility.isVisibleById(
                    title.id,
                    state.restrictedTitleIds,
                    state.activeProfile
                )
            ) {
                withContext(Dispatchers.Main) {
                    _uiState.update { it.copy(activeTab = MainNavTab.HOME) }
                    showToast("This title is hidden for the current profile")
                }
                return@launch
            }
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(activeTab = MainNavTab.HOME, liveCatalog = CatalogPool.merge(it.liveCatalog, listOf(title)))
                }
                openDetail(title)
            }
        }
    }

    // ---------------- Watchlist ----------------

    fun toggleWatchlist(id: String) {
        val inList = _uiState.value.watchlist.contains(id)
        val title = _uiState.value.liveCatalog.firstOrNull { it.id == id }
            ?: _uiState.value.selectedDetail
        viewModelScope.launch(Dispatchers.IO) {
            // The toast used to fire before the write, so a failed insert looked like
            // success and the heart flipped back on the next collection.
            val result = runCatching {
                if (inList) {
                    repository.deleteFavorite(id)
                } else {
                    repository.insertFavorite(
                        FavoriteEntity(
                            id = id,
                            name = title?.title ?: id,
                            poster = title?.posterUrl.orEmpty(),
                            isTvShow = title?.category != MediaCategory.MOVIE,
                            rating = title?.rating,
                            year = title?.year?.takeIf { it > 0 }?.toString()
                        )
                    )
                }
            }
            withContext(Dispatchers.Main) {
                when {
                    !result.isSuccess -> {
                        FlixFeedback.play(Sfx.PIN_ERROR)
                        FlixFeedback.haptic(FlixHaptic.ERROR)
                        showToast(if (inList) "Could not remove from Watchlist" else "Could not save to Watchlist")
                    }
                    inList -> {
                        FlixFeedback.play(Sfx.REMOVE)
                        FlixFeedback.haptic(FlixHaptic.LIGHT)
                        showToast("Removed from Watchlist")
                    }
                    else -> {
                        FlixFeedback.play(Sfx.WISHLIST_ADD)
                        FlixFeedback.haptic(FlixHaptic.SUCCESS)
                        showToast("Saved to Watchlist")
                    }
                }
            }
        }
    }

    fun clearWatchlist() {
        FlixFeedback.play(Sfx.REMOVE)
        FlixFeedback.haptic(FlixHaptic.LIGHT)
        viewModelScope.launch(Dispatchers.IO) { repository.clearFavorites() }
        showToast("Cleared Watchlist")
    }

    // ---------------- Downloads ----------------

    /**
     * @param qualityLabel the tier picked in the download sheet (or the settings value). It is
     *   translated to a real play-info tier: the UI words ("Highest", "Auto · Best available")
     *   returned no stream at all, which is why downloads never started.
     */
    fun enqueueDownload(
        item: MediaTitle,
        qualityLabel: String = "",
        sizeMb: Int = 0,
        audioLanguage: String = "",
        subtitleLanguage: String = ""
    ) {
        val first = item.seasons.firstOrNull()?.episodes?.firstOrNull()
        enqueueDownloadInternal(
            item = item,
            season = if (item.category == MediaCategory.MOVIE) 0 else 1,
            episode = if (item.category == MediaCategory.MOVIE) 0 else (first?.number ?: 1),
            label = qualityLabel.ifBlank { "${item.year} · ${item.quality}" },
            qualityLabel = qualityLabel,
            audioLanguage = audioLanguage,
            subtitleLanguage = subtitleLanguage
        )
    }

    /**
     * Queues what the download sheet asked for: one title, one episode, or a whole season, with
     * the chosen audio language and subtitle track.
     *
     * Season downloads are deliberate about ordering and size: the first episode is queued
     * immediately so the user sees the download start, and the rest are queued in order behind
     * it (the service keeps them FIFO), which is what "download this season" should feel like.
     */
    fun enqueueDownload(item: MediaTitle, request: com.flixvora.ui.screens.DownloadRequest) {
        val subtitle = request.subtitleLanguage
        val audio = request.audioLanguage
        // The sheet's per-episode selection wins: each row carries its own tier, so a season is no
        // longer flattened to one quality.
        if (request.selectedEpisodes.isNotEmpty()) {
            showToast("Queuing ${request.selectedEpisodes.size} episode(s)")
            request.selectedEpisodes.forEach { pick ->
                enqueueDownloadInternal(
                    item = item,
                    season = pick.season,
                    episode = pick.episodeNumber,
                    label = "S${pick.season} · Ep${pick.episodeNumber} · ${pick.title}",
                    qualityLabel = pick.quality,
                    audioLanguage = audio,
                    subtitleLanguage = subtitle,
                )
            }
            return
        }
        if (request.wholeSeason) {
            val season = item.seasons.firstOrNull { it.seasonNumber == request.season }
                ?: item.seasons.firstOrNull()
            if (season == null || season.episodes.isEmpty()) {
                showToast("This title has no episodes to download")
                return
            }
            showToast("Queuing ${season.episodes.size} episodes of ${season.label}")
            season.episodes.sortedBy { it.number }.forEach { episode ->
                enqueueDownloadInternal(
                    item = item,
                    season = season.seasonNumber,
                    episode = episode.number,
                    label = "S${season.seasonNumber} · Ep${episode.number} · ${episode.title}",
                    qualityLabel = request.quality,
                    audioLanguage = audio,
                    subtitleLanguage = subtitle,
                )
            }
            return
        }
        val episode = request.episode
        if (episode != null) {
            enqueueDownloadInternal(
                item = item,
                season = request.season,
                episode = episode.number,
                label = "S${request.season} · Ep${episode.number} · ${episode.title}",
                qualityLabel = request.quality,
                audioLanguage = audio,
                subtitleLanguage = subtitle,
            )
            return
        }
        val first = item.seasons.firstOrNull()?.episodes?.firstOrNull()
        enqueueDownloadInternal(
            item = item,
            season = if (item.category == MediaCategory.MOVIE) 0 else 1,
            episode = if (item.category == MediaCategory.MOVIE) 0 else (first?.number ?: 1),
            label = request.quality.ifBlank { "${item.year} · ${item.quality}" },
            qualityLabel = request.quality,
            audioLanguage = audio,
            subtitleLanguage = subtitle,
        )
    }

    fun enqueueEpisodeDownload(
        item: MediaTitle,
        season: Int,
        episode: EpisodeItem,
        audioLanguage: String = "",
        subtitleLanguage: String = ""
    ) {
        enqueueDownloadInternal(
            item, season, episode.number,
            label = "S$season · Ep${episode.number} · ${episode.title}",
            qualityLabel = "",
            audioLanguage = audioLanguage,
            subtitleLanguage = subtitleLanguage
        )
    }

    /** Download button in the player: works for every content type, not just detail-screen titles. */
    fun downloadActiveSession() {
        val session = _uiState.value.activePlayerSession
        if (session == null) {
            showToast("Nothing to download")
            return
        }
        if (session.streamUrl.startsWith("file:", ignoreCase = true)) {
            showToast("Already downloaded")
            return
        }
        if (session.isLive) {
            showToast("Live channels cannot be downloaded")
            return
        }
        val source = _uiState.value.streamSources
            .firstOrNull { it.id == _uiState.value.activeSourceId }
            ?: _uiState.value.streamSources.firstOrNull()
        val quality = source?.quality.orEmpty()
        val cookie = session.headers.entries.joinToString("; ") { "${it.key}=${it.value}" }
        // The session already carries every subtitle track the catalogue published; save the one
        // matching the playback preference. Audio comes from the resolved stream itself, so it is
        // whatever the player is really decoding.
        val liveSubtitle = session.subtitleTracks
            .firstOrNull { com.flixvora.core.LanguageCodes.same(it.language, prefs.subtitleLanguage) }
        val started = DownloadService.enqueue(
            getApplication(),
            RealDownloadTask(
                id = downloadIdCounter.incrementAndGet(),
                title = listOfNotNull(
                    session.title,
                    session.subtitle.takeIf { it.isNotBlank() },
                ).joinToString(" · "),
                subjectId = session.subjectId,
                streamUrl = session.streamUrl,
                cookies = cookie,
                isHls = session.streamUrl.contains(".m3u8", ignoreCase = true),
                posterUrl = session.backdropUrl,
                subtitleUrl = liveSubtitle?.url.orEmpty(),
                subtitleLanguage = liveSubtitle?.language.orEmpty(),
                quality = DownloadQualityPolicy.apiQuality(quality)
            )
        )
        if (!started) {
            showToast("Download could not start — the download service was refused")
            return
        }
        val sub = liveSubtitle?.let { " · ${it.language} subs" }.orEmpty()
        FlixFeedback.play(Sfx.DOWNLOAD_START)
        FlixFeedback.haptic(FlixHaptic.LIGHT)
        showToast("Download started: ${session.title}$sub")
    }

    private fun enqueueDownloadInternal(
        item: MediaTitle,
        season: Int,
        episode: Int,
        label: String,
        qualityLabel: String,
        audioLanguage: String = "",
        subtitleLanguage: String = ""
    ) {
        showToast("Preparing download: ${item.title}")
        viewModelScope.launch(Dispatchers.IO) {
            downloadResolveMutex.withLock {
            val requested = qualityLabel.ifBlank { prefs.defaultDownloadQuality }
            val downloadQuality = DownloadQualityPolicy.apiQuality(requested, prefs.dataSaver)
            // Resolution order matters: the catalogue answers every tier with the same ladder, so
            // "download 1080p" used to fetch whichever rendition the ladder happened to start at.
            // Ask the master playlist for the exact variant URL instead, and only fall back to the
            // play-info entry when the URL is not an HLS master or the probe fails.
            val (stream, actualQuality) =
                resolveDownloadStream(item, season, episode, downloadQuality, audioLanguage)
            if (stream == null) {
                withContext(Dispatchers.Main) { showToast("No downloadable stream found for ${item.title}") }
                return@launch
            }
            if (stream.url.contains(".mpd", ignoreCase = true)) {
                withContext(Dispatchers.Main) { showToast("DASH streams cannot be downloaded yet") }
                return@launch
            }
            val headers = buildHeaders(stream.cookie, item)
            val cookie = headers.entries.joinToString("; ") { "${it.key}=${it.value}" }
            // The subtitle choice is resolved against the tracks this exact play-info response
            // published, so "download with Hindi subtitles" cannot silently save English ones.
            val chosenSubtitle = pickSubtitleForDownload(item, season, episode, subtitleLanguage, downloadQuality)
            val started = DownloadService.enqueue(
                getApplication<Application>(),
                RealDownloadTask(
                    id = downloadIdCounter.incrementAndGet(),
                    title = "${item.title} · $label",
                    subjectId = item.id,
                    streamUrl = stream.url,
                    cookies = cookie,
                    isHls = stream.url.contains(".m3u8", ignoreCase = true),
                    posterUrl = item.posterUrl,
                    subtitleUrl = chosenSubtitle?.url.orEmpty(),
                    subtitleLanguage = chosenSubtitle?.language.orEmpty(),
                    quality = actualQuality
                )
            )
            if (!started) {
                withContext(Dispatchers.Main) { showToast("Download could not start — the download service was refused") }
                return@withLock
            }
            withContext(Dispatchers.Main) {
                val suffix = chosenSubtitle?.let { " · ${it.language} subs" }.orEmpty()
                FlixFeedback.play(Sfx.DOWNLOAD_START)
                FlixFeedback.haptic(FlixHaptic.LIGHT)
                showToast("Download started: ${item.title} · $actualQuality$suffix")
            }
            }
        }
    }

    fun removeHistoryEntry(id: String) {
        FlixFeedback.play(Sfx.REMOVE)
        FlixFeedback.haptic(FlixHaptic.LIGHT)
        viewModelScope.launch(Dispatchers.IO) {
            repository.deleteHistory(id)
            withContext(Dispatchers.Main) { showToast("Removed from history") }
        }
    }

    fun clearHistory() {
        FlixFeedback.play(Sfx.REMOVE)
        FlixFeedback.haptic(FlixHaptic.LIGHT)
        viewModelScope.launch(Dispatchers.IO) {
            repository.history.first().forEach { row -> repository.deleteHistory(row.id) }
            withContext(Dispatchers.Main) { showToast("History cleared") }
        }
    }

    fun toggleDownloadStatus(id: String) {
        val numeric = id.removePrefix("dl_").toLongOrNull() ?: return
        val current = _uiState.value.downloads.firstOrNull { it.id == id }
        if (current?.status == DownloadStatus.COMPLETED) return
        FlixFeedback.play(Sfx.TOGGLE)
        FlixFeedback.haptic(FlixHaptic.LIGHT)
        if (current?.status == DownloadStatus.PAUSED || current?.status == DownloadStatus.FAILED) {
            DownloadService.resume(getApplication<Application>(), numeric)
        } else {
            DownloadService.pause(getApplication<Application>(), numeric)
        }
    }

    /**
     * A failed transfer is nearly always a dropped connection rather than a bad URL, so the app
     * retries each failure once by itself when the device comes back online instead of leaving a
     * red row the user has to notice and tap. Two attempts per task, then it stays failed.
     */
    private val autoRetriesAfterReconnect = mutableMapOf<String, Int>()

    private fun retryFailedDownloadsAfterReconnect() {
        val failed = _uiState.value.downloads.filter { it.status == DownloadStatus.FAILED }
        if (failed.isEmpty()) return
        var retried = 0
        failed.forEach { task ->
            val attempts = autoRetriesAfterReconnect[task.id] ?: 0
            if (attempts >= 2) return@forEach
            val numeric = task.id.removePrefix("dl_").toLongOrNull() ?: return@forEach
            autoRetriesAfterReconnect[task.id] = attempts + 1
            DownloadService.resume(getApplication<Application>(), numeric)
            retried++
        }
        if (retried > 0) showToast("Back online — retrying ${retried} download${if (retried == 1) "" else "s"}")
    }

    fun removeDownload(id: String) {
        val numeric = id.removePrefix("dl_").toLongOrNull() ?: return
        FlixFeedback.play(Sfx.REMOVE)
        FlixFeedback.haptic(FlixHaptic.LIGHT)
        DownloadService.cancel(getApplication<Application>(), numeric)
        showToast("Download removed")
    }

    fun clearDownloads() {
        FlixFeedback.play(Sfx.REMOVE)
        FlixFeedback.haptic(FlixHaptic.LIGHT)
        _uiState.value.downloads.forEach { task ->
            task.id.removePrefix("dl_").toLongOrNull()?.let { DownloadService.cancel(getApplication<Application>(), it) }
        }
        showToast("Cleared all downloads")
    }

    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private fun observeConnectivity() {
        val manager = getApplication<Application>()
            .getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        connectivityManager = manager

        fun hasInternet(): Boolean {
            val active = manager.activeNetwork ?: return false
            val caps = manager.getNetworkCapabilities(active) ?: return false
            return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }

        _uiState.update { it.copy(networkOnline = hasInternet()) }

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = !_uiState.value.networkOnline
                _uiState.update { it.copy(networkOnline = true) }
                if (wasOffline) retryFailedDownloadsAfterReconnect()
            }

            override fun onLost(network: Network) {
                _uiState.update { it.copy(networkOnline = hasInternet()) }
            }

            override fun onCapabilitiesChanged(network: Network, capabilities: NetworkCapabilities) {
                _uiState.update { it.copy(networkOnline = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) }
            }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
        networkCallback = callback
    }

    override fun onCleared() {
        CastController.removeListener(castStateListener)
        val manager = connectivityManager
        val callback = networkCallback
        if (manager != null && callback != null) runCatching { manager.unregisterNetworkCallback(callback) }
        super.onCleared()
    }

    // ---------------- Rankings / Inbox / Browse ----------------

    private var rankLoaded = false

    fun loadRank(force: Boolean = false) {
        if (rankLoaded && !force && _uiState.value.rankItems.isNotEmpty()) return
        _uiState.update { it.copy(rankLoading = true, rankError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            val categories = runCatching { repository.getRankingCategories() }.getOrDefault(emptyList())
            val type = _uiState.value.rankCategoryType
                ?: categories.firstOrNull { it.type.isNotBlank() }?.type
            // Only a failed chart request is an error; an empty chart is just empty.
            var failure: Throwable? = null
            val subjects = runCatching { repository.getRankingList(type, 1) }
                .onFailure { failure = it }
                .getOrDefault(emptyList())
            val mapped = subjects.map { DataBridge.movieSubjectToMediaTitle(it) }
            rememberRestricted(mapped)
            val items = visibleForProfile(mapped)
            rankLoaded = items.isNotEmpty()
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        rankCategories = if (categories.isEmpty()) it.rankCategories else categories,
                        rankItems = items,
                        rankCategoryType = type,
                        rankPage = 1,
                        rankHasMore = failure == null && subjects.size >= RANK_PAGE_SIZE,
                        rankLoading = false,
                        rankLoadingMore = false,
                        rankError = failure?.let {
                            "Could not load rankings — check your connection and retry."
                        }
                    )
                }
            }
        }
    }

    fun loadMoreRank() {
        val snapshot = _uiState.value
        if (snapshot.rankLoading || snapshot.rankLoadingMore || !snapshot.rankHasMore) return
        val type = snapshot.rankCategoryType
        val nextPage = snapshot.rankPage + 1
        _uiState.update { it.copy(rankLoadingMore = true) }
        viewModelScope.launch(Dispatchers.IO) {
            var failure: Throwable? = null
            val subjects = runCatching { repository.getRankingList(type, nextPage) }
                .onFailure { failure = it }
                .getOrDefault(emptyList())
            val mapped = subjects.map { DataBridge.movieSubjectToMediaTitle(it) }
            rememberRestricted(mapped)
            val visible = visibleForProfile(mapped)
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    if (current.rankCategoryType != type) return@update current
                    val merged = com.flixvora.core.PagePaging.merge(current.rankItems, visible) { it.id }
                    current.copy(
                        rankItems = merged.items,
                        rankPage = nextPage,
                        rankHasMore = failure == null &&
                            subjects.size >= RANK_PAGE_SIZE && merged.added > 0,
                        rankLoadingMore = false,
                        rankError = failure?.let {
                            "Could not load more rankings — check your connection and retry."
                        } ?: current.rankError
                    )
                }
            }
        }
    }

    fun selectRankCategory(type: String?) {
        if (type == _uiState.value.rankCategoryType && _uiState.value.rankItems.isNotEmpty()) return
        rankLoaded = false
        _uiState.update {
            it.copy(
                rankCategoryType = type,
                rankItems = emptyList(),
                rankPage = 1,
                rankHasMore = false,
                rankError = null
            )
        }
        loadRank(force = true)
    }

    fun loadInbox(force: Boolean = false) {
        _uiState.update { it.copy(inboxLoading = true, inboxError = null) }
        viewModelScope.launch(Dispatchers.IO) {
            // An empty inbox is a state, not a failure: only a thrown request is an error.
            var failure: Throwable? = null
            val messages = runCatching { repository.getInbox(1) }
                .onFailure { failure = it }
                .getOrDefault(emptyList())
            val counts = runCatching { repository.getUnreadCounts() }.getOrNull()
            val unread = counts?.let {
                it.systemCnt + it.interactiveCnt + it.commentCnt + it.likeCnt + it.newFollowerCnt + it.dmUnreadCnt
            } ?: messages.count { !it.isRead }
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        inbox = messages.map(::toAppNotification),
                        unreadCount = unread,
                        inboxPage = 1,
                        inboxHasMore = failure == null && messages.size >= INBOX_PAGE_SIZE,
                        inboxLoading = false,
                        inboxLoadingMore = false,
                        inboxError = failure?.let {
                            "Could not load messages — check your connection and retry."
                        }
                    )
                }
            }
        }
    }

    fun loadMoreInbox() {
        val snapshot = _uiState.value
        if (snapshot.inboxLoading || snapshot.inboxLoadingMore || !snapshot.inboxHasMore) return
        val nextPage = snapshot.inboxPage + 1
        _uiState.update { it.copy(inboxLoadingMore = true) }
        viewModelScope.launch(Dispatchers.IO) {
            var failure: Throwable? = null
            val messages = runCatching { repository.getInbox(nextPage) }
                .onFailure { failure = it }
                .getOrDefault(emptyList())
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    val merged = com.flixvora.core.PagePaging.merge(
                        current.inbox,
                        messages.map(::toAppNotification),
                    ) { it.id }
                    current.copy(
                        inbox = merged.items,
                        inboxPage = nextPage,
                        inboxHasMore = failure == null &&
                            messages.size >= INBOX_PAGE_SIZE && merged.added > 0,
                        inboxLoadingMore = false,
                        inboxError = failure?.let {
                            "Could not load more messages — check your connection and retry."
                        } ?: current.inboxError
                    )
                }
            }
        }
    }

    private fun toAppNotification(message: MessageItem): AppNotification = AppNotification(
        id = message.id.ifBlank { message.messageId },
        title = message.title.ifBlank { "MovieBox" },
        body = message.content.ifBlank { message.body },
        imageUrl = message.cover?.url ?: message.image?.url.orEmpty(),
        timeLabel = message.timeDesc.ifBlank { formatInboxTime(message.createTime) },
        unread = !message.isRead,
        linkUrl = message.jumpUrl.ifBlank { message.redirectUrl }.takeIf { url -> url.isNotBlank() }
    )

    fun refreshUnreadCount() {
        viewModelScope.launch(Dispatchers.IO) {
            val counts = runCatching { repository.getUnreadCounts() }.getOrNull() ?: return@launch
            val unread = counts.systemCnt + counts.interactiveCnt + counts.commentCnt +
                counts.likeCnt + counts.newFollowerCnt + counts.dmUnreadCnt
            withContext(Dispatchers.Main) { _uiState.update { it.copy(unreadCount = unread) } }
        }
    }

    fun markInboxRead() {
        _uiState.update { state ->
            state.copy(inbox = state.inbox.map { it.copy(unread = false) }, unreadCount = 0)
        }
    }

    private fun formatInboxTime(epochMs: Long): String {
        if (epochMs <= 0L) return ""
        val millis = if (epochMs < 100_000_000_000L) epochMs * 1000 else epochMs
        return java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(millis))
    }

    fun openBrowse(tabId: Int, title: String) {
        _uiState.update {
            it.copy(
                browseTabId = tabId,
                browseTitle = title,
                browseItems = emptyList(),
                browsePage = 1,
                browseHasMore = false,
                browseError = null,
                browseLoading = true
            )
        }
        loadBrowsePage(tabId, 1, title)
    }

    fun loadMoreBrowse() {
        val state = _uiState.value
        val tabId = state.browseTabId ?: return
        if (state.browseLoading || !state.browseHasMore) return
        _uiState.update { it.copy(browseLoading = true) }
        loadBrowsePage(tabId, state.browsePage + 1, state.browseTitle)
    }

    private fun loadBrowsePage(tabId: Int, page: Int, title: String) {
        viewModelScope.launch(Dispatchers.IO) {
            val fetched = runCatching { repository.getCategoryList(tabId, page, 50) }
            // A browse route carries the tab it came from, so it can hold the same line the chips
            // do: tab 8 is anime, tab 1 films, tab 5 series.
            val chip = when (tabId) {
                1 -> "Movies"
                5 -> "Web Series"
                8 -> "Anime"
                else -> null
            }
            val mapped = fetched.getOrDefault(emptyList())
                .map { subject ->
                    DataBridge.movieSubjectToMediaTitle(subject, CategoryFilter.categoryOf(chip.orEmpty()))
                }
                .let { rows -> if (chip == null) rows else CategoryFilter.apply(rows, chip) }
            rememberRestricted(mapped)
            val items = visibleForProfile(mapped)
            withContext(Dispatchers.Main) {
                _uiState.update { state ->
                    if (state.browseTabId != tabId) return@update state
                    val previous = if (page == 1) emptyList() else state.browseItems
                    val merged = (previous + items).distinctBy { it.id }
                    val added = merged.size - previous.size
                    state.copy(
                        browseItems = merged,
                        browsePage = page,
                        browseLoading = false,
                        // Page size is 50; a short page is not the end (the proxy fans out and
                        // dedupes). Only a page that added nothing new ends the list.
                        browseHasMore = fetched.isSuccess && added > 0,
                        browseError = if (fetched.isFailure) {
                            "Could not load more titles. Check the connection and retry."
                        } else null,
                        browseTitle = state.browseTitle.ifBlank { title }
                    )
                }
            }
        }
    }

    fun closeBrowse() {
        _uiState.update {
            it.copy(browseTabId = null, browseItems = emptyList(), browsePage = 1, browseLoading = false, browseHasMore = false)
        }
    }

    // ---------------- Playback ----------------

    private suspend fun resolveStreams(
        item: MediaTitle,
        season: Int,
        episode: Int,
        qualityOverride: String? = null,
        resourceId: String? = null,
        resourceIds: List<String> = emptyList()
    ): Pair<List<StreamItem>, List<com.flixvora.data.model.SubtitleItem>> {
        val attempts = mutableListOf(season to episode)
        if (item.category != MediaCategory.MOVIE) {
            if (season <= 0) attempts.add(1 to 1)
            if (episode <= 0) attempts.add(0 to 0)
        }
        // Data saver wins over the explicit choice: it exists to cut bandwidth, so it caps
        // the target height instead of trusting a 1080p preference.
        val targetQuality = qualityOverride ?: if (prefs.dataSaver) "480p" else prefs.defaultStreamQuality
        // A feed row has no resource id; the detail payload does. Asking play-info without it
        // can return an empty ladder for every title, which is the "No stream" report. Try the
        // plain address first (it is the cheapest and still correct for movies), then each
        // detail detector.
        val resourceAttempts: List<String?> = when {
            resourceId != null -> listOf(resourceId)
            else -> (listOf<String?>(null) + resourceIds).distinct()
        }
        for ((s, e) in attempts.distinct()) {
            for (rid in resourceAttempts) {
                val info = runCatching {
                    repository.getPlayInfo(item.id, s, e, quality = targetQuality, resourceId = rid)
                }.getOrNull() ?: continue
                val playable = info.streamList
                    .filter { StreamUrlPolicy.isPlayableUrl(it.url) }
                if (playable.isNotEmpty()) {
                    return orderByQuality(expandRenditions(playable, item), targetQuality) to info.subTitleList
                }
            }
        }
        val fallback = if (resourceId == null) fallbackStreamsFor(item, season, episode) else emptyList()
        if (fallback.isNotEmpty()) {
            return orderByQuality(fallback, targetQuality) to emptyList()
        }
        return emptyList<StreamItem>() to emptyList()
    }

    /**
     * Detail payloads often carry the signed media URL even when play-info answers with an
     * empty ladder. Prefer the exact episode, then a movie-shaped entry, then anything.
     */
    private fun fallbackStreamsFor(item: MediaTitle, season: Int, episode: Int): List<StreamItem> {
        if (item.fallbackStreams.isEmpty()) return emptyList()
        val exact = item.fallbackStreams.filter { it.season == season && it.episode == episode }
        val movieShaped = item.fallbackStreams.filter { it.season == 0 && it.episode == 0 }
        val selected = exact.ifEmpty { movieShaped }.ifEmpty { item.fallbackStreams }
        return selected
            .filter { StreamUrlPolicy.isPlayableUrl(it.url) }
            .map {
                StreamItem(
                    quality = it.quality,
                    url = it.url,
                    cookie = it.cookie,
                    track = it.track,
                )
            }
    }

    /**
     * Turns the catalogue's single stream into one entry per selectable tier.
     *
     * Two sources of truth, in order:
     *
     * 1. **The master playlist.** An HLS master lists real variant URLs, so each entry can be
     *    downloaded on its own. Best case.
     * 2. **The catalogue's `resolutions` field** ("480,720,1080"). The API returns ONE url and
     *    says which heights its ladder contains; the old code only ever produced one row from it,
     *    which is exactly why the download sheet showed a single quality. The player pins the
     *    requested height with `maxVideoSize`, and the download resolves the variant from the
     *    master at fetch time, so a row per advertised height is honest.
     *
     * Masters whose variants sit behind an external audio group are left alone: ExoPlayer needs
     * the master to attach that audio, and the single catalogue entry already plays.
     */
    private suspend fun expandRenditions(streams: List<StreamItem>, item: MediaTitle): List<StreamItem> {
        if (streams.size > 4) return streams
        return streams.flatMap { stream ->
            val variants = PlaylistProbe.renditions(stream.url, buildHeaders(stream.cookie, item))
            val selectable = RenditionOptions.selectable(variants)
            when {
                selectable.isNotEmpty() ->
                    selectable.map { variant -> stream.copy(quality = "${variant.height}p", url = variant.url) }
                // No probe-able master: use what the catalogue advertised. `heights` is already
                // best-first and de-duplicated.
                stream.heights.size > 1 ->
                    stream.heights.map { height -> stream.copy(quality = "${height}p") }
                else -> listOf(stream)
            }
        }
    }

    /** Preferred height first, then the rest, so a missing tier still falls back instead of failing. */
    private fun orderByQuality(streams: List<StreamItem>, preferred: String): List<StreamItem> {
        val target = qualityRank(preferred)
        if (target <= 0) return streams.sortedByDescending { qualityRank(it.quality) }
        return streams.sortedWith(
            compareBy({ kotlin.math.abs(qualityRank(it.quality) - target) }, { -qualityRank(it.quality) })
        )
    }

    /**
     * Applies the active profile to any list before it reaches the UI.
     *
     * Only the home feed used to be filtered, so Search, Browse, Rank, rails and Shorts could
     * surface restricted titles to a Kids profile.
     */
    private fun visibleForProfile(items: List<MediaTitle>): List<MediaTitle> {
        val state = _uiState.value
        return ProfileVisibility.visible(
            rows = items,
            profile = state.activeProfile,
            restrictedIds = restrictedIds.toSet(),
            idOf = { it.id },
            restrictedOf = { it.isRestricted },
            ageRatingOf = { it.ageRating }
        )
    }

    /** Keeps the per-title caches bounded; they were never evicted before. */
    private fun <T> capCache(map: Map<String, T>, limit: Int = 24): Map<String, T> =
        if (map.size <= limit) map else map.entries.drop(map.size - limit).associate { it.key to it.value }

    private fun qualityRank(quality: String): Int =
        quality.filter { it.isDigit() }.toIntOrNull() ?: 0

    private fun buildHeaders(cookie: String, item: MediaTitle): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        if (cookie.isNotBlank()) {
            if (cookie.contains("=") && (cookie.contains("Referer=", true) || cookie.contains("Origin=", true))) {
                cookie.split(";").forEach { pair ->
                    val parts = pair.split("=", limit = 2)
                    if (parts.size == 2) headers[parts[0].trim()] = parts[1].trim()
                }
            } else {
                headers["Cookie"] = cookie
            }
        }
        // Route by id prefix, never by category: a MovieBox anime title is still
        // a MovieBox stream. AniFam's CDN checks the referer it shipped in
        // media_headers, while MovieBox's signed CDN authorises by signCookie
        // alone, so fabricating a referer there only risks a 403.
        fun hasHeader(name: String) = headers.keys.any { it.equals(name, ignoreCase = true) }
        if (item.id.startsWith("anifam_")) {
            if (!hasHeader("Referer")) headers["Referer"] = "https://zokoanime.video/"
            if (!hasHeader("Origin")) headers["Origin"] = "https://zokoanime.video"
        }
        return headers
    }

    /**
     * Per-episode download rows: the tier list and the size of that tier for every episode in the
     * selected season, plus which episodes the user ticked.
     *
     * The sheet used to show one quality for the whole title, so choosing 720p downloaded whatever
     * the service happened to pick and the sizes in the episode rows came from a static field
     * rather than from the stream. Probing each episode is the only way to show a real size per
     * episode per tier, and it is bounded: one play-info call per episode of the open season, at
     * most [EPISODE_PROBE_LIMIT] episodes.
     *
     * @param season season number to probe; the sheet re-calls this when the picker changes.
     */
    fun loadEpisodeDownloadOptions(item: MediaTitle, season: Int) {
        if (_uiState.value.selectedDetail?.id != item.id) return
        _uiState.update { it.copy(episodeDownloadLoading = true) }
        viewModelScope.launch(Dispatchers.IO) {
            val seasonItem = item.seasons.firstOrNull { it.seasonNumber == season }
                ?: item.seasons.firstOrNull()
            val episodes = seasonItem?.episodes.orEmpty()
                .sortedBy { it.number }
                .take(EPISODE_PROBE_LIMIT)
            val rows = episodes.map { episode ->
                val info = runCatching {
                    repository.getPlayInfo(item.id, season, episode.number)
                }.getOrNull()
                val stream = info?.streamList
                    ?.firstOrNull { it.url.isNotBlank() && !StreamUrlPolicy.isDecoyUrl(it.url) }
                val master = stream?.let {
                    PlaylistProbe.renditions(it.url, buildHeaders(it.cookie, item))
                }.orEmpty()
                val topHeight = master.maxOfOrNull { it.height } ?: stream?.heights?.maxOrNull() ?: 0
                val totalSize = stream?.sizeBytes ?: 0L
                val heights = (master.map { it.height } + stream?.heights.orEmpty())
                    .filter { it > 0 }
                    .distinct()
                    .sortedDescending()
                    .ifEmpty { listOf(0) }
                val episodeTop = topHeight.takeIf { it > 0 } ?: heights.first()
                val tiers = heights.map { h ->
                    com.flixvora.data.model.DownloadTier(
                        label = if (h > 0) "${h}p" else "Auto",
                        height = h,
                        sizeBytes = estimateSize(totalSize, h, episodeTop),
                    )
                }
                com.flixvora.data.model.EpisodeDownloadRow(
                    season = season,
                    episodeNumber = episode.number,
                    title = episode.title,
                    tiers = tiers,
                )
            }
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    if (current.selectedDetail?.id != item.id) current
                    else current.copy(
                        episodeDownloadRows = rows,
                        episodeDownloadLoading = false,
                    )
                }
            }
        }
    }

    /**
     * Finds the subtitle track the user asked for, by language label, for this episode.
     *
     * [requested] may be a language name ("Hindi"), a code ("hi") or blank. Blank means "no
     * subtitles", which is a real choice in the download sheet: the toggle exists so a user can
     * keep the file clean. A non-blank request that matches nothing returns null instead of
     * quietly substituting another language.
     */
    private suspend fun pickSubtitleForDownload(
        item: MediaTitle,
        season: Int,
        episode: Int,
        requested: String,
        quality: String
    ): com.flixvora.data.model.SubtitleItem? {
        val wanted = requested.trim()
        if (wanted.isBlank()) return null
        val tracks = runCatching {
            repository.getPlayInfo(item.id, season, episode, quality = quality).subTitleList
        }.getOrDefault(emptyList())
        if (tracks.isEmpty()) return null
        return tracks.firstOrNull { track ->
            com.flixvora.core.LanguageCodes.same(track.language, wanted)
        }
    }

    /**
     * Resolves one downloadable stream plus the tier it will actually download at.
     *
     * Two things the old path got wrong:
     *
     * 1. **Quality.** `getPlayInfo(quality = "1080p")` echoes the same ladder whatever tier is
     *    asked for, so the queue took the first ladder entry — often 480p — and the user who
     *    picked 1080p got 480p. The master playlist is the only honest source of variants, so it
     *    is asked for the exact URL of the requested (or nearest) height.
     * 2. **Language.** A dub is a separate [StreamItem] with `track` set, and the old code took
     *    whichever came first. [language] is matched against that tag (and against the stream URL
     *    as a last resort) before the tier is chosen.
     *
     * @return the stream and the quality label to store on the task; `null` stream when nothing
     *   playable came back.
     */
    private suspend fun resolveDownloadStream(
        item: MediaTitle,
        season: Int,
        episode: Int,
        requestedTier: String,
        language: String = ""
    ): Pair<StreamItem?, String> {
        // A language-pinned request must not be satisfied by a different audio track, so the
        // tier ordering below only ever runs inside the filtered set.
        val wanted = language.trim()
        val audioTrack = item.audioTracks.firstOrNull { track ->
            track.language.equals(wanted, ignoreCase = true) ||
                com.flixvora.core.LanguageCodes.same(track.language, wanted)
        }
        // Each dub is its own catalogue subject, so the language has to be asked for at play-info
        // time: filtering the original's stream list can only ever find the original audio.
        val dubResourceId = audioTrack?.dubResourceId?.takeIf { it.isNotBlank() }
        val all = resolveStreamsRaw(
            item, season, episode, requestedTier, dubResourceId,
            resourceIds = item.streamResourceIds,
        )
        if (all.isEmpty()) return null to requestedTier
        val byLanguage = if (wanted.isBlank() || dubResourceId != null) {
            emptyList()
        } else {
            all.filter { stream ->
                stream.track.equals(wanted, ignoreCase = true) ||
                    stream.quality.contains(wanted, ignoreCase = true) ||
                    stream.url.contains(wanted, ignoreCase = true)
            }
        }
        val candidates = when {
            wanted.isBlank() || dubResourceId != null -> all
            byLanguage.isNotEmpty() -> byLanguage
            else -> return null to requestedTier
        }
        val target = DownloadQualityPolicy.heightOf(requestedTier)

        // Best candidate for the requested height. The probe is per URL, so this is the only
        // place that can tell a 1080p master from a 480p one.
        var bestStream: StreamItem? = null
        var bestQuality = ""
        var bestDistance = Int.MAX_VALUE
        for (stream in candidates) {
            val variants = PlaylistProbe.renditions(stream.url, buildHeaders(stream.cookie, item))
            if (variants.isEmpty()) {
                // Not an HLS master (progressive MP4): its tier is whatever the catalogue said.
                val distance = kotlin.math.abs(DownloadQualityPolicy.heightOf(stream.quality) - target)
                if (distance < bestDistance) {
                    bestStream = stream; bestQuality = stream.quality; bestDistance = distance
                }
                continue
            }
            val chosen = variants
                .filter { it.hasMuxedAudio }
                .minByOrNull { kotlin.math.abs(it.height - target) }
                ?: variants.minByOrNull { kotlin.math.abs(it.height - target) }
                ?: continue
            val distance = kotlin.math.abs(chosen.height - target)
            if (distance < bestDistance) {
                bestStream = stream.copy(url = chosen.url, quality = "${chosen.height}p")
                bestQuality = "${chosen.height}p"
                bestDistance = distance
            }
        }
        if (bestStream == null) {
            // Every probe failed: keep the catalogue entry so the download still starts.
            val fallback = candidates.first()
            return fallback to fallback.quality.ifBlank { requestedTier }
        }
        return bestStream to bestQuality
    }

    /** [resolveStreams] without the quality ordering: the caller picks the tier itself. */
    private suspend fun resolveStreamsRaw(
        item: MediaTitle,
        season: Int,
        episode: Int,
        quality: String,
        resourceId: String? = null,
        resourceIds: List<String> = emptyList()
    ): List<StreamItem> {
        val attempts = mutableListOf(season to episode)
        if (item.category != MediaCategory.MOVIE) {
            if (season <= 0) attempts.add(1 to 1)
            if (episode <= 0) attempts.add(0 to 0)
        }
        val resourceAttempts: List<String?> = when {
            resourceId != null -> listOf(resourceId)
            else -> (listOf<String?>(null) + resourceIds).distinct()
        }
        for ((s, e) in attempts.distinct()) {
            for (rid in resourceAttempts) {
                val info = runCatching {
                    repository.getPlayInfo(item.id, s, e, quality = quality, resourceId = rid)
                }.getOrNull() ?: continue
                val playable = info.streamList
                    .filter { StreamUrlPolicy.isPlayableUrl(it.url) }
                if (playable.isNotEmpty()) return playable
            }
        }
        return if (resourceId == null) fallbackStreamsFor(item, season, episode) else emptyList()
    }

    private fun toStreamSources(streams: List<StreamItem>, item: MediaTitle): List<StreamSource> =
        streams.mapIndexed { index, stream ->
            // Sub is the default row, so only the dub row needs to say which audio it carries.
            val label = stream.quality + if (stream.track.equals("Dub", true)) " · Dub" else ""
            StreamSource(
                id = "src_${index}_${stream.url.hashCode()}",
                name = "Source ${index + 1} · $label",
                provider = if (item.id.startsWith("anifam_")) "AniFam" else "MovieBox",
                protocol = when {
                    stream.url.contains(".m3u8", true) -> "HLS"
                    stream.url.contains(".mpd", true) -> "DASH"
                    else -> "MP4"
                },
                quality = label,
                pingMs = 0,
                bitrateMbps = 0f,
                isPrimary = index == 0,
                url = stream.url,
                headers = buildHeaders(stream.cookie, item)
            )
        }

    /** Subtitle track matching the user's language preference, else the first one published. */
    private fun preferredSubtitle(tracks: List<com.flixvora.data.model.SubtitleItem>) =
        tracks.firstOrNull {
            com.flixvora.core.LanguageCodes.same(it.language, prefs.subtitleLanguage)
        } ?: tracks.firstOrNull()

    /**
     * Resume position for the session being opened, read from history.
     *
     * The old path derived it from `progressByTitle[subjectId]`, which is keyed by subject and
     * only exists for movies, so series and anything past 97% never resumed.
     */
    fun resumeMsFor(session: PlayerSession): Long {
        if (session.isLive) return 0L
        val key = if (session.season > 0) {
            "${session.subjectId}_S${session.season}_E${session.episode}"
        } else {
            session.subjectId
        }
        val row = _uiState.value.historyRows.firstOrNull { it.id == key }
            ?: (if (session.season <= 0) {
                _uiState.value.historyRows.firstOrNull { it.subjectId == session.subjectId }
            } else null)
            ?: return 0L
        if (row.percent >= 97) return 0L
        return row.watchedMs
    }

    /**
     * Next episode triggered from the player. The title is not necessarily in the home feed
     * (search, rails, rank, deep links), so the session itself supplies the identity.
     */
    fun playNextEpisode(session: PlayerSession, season: Int, episode: EpisodeItem) {
        // The richest copy wins: the player's own title (or the open detail page) carries the
        // seasons and audio tracks that a bare feed row does not.
        val known = _uiState.value.let { state ->
            sequenceOf(state.playerTitle, state.selectedDetail)
                .filterNotNull()
                .firstOrNull { it.id == session.subjectId && it.seasons.isNotEmpty() }
                ?: state.liveCatalog.firstOrNull { it.id == session.subjectId }
                ?: state.searchResults.firstOrNull { it.id == session.subjectId }
                ?: state.browseItems.firstOrNull { it.id == session.subjectId }
                ?: state.categoryItems.firstOrNull { it.id == session.subjectId }
        }
        if (known != null) {
            playEpisode(known, season, episode)
            return
        }
        val fallback = MediaTitle(
            id = session.subjectId,
            tmdbId = session.tmdbId,
            title = session.title,
            editorialTagline = "",
            category = MediaCategory.SERIES,
            year = 0,
            duration = "",
            rating = "",
            ageRating = "",
            quality = "",
            genres = emptyList(),
            ottProvider = "",
            synopsis = "",
            posterUrl = session.backdropUrl,
            backdropUrl = session.backdropUrl
        )
        playEpisode(fallback, season, episode)
    }

    /**
     * Music is not a MediaCategory, so it is recognised from the catalogue: the Music tab
     * (id 4) and its sections, or a music-ish genre. Those titles used to open the video
     * player, which is why the Music tab felt like a list of broken videos.
     */
    /** The rail the title was opened from, so next/previous track stays inside that list. */
    fun playTitle(item: MediaTitle) = play(item, 0, 0)

    fun playEpisode(item: MediaTitle, season: Int, episode: EpisodeItem) =
        play(item, season, episode.number)

    private fun play(item: MediaTitle, season: Int, episode: Int) {
        // The PIN only guarded profile switching; a restricted title could be played directly.
        val state = _uiState.value
        if (item.isRestricted && state.activeProfile != ProfileType.ADULT) {
            _uiState.update {
                it.copy(
                    pendingRestrictedPlay = item,
                    pendingRestrictedSeason = season,
                    pendingRestrictedEpisode = episode,
                    showPinDialogFor = ProfileType.ADULT,
                    pinSetupRequired = !state.hasParentalPin,
                )
            }
            return
        }
        failedSourceIds.clear()
        _uiState.update { it.copy(showStreamResolver = false) }
        showToast("Resolving stream: ${item.title}")
        viewModelScope.launch(Dispatchers.IO) {
            var startSeason = season
            var startEpisode = episode
            // "Play" on a series must continue where the user stopped, not restart at S1E1.
            if (startSeason <= 0 && startEpisode <= 0 && item.category != MediaCategory.MOVIE) {
                repository.lastWatchedEpisode(item.id)?.let { (s, e) ->
                    startSeason = s
                    startEpisode = e
                }
            }
            // A feed row carries no resource id; play-info can then answer with no streams.
            // Fetch the detail once and use its detectors for the stream request and the player.
            var playItem = item
            var detailFetched = false
            if (item.streamResourceIds.isEmpty() || item.fallbackStreams.isEmpty()) {
                detailFetched = true
                runCatching { repository.getDetail(item.id) }
                    .getOrNull()
                    ?.let { playItem = DataBridge.movieSubjectToMediaTitle(it) }
            }
            val (streams, subtitles) = resolveStreams(
                playItem,
                startSeason,
                startEpisode,
                resourceIds = playItem.streamResourceIds,
            )
            android.util.Log.i(
                "FlixvoraPlay",
                "resolve ${playItem.id} s=$startSeason e=$startEpisode streams=${streams.size} " +
                    "error=${repository.lastPlayError}"
            )
            val best = streams.firstOrNull()
            if (best == null) {
                val reason = repository.lastPlayError.ifBlank { "play-info returned no streams" }
                withContext(Dispatchers.Main) {
                    showToast("No stream for ${item.title} · $reason".take(160))
                }
                return@launch
            }
            val sources = toStreamSources(streams, playItem)
            val session = PlayerSession(
                title = playItem.title,
                subtitle = MetaLine.join(MetaLine.year(playItem.year), best.quality),
                backdropUrl = playItem.backdropUrl,
                durationSeconds = 0,
                tmdbId = playItem.tmdbId,
                audioTracks = playItem.audioTracks,
                isLive = false,
                introEndSeconds = playItem.introEndSeconds,
                streamUrl = best.url,
                subtitleUrl = preferredSubtitle(subtitles)?.url,
                subtitleTracks = subtitles,
                headers = sources.firstOrNull()?.headers ?: emptyMap(),
                subjectId = playItem.id,
                season = startSeason,
                episode = startEpisode,
                audioOnly = false
            )
            withContext(Dispatchers.Main) {
                _uiState.update {
                    it.copy(
                        activePlayerSession = session,
                        playerTitle = playItem,
                        // Every new playback opens on the stage frame. Fullscreen is a step the
                        // viewer takes, never the thing they are dropped into.
                        playerMode = PlayerMode.STAGE,
                        streamSources = sources,
                        activeSourceId = sources.firstOrNull()?.id ?: ""
                    )
                }
            }
            // A feed row carries no episode list, so a series started from the home rail had no
            // next/previous episode to offer. The detail payload has them; ask for it once and
            // swap it in while the same title is still playing.
            if (!detailFetched && playItem.seasons.isEmpty()) {
                val loaded = runCatching { repository.getDetail(playItem.id) }
                    .getOrNull()
                    ?.let { DataBridge.movieSubjectToMediaTitle(it) }
                    ?.takeIf { it.seasons.isNotEmpty() }
                if (loaded != null) {
                    withContext(Dispatchers.Main) {
                        _uiState.update { current ->
                            if (current.playerTitle?.id == item.id) {
                                current.copy(playerTitle = loaded)
                            } else {
                                current
                            }
                        }
                    }
                }
            }
        }
    }

    fun playDownloaded(titleOrId: String) {
        val task = _uiState.value.downloads.firstOrNull {
            it.id == titleOrId || it.titleId == titleOrId || it.title == titleOrId
        }
        val file = task?.let { DownloadService.resolveLocalFile(getApplication(), it.title) }
        if (task == null || file == null) {
            // The user tapped a finished download, so they expect the file. Silently
            // streaming the same title from the network breaks that promise (and burns
            // data in exactly the situation downloads exist for). Say what happened.
            val hasTask = task != null
            showToast(
                if (hasTask) {
                    "Download file is missing on this device — open the title to stream it instead"
                } else {
                    "Downloaded file not found on this device"
                }
            )
            return
        }
        // The subtitle saved with the download has to reach the player, otherwise downloading
        // "with Hindi subtitles" produces a file whose subtitles the app never shows.
        val localSubtitle = com.flixvora.download.DownloadService
            .resolveLocalSubtitle(getApplication(), task.title)
        val session = PlayerSession(
            title = task.title,
            subtitle = "Offline · ${task.quality}",
            backdropUrl = task.posterUrl,
            durationSeconds = 0,
            tmdbId = 900202,
            audioTracks = emptyList(),
            isLive = false,
            streamUrl = file.toURI().toString(),
            subtitleUrl = localSubtitle?.second?.toURI()?.toString(),
            subtitleTracks = localSubtitle?.let {
                listOf(
                    com.flixvora.data.model.SubtitleItem(
                        language = it.first,
                        url = it.second.toURI().toString(),
                        format = "vtt",
                    )
                )
            }.orEmpty(),
            subjectId = task.titleId,
        )
        startPlayback(session)
    }

    fun startPlayback(session: PlayerSession) {
        if (session.startPositionMs <= 0L) livePositionMs = 0L
        if (session.streamUrl.isNotBlank()) {
            // If a Cast session is already live the receiver takes the stream now;
            // otherwise the URL waits for the user to pick a device.
            val castable = CastController.updateMedia(
                url = session.streamUrl,
                title = session.title,
                subtitle = session.subtitle,
                headers = session.headers,
                isLive = session.isLive
            )
            if (!castable && _uiState.value.castActive) {
                // A downloaded file lives on this phone only; the TV cannot open it.
                showToast("Offline downloads play on this phone only")
            }
            _uiState.update { it.copy(activePlayerSession = session, playerMode = PlayerMode.STAGE) }
            return
        }
        // Unresolved session: the previous title's URL must not be what a device picks up.
        CastController.clearPending()
        val match = _uiState.value.liveCatalog.firstOrNull { it.id == session.subjectId }
        if (match != null) {
            play(match, session.season, session.episode)
        } else {
            showToast("Stream not resolved for ${session.title}")
        }
    }

    /** Feeds the phone's position to the cast request so the TV resumes there. */
    fun onCastProgress(positionMs: Long, durationMs: Long) {
        val session = _uiState.value.activePlayerSession ?: return
        CastController.updatePosition(positionMs, durationMs, session.isLive)
    }

    /** Mirrors a transport command to the receiver. */
    fun setCastPlaying(playing: Boolean) {
        if (playing) CastController.play() else CastController.pause()
    }

    fun stopCasting() {
        CastController.stopCasting()
        showToast("Stopped casting")
    }

    fun saveProgress(session: PlayerSession, positionMs: Long, durationMs: Long) {
        if (positionMs > 0) livePositionMs = positionMs
        if (session.subjectId.isBlank() || session.isLive) return
        // A stream that failed before the first frame still reports position 0 with a known
        // duration; writing that row put titles nobody watched into History at 0%.
        if (!HistoryGate.shouldRecord(positionMs, durationMs)) return
        // The player reports every 15 s; writing every report meant a full row rewrite for a
        // position that had barely moved. Skip writes under 10 s of movement.
        val key = "${session.subjectId}:${session.season}:${session.episode}"
        val last = lastSavedProgress[key]
        if (last != null && kotlin.math.abs(positionMs - last) < 10_000L) return
        lastSavedProgress[key] = positionMs
        viewModelScope.launch(Dispatchers.IO) {
            val historyId = if (session.season > 0) {
                "${session.subjectId}_S${session.season}_E${session.episode}"
            } else {
                session.subjectId
            }
            repository.insertHistory(
                com.flixvora.data.local.HistoryEntity(
                    id = historyId,
                    subjectId = session.subjectId,
                    name = session.title,
                    poster = session.backdropUrl,
                    isTvShow = session.season > 0,
                    season = session.season,
                    episode = session.episode,
                    seeTime = positionMs,
                    totalTime = durationMs
                )
            )
            // "Auto-delete watched downloads" only had a reader here, with the
            // threshold hard-coded inline; the policy keeps the toggle, the 95%
            // boundary and the unknown-duration guard in one testable place.
            if (AutoDeletePolicy.shouldDelete(prefs.storageAutoDeleteWatched, positionMs, durationMs)) {
                DownloadService.deleteDownloadedFilesFor(getApplication(), session.title)
            }
        }
    }

    /** Live playhead, kept so an audio-language switch resumes where the user was. */
    @Volatile
    private var livePositionMs: Long = 0L

    /**
     * Switches the audio language of the playing title.
     *
     * Every dub is its own catalogue subject, so the stream has to be resolved again with that
     * dub's play-info resource id; swapping tracks inside one manifest can only ever pick the
     * original audio. The playhead is carried over so the user does not lose their place.
     */
    fun switchAudioLanguage(track: com.flixvora.data.AudioTrackMetadata) {
        val state = _uiState.value
        val session = state.activePlayerSession ?: return
        val item = state.playerTitle ?: return
        if (session.audioTracks.any { it.id == track.id && it.isDefault }) return
        viewModelScope.launch(Dispatchers.IO) {
            val (streams, subtitles) = resolveStreams(
                item = item,
                season = session.season,
                episode = session.episode,
                resourceId = track.dubResourceId.takeIf { it.isNotBlank() }
            )
            val best = streams.firstOrNull()
            if (best == null) {
                withContext(Dispatchers.Main) {
                    showToast("${track.language} audio is not available for this title")
                }
                return@launch
            }
            // The catalogue advertises a language the stream does not actually change: reloading
            // would restart the picture for nothing, so keep playing and say so.
            if (best.url == session.streamUrl) {
                withContext(Dispatchers.Main) {
                    showToast("${track.language} audio is already in this stream")
                }
                return@launch
            }
            val sources = toStreamSources(streams, item)
            // Resume where the viewer is. livePositionMs is only written once progress arrives,
            // so fall back to the position the session was opened with instead of restarting.
            val position = livePositionMs.takeIf { it > 0L } ?: session.startPositionMs
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    val active = current.activePlayerSession ?: return@update current
                    current.copy(
                        activePlayerSession = active.copy(
                            subtitle = MetaLine.join(MetaLine.year(item.year), best.quality),
                            streamUrl = best.url,
                            headers = sources.firstOrNull()?.headers ?: active.headers,
                            audioTracks = item.audioTracks.map { it.copy(isDefault = it.id == track.id) },
                            subtitleUrl = preferredSubtitle(subtitles)?.url ?: active.subtitleUrl,
                            subtitleTracks = subtitles.ifEmpty { active.subtitleTracks },
                            startPositionMs = position
                        ),
                        streamSources = sources,
                        activeSourceId = sources.firstOrNull()?.id.orEmpty()
                    )
                }
                showToast("Audio: ${track.language}")
            }
        }
    }

    fun closePlayer() {
        _uiState.update { it.copy(activePlayerSession = null, playerTitle = null) }
    }

    /**
     * Moves to the next resolved source after ExoPlayer reports an error, so a
     * dead mirror does not end the session. False once every source is tried.
     */
    fun playNextStreamSource(): Boolean {
        val state = _uiState.value
        val session = state.activePlayerSession ?: return false
        val sources = state.streamSources
        if (sources.isEmpty()) return false
        // `activeSourceId` can be blank or stale; falling back to index 0 would
        // hand the player the URL that just failed, which retries forever and
        // shows no error. Remember failures and never repeat them.
        val currentId = state.activeSourceId.takeIf { id -> sources.any { it.id == id } }
            ?: sources.firstOrNull { it.url == session.streamUrl }?.id
        if (currentId != null) failedSourceIds += currentId
        val next = sources.firstOrNull { it.url.isNotBlank() && it.id !in failedSourceIds }
            ?: return false
        _uiState.update {
            it.copy(
                activeSourceId = next.id,
                activePlayerSession = session.copy(streamUrl = next.url, headers = next.headers),
                toastMessage = "Trying ${next.name}"
            )
        }
        return true
    }

    fun minimizeToBackgroundAudio() {
        val session = _uiState.value.activePlayerSession
        if (session == null || session.streamUrl.isBlank()) {
            showToast("Nothing to play in the background")
            return
        }
        if (!_uiState.value.backgroundAudioEnabled) {
            showToast("Enable Background audio in Me first")
            return
        }
        _uiState.update { current ->
            current.copy(
                miniPlayerSession = session,
                activePlayerSession = null,
                selectedDetail = null,
                miniPlayerPlaying = true,
                toastMessage = "Audio keeps playing in the background"
            )
        }
        BackgroundAudio.play(
            context = getApplication<android.app.Application>(),
            streamUrl = session.streamUrl,
            title = session.title,
            headers = session.headers,
        )
    }

    fun toggleMiniPlayerPlay() {
        BackgroundAudio.toggle()
        _uiState.update { it.copy(miniPlayerPlaying = !it.miniPlayerPlaying) }
    }

    fun expandMiniPlayer() {
        BackgroundAudio.stop()
        _uiState.update {
            it.copy(activePlayerSession = it.miniPlayerSession, miniPlayerSession = null)
        }
    }

    fun closeMiniPlayer() {
        BackgroundAudio.stop()
        _uiState.update { it.copy(miniPlayerSession = null, miniPlayerPlaying = false) }
    }

    fun setStreamResolverOpen(open: Boolean) {
        _uiState.update { it.copy(showStreamResolver = open) }
    }

    fun selectStreamSource(source: StreamSource) {
        _uiState.update { current ->
            val session = current.activePlayerSession
            current.copy(
                activeSourceId = source.id,
                activePlayerSession = if (session != null && source.url.isNotBlank()) {
                    session.copy(streamUrl = source.url, headers = source.headers)
                } else session,
                toastMessage = "Switched to ${source.name}"
            )
        }
        val switched = _uiState.value.activePlayerSession
        // A connected receiver must follow the new source, not keep the old one.
        if (switched != null && _uiState.value.castActive) {
            CastController.updateMedia(
                url = switched.streamUrl,
                title = switched.title,
                subtitle = switched.subtitle,
                headers = switched.headers,
                isLive = switched.isLive
            )
        }
    }

    fun simulateStreamFailover() {
        val sources = _uiState.value.streamSources
        if (sources.size < 2) {
            showToast("Only one source available")
            return
        }
        val currentIndex = sources.indexOfFirst { it.id == _uiState.value.activeSourceId }
        val next = sources[(currentIndex + 1).coerceAtLeast(0) % sources.size]
        selectStreamSource(next)
    }

    // ---------------- Community / party ----------------

    fun openWatchParty(item: MediaTitle?) {
        _uiState.update { it.copy(showWatchPartyFor = item) }
    }

    fun addComment(titleId: String, body: String, hasSpoiler: Boolean) {
        if (body.isBlank()) return
        val optimistic = CommentItem(
            id = "local_${System.currentTimeMillis()}",
            author = "You",
            timestamp = "Just now",
            body = body,
            hasSpoiler = hasSpoiler,
            likes = 0
        )
        _uiState.update { current ->
            val list = current.commentsByTitle[titleId].orEmpty()
            current.copy(commentsByTitle = current.commentsByTitle + (titleId to (listOf(optimistic) + list)))
        }
        viewModelScope.launch(Dispatchers.IO) {
            val posted = runCatching { repository.postComment(titleId, body) }.getOrDefault(false)
            if (!posted) {
                withContext(Dispatchers.Main) { showToast("Comment saved locally (offline)") }
            }
        }
    }

    fun loadStaffFor(titleId: String) {
        val current = _uiState.value
        if (titleId.isBlank() || current.staffByTitle.containsKey(titleId) || current.staffLoadingFor == titleId) return
        _uiState.update { it.copy(staffLoadingFor = titleId) }
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { repository.getStaffInfo(titleId) }
            withContext(Dispatchers.Main) {
                _uiState.update {
                    val staff = result.getOrNull()?.takeIf { rows -> rows.isNotEmpty() }
                    it.copy(
                        staffByTitle = if (staff != null) capCache(it.staffByTitle + (titleId to staff)) else it.staffByTitle,
                        staffLoadingFor = null
                    )
                }
            }
        }
    }

    fun loadSeasonInfo(titleId: String) {
        val current = _uiState.value
        if (titleId.isBlank() || current.seasonInfoByTitle.containsKey(titleId)) return
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { repository.getSeasonInfo(titleId) }
            withContext(Dispatchers.Main) {
                _uiState.update {
                    val seasons = result.getOrNull()?.takeIf { rows -> rows.isNotEmpty() }
                    if (seasons != null) it.copy(seasonInfoByTitle = it.seasonInfoByTitle + (titleId to seasons)) else it
                }
            }
        }
    }

    fun loadCommentsFor(titleId: String) {
        if (titleId.isBlank() || _uiState.value.commentsByTitle.containsKey(titleId)) return
        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { repository.getComments(titleId) }
            withContext(Dispatchers.Main) {
                _uiState.update {
                    val list = result.getOrNull()
                        ?.map { comment -> comment.toUiComment() }
                        ?.takeIf { rows -> rows.isNotEmpty() }
                    if (list != null) it.copy(commentsByTitle = capCache(it.commentsByTitle + (titleId to list))) else it
                }
            }
        }
    }

    fun buildDeepLinkUrl(titleId: String): String = "https://flixvora.app/?title=$titleId"

    // ---------------- Settings / profiles / storage ----------------

    fun clearTempMediaCacheOnly() {
        viewModelScope.launch(Dispatchers.IO) {
            repository.clearCaches()
            val cacheDir = getApplication<Application>().cacheDir
            cacheDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
            val remainingMb = (cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() } /
                (1024L * 1024L)).toInt()
            withContext(Dispatchers.Main) {
                _uiState.update { current ->
                    current.copy(
                        storageConfig = current.storageConfig.copy(
                            mediaBufferMb = remainingMb,
                            thumbCacheMb = 0,
                            feedCacheMb = 0
                        ),
                        toastMessage = "Cleared temporary media & buffer caches"
                    )
                }
            }
        }
    }

    fun updateStorageWifiOnly(wifiOnly: Boolean) {
        prefs.storageWifiOnly = wifiOnly
        _uiState.update {
            it.copy(
                storageConfig = it.storageConfig.copy(wifiOnly = wifiOnly),
                toastMessage = if (wifiOnly) "Downloads set to Wi-Fi only" else "Cellular downloads enabled"
            )
        }
    }

    fun updateAutoDeleteWatched(autoDelete: Boolean) {
        prefs.storageAutoDeleteWatched = autoDelete
        _uiState.update {
            it.copy(
                storageConfig = it.storageConfig.copy(autoDeleteWatched = autoDelete),
                toastMessage = if (autoDelete) "Auto-delete completed titles ON" else "Auto-delete OFF"
            )
        }
    }

    /**
     * Safe mode is free: it is the profile a parent leaves the app in, so it is never locked.
     * Adult (18+) is the only locked profile, and it asks for the PIN every time it is entered.
     * With no PIN stored yet the dialog asks the user to create one instead of verifying.
     */
    fun requestProfileSwitch(target: ProfileType) {
        val state = _uiState.value
        when (ProfileSwitchPolicy.next(state.activeProfile, target, state.hasParentalPin)) {
            ProfileSwitchPolicy.Next.SWITCH -> {
                if (target == state.activeProfile) return
                // applyProfile may purge feed caches (cacheDir listing + deletes), which is
                // disk I/O and must not run on the main thread.
                viewModelScope.launch(Dispatchers.IO) {
                    applyProfile(target)
                    withContext(Dispatchers.Main) {
                        FlixFeedback.play(Sfx.PROFILE_SWITCH)
                        FlixFeedback.haptic(FlixHaptic.SUCCESS)
                    }
                    showToast("Switched to ${target.label}")
                }
            }
            ProfileSwitchPolicy.Next.ASK_PIN -> _uiState.update {
                it.copy(showPinDialogFor = target, pinSetupRequired = false)
            }
            ProfileSwitchPolicy.Next.CREATE_PIN -> _uiState.update {
                it.copy(showPinDialogFor = target, pinSetupRequired = true)
            }
        }
    }

    fun verifyPinAndUnlock(pin: String) {
        val target = _uiState.value.showPinDialogFor ?: return
        if (_uiState.value.pinBusy) return
        _uiState.update { it.copy(pinBusy = true, pinError = false) }
        viewModelScope.launch {
            // PBKDF2 is deliberately slow; verifying it on the main thread would
            // stutter the dialog animation.
            val verdict = withContext(Dispatchers.Default) { checkPin(pin) }
            _uiState.update { it.copy(pinBusy = false).withPinVerdict(verdict) }
            if (verdict != PinVerdict.OK) return@launch
            finishUnlock(target)
        }
    }

    /** Wrong PIN and locked keypad need different copy in the prompt, not just a toast. */
    private fun FlixvoraUiState.withPinVerdict(verdict: PinVerdict): FlixvoraUiState = copy(
        pinError = verdict == PinVerdict.WRONG,
        pinLockSeconds = PinLockout.secondsLeft(pinLimiter.lockedForMs()),
    )

    /** First-time path: no PIN exists yet, so the entered PIN becomes the lock for Adult mode. */
    fun createPinAndUnlockAdult(pin: String) {
        val target = _uiState.value.showPinDialogFor ?: return
        if (!PinRules.isValid(pin)) {
            FlixFeedback.play(Sfx.PIN_ERROR)
            FlixFeedback.haptic(FlixHaptic.ERROR)
            showToast("PIN must be 4-6 digits")
            _uiState.update { it.copy(pinError = true) }
            return
        }
        if (_uiState.value.pinBusy) return
        _uiState.update { it.copy(pinBusy = true, pinError = false) }
        viewModelScope.launch {
            // Same PBKDF2 cost as verify: hashing on the UI thread froze the dialog long
            // enough for the system to raise an ANR on slower devices.
            val hash = withContext(Dispatchers.Default) { PinPolicy.hash(pin) }
            prefs.parentalPinHash = hash
            _uiState.update { it.copy(hasParentalPin = true, pinBusy = false) }
            finishUnlock(target)
        }
    }

    /** Typing clears the inline error so the dialog never looks stuck. */
    fun clearPinError() {
        if (_uiState.value.pinError) _uiState.update { it.copy(pinError = false) }
    }

    private suspend fun finishUnlock(target: ProfileType) {
        FlixFeedback.play(Sfx.PROFILE_SWITCH)
        FlixFeedback.haptic(FlixHaptic.SUCCESS)
        prefs.unlockedProfiles = prefs.unlockedProfiles.apply { add(target.id) }
        prefs.adultContentEnabled = target == ProfileType.ADULT
        _uiState.update {
            it.copy(
                showPinDialogFor = null,
                pinSetupRequired = false,
                pinError = false,
                pinBusy = false,
                pinLockSeconds = null,
            )
        }
        // Feeds were fetched and cached under the previous rule (adult rows dropped). Without
        // this purge the newly allowed rows stay hidden for the cache TTL, and the reverse case
        // (back to Safe) keeps serving rows that should be gone. applyProfile reloads.
        withContext(Dispatchers.IO) { applyProfile(target) }
        showToast("${target.label} unlocked")
        val pending = _uiState.value.pendingRestrictedPlay
        if (pending != null) {
            val pendingSeason = _uiState.value.pendingRestrictedSeason
            val pendingEpisode = _uiState.value.pendingRestrictedEpisode
            _uiState.update {
                it.copy(pendingRestrictedPlay = null, pendingRestrictedSeason = 0, pendingRestrictedEpisode = 0)
            }
            play(pending, pendingSeason, pendingEpisode)
        }
    }

    private enum class PinVerdict { OK, WRONG, LOCKED }

    private fun pinMatches(pin: String): Boolean = checkPin(pin) == PinVerdict.OK

    /**
     * Wrong and locked are different answers: a locked keypad used to report "Incorrect PIN",
     * which reads as "your PIN is wrong" when the real cause is the backoff.
     */
    private fun checkPin(pin: String): PinVerdict {
        val stored = prefs.parentalPinHash ?: return PinVerdict.WRONG
        if (pinLimiter.isLocked()) {
            FlixFeedback.play(Sfx.PIN_ERROR)
            FlixFeedback.haptic(FlixHaptic.ERROR)
            return PinVerdict.LOCKED
        }
        if (!PinPolicy.verify(pin, stored)) {
            FlixFeedback.play(Sfx.PIN_ERROR)
            FlixFeedback.haptic(FlixHaptic.ERROR)
            pinLimiter.registerFailure()
            persistPinLimiter()
            return if (pinLimiter.isLocked()) PinVerdict.LOCKED else PinVerdict.WRONG
        }
        pinLimiter.reset()
        persistPinLimiter()
        // Hashes written before salting are upgraded the first time they verify.
        if (PinPolicy.needsUpgrade(stored)) prefs.parentalPinHash = PinPolicy.hash(pin)
        return PinVerdict.OK
    }

    private fun persistPinLimiter() {
        prefs.pinFailureCount = pinLimiter.failureCount()
        prefs.pinLockedUntilMs = pinLimiter.lockedUntilMs()
    }

    /** Sets or replaces the parental PIN. When a PIN already exists the old one must match. */
    fun setParentalPin(currentPin: String?, newPin: String) {
        if (!PinRules.isValid(newPin)) {
            FlixFeedback.play(Sfx.PIN_ERROR)
            FlixFeedback.haptic(FlixHaptic.ERROR)
            showToast("PIN must be 4-6 digits")
            return
        }
        if (_uiState.value.pinBusy) return
        _uiState.update { it.copy(pinBusy = true) }
        viewModelScope.launch {
            val existing = prefs.parentalPinHash
            val currentOk = withContext(Dispatchers.Default) {
                existing == null || (currentPin != null && pinMatches(currentPin))
            }
            if (!currentOk) {
                _uiState.update { it.copy(pinBusy = false) }
                showToast("Current PIN is incorrect")
                return@launch
            }
            val hash = withContext(Dispatchers.Default) { PinPolicy.hash(newPin) }
            prefs.parentalPinHash = hash
            _uiState.update { it.copy(hasParentalPin = true, pinSetupRequired = false, pinBusy = false) }
            FlixFeedback.play(Sfx.PIN_OK)
            FlixFeedback.haptic(FlixHaptic.SUCCESS)
            showToast("Parental PIN saved")
        }
    }

    fun removeParentalPin(currentPin: String) {
        if (_uiState.value.pinBusy) return
        _uiState.update { it.copy(pinBusy = true) }
        viewModelScope.launch {
            val ok = withContext(Dispatchers.Default) { pinMatches(currentPin) }
            if (!ok) {
                _uiState.update { it.copy(pinBusy = false) }
                showToast("PIN is incorrect")
                return@launch
            }
            prefs.parentalPinHash = null
            prefs.unlockedProfiles = mutableSetOf()
            _uiState.update { it.copy(hasParentalPin = false, pinBusy = false) }
            FlixFeedback.play(Sfx.REMOVE)
            FlixFeedback.haptic(FlixHaptic.LIGHT)
            // Adult mode can never be reachable without a lock, so removing the PIN drops back to
            // Safe mode instead of leaving the 18+ catalogue open.
            withContext(Dispatchers.IO) { applyProfile(ProfileType.SAFE) }
            showToast("PIN removed. Switched to Safe mode")
        }
    }

    private fun applyProfile(target: ProfileType) {
        prefs.lastProfileId = target.id
        val previousAdult = prefs.adultContentEnabled
        prefs.adultContentEnabled = target == ProfileType.ADULT
        _uiState.update {
            it.copy(
                activeProfile = target,
                showPinDialogFor = null,
                pinSetupRequired = false,
                selectedDetail = null,
                searchQuery = "",
                searchResults = emptyList()
            )
        }
        // The profile is the visibility rule, so every switch can change what is allowed.
        if (previousAdult != (target == ProfileType.ADULT)) {
            repository.clearFeedCaches()
            loadHome(force = true)
        }
    }

    fun switchProfile(target: ProfileType) {
        if (target == _uiState.value.activeProfile) return
        requestProfileSwitch(target)
    }

    // ---------------- Settings ----------------

    fun recordSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return
        val updated = (listOf(trimmed) + prefs.recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) }).take(8)
        prefs.recentSearches = updated
        _uiState.update { it.copy(recentSearches = updated) }
    }

    fun clearRecentSearches() {
        prefs.recentSearches = emptyList()
        _uiState.update { it.copy(recentSearches = emptyList()) }
    }

    fun setAutoplayNext(enabled: Boolean) {
        prefs.autoplayNext = enabled
        _uiState.update { it.copy(autoplayNext = enabled) }
    }

    fun setPlayerGradient(enabled: Boolean) {
        prefs.playerGradient = enabled
        _uiState.update { it.copy(playerGradient = enabled) }
    }

    fun setPlayerMode(mode: PlayerMode) {
        prefs.playerStageMode = mode == PlayerMode.STAGE
        _uiState.update { it.copy(playerMode = mode) }
    }

    fun setBarGradient(enabled: Boolean) {
        prefs.barGradient = enabled
        _uiState.update { it.copy(barGradient = enabled) }
    }

    /** "Later" on the full-screen update prompt: quiet until a newer build is published. */
    fun skipUpdate(version: String, versionCode: Int = 0) {
        prefs.skippedUpdateVersion = version
        prefs.skippedUpdateVersionCode = versionCode
        _uiState.update { it.copy(skippedUpdateVersion = version, skippedUpdateVersionCode = versionCode) }
    }

    fun setDataSaver(enabled: Boolean) {
        prefs.dataSaver = enabled
        _uiState.update { it.copy(dataSaver = enabled) }
    }

    fun setSubtitleSize(sp: Int) {
        prefs.subtitleSizeSp = sp
        _uiState.update { it.copy(subtitleSizeSp = sp.coerceIn(12, 28)) }
    }

    fun setSubtitleLanguage(language: String) {
        prefs.subtitleLanguage = language
        _uiState.update { it.copy(subtitleLanguage = language) }
    }

    fun setStreamQuality(quality: String) {
        prefs.defaultStreamQuality = quality
        _uiState.update { it.copy(defaultStreamQuality = quality) }
    }

    fun setDownloadQuality(quality: String) {
        prefs.defaultDownloadQuality = quality
        _uiState.update { it.copy(defaultDownloadQuality = quality) }
    }

    fun refreshCacheSize() {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            val bytes = listOfNotNull(app.cacheDir, app.externalCacheDir)
                .sumOf { dir -> dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } }
            val mb = (bytes / (1024L * 1024L)).toInt()
            withContext(Dispatchers.Main) { _uiState.update { it.copy(cacheSizeMb = mb) } }
        }
    }

    fun clearAllCache() {
        viewModelScope.launch(Dispatchers.IO) {
            val app = getApplication<Application>()
            listOfNotNull(app.cacheDir, app.externalCacheDir).forEach { dir ->
                dir.listFiles()?.forEach { child -> runCatching { child.deleteRecursively() } }
            }
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(cacheSizeMb = 0, toastMessage = "Cache cleared") }
            }
        }
    }

    fun dismissPinDialog() {
        _uiState.update {
            it.copy(
                showPinDialogFor = null,
                pinSetupRequired = false,
                pendingRestrictedPlay = null,
                pinError = false,
                pinBusy = false,
            )
        }
    }

    /** PIN check for a single restricted title; does not switch the active profile. */
    fun verifyPinForPlayback(pin: String) {
        val pending = _uiState.value.pendingRestrictedPlay
        val pendingSeason = _uiState.value.pendingRestrictedSeason
        val pendingEpisode = _uiState.value.pendingRestrictedEpisode
        if (_uiState.value.pinBusy) return
        _uiState.update { it.copy(pinBusy = true, pinError = false) }
        viewModelScope.launch {
            val verdict = withContext(Dispatchers.Default) { checkPin(pin) }
            _uiState.update { it.copy(pinBusy = false).withPinVerdict(verdict) }
            if (verdict != PinVerdict.OK) return@launch
            _uiState.update {
                it.copy(
                    showPinDialogFor = null,
                    pendingRestrictedPlay = null,
                    pendingRestrictedSeason = 0,
                    pendingRestrictedEpisode = 0,
                )
            }
            if (pending != null) play(pending, pendingSeason, pendingEpisode)
        }
    }

    // ---------------- Sound and haptics ----------------

    /**
     * Every change is written through to the engine immediately: the very next tap must already
     * obey the new setting, not the one loaded at launch.
     */
    private fun applySfx(next: SfxSettings) {
        val sanitized = next.copy(volume = SfxSettings.sanitizeVolume(next.volume))
        prefs.sfxSettings = sanitized
        FlixFeedback.applySettings(sanitized)
        _uiState.update { it.copy(sfx = sanitized) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        applySfx(_uiState.value.sfx.copy(soundEnabled = enabled))
        if (enabled) FlixFeedback.play(Sfx.TOGGLE)
    }

    fun setSfxVolume(volume: Float) {
        applySfx(_uiState.value.sfx.copy(volume = volume))
    }

    fun setRespectSilent(respect: Boolean) {
        applySfx(_uiState.value.sfx.copy(respectSilent = respect))
    }

    fun setHapticsEnabled(enabled: Boolean) {
        applySfx(_uiState.value.sfx.copy(hapticsEnabled = enabled))
        if (enabled) FlixFeedback.haptic(FlixHaptic.LIGHT)
    }

    /** Applies the new strength and buzzes at it, so the choice can be felt without leaving Settings. */
    fun setHapticStrength(strength: HapticStrength) {
        applySfx(_uiState.value.sfx.copy(hapticStrength = strength, hapticsEnabled = true))
        FlixFeedback.haptic(FlixHaptic.MEDIUM)
    }

    fun setSfxGroupEnabled(group: SfxGroup, enabled: Boolean) {
        applySfx(_uiState.value.sfx.withGroup(group, enabled))
        if (enabled) FlixFeedback.play(Sfx.TOGGLE)
    }

    /** Plays one clip at the current volume, so a switch can be heard before leaving Settings. */
    fun previewSfx(event: Sfx) {
        FlixFeedback.play(event)
        if (event.isTapLike) FlixFeedback.haptic(FlixHaptic.LIGHT)
    }

    fun setAccentTheme(theme: FlixvoraAccentTheme) {
        prefs.accentThemeId = theme.id
        _uiState.update { it.copy(accentTheme = theme, toastMessage = "Theme applied: ${theme.label}") }
    }

    fun setOledBlack(enabled: Boolean) {
        prefs.oledBlack = enabled
        _uiState.update { it.copy(oledBlack = enabled) }
    }

    fun toggleBackgroundAudio() {
        val next = !_uiState.value.backgroundAudioEnabled
        prefs.backgroundAudioEnabled = next
        _uiState.update { current ->
            current.copy(
                backgroundAudioEnabled = next,
                toastMessage = if (next) "Background Audio Enabled" else "Background Audio Disabled"
            )
        }
    }

    fun syncTrakt() {
        showToast("Trakt sync needs an account link — not configured in this build")
    }

    fun toggleComingSoonReminder(id: String, title: String) {
        val added = id !in _uiState.value.remindedReleases
        val next = if (added) _uiState.value.remindedReleases + id else _uiState.value.remindedReleases - id
        prefs.remindedReleases = next
        _uiState.update { current ->
            current.copy(
                remindedReleases = next,
                toastMessage = if (added) "Reminder set for $title" else "Removed reminder for $title"
            )
        }
    }

    // ---------------- Real GitHub release updates ----------------

    private data class ReleaseInfo(
        val versionCode: Int = 0,
        val sha256: String? = null,
        val sizeBytes: Long = 0L,
        val forceUpdate: Boolean = false,
        val version: String,
        val releaseUrl: String?,
        val apkUrl: String?,
        val notes: String?
    )

    fun checkForUpdates(isManual: Boolean = true) {
        if (_uiState.value.update.isChecking) return
        _uiState.update {
            it.copy(update = it.update.copy(isChecking = true, currentVersion = BuildConfig.VERSION_NAME))
        }
        viewModelScope.launch(Dispatchers.IO) {
            val release = fetchLatestRelease()
            withContext(Dispatchers.Main) {
                if (release == null) {
                    _uiState.update {
                        it.copy(
                            update = it.update.copy(
                                isChecking = false,
                                message = "Update check failed — could not reach GitHub."
                            )
                        )
                    }
                    if (isManual) showToast("Update check failed")
                    return@withContext
                }
                // versionCode is the only monotonic field; a re-published 13.2 build with a new
                // code must still count as newer.
                val newer = if (release.versionCode > 0) {
                    release.versionCode > BuildConfig.VERSION_CODE
                } else {
                    AppVersion.isNewer(release.version, BuildConfig.VERSION_NAME)
                }
                val message = if (newer) {
                    "Update available: v${release.version} (you have v${BuildConfig.VERSION_NAME})"
                } else {
                    "You are on the latest version (v${BuildConfig.VERSION_NAME})"
                }
                val cached = if (newer) {
                    withContext(Dispatchers.IO) {
                        verifiedUpdateFile(release.version, release.sha256, release.sizeBytes)
                    }
                } else null
                _uiState.update {
                    it.copy(
                        update = AppUpdateState(
                            currentVersion = BuildConfig.VERSION_NAME,
                            latestVersion = release.version,
                            isChecking = false,
                            isUpdateAvailable = newer,
                            readyToInstall = cached != null,
                            releaseUrl = release.releaseUrl,
                            apkUrl = release.apkUrl,
                            notes = release.notes,
                            message = message,
                            sha256 = release.sha256,
                            sizeBytes = release.sizeBytes,
                            latestVersionCode = release.versionCode,
                            forceUpdate = release.forceUpdate
                        )
                    )
                }
                // Only an unasked-for check is worth a chime: a manual check already ends in a toast
                // and the user is looking at the screen.
                if (newer && !isManual) {
                    FlixFeedback.play(Sfx.UPDATE_AVAILABLE)
                    FlixFeedback.haptic(FlixHaptic.WARNING)
                }
                if (isManual) showToast(message)
            }
        }
    }

    private fun fetchLatestRelease(): ReleaseInfo? {
        // The dist manifest goes first: it is the only endpoint with a versionCode, and the answer
        // with a code wins over a tag name, which cannot order 1.0.1 against 15.20.
        val endpoints = listOf(
            BuildConfig.UPDATE_MANIFEST_URL_DIST,
            BuildConfig.UPDATE_MANIFEST_URL,
            BuildConfig.UPDATE_MANIFEST_URL_2,
        )
        var byName: ReleaseInfo? = null
        for (endpoint in endpoints) {
            try {
                val request = Request.Builder()
                    .url(endpoint)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "Flixvora-Android")
                    .build()
                val body = http.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) null else response.body?.string()
                } ?: continue
                val trimmed = body.trimStart()
                val obj = if (trimmed.startsWith("[")) JSONArray(body).optJSONObject(0) else JSONObject(body)
                if (obj == null) continue
                val tag = obj.optString("tag_name").ifBlank { obj.optString("versionName") }
                if (tag.isBlank()) continue
                var apkUrl: String? = null
                val assets = obj.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url").ifBlank { null }
                            break
                        }
                    }
                }
                // Our own manifest (dist/flixvora/version.json) publishes a direct downloadUrl,
                // sha256 and versionCode; none of these were read before, which is why a detected
                // update ended in "No update download available".
                val directUrl = obj.optString("downloadUrl").ifBlank {
                    obj.optString("apkUrl").ifBlank { obj.optString("url") }
                }.ifBlank { null }
                val info = ReleaseInfo(
                    version = tag.removePrefix("v"),
                    releaseUrl = obj.optString("html_url").ifBlank { null },
                    // The self-hosted manifest may publish "/flixvora/Flixvora.apk" so the
                    // download follows whatever host served the manifest, instead of a
                    // hard-coded runtime URL that dies with the sandbox.
                    apkUrl = com.flixvora.data.network.ManifestUrl.resolve(endpoint, apkUrl ?: directUrl),
                    notes = obj.optString("body").ifBlank { obj.optString("changelog").ifBlank { null } },
                    sha256 = obj.optString("sha256").ifBlank { null },
                    sizeBytes = obj.optLong("sizeBytes", 0L),
                    versionCode = obj.optInt("versionCode", 0),
                    forceUpdate = obj.optBoolean("forceUpdate", false)
                )
                if (info.versionCode > 0) return info
                if (byName == null) byName = info
            } catch (_: Exception) {
            }
        }
        return byName
    }

    /**
     * Downloads the published APK in-app, verifies it, then hands it to the system installer.
     *
     * Previously this just opened the URL in a browser, so the app could not verify the file it
     * had just told the user to install.
     */
    fun downloadUpdate() {
        val update = _uiState.value.update
        if (update.isDownloading) return
        // A verified APK survives a failed or cancelled installer: reuse it and skip the network.
        if (update.readyToInstall) {
            updateJob?.cancel()
            updateJob = viewModelScope.launch(Dispatchers.IO) {
                val cached = verifiedUpdateFile(update.latestVersion, update.sha256, update.sizeBytes)
                withContext(Dispatchers.Main) {
                    if (cached != null) {
                        installApk(cached)
                    } else {
                        _uiState.update { it.copy(update = it.update.copy(readyToInstall = false)) }
                    }
                }
            }
            return
        }
        val target = update.apkUrl
        if (target.isNullOrBlank()) {
            val fallback = update.releaseUrl
            if (fallback.isNullOrBlank()) {
                showToast("No update download available")
            } else {
                openExternally(fallback)
            }
            return
        }
        updateJob?.cancel()
        _uiState.update { it.copy(update = it.update.copy(isDownloading = true, downloadProgress = 0)) }
        updateJob = viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { downloadAndVerifyUpdate(target, update) }
            withContext(Dispatchers.Main) {
                _uiState.update { it.copy(update = it.update.copy(isDownloading = false)) }
                result.onSuccess { file ->
                    _uiState.update { it.copy(update = it.update.copy(readyToInstall = true)) }
                    installApk(file)
                }
                    .onFailure { error ->
                        showToast(error.message ?: "Update download failed")
                    }
            }
        }
    }

    private suspend fun downloadAndVerifyUpdate(
        url: String,
        update: AppUpdateState
    ): java.io.File = withContext(Dispatchers.IO) {
        val dir = java.io.File(getApplication<Application>().cacheDir, "updates").apply { mkdirs() }
        val target = java.io.File(dir, "flixvora-${update.latestVersion ?: "latest"}.apk")
        // Re-download only what is not already here: the previous build deleted the file on every
        // retry, so a failed installer cost a full download.
        verifiedUpdateFile(update.latestVersion, update.sha256, update.sizeBytes)?.let { return@withContext it }
        if (target.exists()) target.delete()
        val request = Request.Builder().url(url).header("User-Agent", "Flixvora-Android").build()
        val response = http.newCall(request).execute()
        response.use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("Update download failed (HTTP ${resp.code})")
            val body = resp.body ?: throw IllegalStateException("Update download returned no body")
            val total = body.contentLength().coerceAtLeast(0L)
            body.byteStream().use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var written = 0L
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        written += read
                        if (total > 0) {
                            val percent = ((written * 100) / total).toInt().coerceIn(0, 100)
                            withContext(Dispatchers.Main) {
                                _uiState.update { it.copy(update = it.update.copy(downloadProgress = percent)) }
                            }
                        }
                    }
                }
            }
        }
        if (update.sizeBytes > 0 && target.length() != update.sizeBytes) {
            target.delete()
            throw IllegalStateException("Update file size mismatch — download again")
        }
        update.sha256?.takeIf { it.isNotBlank() }?.let { expected ->
            val actual = sha256Of(target)
            if (!actual.equals(expected, ignoreCase = true)) {
                target.delete()
                throw IllegalStateException("Update failed integrity check — download again")
            }
        }
        if (!isSameAppApk(target)) {
            val archivePackage = archivePackageName(target)
            target.delete()
            val signatureConflict = archivePackage == getApplication<Application>().packageName
            if (signatureConflict) {
                withContext(Dispatchers.Main) {
                    _uiState.update {
                        it.copy(update = it.update.copy(signatureConflict = true, readyToInstall = false))
                    }
                }
                throw IllegalStateException(
                    "This build is signed with a different key. Uninstall the app once, then install again."
                )
            }
            throw IllegalStateException("Update rejected: not a Flixvora package")
        }
        target
    }

    /**
     * The verified download for [version], if it is still on disk. Cheap enough to call from the
     * install path: an intact file is returned without touching the network.
     */
    private fun verifiedUpdateFile(
        version: String?,
        sha256: String?,
        sizeBytes: Long,
    ): java.io.File? {
        val name = version?.takeIf { it.isNotBlank() } ?: return null
        val file = java.io.File(java.io.File(getApplication<Application>().cacheDir, "updates"), "flixvora-$name.apk")
        if (!file.exists() || file.length() == 0L) return null
        if (sizeBytes > 0L && file.length() != sizeBytes) return null
        sha256?.takeIf { it.isNotBlank() }?.let { expected ->
            if (!sha256Of(file).equals(expected, ignoreCase = true)) return null
        }
        return file.takeIf { isSameAppApk(it) }
    }

    /** Deletes installers for builds this app has already moved past. */
    @Suppress("DEPRECATION")
    private fun pruneUpdateFiles() {
        val stale = java.io.File(getApplication<Application>().cacheDir, "updates").listFiles().orEmpty()
        if (stale.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            stale.forEach { file ->
                val code = getApplication<Application>().packageManager
                    .getPackageArchiveInfo(file.absolutePath, 0)?.versionCode ?: 0
                if (code in 1..BuildConfig.VERSION_CODE) file.delete()
            }
        }
    }

    private fun sha256Of(file: java.io.File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun archivePackageName(file: java.io.File): String? =
        getApplication<Application>().packageManager
            .getPackageArchiveInfo(file.absolutePath, 0)?.packageName

    /**
     * Opens the system uninstall sheet for this app. A build signed with another key can never be
     * updated in place, so the user has to remove it once; the release page then installs cleanly.
     */
    fun requestUninstallForSignatureChange() {
        val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${getApplication<Application>().packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { getApplication<Application>().startActivity(intent) }
            .onFailure { showToast("Open Settings → Apps → Flixvora → Uninstall") }
    }

    /** Rejects an APK that is not our package or is signed by a different key. */
    private fun isSameAppApk(file: java.io.File): Boolean {
        val pm = getApplication<Application>().packageManager
        val pkg = getApplication<Application>().packageName
        // GET_SIGNING_CERTIFICATES and PackageInfo.signingInfo only exist from API 28. Asking for
        // them on Android 7/8 threw NoSuchFieldError and the update silently never installed.
        val flags = if (android.os.Build.VERSION.SDK_INT >= 28) {
            android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            android.content.pm.PackageManager.GET_SIGNATURES
        }
        val archive = pm.getPackageArchiveInfo(file.absolutePath, flags) ?: return false
        if (archive.packageName != pkg) return false
        val remote = signerHashes(archive) ?: return false
        val local = signerHashes(pm.getPackageInfo(pkg, flags)) ?: return false
        return remote.intersect(local).isNotEmpty()
    }

    private fun signerHashes(info: android.content.pm.PackageInfo): Set<String>? {
        val signers = if (android.os.Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        if (signers.isNullOrEmpty()) return null
        return signers.map { it.toByteArray().contentHash() }.toSet()
    }

    private fun ByteArray.contentHash(): String =
        java.security.MessageDigest.getInstance("SHA-256").digest(this).joinToString("") { "%02x".format(it) }

    private fun installApk(file: java.io.File) {
        try {
            val uri = androidx.core.content.FileProvider.getUriForFile(
                getApplication(),
                "${getApplication<Application>().packageName}.provider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            getApplication<Application>().startActivity(intent)
            showToast("Verified update ready to install")
        } catch (e: Exception) {
            openExternally(_uiState.value.update.releaseUrl.orEmpty())
        }
    }

    private fun openExternally(url: String) {
        if (!com.flixvora.core.ExternalLinkPolicy.isSafe(url)) {
            showToast("Could not open the update link")
            return
        }
        try {
            getApplication<Application>().startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        } catch (_: Exception) {
            showToast("Could not open the update link")
        }
    }

    // ---------------- Toast ----------------

    fun completeIntro() {
        prefs.introSeen = true
        _uiState.update { it.copy(introSeen = true) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        prefs.notificationsEnabled = enabled
        _uiState.update { it.copy(notificationsEnabled = enabled) }
        if (enabled) {
            FlixNotifier.ensureChannel(getApplication())
            NotificationSyncWorker.schedule(getApplication())
            showToast("Notifications on")
        } else {
            NotificationSyncWorker.cancel(getApplication())
            showToast("Notifications off")
        }
    }

    /** Empty string means "follow the device language". */
    fun setAppLanguage(tag: String) {
        prefs.appLanguage = tag
        val locales = if (tag.isBlank()) {
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(tag)
        }
        AppCompatDelegate.setApplicationLocales(locales)
        _uiState.update { it.copy(appLanguage = tag) }
    }

    fun setCountry(iso: String) {
        val option = Countries.byIso(iso)
        prefs.countryCode = option.dial
        prefs.localIso = option.iso.lowercase()
        prefs.localCountry = option.name
        prefs.tvCountryIso = option.iso.uppercase()
        _uiState.update { it.copy(countryIso = option.iso.uppercase()) }
        showToast("Region set to ${option.name} (+${option.dial})")
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
    }

    fun clearToast() {
        _uiState.update { it.copy(toastMessage = null) }
    }

    private companion object {
        /** A published schedule is reused for this long before it is fetched again. */
        const val GUIDE_TTL_MS = 10 * 60 * 1000L

        /** Pages a single scroll may walk through before it gives up on finding a new title. */
        const val MAX_PAGES_PER_SCROLL = 3

        /** Enough trail for recommendation hopping without holding a whole session. */
        const val DETAIL_HISTORY_LIMIT = 8
        const val TAB_HISTORY_LIMIT = 6

        /** Page sizes the ranking and inbox routes accept. */
        const val RANK_PAGE_SIZE = 30
        const val INBOX_PAGE_SIZE = 30
    }
}
