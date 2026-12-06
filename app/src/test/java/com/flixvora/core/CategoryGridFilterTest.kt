package com.flixvora.core

import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryGridFilterTest {

    private fun title(id: String, genres: List<String> = emptyList()) = MediaTitle(
        id = id,
        tmdbId = 0,
        title = "Title $id",
        editorialTagline = "",
        category = MediaCategory.MOVIE,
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

    private val grid = listOf(
        title("m1", listOf("Action", "Thriller")),
        title("m2", listOf("Action")),
        title("m3", listOf("Horror")),
        title("m4", listOf("Thriller", "Comedy")),
        title("m5", emptyList()),
    )

    @Test
    fun `options lead with All and follow how often a genre appears`() {
        assertEquals(listOf("All", "Action", "Thriller", "Horror"), CategoryGridFilter.options(grid))
    }

    @Test
    fun `options never offer more than three genres`() {
        val many = listOf("A", "B", "C", "D", "E").mapIndexed { i, genre -> title("g$i", listOf(genre)) }
        assertEquals(4, CategoryGridFilter.options(many).size)
    }

    @Test
    fun `a grid without genres offers All alone`() {
        assertEquals(listOf(CategoryGridFilter.ALL), CategoryGridFilter.options(listOf(title("x"), title("y"))))
        assertEquals(listOf(CategoryGridFilter.ALL), CategoryGridFilter.options(emptyList()))
    }

    @Test
    fun `All keeps every title`() {
        assertEquals(grid.map { it.id }, CategoryGridFilter.apply(grid, CategoryGridFilter.ALL).map { it.id })
        assertEquals(grid.map { it.id }, CategoryGridFilter.apply(grid, "").map { it.id })
    }

    @Test
    fun `a genre keeps only the titles that carry it`() {
        assertEquals(listOf("m1", "m2"), CategoryGridFilter.apply(grid, "Action").map { it.id })
        assertEquals(listOf("m1", "m4"), CategoryGridFilter.apply(grid, "Thriller").map { it.id })
        assertTrue(CategoryGridFilter.apply(grid, "Documentary").isEmpty())
    }

    @Test
    fun `genre match ignores case`() {
        assertEquals(listOf("m3"), CategoryGridFilter.apply(grid, "horror").map { it.id })
    }
}
