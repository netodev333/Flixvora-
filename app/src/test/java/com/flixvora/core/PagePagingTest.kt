package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

class PagePagingTest {

    private data class Row(val id: String)

    @Test
    fun `repeated ids are not added twice`() {
        val merged = PagePaging.merge(
            listOf(Row("a"), Row("b")),
            listOf(Row("b"), Row("c"), Row("c")),
        ) { it.id }
        assertEquals(listOf("a", "b", "c"), merged.items.map { it.id })
        assertEquals(1, merged.added)
    }

    @Test
    fun `a page that adds nothing reports zero`() {
        val merged = PagePaging.merge(listOf(Row("a")), listOf(Row("a"))) { it.id }
        assertEquals(1, merged.items.size)
        assertEquals(0, merged.added)
    }

    @Test
    fun `empty previous keeps page order`() {
        val merged = PagePaging.merge(emptyList(), listOf(Row("x"), Row("y"))) { it.id }
        assertEquals(listOf("x", "y"), merged.items.map { it.id })
        assertEquals(2, merged.added)
    }
}
