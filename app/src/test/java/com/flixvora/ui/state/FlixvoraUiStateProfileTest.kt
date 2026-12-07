package com.flixvora.ui.state

import com.flixvora.data.CatalogRail
import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.ProfileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lists are filtered when they are read, so switching profile hides titles that
 * were fetched under the previous profile without a reload.
 */
class FlixvoraUiStateProfileTest {

    private fun title(id: String, restricted: Boolean, rating: String = "U/A 13+") = MediaTitle(
        id = id,
        tmdbId = 0,
        title = "Title $id",
        editorialTagline = "",
        category = MediaCategory.MOVIE,
        year = 2024,
        duration = "2h",
        rating = "8.0",
        ageRating = rating,
        quality = "HD",
        genres = emptyList(),
        ottProvider = "MovieBox",
        synopsis = "",
        posterUrl = "",
        backdropUrl = "",
        isRestricted = restricted
    )

    private fun download(id: String) = DownloadTask(
        id = "dl_$id",
        titleId = id,
        title = "Title $id",
        subtitle = "",
        posterUrl = "",
        sizeMb = 100,
        progress = 10,
        quality = "1080p",
        status = DownloadStatus.DOWNLOADING,
        chunks = emptyList()
    )

    private fun state(profile: ProfileType, restrictedIds: Set<String> = emptySet()) =
        FlixvoraUiState(
            activeProfile = profile,
            restrictedTitleIds = restrictedIds,
            rails = listOf(
                CatalogRail("mixed", "Mixed", listOf(title("kids-1", false), title("adult-1", true))),
                CatalogRail("adults", "Adults", listOf(title("adult-2", true))),
            ),
            rankItems = listOf(title("kids-2", false), title("adult-3", true)),
            browseItems = listOf(title("adult-4", true), title("kids-3", false)),
            categoryItems = listOf(title("adult-5", true)),
            searchResults = listOf(title("adult-6", true), title("kids-4", false)),
            detailRecommendations = listOf(title("adult-7", true)),
            watchlistItems = listOf(title("kids-5", false), title("adult-8", true)),
            // Downloads carry only ids, so they are filtered by the remembered set.
            downloads = listOf(download("kids-6"), download("adult-9")),
            liveCatalog = listOf(title("kids-8", false), title("adult-12", true))
        )

    @Test
    fun `safe mode hides restricted titles on every surface`() {
        val s = state(ProfileType.SAFE, restrictedIds = setOf("adult-9", "adult-10"))
        assertEquals(listOf("kids-1"), s.safeRails.flatMap { it.items }.map { it.id })
        assertEquals(1, s.safeRails.size)
        assertEquals(listOf("kids-2"), s.safeRankItems.map { it.id })
        assertEquals(listOf("kids-3"), s.safeBrowseItems.map { it.id })
        assertTrue(s.safeCategoryItems.isEmpty())
        assertEquals(listOf("kids-4"), s.safeSearchResults.map { it.id })
        assertTrue(s.safeDetailRecommendations.isEmpty())
        assertEquals(listOf("kids-5"), s.safeWatchlistItems.map { it.id })
        assertEquals(listOf("kids-6"), s.safeDownloads.map { it.titleId })
        assertEquals(listOf("kids-8"), s.safeCatalog.map { it.id })
    }

    @Test
    fun `adult profile sees everything`() {
        val s = state(ProfileType.ADULT)
        assertEquals(2, s.safeCatalog.size)
        assertEquals(2, s.safeRails.size)
        assertEquals(3, s.safeRails.flatMap { it.items }.size)
        assertEquals(2, s.safeRankItems.size)
        assertEquals(2, s.safeBrowseItems.size)
        assertEquals(1, s.safeCategoryItems.size)
        assertEquals(2, s.safeSearchResults.size)
        assertEquals(1, s.safeDetailRecommendations.size)
        assertEquals(2, s.safeWatchlistItems.size)
        assertEquals(2, s.safeDownloads.size)
    }

    @Test
    fun `a remembered id is hidden even when the feed no longer flags it`() {
        val s = FlixvoraUiState(
            activeProfile = ProfileType.SAFE,
            restrictedTitleIds = setOf("adult-x"),
            liveCatalog = listOf(title("adult-x", false), title("kids-x", false))
        )
        assertEquals(listOf("kids-x"), s.safeCatalog.map { it.id })
    }

    @Test
    fun `safe mode search results and deck exclude adult titles`() {
        val s = state(ProfileType.SAFE, restrictedIds = setOf("adult-9"))
        // Search and the shuffled deck are built from these lists, so one filter covers both.
        assertEquals(listOf("kids-4"), s.safeSearchResults.map { it.id })
        assertEquals(listOf("kids-1"), s.safeRails.flatMap { it.items }.map { it.id })
        assertEquals(listOf("kids-8"), s.safeCatalog.map { it.id })
    }

    @Test
    fun `adult mode search results and deck include adult titles`() {
        val s = state(ProfileType.ADULT, restrictedIds = setOf("adult-9"))
        assertEquals(2, s.safeSearchResults.size)
        assertEquals(3, s.safeRails.flatMap { it.items }.size)
        assertEquals(2, s.safeCatalog.size)
    }
}
