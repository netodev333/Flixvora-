package com.flixvora.core

import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryFallbackTest {

    private fun title(
        id: String,
        category: MediaCategory,
        genres: List<String> = emptyList(),
        name: String = "Title $id",
    ) = MediaTitle(
        id = id,
        tmdbId = 0,
        title = name,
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

    private val catalogue = listOf(
        title("m1", MediaCategory.MOVIE, listOf("Action")),
        title("m2", MediaCategory.MOVIE, listOf("Drama")),
        title("s1", MediaCategory.SERIES, listOf("Drama", "Korean")),
        title("a1", MediaCategory.ANIME, listOf("Animation")),
    )

    @Test
    fun `movies and series split by category`() {
        assertEquals(listOf("m1", "m2"), CategoryFallback.pick(catalogue, "Movies").map { it.id })
        assertEquals(listOf("s1"), CategoryFallback.pick(catalogue, "TV Shows").map { it.id })
        assertEquals(listOf("a1"), CategoryFallback.pick(catalogue, "Anime").map { it.id })
    }

    @Test
    fun `asian keeps anime and asian-genre titles only`() {
        assertEquals(listOf("s1", "a1"), CategoryFallback.pick(catalogue, "Asian").map { it.id })
    }

    @Test
    fun `duplicates collapse and unknown chips stay empty`() {
        val doubled = catalogue + catalogue
        assertEquals(4, CategoryFallback.pick(doubled, "Movies").size + CategoryFallback.pick(doubled, "TV Shows").size + CategoryFallback.pick(doubled, "Anime").size)
        assertTrue(CategoryFallback.pick(catalogue, "Trending").isEmpty())
        assertTrue(CategoryFallback.pick(emptyList(), "Movies").isEmpty())
    }
}
