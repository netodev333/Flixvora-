package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchIntentTest {

    @Test
    fun `sports words map to the sports genre`() {
        listOf("cricket", "football", "soccer", "sports", "match").forEach { word ->
            assertEquals(word, "sports", SearchIntent.of(word)?.genreSlug)
        }
    }

    @Test
    fun `topic words map to their genre`() {
        assertEquals("music", SearchIntent.of("songs")?.genreSlug)
        assertEquals("educational", SearchIntent.of("education")?.genreSlug)
        assertEquals("school", SearchIntent.of("college")?.genreSlug)
        assertEquals("gourmet", SearchIntent.of("food")?.genreSlug)
    }

    @Test
    fun `type words map to a catalogue type`() {
        assertEquals("Movie", SearchIntent.of("movies")?.type)
        assertEquals("TV", SearchIntent.of("web series")?.type)
    }

    @Test
    fun `titles are not treated as an intent`() {
        assertNull(SearchIntent.of("naruto"))
        assertNull(SearchIntent.of("breaking bad"))
    }
}
