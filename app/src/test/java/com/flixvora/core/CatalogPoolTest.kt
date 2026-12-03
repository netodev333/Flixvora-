package com.flixvora.core

import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogPoolTest {

    private fun title(id: String, name: String = "Title $id") = MediaTitle(
        id = id,
        tmdbId = 0,
        title = name,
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
    fun `append keeps existing order`() {
        val merged = CatalogPool.merge(listOf(title("a"), title("b")), listOf(title("c")))
        assertEquals(listOf("a", "b", "c"), merged.map { it.id })
    }

    @Test
    fun `a repeated id keeps the newest copy`() {
        val merged = CatalogPool.merge(listOf(title("a", "old")), listOf(title("a", "new")))
        assertEquals(1, merged.size)
        assertEquals("new", merged.single().title)
    }

    @Test
    fun `empty page leaves the pool untouched`() {
        val current = listOf(title("a"))
        assertEquals(current, CatalogPool.merge(current, emptyList()))
    }

    @Test
    fun `cap keeps the most recent entries`() {
        val current = (1..5).map { title("t$it") }
        val merged = CatalogPool.merge(current, listOf(title("t6"), title("t7")), limit = 4)
        assertEquals(listOf("t4", "t5", "t6", "t7"), merged.map { it.id })
        assertTrue(merged.size <= 4)
    }

    @Test
    fun `default cap bounds a long session`() {
        var pool = emptyList<MediaTitle>()
        repeat(40) { page -> pool = CatalogPool.merge(pool, (1..30).map { title("p$page-$it") }) }
        assertTrue(pool.size <= CatalogPool.DEFAULT_LIMIT)
        assertEquals("p39-30", pool.last().id)
    }
}
