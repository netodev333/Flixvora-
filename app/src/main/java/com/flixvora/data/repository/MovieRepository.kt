package com.flixvora.data.repository

import com.flixvora.core.ContentPolicy
import com.flixvora.core.SportStreamCandidates
import com.flixvora.data.local.FavoriteEntity
import com.flixvora.data.local.HistoryEntity
import com.flixvora.data.local.MovieDao
import com.flixvora.data.model.*
import com.flixvora.data.network.AniFamApi
import com.flixvora.data.network.AniFamRetrofitClient
import com.flixvora.data.network.ExtendedApi
import com.flixvora.data.model.AppTab
import com.flixvora.data.model.GuideEntry
import com.flixvora.data.model.Promotion
import com.flixvora.data.model.VipStatus
import com.flixvora.data.parse.JsonDigger
import com.flixvora.data.network.GetListRequest
import com.flixvora.data.network.MovieBoxApi
import com.flixvora.data.network.MovieBoxRetrofitClient
import com.flixvora.data.preferences.PreferencesManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

class MovieRepository(
    private val api: MovieBoxApi,
    private val dao: MovieDao,
    private val prefs: PreferencesManager? = null
) {
    // Room Databases operations
    val favorites: Flow<List<FavoriteEntity>> = dao.getAllFavorites()
    val history: Flow<List<HistoryEntity>> = dao.getAllHistory()

    suspend fun insertFavorite(favorite: FavoriteEntity) = withContext(Dispatchers.IO) {
        dao.insertFavorite(favorite)
    }

    suspend fun deleteFavorite(id: String) = withContext(Dispatchers.IO) {
        dao.deleteFavoriteById(id)
    }

    suspend fun clearFavorites() = withContext(Dispatchers.IO) {
        dao.deleteAllFavorites()
    }

    suspend fun syncFavorites(favorites: List<FavoriteEntity>) = withContext(Dispatchers.IO) {
        dao.syncFavorites(favorites)
    }

    fun isFavorite(id: String): Flow<Boolean> = dao.isFavorite(id)
    suspend fun isFavoriteDirect(id: String): Boolean = withContext(Dispatchers.IO) {
        dao.isFavoriteDirect(id)
    }

    suspend fun insertHistory(history: HistoryEntity) = withContext(Dispatchers.IO) {
        dao.insertHistory(history)
    }

    suspend fun deleteHistory(id: String) = withContext(Dispatchers.IO) {
        dao.deleteHistoryById(id)
    }

    suspend fun getHistoryById(id: String): HistoryEntity? = withContext(Dispatchers.IO) {
        dao.getHistoryById(id)
    }

    /** Most recently watched episode of a series, used to resume from the detail Play button. */
    suspend fun lastWatchedEpisode(subjectId: String): Pair<Int, Int>? = withContext(Dispatchers.IO) {
        dao.lastEpisodeFor(subjectId)?.let { row ->
            if (row.season > 0 && row.episode > 0) row.season to row.episode else null
        }
    }

    // AniFam API & Helper
    private val aniFamApi: AniFamApi
        get() = AniFamRetrofitClient.getApi(prefs)

    val isAniFam: Boolean
        get() = prefs?.isAniFam == true

    /**
     * Whether adult (18+) rows may be returned. Read live on every call so a
     * toggle in Settings takes effect without rebuilding the repository.
     */
    val adultContentEnabled: Boolean
        get() = prefs?.adultContentEnabled == true

    /**
     * Single gate for adult rows. Every list-returning read funnels through
     * here, so a new call path cannot forget the check.
     */
    private fun List<MovieSubject>.filterAdultMovies(): List<MovieSubject> =
        filterNot { ContentPolicy.isOutOfScope(it.name, it.genres, it.subjectType) }
            .filterNot { !isAniFam && ContentPolicy.isCartoon(it.genres) }
            .let { if (adultContentEnabled) it else it.filterNot { s -> s.isAdult } }

    private fun List<CategorySection>.filterAdultSections(): List<CategorySection> =
        filterNot { ContentPolicy.isBlockedRowTitle(it.title) }.mapNotNull { section ->
            val kept = section.items
                .filterNot { ContentPolicy.isOutOfScope(it.name, it.genres, it.subjectType) }
                .filterNot { !isAniFam && ContentPolicy.isCartoon(it.genres) }
                .filterNot { !adultContentEnabled && it.isAdult }
                .filterPeople()
            if (kept.size < 2) null else section.copy(items = kept)
        }

    /** Drops portrait-only records (people) from a list that mixes them with titles. */
    private fun List<MovieSubject>.filterPeople(): List<MovieSubject> =
        ContentPolicy.dropPeople(this) { subject ->
            ContentPolicy.PersonShape(
                name = subject.name,
                genres = subject.genres,
                year = subject.year,
                rating = subject.rating,
                description = subject.description,
                seasons = subject.seasonList.size,
                duration = subject.duration
            )
        }

    private val detailCache = ConcurrentHashMap<String, MovieSubject>()
    private val aniFamDetailCache = ConcurrentHashMap<Int, AniFamAnimeDetail>()
    private val aniFamEpisodeMap = ConcurrentHashMap<String, Int>() // "subjectId_epNumber" -> episodeId
    private val aniFamEpisodeItemMap = ConcurrentHashMap<Int, AniFamEpisodeItem>()
    private val aniFamGenresCache = CopyOnWriteArrayList<AniFamGenreItem>()
    private val memoryAnimeRails = CopyOnWriteArrayList<CategorySection>()
    private val memoryTrendingCache = CopyOnWriteArrayList<MovieSubject>()
    private val memoryCategoryCache = ConcurrentHashMap<Int, List<MovieSubject>>()
    private val memorySectionsCache = ConcurrentHashMap<Int, List<CategorySection>>()

    private val moshi = com.squareup.moshi.Moshi.Builder()
        .add(MovieSubjectAdapter())
        .build()
    private val sectionsListAdapter: com.squareup.moshi.JsonAdapter<List<CategorySection>> = moshi.adapter(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, CategorySection::class.java)
    )
    private val moviesListAdapter: com.squareup.moshi.JsonAdapter<List<MovieSubject>> = moshi.adapter(
        com.squareup.moshi.Types.newParameterizedType(List::class.java, MovieSubject::class.java)
    )

    private fun getCacheFile(filename: String): java.io.File? {
        val dir = prefs?.context?.cacheDir ?: return null
        return java.io.File(dir, filename)
    }

    private fun saveSectionsToDisk(key: String, sections: List<CategorySection>) {
        try {
            val file = getCacheFile("feed_sec_${key}.json") ?: return
            file.writeText(sectionsListAdapter.toJson(sections))
        } catch (_: Exception) {}
    }

    private fun loadSectionsFromDisk(key: String): List<CategorySection>? {
        try {
            val file = getCacheFile("feed_sec_${key}.json") ?: return null
            if (!file.exists()) return null
            val json = file.readText()
            if (json.isBlank()) return null
            return sectionsListAdapter.fromJson(json)
        } catch (_: Exception) {
            return null
        }
    }

    /**
     * Detail rows are cached on disk too: feeds are served from disk on a cold
     * start, so without this the episode list had nothing to read until the
     * network detail call came back and the season view sat on a spinner.
     */
    private fun saveDetailToDisk(subjectId: String, subject: MovieSubject) {
        try {
            val file = getCacheFile("detail_${subjectId.replace('/', '_')}.json") ?: return
            file.writeText(moviesListAdapter.toJson(listOf(subject)))
        } catch (_: Exception) {}
    }

    private fun loadDetailFromDisk(subjectId: String): MovieSubject? {
        try {
            val file = getCacheFile("detail_${subjectId.replace('/', '_')}.json") ?: return null
            if (!file.exists()) return null
            val json = file.readText()
            if (json.isBlank()) return null
            return moviesListAdapter.fromJson(json)?.firstOrNull()
        } catch (_: Exception) {
            return null
        }
    }

    private fun saveMoviesToDisk(key: String, items: List<MovieSubject>) {
        try {
            val file = getCacheFile("feed_mov_${key}.json") ?: return
            file.writeText(moviesListAdapter.toJson(items))
        } catch (_: Exception) {}
    }

    private fun loadMoviesFromDisk(key: String): List<MovieSubject>? {
        try {
            val file = getCacheFile("feed_mov_${key}.json") ?: return null
            if (!file.exists()) return null
            val json = file.readText()
            if (json.isBlank()) return null
            return moviesListAdapter.fromJson(json)
        } catch (_: Exception) {
            return null
        }
    }

    fun getCachedCategorySections(categoryId: Int): List<CategorySection> {
        val mem = memorySectionsCache[categoryId]
        if (!mem.isNullOrEmpty()) return mem.filterAdultSections()
        val disk = loadSectionsFromDisk("${if (isAniFam) "anifam" else "moviebox"}_$categoryId")
        if (!disk.isNullOrEmpty()) {
            memorySectionsCache[categoryId] = disk
            return disk.filterAdultSections()
        }
        return emptyList()
    }

    fun getCachedCategoryList(categoryId: Int): List<MovieSubject> {
        val mem = memoryCategoryCache[categoryId]
        if (!mem.isNullOrEmpty()) return mem.filterAdultMovies()
        val disk = loadMoviesFromDisk("${if (isAniFam) "anifam" else "moviebox"}_$categoryId")
        if (!disk.isNullOrEmpty()) {
            memoryCategoryCache[categoryId] = disk
            return disk.filterAdultMovies()
        }
        return emptyList()
    }

    fun getCachedTrending(): List<MovieSubject> {
        if (memoryTrendingCache.isNotEmpty()) return memoryTrendingCache.toList().filterAdultMovies()
        val disk = loadMoviesFromDisk("trending_${if (isAniFam) "anifam" else "moviebox"}")
        if (!disk.isNullOrEmpty()) {
            memoryTrendingCache.clear()
            memoryTrendingCache.addAll(disk)
            return disk.filterAdultMovies()
        }
        return emptyList()
    }

    private suspend fun <T> retryWithBackoff(
        retries: Int = 2,
        initialDelayMs: Long = 400,
        factor: Double = 2.0,
        block: suspend () -> T
    ): T {
        var currentDelay = initialDelayMs
        var lastException: Exception? = null
        repeat(retries) { attempt ->
            try {
                return block()
            } catch (e: Exception) {
                lastException = e
                if (e is kotlinx.coroutines.CancellationException) throw e
                if (attempt < retries - 1) {
                    kotlinx.coroutines.delay(currentDelay)
                    currentDelay = (currentDelay * factor).toLong()
                }
            }
        }
        throw lastException ?: java.io.IOException("Request failed after retries")
    }

    val defaultAniFamGenres = listOf(
        AniFamGenreItem(1, "action", "Action"),
        AniFamGenreItem(22, "action-adventure", "Action & Adventure"),
        AniFamGenreItem(2, "adventure", "Adventure"),
        AniFamGenreItem(23, "animation", "Animation"),
        AniFamGenreItem(5, "comedy", "Comedy"),
        AniFamGenreItem(12, "drama", "Drama"),
        AniFamGenreItem(3, "fantasy", "Fantasy"),
        AniFamGenreItem(19, "horror", "Horror"),
        AniFamGenreItem(40, "isekai", "Isekai"),
        AniFamGenreItem(15, "romance", "Romance"),
        AniFamGenreItem(8, "sci-fi", "Sci-Fi"),
        AniFamGenreItem(13, "sports", "Sports"),
        AniFamGenreItem(9, "supernatural", "Supernatural"),
        AniFamGenreItem(20, "suspense", "Suspense"),
        AniFamGenreItem(29, "thriller", "Thriller"),
        AniFamGenreItem(17, "slice-of-life", "Slice of Life")
    )

    suspend fun getAniFamGenres(): List<AniFamGenreItem> = withContext(Dispatchers.IO) {
        if (aniFamGenresCache.isNotEmpty()) return@withContext aniFamGenresCache.toList()
        try {
            val list = retryWithBackoff { aniFamApi.getGenres() }
            if (list.isNotEmpty()) {
                aniFamGenresCache.clear()
                aniFamGenresCache.addAll(list)
                return@withContext list
            }
        } catch (_: Exception) {}
        defaultAniFamGenres
    }

    /**
     * Anime shelves for the single merged feed.
     *
     * Both catalogues are always on, so this deliberately ignores the
     * provider flag: it reads AniFam directly and labels each rail with its
     * own heading. Cached separately from the MovieBox category caches
     * because it is keyed by nothing but "the anime home page".
     */
    suspend fun getAnimeRails(): List<CategorySection> = withContext(Dispatchers.IO) {
        val cached = memoryAnimeRails
        if (cached.isNotEmpty()) return@withContext cached.filterAdultSections()
        val homeResult = runCatching { retryWithBackoff { aniFamApi.getHome() } }
        val home = homeResult.getOrNull()
        val rails = mutableListOf<CategorySection>()
        if (home != null) {
            if (home.trending.isNotEmpty()) {
                rails.add(CategorySection("Trending Anime", "TRENDING", home.trending.map { it.toMovieSubject() }))
            }
            if (home.top_airing.isNotEmpty()) {
                rails.add(CategorySection("Top Airing Anime", "AIRING", home.top_airing.map { it.toMovieSubject() }))
            }
            if (home.latest.isNotEmpty()) {
                rails.add(CategorySection("Latest Episodes", "LATEST", home.latest.map { it.toMovieSubject() }))
            }
            if (home.most_popular.isNotEmpty()) {
                rails.add(CategorySection("Most Popular Anime", "POPULAR", home.most_popular.map { it.toMovieSubject() }))
            }
            if (home.top_movies.isNotEmpty()) {
                rails.add(CategorySection("Anime Movies", "MOVIES", home.top_movies.map { it.toMovieSubject() }))
            }
            if (home.new_releases.isNotEmpty()) {
                rails.add(CategorySection("New Anime Releases", "NEW", home.new_releases.map { it.toMovieSubject() }))
            }
            if (home.top10.today.isNotEmpty()) {
                rails.add(CategorySection("Top 10 Today", "TOP10", home.top10.today.map { it.toMovieSubject() }))
            }
            if (home.completed.isNotEmpty()) {
                rails.add(CategorySection("Completed Anime", "COMPLETED", home.completed.map { it.toMovieSubject() }))
            }
        }
        if (rails.isEmpty()) {
            rails.addAll(aniFamBrowseRails())
        }
        if (rails.isNotEmpty()) {
            memoryAnimeRails.clear()
            memoryAnimeRails.addAll(rails)
        }
        val visible = rails.filterAdultSections()
        android.util.Log.i(
            "MovieRepository",
            "anime rails: homeOk=${homeResult.isSuccess} built=${rails.size} visible=${visible.size} items=${visible.sumOf { it.items.size }}"
        )
        if (visible.isEmpty()) {
            // Nothing came back and both endpoints failed with a reason the caller never used
            // to see: the home screen reported "no titles" instead of the real cause.
            homeResult.exceptionOrNull()?.let { throw it }
        }
        visible
    }

    /** Real AniFam rows for when /app/home is unavailable or empty. */
    private suspend fun aniFamBrowseRails(): List<CategorySection> {
        val sections = mutableListOf<CategorySection>()
        val popular = runCatching { aniFamApi.browse(sort = "popular", page = 1) }.getOrNull()
            ?.data?.map { it.toMovieSubject() }.orEmpty()
        if (popular.isNotEmpty()) {
            sections.add(CategorySection("Popular Anime", "ANIFAM_POPULAR", popular))
        }
        val latest = runCatching { aniFamApi.browse(sort = "latest", page = 1) }.getOrNull()
            ?.data?.map { it.toMovieSubject() }.orEmpty()
        val fresh = latest.filter { item -> popular.none { it.id == item.id } }
        if (fresh.isNotEmpty()) {
            sections.add(CategorySection("New Anime", "ANIFAM_NEW", fresh))
        }
        return sections
    }

    /**
     * AniFam rows of one type ("Movie", "TV", "ONA"). The MovieBox tab route is region-blocked on
     * some networks, and anime films/series are still real films/series for the Movies and TV
     * Shows chips.
     */
    suspend fun getAniFamByType(type: String, page: Int = 1): List<MovieSubject> =
        withContext(Dispatchers.IO) {
            runCatching { aniFamApi.browse(type = type, sort = "popular", page = page) }
                .getOrNull()?.data?.map { it.toMovieSubject() }.orEmpty().filterAdultMovies()
        }

    suspend fun getTrending(page: Int = 1, pageSize: Int = 20): List<MovieSubject> = withContext(Dispatchers.IO) {
        val providerKey = if (isAniFam) "anifam" else "moviebox"
        val cached = if (page == 1) getCachedTrending() else emptyList()
        if (isAniFam) {
            try {
                val home = retryWithBackoff { aniFamApi.getHome() }
                val list = (if (home.trending.isNotEmpty()) home.trending else home.spotlight).map { it.toMovieSubject() }
                if (list.isNotEmpty()) {
                    memoryTrendingCache.clear()
                    memoryTrendingCache.addAll(list)
                    if (page == 1) saveMoviesToDisk("trending_anifam", list)
                }
                (if (list.isNotEmpty()) list else cached).filterAdultMovies().filterPeople()
            } catch (e: Exception) {
                cached.ifEmpty { memoryTrendingCache.toList() }.filterAdultMovies().filterPeople()
            }
        } else {
            try {
                val response = retryWithBackoff { api.getTrending(page, pageSize) }
                val list = response.data?.let { data ->
                    if (data.list.isNotEmpty()) data.list else data.items
                } ?: emptyList()
                if ((response.code == 200 || response.code == 0) && list.isNotEmpty()) {
                    if (page == 1) {
                        memoryTrendingCache.clear()
                        memoryTrendingCache.addAll(list)
                        saveMoviesToDisk("trending_moviebox", list)
                    }
                    list.filterAdultMovies().filterPeople()
                } else {
                    cached.ifEmpty { memoryTrendingCache.toList() }.filterAdultMovies().filterPeople()
                }
            } catch (e: Exception) {
                cached.ifEmpty { memoryTrendingCache.toList() }.filterAdultMovies().filterPeople()
            }
        }
    }

    suspend fun getDetailRec(subjectId: String): List<MovieSubject> = withContext(Dispatchers.IO) {
        if (isAniFamSubject(subjectId)) {
            val numId = parseAniFamId(subjectId)
            val cached = if (numId != null) aniFamDetailCache[numId] else null
            if (cached != null && cached.recommended.isNotEmpty()) {
                return@withContext cached.recommended.map { it.toMovieSubject() }.filterAdultMovies()
            }
            emptyList()
        } else {
            try {
                val req = mapOf(
                    "subjectId" to subjectId,
                    "page" to 1,
                    "pageSize" to 15
                )
                val response = api.getDetailRec(req)
                val list = response.data?.let { data ->
                    if (data.list.isNotEmpty()) data.list else data.items
                } ?: emptyList()
                if (response.code == 0 || response.code == 200) list.filterAdultMovies() else emptyList()
            } catch (e: Exception) {
                emptyList()
            }
        }
    }

    suspend fun getCategorySections(categoryId: Int, page: Int = 1, pageSize: Int = 50): List<CategorySection> = withContext(Dispatchers.IO) {
        val providerKey = if (isAniFam) "anifam" else "moviebox"
        val cached = if (page == 1) getCachedCategorySections(categoryId) else (memorySectionsCache[categoryId] ?: emptyList())
        if (isAniFam) {
            if (page > 1) {
                val more = runCatching { aniFamApi.browse(sort = "popular", page = page) }
                    .getOrNull()?.data?.map { it.toMovieSubject() }.orEmpty()
                return@withContext if (more.isEmpty()) emptyList() else
                    listOf(CategorySection("More Anime", "BROWSE", more))
            }
            try {
                if (categoryId == 0 || categoryId == 1 || categoryId == 2 || categoryId == 5 || categoryId == 8 || categoryId == 18) {
                    val home = runCatching { retryWithBackoff { aniFamApi.getHome() } }
                        .getOrDefault(AniFamHomeResponse())
                    val sections = mutableListOf<CategorySection>()
                    if (home.spotlight.isNotEmpty()) {
                        sections.add(CategorySection("Spotlight", "SPOTLIGHT", home.spotlight.map { it.toMovieSubject() }))
                    }
                    if (home.trending.isNotEmpty()) {
                        sections.add(CategorySection("Trending Anime", "TRENDING", home.trending.map { it.toMovieSubject() }))
                    }
                    if (home.latest.isNotEmpty()) {
                        sections.add(CategorySection("Latest Episodes", "LATEST", home.latest.map { it.toMovieSubject() }))
                    }
                    if (home.new_releases.isNotEmpty()) {
                        sections.add(CategorySection("New Releases", "NEW", home.new_releases.map { it.toMovieSubject() }))
                    }
                    if (home.top_airing.isNotEmpty()) {
                        sections.add(CategorySection("Top Airing", "AIRING", home.top_airing.map { it.toMovieSubject() }))
                    }
                    if (home.most_popular.isNotEmpty()) {
                        sections.add(CategorySection("Most Popular", "POPULAR", home.most_popular.map { it.toMovieSubject() }))
                    }
                    if (home.completed.isNotEmpty()) {
                        sections.add(CategorySection("Completed Anime", "COMPLETED", home.completed.map { it.toMovieSubject() }))
                    }
                    if (home.top10.today.isNotEmpty()) {
                        sections.add(CategorySection("Top 10 Today", "TOP10", home.top10.today.map { it.toMovieSubject() }))
                    }
                    if (home.top_movies.isNotEmpty()) {
                        sections.add(CategorySection("Top Anime Movies", "MOVIES", home.top_movies.map { it.toMovieSubject() }))
                    }
                    if (sections.isEmpty()) {
                        sections.addAll(aniFamBrowseRails())
                    }
                    if (sections.isNotEmpty()) {
                        memorySectionsCache[categoryId] = sections
                        if (page == 1) saveSectionsToDisk("${providerKey}_$categoryId", sections)
                    }
                    (if (sections.isNotEmpty()) sections else cached).filterAdultSections()
                } else {
                    val genreItem = getAniFamGenres().find { it.id == categoryId }
                    val slug = genreItem?.slug
                    val browse = retryWithBackoff { aniFamApi.browse(genre = slug, page = page) }
                    val items = browse.data.map { it.toMovieSubject() }
                    val sec = listOf(CategorySection(genreItem?.name ?: "Anime", "GENRE", items))
                    if (items.isNotEmpty()) {
                        memorySectionsCache[categoryId] = sec
                        if (page == 1) saveSectionsToDisk("${providerKey}_$categoryId", sec)
                    }
                    (if (items.isNotEmpty()) sec else cached).filterAdultSections()
                }
            } catch (e: Exception) {
                cached.filterAdultSections()
            }
        } else {
            try {
                val response = retryWithBackoff { api.getList(GetListRequest(categoryId, page, pageSize)) }
                val sections = response.data?.sections ?: emptyList()
                if ((response.code == 200 || response.code == 0) && sections.isNotEmpty()) {
                    if (page == 1) {
                        memorySectionsCache[categoryId] = sections
                        saveSectionsToDisk("${providerKey}_$categoryId", sections)
                    }
                    sections.filterAdultSections()
                } else {
                    cached.filterAdultSections()
                }
            } catch (e: Exception) {
                cached.filterAdultSections()
            }
        }
    }

    suspend fun getCategoryList(categoryId: Int, page: Int = 1, pageSize: Int = 50): List<MovieSubject> = withContext(Dispatchers.IO) {
        val providerKey = if (isAniFam) "anifam" else "moviebox"
        val cached = if (page == 1) getCachedCategoryList(categoryId) else (memoryCategoryCache[categoryId] ?: emptyList())
        if (isAniFam) {
            val sections = getCategorySections(categoryId, page, pageSize)
            var allItems = sections.flatMap { it.items }
            if (allItems.isEmpty()) {
                allItems = getAnimeRails().flatMap { it.items }
            }
            if (allItems.isNotEmpty()) {
                memoryCategoryCache[categoryId] = allItems
                if (page == 1) saveMoviesToDisk("${providerKey}_$categoryId", allItems)
                allItems.filterAdultMovies()
            } else {
                cached.filterAdultMovies()
            }
        } else {
            try {
                val response = retryWithBackoff { api.getList(GetListRequest(categoryId, page, pageSize)) }
                val sections = response.data?.sections ?: emptyList()
                if (sections.isNotEmpty() && page == 1) {
                    memorySectionsCache[categoryId] = sections
                    saveSectionsToDisk("${providerKey}_$categoryId", sections)
                }
                val list = response.data?.let { data ->
                    if (data.list.isNotEmpty()) data.list else data.items
                } ?: emptyList()
                if ((response.code == 200 || response.code == 0) && list.isNotEmpty()) {
                    if (page == 1) {
                        memoryCategoryCache[categoryId] = list
                        saveMoviesToDisk("${providerKey}_$categoryId", list)
                    }
                    list.filterAdultMovies()
                } else {
                    cached.filterAdultMovies()
                }
            } catch (e: Exception) {
                cached.filterAdultMovies()
            }
        }
    }

    fun getCachedDetail(subjectId: String): MovieSubject? {
        detailCache[subjectId]?.let { return it }
        return loadDetailFromDisk(subjectId)?.also { detailCache[subjectId] = it }
    }

    fun getCachedEpisodes(subjectId: String, season: Int): List<Episode> {
        val detail = getCachedDetail(subjectId) ?: return emptyList()
        val seasonInfo = detail.seasonList.find { it.season == season } ?: return emptyList()
        return seasonInfo.episodeList.map { epInfo ->
            Episode(
                episodeId = "${subjectId}_S${season}_E${epInfo.episode}",
                title = epInfo.title.ifEmpty { "Episode ${epInfo.episode}" },
                episodeNumber = epInfo.episode,
                seasonNumber = season,
                stillPath = epInfo.stillPath
            )
        }
    }

    private fun isAniFamSubject(subjectId: String): Boolean {
        return subjectId.startsWith("anifam_")
    }

    private fun parseAniFamId(subjectId: String): Int? {
        return subjectId.removePrefix("anifam_").toIntOrNull()
    }

    /**
     * Fetches ALL episodes for an AniFam anime by walking through every page.
     * The API may return paginated results (last_page > 1); this collects them all.
     *
     * The live API ignores `page` for some titles (288 episodes answered identically for
     * pages 1..3), so a full page is only treated as "more to come" while the response
     * actually advertises a last page, or while paging still yields unseen episodes.
     */
    private suspend fun fetchAllAniFamEpisodes(numId: Int): List<com.flixvora.data.model.AniFamEpisodeItem> {
        val allEpisodes = mutableListOf<com.flixvora.data.model.AniFamEpisodeItem>()
        val seenIds = HashSet<Int>()
        try {
            var page = 1
            while (true) {
                val response = aniFamApi.getEpisodes(numId, page)
                var added = 0
                response.data.forEach { ep ->
                    if (seenIds.add(ep.id)) {
                        allEpisodes.add(ep)
                        added++
                    }
                }
                val lastPage = response.last_page
                // AniFam ignores `page` and repeats the same 288-item payload, so a page that
                // adds nothing new is the end even when `last_page` claims otherwise.
                val hasNext = added > 0 && (lastPage?.let { page < it } ?: (response.data.isNotEmpty() && page < 50))
                if (!hasNext) break
                page++
            }
        } catch (e: Exception) {
            android.util.Log.w("MovieRepository", "fetchAllAniFamEpisodes failed for $numId: ${e.message}")
        }
        return allEpisodes
    }

    suspend fun getDetail(subjectId: String): MovieSubject? = withContext(Dispatchers.IO) {
        val cached = detailCache[subjectId]
        if (cached != null) return@withContext cached

        if (isAniFamSubject(subjectId)) {
            val numId = parseAniFamId(subjectId) ?: return@withContext null
            try {
                val detail = aniFamApi.getAnimeDetail(numId)
                aniFamDetailCache[numId] = detail

                // Pre-fetch ALL episodes (paginated) so seasonList is fully populated
                val epList = fetchAllAniFamEpisodes(numId)

                epList.forEach { ep ->
                    aniFamEpisodeMap["${numId}_${ep.episodeNumber}"] = ep.id
                    aniFamEpisodeItemMap[ep.id] = ep
                }

                // Determine sub/dub options from episodes
                val hasAnySub = epList.any { it.isSubAvailable }
                val hasAnyDub = epList.any { it.isDubAvailable }
                val dubOptions = mutableListOf<String>()
                if (hasAnySub) dubOptions.add("Sub")
                if (hasAnyDub) dubOptions.add("Dub")
                if (dubOptions.isEmpty()) dubOptions.add("Sub")

                val resourceDetectors = mutableListOf<ResourceDetector>()
                if (hasAnySub) {
                    resourceDetectors.add(ResourceDetector("sub", "Sub"))
                    resourceDetectors.add(ResourceDetector("sub_server_2", "Sub 1"))
                    resourceDetectors.add(ResourceDetector("sub_server_3", "Sub 2"))
                    resourceDetectors.add(ResourceDetector("sub_server_4", "Sub 3"))
                    resourceDetectors.add(ResourceDetector("sub_server_5", "Sub 4"))
                }
                if (hasAnyDub) {
                    resourceDetectors.add(ResourceDetector("dub", "Dub"))
                    resourceDetectors.add(ResourceDetector("dub_server_2", "Dub 1"))
                    resourceDetectors.add(ResourceDetector("dub_server_3", "Dub 2"))
                    resourceDetectors.add(ResourceDetector("dub_server_4", "Dub 3"))
                    resourceDetectors.add(ResourceDetector("dub_server_5", "Dub 4"))
                }
                if (resourceDetectors.isEmpty()) {
                    resourceDetectors.add(ResourceDetector("sub", "Sub"))
                }

                val episodeInfoList = epList.map { ep ->
                    EpisodeInfo(
                        episode = ep.episodeNumber,
                        title = ep.title ?: "Episode ${ep.episodeNumber}",
                        duration = detail.duration ?: "24 min",
                        stillPath = detail.fullPosterUrl
                    )
                }

                val movieSubject = MovieSubject(
                    id = if (subjectId.startsWith("anifam_")) subjectId else "anifam_$subjectId",
                    name = detail.displayName,
                    poster = detail.fullPosterUrl,
                    backdrop = detail.fullBannerUrl,
                    description = detail.synopsis ?: "",
                    rating = detail.score?.let { String.format("%.1f", it) },
                    year = detail.type ?: "Anime",
                    genres = detail.genres.map { it.name },
                    isTvShow = detail.type?.equals("Movie", ignoreCase = true) != true,
                    totalSeasons = 1,
                    duration = detail.duration,
                    dubs = dubOptions,
                    resourceDetectors = resourceDetectors,
                    seasonList = listOf(SeasonInfo(season = 1, episodeList = episodeInfoList))
                )

                detailCache[subjectId] = movieSubject
                detailCache[movieSubject.id] = movieSubject
                saveDetailToDisk(subjectId, movieSubject)
                movieSubject
            } catch (e: Exception) {
                // Returning null silently made a broken detail call look like a title
                // that simply has no episodes (F-17).
                android.util.Log.w("MovieRepository", "AniFam detail failed for $subjectId: ${e.javaClass.simpleName}: ${e.message}")
                null
            }
        } else {
            try {
                val response = api.getDetail(subjectId)
                if ((response.code == 200 || response.code == 0) && response.data != null) {
                    detailCache[subjectId] = response.data
                    saveDetailToDisk(subjectId, response.data)
                    response.data
                } else {
                    null
                }
            } catch (e: Exception) {
                null
            }
        }
    }

    suspend fun getEpisodes(subjectId: String, season: Int): List<Episode> = withContext(Dispatchers.IO) {
        if (isAniFamSubject(subjectId)) {
            val numId = parseAniFamId(subjectId) ?: return@withContext emptyList()
            try {
                val epList = fetchAllAniFamEpisodes(numId)
                val detail = detailCache[subjectId] ?: detailCache["anifam_$numId"] ?: detailCache[numId.toString()]
                val still = detail?.poster ?: ""
                epList.map { ep ->
                    aniFamEpisodeMap["${numId}_${ep.episodeNumber}"] = ep.id
                    aniFamEpisodeItemMap[ep.id] = ep
                    Episode(
                        episodeId = "anifam_${numId}_S1_E${ep.episodeNumber}",
                        title = ep.title ?: "Episode ${ep.episodeNumber}",
                        episodeNumber = ep.episodeNumber,
                        seasonNumber = 1,
                        duration = detail?.duration ?: "24 min",
                        stillPath = still
                    )
                }
            } catch (e: Exception) {
                emptyList()
            }
        } else {
            val detail = getDetail(subjectId)
            if (detail != null && detail.seasonList.isNotEmpty()) {
                val seasonInfo = detail.seasonList.find { it.season == season }
                if (seasonInfo != null) {
                    return@withContext seasonInfo.episodeList.map { epInfo ->
                        Episode(
                            episodeId = "${subjectId}_S${season}_E${epInfo.episode}",
                            title = epInfo.title.ifEmpty { "Episode ${epInfo.episode}" },
                            episodeNumber = epInfo.episode,
                            seasonNumber = season,
                            duration = epInfo.duration.ifEmpty { "45 min" },
                            stillPath = epInfo.stillPath
                        )
                    }
                }
            }
            emptyList()
        }
    }

    suspend fun getPlayInfo(
        subjectId: String,
        season: Int,
        episode: Int,
        quality: String = "1080p",
        resourceId: String? = null
    ): PlayInfo = withContext(Dispatchers.IO) {
        if (isAniFamSubject(subjectId)) {
            val numId = parseAniFamId(subjectId) ?: return@withContext PlayInfo()
            val episodeNumber = if (episode > 0) episode else 1
            val epId = aniFamEpisodeMap["${numId}_$episodeNumber"]
                ?: try {
                    val allEps = fetchAllAniFamEpisodes(numId)
                    allEps.forEach { ep ->
                        aniFamEpisodeMap["${numId}_${ep.episodeNumber}"] = ep.id
                        aniFamEpisodeItemMap[ep.id] = ep
                    }
                    allEps.find { it.episodeNumber == episodeNumber }?.id ?: allEps.firstOrNull()?.id
                } catch (e: Exception) { null }

            if (epId == null) return@withContext PlayInfo()

            val track = if (resourceId?.lowercase()?.contains("dub") == true) "dub" else "sub"
            val targetServerId = Regex("_server_(\\d+)").find(resourceId ?: "")?.groupValues?.get(1)?.toIntOrNull()
            try {
                val playResp = aniFamApi.playEpisode(epId, mapOf("track" to track))
                val streams = mutableListOf<StreamItem>()
                val subtitles = mutableListOf<SubtitleItem>()

                var directSource: AniFamPlaySource? = null

                if (targetServerId != null) {
                    try {
                        val resolved = aniFamApi.resolveSource(epId, mapOf("server_id" to targetServerId, "track" to track))
                        if (!resolved.url.isNullOrEmpty()) {
                            directSource = resolved
                        }
                    } catch (e: Exception) {
                        android.util.Log.w("MovieRepository", "Failed to resolve AniFam server $targetServerId: ${e.message}")
                    }
                }

                if (directSource == null || directSource.url.isNullOrEmpty()) {
                    directSource = playResp.sources.find { it.kind == "hls" && !it.url.isNullOrEmpty() }
                }
                if (directSource == null || directSource.url.isNullOrEmpty()) {
                    val sId = playResp.sources.firstOrNull { it.server_id != null }?.server_id ?: 2
                    try {
                        val resolved = aniFamApi.resolveSource(epId, mapOf("server_id" to sId, "track" to track))
                        if (!resolved.url.isNullOrEmpty()) {
                            directSource = resolved
                        }
                    } catch (_: Exception) {}
                }
                if (directSource == null) {
                    directSource = playResp.sources.firstOrNull { !it.url.isNullOrEmpty() }
                }

                if (directSource?.url != null) {
                    val mainUrl = directSource.url
                    val cookies = directSource.media_headers?.entries?.joinToString("; ") { "${it.key}=${it.value}" } ?: ""

                    // One entry per distinct URL: the API repeats the same manifest for every
                    // advertised height, so emitting one row per height produced duplicate
                    // "sources" that all failed together.
                    val label = directSource.qualities
                        .mapNotNull { it.height }
                        .maxOrNull()
                        ?.let { "${it}p" }
                        ?: "Auto"
                    // The heights AniFam advertised, carried through so the download sheet can offer
                    // one row per tier instead of only the best one.
                    val heightsRaw = directSource.qualities
                        .mapNotNull { it.height }
                        .distinct()
                        .sortedDescending()
                        .joinToString(",")
                    streams.add(
                        StreamItem(
                            quality = label,
                            url = mainUrl,
                            cookie = cookies,
                            track = if (track == "dub") "Dub" else "Sub",
                            resolutionsRaw = heightsRaw,
                        )
                    )

                    // A title with a dub track also gets the dubbed audio as its own source, so
                    // the language is a real choice instead of a hidden fallback.
                    if (track == "sub" && playResp.tracks.contains("dub")) {
                        runCatching { aniFamApi.playEpisode(epId, mapOf("track" to "dub")) }
                            .getOrNull()
                            ?.sources
                            ?.firstOrNull { it.kind == "hls" && !it.url.isNullOrEmpty() }
                            ?.let { dubSource ->
                                streams.add(
                                    StreamItem(
                                        quality = dubSource.qualities.mapNotNull { it.height }.maxOrNull()
                                            ?.let { "${it}p" } ?: "Auto",
                                        url = dubSource.url.orEmpty(),
                                        cookie = dubSource.media_headers?.entries
                                            ?.joinToString("; ") { "${it.key}=${it.value}" } ?: "",
                                        track = "Dub",
                                        resolutionsRaw = dubSource.qualities
                                            .mapNotNull { it.height }
                                            .distinct()
                                            .sortedDescending()
                                            .joinToString(","),
                                    )
                                )
                            }
                    }

                    directSource.subtitles.forEach { sub ->
                        if (!sub.url.isNullOrEmpty()) {
                            val label = sub.label?.trim()
                            val cleanLang = when {
                                !label.isNullOrBlank() -> {
                                    // Remove long uploader tags like "(Subtitled by @Shridhuu)" but keep language name
                                    if (label.contains("English", ignoreCase = true) && label.contains("subtitled by", ignoreCase = true)) {
                                        "English"
                                    } else {
                                        label
                                    }
                                }
                                sub.lang?.equals("en", ignoreCase = true) == true -> "English"
                                !sub.lang.isNullOrBlank() -> sub.lang.uppercase()
                                else -> "English"
                            }
                            subtitles.add(SubtitleItem(language = cleanLang, url = sub.url))
                        }
                    }
                }

                if (streams.isEmpty() && track == "sub") {
                    return@withContext getPlayInfo(subjectId, season, episode, quality, "dub")
                }
                PlayInfo(streamList = streams, subTitleList = subtitles)
            } catch (e: Exception) {
                PlayInfo()
            }
        } else {
            try {
                val primary = api.playInfo(subjectId, season, episode, quality, resourceId)
                if (primary.streamList.isNotEmpty()) return@withContext primary

                // Movies answer at se=0&ep=0 and series at their real
                // season/episode, but a subject's isTvShow flag can disagree with
                // how the catalogue addresses it. Try the equivalent first
                // episode before giving up, and never invent deeper seasons.
                val alternatives = when {
                    season <= 0 && episode <= 0 -> listOf(1 to 1, 0 to 1, 1 to 0)
                    season <= 0 -> listOf(1 to episode)
                    episode <= 0 -> listOf(season to 1)
                    else -> emptyList()
                }
                for ((altSeason, altEpisode) in alternatives) {
                    try {
                        val alt = api.playInfo(subjectId, altSeason, altEpisode, quality, resourceId)
                        if (alt.streamList.isNotEmpty()) return@withContext alt
                    } catch (_: Exception) {
                    }
                }
                primary
            } catch (e: Exception) {
                lastPlayError = "play-info failed: ${e.javaClass.simpleName}: ${e.message ?: "no message"}"
                PlayInfo(emptyList(), emptyList())
            }
        }
    }

    /**
     * Raw (pre-filter) item count of the most recent [search] page. Search
     * pagination must be decided on this: the merged, de-duplicated and
     * adult-filtered list can be shorter than the page the API returned, which
     * used to disable "load more" while later pages still existed.
     */
    @Volatile
    var lastSearchPageRawCount: Int = 0
        private set

    private companion object {
        /** Page size asked of both search backends. */
        const val SEARCH_PAGE_SIZE = 50
    }

    suspend fun search(query: String, page: Int = 1): List<MovieSubject> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim()
        if (cleanQuery.isBlank()) return@withContext emptyList()
        val movieBox = try {
            val response = retryWithBackoff { api.search(cleanQuery, page, SEARCH_PAGE_SIZE) }
            val items = response.data?.let { data ->
                if (data.items.isNotEmpty()) data.items else data.list
            } ?: emptyList()
            if ((response.code == 200 || response.code == 0) && items.isNotEmpty()) items else emptyList()
        } catch (e: Exception) {
            emptyList()
        }

        // One search box covers both catalogues; a failure on either side
        // still returns the other side's hits.
        val anime = try {
            retryWithBackoff { aniFamApi.search(cleanQuery, page) }.data.map { it.toMovieSubject() }
        } catch (e: Exception) {
            emptyList()
        }

        lastSearchPageRawCount = maxOf(movieBox.size, anime.size)
        // The local proxy fans one page out to several upstream sub-pages, so a
        // "short" page does not mean the end. Only a page with nothing at all does.
        lastSearchExhausted = movieBox.isEmpty() && anime.isEmpty()
        (movieBox + anime).distinctBy { it.id }.filterAdultMovies()
    }

    /**
     * True when the last [search] page came back short on both catalogues, so
     * there is nothing left to ask for. The two backends paginate independently,
     * hence "both" rather than either.
     */
    @Volatile
    var lastSearchExhausted: Boolean = false
        private set

    suspend fun getSearchSuggestions(query: String? = null): List<String> = withContext(Dispatchers.IO) {
        val movieBox = run {
            try {
                val response = api.getSearchSuggestions(query)
                if ((response.code == 0 || response.code == 200) && response.data.isNotEmpty()) {
                    response.data
                } else if (query.isNullOrBlank()) {
                    emptyList()
                } else {
                    emptyList()
                }
            } catch (e: Exception) {
                if (query.isNullOrBlank()) {
                    emptyList()
                } else {
                    emptyList()
                }
            }
        }

        val anime = if (query.isNullOrBlank()) emptyList() else try {
            aniFamApi.searchSuggest(query).map { it.displayName }
        } catch (e: Exception) {
            emptyList()
        }

        (movieBox + anime).distinct().take(20)
    }

    // ---- Extended official-API features ----
    // Served through the on-device proxy's /api-proxy passthrough, which signs
    // each request and forwards it to the real MovieBox backend.

    private val extApi: ExtendedApi?
        get() = prefs?.let { MovieBoxRetrofitClient.getExtendedApi(it) }

    private suspend fun <T> safeExt(block: suspend (ExtendedApi) -> T): T? = withContext(Dispatchers.IO) {
        val api = extApi ?: run {
            android.util.Log.w("MovieRepository", "ext call skipped: local proxy is not running")
            return@withContext null
        }
        if (isAniFam) return@withContext null
        try {
            block(api)
        } catch (e: Exception) {
            // Swallowing the reason made a broken request indistinguishable from an empty
            // catalogue: Shorts and Sports showed "nothing published" for a failed call and
            // left logcat empty, so nothing could be diagnosed in the field.
            android.util.Log.w("MovieRepository", "ext call failed: ${e.javaClass.simpleName}: ${e.message}")
            null
        }
    }

    /**
     * Same call as [safeExt] but surfaces the failure to the caller, for surfaces that have a
     * real error state (Shorts, Sports) and must not lie about an empty list.
     */
    private suspend fun <T> strictExt(block: suspend (ExtendedApi) -> T): T = withContext(Dispatchers.IO) {
        val api = extApi ?: throw IllegalStateException("Local proxy is not running")
        if (isAniFam) throw IllegalStateException("Extended catalogue is not active")
        block(api)
    }

    suspend fun getRankingCategories(): List<RankingCategory> =
        safeExt { it.getRankingList(null, 1, 1).data?.categoryList } ?: emptyList()

    suspend fun getRankingList(type: String?, page: Int = 1): List<MovieSubject> =
        safeExt { it.getRankingList(type, page, 30).data?.subjects?.filterAdultMovies() } ?: emptyList()

    suspend fun getGenreTop(genre: String, page: Int = 1): List<MovieSubject> = withContext(Dispatchers.IO) {
        if (isAniFam) {
            aniFamGenreTop(genre, page)
        } else {
            // The MovieBox genre route answers 403 in most regions, and the home rails fall
            // back to AniFam there — so a genre query has to fall back with them.
            val fromExt = safeExt {
                it.getGenreTop(mapOf("type" to "0", "genre" to genre, "page" to page, "pageSize" to 30))
                    .data?.list?.filterAdultMovies()
            } ?: emptyList()
            if (fromExt.isNotEmpty()) fromExt else aniFamGenreTop(genre, page)
        }
    }

    private suspend fun aniFamGenreTop(genre: String, page: Int): List<MovieSubject> {
        val slug = getAniFamGenres().firstOrNull { it.name.equals(genre, true) }?.slug ?: genre.lowercase()
        return runCatching {
            aniFamApi.browse(genre = slug, sort = "popular", page = page)
                .data.map { it.toMovieSubject() }.filterAdultMovies()
        }.getOrDefault(emptyList())
    }

    suspend fun getFilterOptions(categoryId: Int = 2): List<FilterOption> =
        safeExt { it.getFilterOptions(categoryId).data?.typeList?.firstOrNull()?.items } ?: emptyList()

    suspend fun getDailyMovieRec(page: Int = 1): List<MovieSubject> =
        safeExt {
            it.getDailyMovieRec(mapOf("page" to page, "pageSize" to 20)).data?.items?.filterAdultMovies()
        } ?: emptyList()

    suspend fun getTabOperatingSubjects(tabId: Int, page: Int = 1): List<MovieSubject> =
        safeExt {
            it.getTabOperating(tabId, page, 30).data?.items
                ?.filterNot { module ->
                    ContentPolicy.isBlockedRowTitle(module.title) ||
                        ContentPolicy.isBlockedRowType(module.type)
                }
                ?.flatMap { module ->
                    module.subjects + (module.customData?.items ?: emptyList())
                        .filterNot { c -> ContentPolicy.isBlockedLink(c.deepLink) }
                        .mapNotNull { c -> c.subject }
                }
                ?.filterAdultMovies()
        } ?: emptyList()

    /**
     * Raw, titled modules of a catalogue tab (e.g. "Trending Now", "Top Series").
     *
     * The home UI renders real rails, so it needs the module titles the
     * catalogue sends instead of one flattened list. Promo rows are dropped by
     * exact title; matching substrings removed real content rails.
     */
    suspend fun getTabOperatingModules(tabId: Int, page: Int = 1): List<CategorySection> {
        val typed = safeExt {
            it.getTabOperating(tabId, page, 30).data?.items
                ?.filterNot { module ->
                    ContentPolicy.isBlockedRowTitle(module.title) ||
                        ContentPolicy.isBlockedRowType(module.type)
                }
                ?.mapNotNull { module ->
                    val items = module.subjects +
                        (module.customData?.items ?: emptyList())
                            .filterNot { c -> ContentPolicy.isBlockedLink(c.deepLink) }
                            .mapNotNull { c -> c.subject }
                            .filterNot { s ->
                                ContentPolicy.isPersonLike(
                                    name = s.name,
                                    genres = s.genres,
                                    year = s.year,
                                    rating = s.rating,
                                    description = s.description,
                                    seasons = s.seasonList.size,
                                    duration = s.duration
                                )
                            }
                    val filtered = items.distinctBy { s -> s.id }.filterAdultMovies()
                    if (filtered.isEmpty()) null
                    else CategorySection(
                        title = module.title.ifBlank { "Tab $tabId" },
                        type = module.type.ifBlank { "SUBJECTS_MOVIE" },
                        items = filtered
                    )
                }
        } ?: emptyList()
        if (typed.isNotEmpty()) return typed

        // `tab-operating-page` is the paged variant of the same feed. Its payload
        // is untyped, so rows are dug out and mapped onto the subject shape; it
        // only runs when the typed route produced nothing.
        val raw = safeExt { it.getTabOperatingPage(tabId, page, 30).string() } ?: return emptyList()
        val root = JsonDigger.parse(raw) ?: return emptyList()
        val subjects = JsonDigger.objectsWith(root, listOf("subjectId", "cover", "poster"))
            .mapNotNull { obj ->
                val id = firstNonBlank(obj.optString("subjectId"), obj.optString("id"))
                val name = firstNonBlank(obj.optString("title"), obj.optString("name"), obj.optString("subjectName"))
                if (id.isBlank() || name.isBlank()) return@mapNotNull null
                MovieSubject(
                    id = id,
                    name = name,
                    poster = firstNonBlank(obj.optString("cover"), obj.optString("poster"), obj.optString("image")),
                    rating = firstNonBlank(obj.optString("rating"), obj.optString("score")).ifBlank { null },
                    year = firstNonBlank(obj.optString("year"), obj.optString("releaseYear")).ifBlank { null }
                )
            }
            .distinctBy { it.id }
            .filterAdultMovies()
        return if (subjects.isEmpty()) emptyList()
        else listOf(CategorySection(title = "Tab $tabId", type = "SUBJECTS_MOVIE", items = subjects))
    }

    suspend fun getShortsFeed(page: Int = 1): List<PostItem> =
        safeExt { it.getShortsFeed(page, 20).data?.items } ?: emptyList()

    /** Shorts with an honest failure: the caller decides empty vs broken. */
    suspend fun getShortsFeedStrict(page: Int = 1): List<PostItem> =
        strictExt { it.getShortsFeed(page, 20).data?.items ?: emptyList() }

    suspend fun getSportMatchesStrict(page: Int = 1): List<SportMatch> =
        strictExt { it.getSportMatchList(page, 20).data?.list ?: emptyList() }

    suspend fun getSportMatchesUpcomingStrict(page: Int = 1): List<SportMatch> =
        strictExt { it.getSportMatchRangeList(page, 20).data?.list ?: emptyList() }

    suspend fun getSportNewsStrict(page: Int = 1): List<SportNewsItem> =
        strictExt { it.getSportNewsTrending(page, 20).data?.items ?: emptyList() }

    suspend fun getSportMatches(page: Int = 1): List<SportMatch> =
        safeExt { it.getSportMatchList(page, 20).data?.list } ?: emptyList()

    /**
     * Cast & crew straight from `subject-api/staff-info`. The payload shape is
     * untyped, so JsonDigger picks the person records out of whatever nesting
     * the API uses.
     */
    suspend fun getStaffInfo(subjectId: String): List<CastMember> {
        val raw = safeExt { it.getStaffInfo(subjectId).string() } ?: return emptyList()
        val root = JsonDigger.parse(raw) ?: return emptyList()
        val people = JsonDigger.objectsWith(root, listOf("character", "role", "staffType", "job", "staffRole"))
        return people.mapNotNull { obj ->
            val name = obj.optString("name").ifBlank { obj.optString("staffName") }
            if (name.isBlank()) return@mapNotNull null
            CastMember(
                name = name,
                role = obj.optString("character").ifBlank {
                    obj.optString("role").ifBlank { obj.optString("job").ifBlank { obj.optString("staffType") } }
                },
                avatar = obj.optString("avatar").ifBlank { obj.optString("cover") }
            )
        }.distinctBy { it.name }.take(60)
    }

    /** Extra fixture rows for the sports sheet; keys are whatever the API sends. */
    suspend fun getMatchDetail(matchId: String): Map<String, String> {
        val raw = safeExt { it.getMatchDetail(matchId).string() } ?: return emptyMap()
        val root = JsonDigger.parse(raw) ?: return emptyMap()
        val detail = JsonDigger.objectsWith(root, listOf("team1", "team2", "matchStatus", "playPath"))
            .maxByOrNull { it.length() } ?: return emptyMap()
        return JsonDigger.scalarFields(
            detail,
            skip = setOf("team1", "team2", "cover", "poster", "icon", "id")
        ).mapKeys { (k, _) -> k }
    }

    /** Season/episode counts per season for a series. */
    suspend fun getSeasonInfo(subjectId: String): List<Pair<String, String>> {
        val raw = safeExt { it.getSeasonInfo(subjectId).string() } ?: return emptyList()
        val root = JsonDigger.parse(raw) ?: return emptyList()
        return JsonDigger.objectsWith(root, listOf("season", "seasonNumber", "seasonName"))
            .mapNotNull { obj ->
                val label = obj.optString("seasonName").ifBlank {
                    obj.optString("season").ifBlank {
                        obj.optInt("seasonNumber", 0).takeIf { it > 0 }?.let { "Season $it" } ?: ""
                    }
                }
                if (label.isBlank()) return@mapNotNull null
                val count = obj.optInt("episodeCount", obj.optInt("episodes", 0))
                label to if (count > 0) "$count episodes" else obj.optString("desc")
            }.distinctBy { it.first }
    }

    /**
     * VIP membership status from `vip/member/detail`.
     *
     * The route answers with an untyped envelope, so every field is discovered
     * rather than assumed: the richest object that mentions a level or a
     * benefit list wins, and a region-gated 403 degrades to an empty status.
     */
    suspend fun getVipStatus(): VipStatus {
        val raw = safeExt { it.getVipMemberDetail().string() } ?: return VipStatus()
        val root = JsonDigger.parse(raw) ?: return VipStatus()
        val holder = JsonDigger.objectsWith(
            root,
            listOf("vipLevel", "memberLevel", "isVip", "vipStatus", "expireTime", "vipEndTime", "benefits", "rights")
        ).maxByOrNull { it.length() } ?: return VipStatus()

        val level = firstNonBlank(
            holder.optString("vipLevel"),
            holder.optString("memberLevel"),
            holder.optString("levelName"),
            holder.optString("level")
        )
        val expires = firstNonBlank(
            holder.optString("expireTime"),
            holder.optString("vipEndTime"),
            holder.optString("endTime"),
            holder.optString("expireDate")
        )
        val points = firstNonBlank(
            holder.optString("points"),
            holder.optString("integral"),
            holder.optString("coin")
        )
        val benefits = mutableListOf<String>()
        val arrays = listOf("benefits", "rights", "privilegeList", "privileges")
        for (key in arrays) {
            val array = holder.optJSONArray(key) ?: continue
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i)
                val label = if (obj != null) {
                    firstNonBlank(
                        obj.optString("name"),
                        obj.optString("title"),
                        obj.optString("desc"),
                        obj.optString("rightName")
                    )
                } else {
                    array.optString(i)
                }
                if (label.isNotBlank() && label !in benefits) benefits += label
            }
        }
        val member = holder.optBoolean("isVip", false) ||
            holder.optInt("vipStatus", 0) > 0 ||
            level.isNotBlank()
        return VipStatus(
            isMember = member,
            level = level,
            expiresAt = expires,
            points = points,
            benefits = benefits.take(12)
        )
    }

    /**
     * SKU promotions from `activity/marketing/sku-promotion`.
     *
     * Prices stay display strings on purpose: the payload never states a
     * currency per row reliably, and computing a price would invent one.
     */
    suspend fun getPromotions(): List<Promotion> {
        val raw = safeExt { it.getSkuPromotions().string() } ?: return emptyList()
        val root = JsonDigger.parse(raw) ?: return emptyList()
        return JsonDigger.objectsWith(
            root,
            listOf("skuName", "skuTitle", "productName", "salePrice", "price", "actualPrice")
        ).mapNotNull { obj ->
            val title = firstNonBlank(
                obj.optString("skuName"),
                obj.optString("skuTitle"),
                obj.optString("productName"),
                obj.optString("name"),
                obj.optString("title")
            )
            if (title.isBlank()) return@mapNotNull null
            val price = priceText(obj.opt("salePrice"))
                .ifBlank { priceText(obj.opt("actualPrice")) }
                .ifBlank { priceText(obj.opt("price")) }
            Promotion(
                id = firstNonBlank(obj.optString("skuId"), obj.optString("id"), title),
                title = title,
                subtitle = firstNonBlank(obj.optString("desc"), obj.optString("subTitle"), obj.optString("description")),
                price = price,
                badge = firstNonBlank(obj.optString("tag"), obj.optString("badge"), obj.optString("label")),
                image = firstNonBlank(obj.optString("cover"), obj.optString("image"), obj.optString("picUrl")),
                endsAt = firstNonBlank(obj.optString("endTime"), obj.optString("expireTime"), obj.optString("validEnd"))
            )
        }.distinctBy { it.id }.take(40)
    }

    /**
     * Catalogue tabs declared by `subject-api/bottom-tab`.
     *
     * Used to label the Home tab strip from the server's own list instead of a
     * hardcoded array; an empty answer keeps the built-in strip.
     */
    suspend fun getAppTabs(): List<AppTab> {
        val raw = safeExt { it.getBottomTabs().string() } ?: return emptyList()
        val root = JsonDigger.parse(raw) ?: return emptyList()
        return JsonDigger.objectsWith(root, listOf("tabId", "cid", "tabName"))
            .mapNotNull { obj ->
                val id = obj.optInt("tabId", obj.optInt("cid", 0))
                val name = firstNonBlank(obj.optString("tabName"), obj.optString("name"), obj.optString("title"))
                if (id <= 0 || name.isBlank()) null
                else AppTab(id = id, name = name, type = firstNonBlank(obj.optString("tabType"), obj.optString("type")))
            }.distinctBy { it.id }.take(24)
    }

    private fun firstNonBlank(vararg values: String): String =
        values.firstOrNull { it.isNotBlank() }?.trim().orEmpty()

    private fun priceText(value: Any?): String = when (value) {
        null -> ""
        is Number -> value.toString()
        is String -> value
        is org.json.JSONObject -> {
            val amount = firstNonBlank(
                value.optString("amount"),
                value.optString("price"),
                value.optString("value")
            )
            val currency = firstNonBlank(value.optString("currencySymbol"), value.optString("currency"))
            if (amount.isBlank()) "" else {
                val symbol = when (currency.uppercase()) {
                    "INR", "RS", "₹" -> "₹"
                    "USD", "$" -> "$"
                    else -> ""
                }
                if (symbol.isBlank()) "$amount $currency".trim() else "$symbol$amount"
            }
        }
        else -> ""
    }

    suspend fun getSportNews(page: Int = 1): List<SportNewsItem> =
        safeExt { it.getSportNewsTrending(page, 20).data?.items } ?: emptyList()

    suspend fun getTvCountries(): List<TvCountry> =
        safeExt { it.getTvCountries().data?.items } ?: emptyList()

    suspend fun getTvChannels(countryCode: String, page: Int = 1, pageSize: Int = 30): List<TvChannel> =
        safeExt { it.getTvChannelsByCountry(countryCode, page, pageSize).data?.items } ?: emptyList()

    /**
     * Every channel a country publishes.
     *
     * The endpoint serves 10 items per page no matter what pageSize is asked for
     * (India: 289 channels, the US: 588), so a single request showed a fraction
     * of each country. The first response carries the real total, which lets the
     * remaining pages be fetched concurrently instead of in a long serial walk.
     */
    suspend fun getAllTvChannels(countryCode: String, maxPages: Int = 100): List<TvChannel> =
        withContext(Dispatchers.IO) {
            if (isAniFam) return@withContext emptyList()
            val first = try {
                retryWithBackoff { extApi?.getTvChannelsByCountry(countryCode, 1, 30) }?.data
            } catch (e: Exception) {
                null
            } ?: return@withContext emptyList()

            val all = LinkedHashMap<String, TvChannel>()
            first.items.forEach { ch -> if (ch.channelId.isNotEmpty()) all[ch.channelId] = ch }

            val pager = first.pager
            val totalPages = when {
                pager == null -> 1
                pager.totalCount > 0 && pager.perPage > 0 ->
                    ((pager.totalCount + pager.perPage - 1) / pager.perPage).coerceAtMost(maxPages)
                pager.hasMore -> 2
                else -> 1
            }

            if (totalPages > 1) {
                val rest = coroutineScope {
                    (2..totalPages).map { page ->
                        async {
                            try {
                                retryWithBackoff { extApi?.getTvChannelsByCountry(countryCode, page, 30) }?.data?.items
                            } catch (e: Exception) {
                                null
                            }.orEmpty()
                        }
                    }.awaitAll()
                }
                rest.flatten().forEach { ch -> if (ch.channelId.isNotEmpty()) all[ch.channelId] = ch }
            }
            all.values.toList()
        }

    suspend fun getTvChannelStream(channelId: String): String? = getTvChannelStreams(channelId).firstOrNull()

    /** Every mirror the catalogue lists for a channel, so a dead first entry can fall back. */
    suspend fun getTvChannelStreams(channelId: String): List<String> =
        safeExt {
            it.getTvChannel(channelId).data?.streams
                ?.mapNotNull { s -> s.url?.takeIf { url -> url.isNotBlank() } }
                ?.distinct()
        } ?: emptyList()

    /**
     * Public iptv-org playlist used when the catalogue's live-TV endpoints are
     * unavailable (guest sessions, region blocks, or AniFam mode).
     */
    /**
     * Programme guide for one channel.
     *
     * The channel route is untyped beyond its streams, so any schedule it
     * carries is discovered by key name: an object needs a title plus a start
     * time, and both times must parse before the entry is kept. A channel with
     * no schedule returns an empty list rather than an invented lineup.
     */
    suspend fun getChannelGuide(channelId: String): List<GuideEntry> {
        if (channelId.isBlank()) return emptyList()
        val raw = safeExt { it.getTvChannelRaw(channelId).string() } ?: return emptyList()
        val root = JsonDigger.parse(raw) ?: return emptyList()
        val entries = JsonDigger.objectsWith(
            root,
            listOf("programName", "programTitle", "programmeName", "startTime", "beginTime", "startTimestamp")
        ).mapNotNull { obj ->
            val title = firstNonBlank(
                obj.optString("programName"),
                obj.optString("programTitle"),
                obj.optString("programmeName"),
                obj.optString("name"),
                obj.optString("title")
            )
            if (title.isBlank()) return@mapNotNull null
            val start = timeMs(obj.opt("startTime"))
                .takeIf { it > 0L }
                ?: timeMs(obj.opt("beginTime")).takeIf { it > 0L }
                ?: timeMs(obj.opt("startTimestamp")).takeIf { it > 0L }
                ?: return@mapNotNull null
            val end = timeMs(obj.opt("endTime"))
                .takeIf { it > 0L }
                ?: timeMs(obj.opt("stopTime")).takeIf { it > 0L }
                ?: timeMs(obj.opt("endTimestamp")).takeIf { it > 0L }
                ?: 0L
            GuideEntry(
                title = title,
                startMs = start,
                endMs = if (end > start) end else start + 30 * 60_000L
            )
        }.distinctBy { it.startMs to it.title }.sortedBy { it.startMs }

        if (entries.isEmpty()) return emptyList()
        // A schedule that is entirely in the past is a stale cache, not a guide.
        val now = System.currentTimeMillis()
        return if (entries.last().endMs < now - 6 * 60 * 60_000L) emptyList() else entries.take(40)
    }

    /**
     * Accepts epoch seconds, epoch millis, or a date string, because the
     * endpoint's time fields change shape between regions.
     */
    private fun timeMs(value: Any?): Long = when (value) {
        null -> 0L
        is Number -> {
            val raw = value.toLong()
            if (raw <= 0L) 0L else if (raw < 100_000_000_000L) raw * 1000L else raw
        }
        is String -> {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) 0L
            else trimmed.toLongOrNull()?.let { timeMs(it) }
                ?: run {
                    val patterns = listOf(
                        "yyyy-MM-dd HH:mm:ss",
                        "yyyy-MM-dd'T'HH:mm:ss",
                        "yyyy/MM/dd HH:mm:ss",
                        "HH:mm"
                    )
                    var parsed = 0L
                    for (pattern in patterns) {
                        try {
                            val format = java.text.SimpleDateFormat(pattern, java.util.Locale.US).apply {
                                isLenient = false
                            }
                            val date = format.parse(trimmed) ?: continue
                            parsed = date.time
                            break
                        } catch (_: Exception) {
                        }
                    }
                    parsed
                }
        }
        else -> 0L
    }

    /** True when the last play-info attempt failed, for the diagnostics screen. */
    @Volatile
    var lastPlayError: String = ""
        private set

    suspend fun getFallbackTvChannels(countryCode: String = "in"): List<TvChannel> =
        withContext(Dispatchers.IO) {
            val url = "https://iptv-org.github.io/iptv/countries/${countryCode.lowercase()}.m3u"
            val body = try {
                val request = okhttp3.Request.Builder()
                    .url(url)
                    .header("User-Agent", "Flixvora-Android")
                    .build()
                okhttp3.OkHttpClient.Builder()
                    .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                    .readTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
                    .build()
                    .newCall(request)
                    .execute()
                    .use { if (it.isSuccessful) it.body?.string() else null }
            } catch (_: Exception) {
                null
            } ?: return@withContext emptyList()

            val channels = mutableListOf<TvChannel>()
            var pendingTitle: String? = null
            var pendingGroup: String? = null
            for (line in body.lineSequence()) {
                val trimmed = line.trim()
                when {
                    trimmed.startsWith("#EXTINF") -> {
                        pendingTitle = trimmed.substringAfterLast(',', "").trim().ifBlank { null }
                        pendingGroup = Regex("group-title=\"([^\"]*)\"")
                            .find(trimmed)?.groupValues?.get(1)?.ifBlank { null }
                    }
                    trimmed.isNotEmpty() && !trimmed.startsWith("#") && pendingTitle != null -> {
                        val channelId = "iptv_${trimmed.hashCode().toUInt().toString(16)}"
                        channels.add(
                            TvChannel(
                                channelId = channelId,
                                title = pendingTitle.orEmpty(),
                                countryCode = countryCode.uppercase(),
                                countryName = pendingGroup ?: "Live",
                                streams = listOf(TvStream(streamId = channelId, url = trimmed, urlType = "hls"))
                            )
                        )
                        pendingTitle = null
                        pendingGroup = null
                    }
                }
            }
            channels.distinctBy { it.channelId }
        }

    suspend fun getComments(topicId: String, page: Int = 1): List<CommentItem> =
        safeExt { it.getComments(topicId, 1, page, 20).data?.all } ?: emptyList()

    suspend fun postComment(topicId: String, content: String): Boolean =
        safeExt {
            it.postComment(
                mapOf("topicId" to topicId, "topicType" to 1, "content" to content)
            ).code == 0
        } ?: false

    suspend fun likeSubject(subjectId: String): Boolean =
        safeExt {
            it.likeSubject(
                mapOf("subjectId" to subjectId, "subjectType" to 1, "action" to 1)
            ).code == 0
        } ?: false

    suspend fun addToWatchlist(subjectId: String, subjectType: Int = 1, action: Int = 1): Boolean =
        safeExt { it.wantToSee(WantToSeeRequest(subjectId, action, subjectType)).code == 0 } ?: false

    suspend fun getUnreadCounts(): UnreadCounts? =
        safeExt { it.getUnreadCounts().data }

    suspend fun getInbox(page: Int = 1): List<MessageItem> =
        safeExt { it.getNotifications(page, 30).data?.all } ?: emptyList()

    suspend fun getSportMatchesUpcoming(page: Int = 1): List<SportMatch> =
        safeExt { it.getSportMatchRangeList(page, 20).data?.list } ?: emptyList()

    /**
     * A match exposes a `playPath` rather than a ready media URL. Direct http(s)
     * values are used as-is; anything else is treated as a path the local proxy
     * can sign, and the first playable manifest in the answer wins.
     */
    suspend fun resolveSportStream(playPath: String): String? = resolveSportStreams(playPath).firstOrNull()

    /**
     * Every playable candidate for a match page, most likely first.
     *
     * The page is HTML/JSON with no schema, so all absolute media URLs are collected instead of
     * the first one: mirrors are common, and a single dead CDN entry used to look like "no stream".
     */
    suspend fun resolveSportStreams(playPath: String): List<String> = withContext(Dispatchers.IO) {
        val path = playPath.trim()
        if (path.isEmpty()) return@withContext emptyList()
        if (path.startsWith("http://", true) || path.startsWith("https://", true)) {
            return@withContext listOf(path)
        }
        val relative = path.removePrefix("/").removePrefix("api-proxy/")
        val url = "http://127.0.0.1:3000/api-proxy/$relative"
        val body = runCatching {
            val request = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                .header("Referer", "https://www.moviebox.ph/")
                .header("Origin", "https://www.moviebox.ph")
                .build()
            okhttp3.OkHttpClient.Builder()
                .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(25, java.util.concurrent.TimeUnit.SECONDS)
                .build()
                .newCall(request)
                .execute()
                .use { if (it.isSuccessful) it.body?.string() else null }
        }.getOrNull()
        if (body.isNullOrBlank()) {
            lastPlayError = "sport page unreachable"
            return@withContext emptyList()
        }
        val urls = SportStreamCandidates.candidates(body)
        if (urls.isEmpty()) {
            lastPlayError = "sport page carried no media URL"
            return@withContext emptyList()
        }
        urls
    }

    fun clearCaches() {
        detailCache.clear()
        aniFamDetailCache.clear()
        aniFamEpisodeMap.clear()
        aniFamEpisodeItemMap.clear()
        memoryTrendingCache.clear()
        memoryCategoryCache.clear()
        memorySectionsCache.clear()
    }

    /**
     * Drops feed caches only. Used when the adult-content preference changes:
     * cached feeds written under the old setting would otherwise keep serving
     * adult rows after the toggle is switched off (or hide them after it is on)
     * until the on-disk TTL expires.
     */
    fun clearFeedCaches() {
        memoryTrendingCache.clear()
        memoryCategoryCache.clear()
        memorySectionsCache.clear()
        memoryAnimeRails.clear()
        val dir = prefs?.context?.cacheDir ?: return
        dir.listFiles()
            ?.filter { it.name.startsWith("feed_sec_") || it.name.startsWith("feed_mov_") }
            ?.forEach { it.delete() }
    }
}
