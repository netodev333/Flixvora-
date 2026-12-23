package com.flixvora.core

import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.model.MovieSubject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryFilterTest {

    private fun title(id: String, category: MediaCategory, genres: List<String> = emptyList()) = MediaTitle(
        id = id,
        tmdbId = 0,
        title = "Title $id",
        editorialTagline = "",
        category = category,
        year = 2024,
        duration = "2h",
        rating = "8.0",
        ageRating = "U/A 13+",
        quality = "HD",
        genres = genres,
        ottProvider = "MovieBox",
        synopsis = "",
        posterUrl = "",
        backdropUrl = ""
    )

    private val mixed = listOf(
        title("m1", MediaCategory.MOVIE),
        title("s1", MediaCategory.SERIES),
        title("a1", MediaCategory.ANIME),
    )

    @Test
    fun `each chip keeps only its own kind`() {
        assertEquals(listOf("m1"), CategoryFilter.apply(mixed, "Movies").map { it.id })
        assertEquals(listOf("s1"), CategoryFilter.apply(mixed, "Web Series").map { it.id })
        assertEquals(listOf("a1"), CategoryFilter.apply(mixed, "Anime").map { it.id })
    }

    @Test
    fun `trending keeps everything`() {
        assertEquals(mixed, CategoryFilter.apply(mixed, "Trending"))
        assertTrue(CategoryFilter.matches(title("x", MediaCategory.SERIES), "Trending"))
    }

    @Test
    fun `matches is false for a foreign kind`() {
        assertFalse(CategoryFilter.matches(title("s1", MediaCategory.SERIES), "Movies"))
        assertTrue(CategoryFilter.matches(title("m1", MediaCategory.MOVIE), "Movies"))
    }

    @Test
    fun `anime tab labels unlabelled payload as anime`() {
        val payload = MovieSubject(
            id = "9001",
            name = "Some Anime",
            poster = "",
            isTvShow = true,
            genres = emptyList(),
        )
        val hinted = com.flixvora.data.DataBridge.movieSubjectToMediaTitle(
            payload,
            CategoryFilter.categoryOf("Anime")
        )
        assertEquals(MediaCategory.ANIME, hinted.category)

        val unhinted = com.flixvora.data.DataBridge.movieSubjectToMediaTitle(payload)
        assertEquals(MediaCategory.SERIES, unhinted.category)
    }

    @Test
    fun `an anime genre wins over a movie hint`() {
        val payload = MovieSubject(
            id = "9002",
            name = "Anime Movie",
            poster = "",
            isTvShow = false,
            genres = listOf("Anime", "Action"),
        )
        val mapped = com.flixvora.data.DataBridge.movieSubjectToMediaTitle(
            payload,
            CategoryFilter.categoryOf("Movies")
        )
        assertEquals(MediaCategory.ANIME, mapped.category)
        assertTrue(CategoryFilter.apply(listOf(mapped), "Movies").isEmpty())
    }

    @Test
    fun `anifam fallback answers the chip that asked`() {
        val payload = MovieSubject(
            id = "anifam_42",
            name = "Anime Movie",
            poster = "",
            isTvShow = false,
            genres = listOf("Anime", "Action"),
        )
        assertEquals(
            MediaCategory.MOVIE,
            com.flixvora.data.DataBridge.movieSubjectToMediaTitle(
                payload, CategoryFilter.categoryOf("Movies")
            ).category
        )
        assertEquals(
            MediaCategory.SERIES,
            com.flixvora.data.DataBridge.movieSubjectToMediaTitle(
                payload, CategoryFilter.categoryOf("Web Series")
            ).category
        )
        assertEquals(
            MediaCategory.ANIME,
            com.flixvora.data.DataBridge.movieSubjectToMediaTitle(payload).category
        )
    }
}
