package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GenreMatcherTest {

    @Test
    fun `genre words are recognised however they are typed`() {
        assertEquals("Action", GenreMatcher.genreOf("action"))
        assertEquals("Action", GenreMatcher.genreOf("  ACTION "))
        assertEquals("Sci-Fi", GenreMatcher.genreOf("sci fi"))
        assertEquals("Sci-Fi", GenreMatcher.genreOf("science-fiction"))
        assertEquals("Sports", GenreMatcher.genreOf("sport"))
        assertEquals("Romance", GenreMatcher.genreOf("rom com"))
    }

    @Test
    fun `titles and years are not genres`() {
        assertNull(GenreMatcher.genreOf("transformers"))
        assertNull(GenreMatcher.genreOf("2019"))
        assertNull(GenreMatcher.genreOf("ma"))
        // "act" names both Action and Action & Adventure, so it must not pick one.
        assertNull(GenreMatcher.genreOf("act"))
        assertFalse(GenreMatcher.isGenreQuery("bleach"))
    }

    @Test
    fun `ambiguous short prefixes are rejected but long unique ones are not`() {
        assertEquals("Animation", GenreMatcher.genreOf("animat"))
        assertEquals("Romance", GenreMatcher.genreOf("roman"))
    }

    @Test
    fun `matching a title requires the queried genre itself`() {
        assertTrue(GenreMatcher.matches(listOf("Action", "Adventure"), "action"))
        assertTrue(GenreMatcher.matches(listOf("Action & Adventure"), "action"))
        assertTrue(GenreMatcher.matches(listOf("sci-fi"), "science fiction"))
        assertFalse(GenreMatcher.matches(listOf("Comedy"), "action"))
        // A title query must never match through the genre path.
        assertFalse(GenreMatcher.matches(listOf("Action"), "transformers"))
    }
}
