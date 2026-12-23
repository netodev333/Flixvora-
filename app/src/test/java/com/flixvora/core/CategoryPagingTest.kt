package com.flixvora.core

import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryPagingTest {

    private fun title(id: String) = MediaTitle(
        id = id,
        tmdbId = 0,
        title = "Title $id",
        editorialTagline = "",
        year = 2024,
        duration = "2h",
        rating = "8.0",
        ageRating = "U/A 13+",
        quality = "1080p",
        genres = listOf("Action"),
        ottProvider = "MovieBox",
        synopsis = "",
        posterUrl = "",
        backdropUrl = "",
        category = MediaCategory.MOVIE,
    )

    @Test
    fun `a page with new ids is appended and reported as progress`() {
        val merged = CategoryPaging.merge(
            previous = listOf(title("1"), title("2")),
            page = listOf(title("3"), title("4")),
        )

        assertEquals(listOf("1", "2", "3", "4"), merged.items.map { it.id })
        assertEquals(2, merged.added)
    }

    @Test
    fun `overlapping pages keep one copy of each id`() {
        val merged = CategoryPaging.merge(
            previous = listOf(title("1"), title("2")),
            page = listOf(title("2"), title("3")),
        )

        assertEquals(listOf("1", "2", "3"), merged.items.map { it.id })
        assertEquals(1, merged.added)
    }

    @Test
    fun `a page of only known ids reports no progress so the grid stops asking`() {
        val merged = CategoryPaging.merge(
            previous = listOf(title("1"), title("2")),
            page = listOf(title("1"), title("2")),
        )

        assertEquals(2, merged.items.size)
        assertEquals(0, merged.added)
        assertTrue(merged.added == 0)
    }
}
