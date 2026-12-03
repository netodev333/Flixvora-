package com.flixvora.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The live TV screen used to do `liveList.first()` while remembering a selection
 * id. During a country switch the list is briefly empty, and that recomposition
 * threw `NoSuchElementException`. These cover the replacement rule:
 * selection falls back to the first row, and an empty list yields no channel.
 */
class LiveTvSelectionTest {

    private data class Channel(val id: String)

    /** Mirrors LiveTvScreen: resolve the remembered id, else fall back to the head. */
    private fun resolve(channels: List<Channel>, selectedId: String): Channel? =
        channels.firstOrNull { it.id == selectedId } ?: channels.firstOrNull()

    @Test
    fun `empty list resolves to null instead of throwing`() {
        assertNull(resolve(emptyList(), "any"))
        assertNull(resolve(emptyList(), ""))
    }

    @Test
    fun `remembers the requested channel`() {
        val channels = listOf(Channel("a"), Channel("b"), Channel("c"))
        assertEquals("b", resolve(channels, "b")?.id)
    }

    @Test
    fun `falls back to the first channel when the selection disappears`() {
        // A refresh dropped the tuned channel: the screen must not blank out or throw.
        val channels = listOf(Channel("a"), Channel("c"))
        assertEquals("a", resolve(channels, "b")?.id)
    }

    @Test
    fun `blank selection id falls back to the first channel`() {
        assertEquals("a", resolve(listOf(Channel("a"), Channel("b")), "")?.id)
    }
}
