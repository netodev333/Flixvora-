package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LruResponseCacheTest {

    private var now = 1_000_000L

    private fun cache(maxEntries: Int = 3, maxBytes: Int = 10_000, ttlMs: Long = 1_000L) =
        LruResponseCache(maxEntries, maxBytes, ttlMs) { now }

    @Test
    fun `returns a stored body`() {
        val cache = cache()
        cache.put("a", "alpha")
        assertEquals("alpha", cache.get("a"))
    }

    @Test
    fun `expires entries after the ttl`() {
        val cache = cache()
        cache.put("a", "alpha")
        now += 999
        assertEquals("alpha", cache.get("a"))
        now += 2
        assertNull(cache.get("a"))
        assertEquals(0, cache.size())
    }

    @Test
    fun `evicts the least recently used entry when full`() {
        val cache = cache(maxEntries = 2)
        cache.put("a", "alpha")
        cache.put("b", "beta")
        cache.get("a")
        cache.put("c", "gamma")
        assertNull("b was the least recently used", cache.get("b"))
        assertEquals("alpha", cache.get("a"))
        assertEquals("gamma", cache.get("c"))
        assertEquals(2, cache.size())
    }

    @Test
    fun `stays under the byte budget`() {
        val cache = cache(maxEntries = 100, maxBytes = 100)
        repeat(10) { cache.put("k$it", "x".repeat(30)) }
        assertTrue("byte size ${cache.byteSize()} exceeded budget", cache.byteSize() <= 100)
        assertTrue(cache.size() <= 3)
    }

    @Test
    fun `refuses bodies larger than the whole budget`() {
        val cache = cache(maxBytes = 100)
        cache.put("big", "x".repeat(500))
        assertEquals(0, cache.size())
    }

    @Test
    fun `overwriting a key does not double count bytes`() {
        val cache = cache()
        cache.put("a", "x".repeat(100))
        val first = cache.byteSize()
        cache.put("a", "y".repeat(100))
        assertEquals(first, cache.byteSize())
        assertEquals(1, cache.size())
    }

    @Test
    fun `prunes expired entries and reports how many`() {
        val cache = cache(ttlMs = 500)
        cache.put("a", "alpha")
        cache.put("b", "beta")
        now += 600
        assertEquals(2, cache.pruneExpired())
        assertEquals(0, cache.size())
        assertEquals(0, cache.byteSize())
    }

    @Test
    fun `keys come back oldest first for disk pruning`() {
        val cache = cache()
        cache.put("a", "1")
        cache.put("b", "2")
        cache.put("c", "3")
        cache.get("a")
        assertEquals(listOf("b", "c", "a"), cache.keysOldestFirst())
    }

    @Test
    fun `disk tier only keeps small bodies`() {
        val cache = cache()
        assertTrue(cache.shouldPersist("small"))
        assertTrue(!cache.shouldPersist("x".repeat(200_000), maxBodyBytes = 1024))
    }
}
