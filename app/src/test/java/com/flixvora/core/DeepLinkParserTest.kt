package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * flixvora://shorts used to ask the catalogue for a title called "shorts" because the
 * last path segment was treated as a title id for every link.
 */
class DeepLinkParserTest {

    private fun query(vararg pairs: Pair<String, String>): (String) -> String? {
        val map = pairs.toMap()
        return { key -> map[key] }
    }

    @Test
    fun `quick action links carry no title id`() {
        assertNull(DeepLinkParser.titleId("shorts", emptyList(), query()))
        assertNull(DeepLinkParser.titleId("sports", emptyList(), query()))
        assertNull(DeepLinkParser.titleId("browse", emptyList(), query("tab" to "4", "label" to "Music")))
        assertNull(DeepLinkParser.titleId("live", emptyList(), query()))
    }

    @Test
    fun `query parameters win`() {
        assertEquals("900003", DeepLinkParser.titleId("flixvora.app", emptyList(), query("title" to "900003")))
        assertEquals("42", DeepLinkParser.titleId("detail", listOf("title", "7"), query("id" to "42")))
        assertEquals("9", DeepLinkParser.titleId(null, emptyList(), query("subjectId" to "9")))
    }

    @Test
    fun `detail links take the last segment`() {
        assertEquals("900003", DeepLinkParser.titleId("detail", listOf("title", "900003"), query()))
        assertEquals("900003", DeepLinkParser.titleId("detail", listOf("900003"), query()))
        assertEquals("900003", DeepLinkParser.titleId("flixvora.app", listOf("detail", "title", "900003"), query()))
        assertEquals("900003", DeepLinkParser.titleId("flixvora.app", listOf("title", "900003"), query()))
    }

    @Test
    fun `blank query values fall through to the path`() {
        assertEquals("900003", DeepLinkParser.titleId("detail", listOf("900003"), query("title" to " ")))
    }

    @Test
    fun `routes match the widget contract`() {
        assertEquals("downloads", DeepLinkParser.route("flixvora", "downloads", query()))
        assertEquals("browse:1:Movies", DeepLinkParser.route("flixvora", "browse", query()))
        assertEquals("browse:8:Anime", DeepLinkParser.route("FLIXVORA", "browse", query("tab" to "8", "label" to "Anime")))
        assertNull(DeepLinkParser.route("flixvora", "detail", query()))
        assertNull(DeepLinkParser.route("moviebox", "downloads", query()))
        assertNull(DeepLinkParser.route(null, null, query()))
    }
}
