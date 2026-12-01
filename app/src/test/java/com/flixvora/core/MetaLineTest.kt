package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The hero printed "- · ONA" and poster cards printed "0 · -" because the catalogue
 * uses "-" and "0" as placeholders. A placeholder is not a value.
 */
class MetaLineTest {

    @Test
    fun `dash rating never reaches the meta line`() {
        assertEquals("2024", MetaLine.join(MetaLine.year(2024), "-"))
        assertEquals("ONA", MetaLine.join(MetaLine.year(0), "-", "ONA"))
    }

    @Test
    fun `year zero is dropped`() {
        assertEquals("8.4", MetaLine.join(MetaLine.year(0), "8.4"))
        assertEquals(null, MetaLine.year(0))
        assertEquals("2024", MetaLine.year(2024))
    }

    @Test
    fun `rating placeholder is filtered`() {
        assertEquals(null, MetaLine.rating("-"))
        assertEquals(null, MetaLine.rating("0"))
        assertEquals(null, MetaLine.rating("  "))
        assertEquals(null, MetaLine.rating(null))
        assertEquals("7.8", MetaLine.rating("7.8"))
    }

    @Test
    fun `separator never leads or trails`() {
        assertEquals("", MetaLine.join(null, "", "  "))
        assertEquals("HD", MetaLine.join("-", "HD", null))
        assertEquals("Season 1 · HD", MetaLine.join("Season 1", "HD"))
    }

    @Test
    fun `no empty segments between values`() {
        assertEquals("2024 · 8.4", MetaLine.join(MetaLine.year(2024), MetaLine.rating("8.4"), "", null))
    }
}
