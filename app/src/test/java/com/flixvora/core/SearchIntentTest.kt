package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SearchIntentTest {

    @Test
    fun `topic words map to their genre`() {
        assertEquals("gourmet", SearchIntent.of("food")?.genreSlug)
        assertEquals("mecha", SearchIntent.of("robots")?.genreSlug)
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
