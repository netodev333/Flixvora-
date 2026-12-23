package com.flixvora.core

import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchPagingTest {

    private fun title(id: String) = MediaTitle(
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
        genres = emptyList(),
        ottProvider = "MovieBox",
        synopsis = "",
        posterUrl = "",
        backdropUrl = ""
    )

    @Test
    fun `whitespace is not a query change`() {
        assertFalse(SearchPaging.isStale("dune", "dune "))
        assertFalse(SearchPaging.isStale(" dune ", "dune"))
        assertTrue(SearchPaging.isStale("dune 2", "dune"))
    }

    @Test
    fun `a page that adds nothing ends the list`() {
        val current = listOf(title("a"), title("b"))
        val (merged, hasMore) = SearchPaging.merge(current, listOf(title("a"), title("b")))
        assertEquals(2, merged.size)
        assertFalse(hasMore)
    }

    @Test
    fun `an empty page ends the list`() {
        val current = listOf(title("a"))
        val (merged, hasMore) = SearchPaging.merge(current, emptyList())
        assertEquals(current, merged)
        assertFalse(hasMore)
    }

    @Test
    fun `a page with new titles keeps paging alive`() {
        val (merged, hasMore) = SearchPaging.merge(listOf(title("a")), listOf(title("b"), title("c")))
        assertEquals(listOf("a", "b", "c"), merged.map { it.id })
        assertTrue(hasMore)
    }
}
