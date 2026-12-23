package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ContinueWatchingOrderTest {

    private data class Row(val id: String, val percent: Int?)

    private fun order(items: List<Row>, recency: List<String>) =
        ContinueWatchingOrder.byRecency(items, recency, { it.id }, { it.percent }).map { it.id }

    @Test
    fun `recency wins over percent`() {
        val items = listOf(Row("old", 90), Row("new", 5))
        assertEquals(listOf("new", "old"), order(items, listOf("new", "old")))
    }

    @Test
    fun `unknown ids come last, ordered by percent`() {
        val items = listOf(Row("a", 10), Row("x", 40), Row("y", 70))
        assertEquals(listOf("a", "y", "x"), order(items, listOf("a")))
    }

    @Test
    fun `missing progress sorts as zero instead of crashing`() {
        val items = listOf(Row("a", null), Row("b", 20))
        // Known in history: recency decides, the null progress never matters.
        assertEquals(listOf("a", "b"), order(items, listOf("a", "b")))
        // Unknown: percent decides, null counts as zero so it lands last.
        assertEquals(listOf("b", "a"), order(items, emptyList()))
    }

    @Test
    fun `single item and empty list are returned as is`() {
        assertEquals(emptyList<String>(), order(emptyList(), listOf("a")))
        assertEquals(listOf("a"), order(listOf(Row("a", 3)), emptyList()))
    }

    @Test
    fun `duplicate recency ids keep the first position`() {
        val items = listOf(Row("a", 1), Row("b", 2))
        assertEquals(listOf("b", "a"), order(items, listOf("b", "a", "b")))
    }
}
