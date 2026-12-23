package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TextPluralTest {

    @Test
    fun `one is singular`() {
        assertEquals("1 title", TextPlural.count(1, "title"))
        assertEquals("1 episode", TextPlural.count(1, "episode"))
    }

    @Test
    fun `zero and many are plural`() {
        assertEquals("0 titles", TextPlural.count(0, "title"))
        assertEquals("12 titles", TextPlural.count(12, "title"))
    }

    @Test
    fun `irregular plural can be supplied`() {
        assertEquals("1 entry", TextPlural.count(1, "entry", "entries"))
        assertEquals("3 entries", TextPlural.count(3, "entry", "entries"))
    }

    @Test
    fun `long counts behave like int counts`() {
        assertEquals("1 title", TextPlural.count(1L, "title"))
        assertEquals("5000 titles", TextPlural.count(5000L, "title"))
    }
}
