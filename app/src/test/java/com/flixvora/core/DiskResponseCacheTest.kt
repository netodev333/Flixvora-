package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DiskResponseCacheTest {

    private class FakeStore(initial: Map<String, String> = emptyMap()) : KeyValueStore {
        val data = LinkedHashMap(initial)
        var writes = 0
        override fun readAll(): Map<String, String> = data.toMap()
        override fun read(key: String): String? = data[key]
        override fun write(key: String, value: String) {
            writes++
            data[key] = value
        }
        override fun remove(key: String) {
            data.remove(key)
        }
    }

    private var now = 1_000_000L

    private fun cache(store: FakeStore, maxEntries: Int = 3, ttlMs: Long = 1_000L) =
        DiskResponseCache(store, maxEntries = maxEntries, ttlMs = ttlMs) { now }

    @Test
    fun `round trips a body without the timestamp prefix`() {
        val store = FakeStore()
        val cache = cache(store)
        cache.put("k", "{\"ok\":true}")
        assertEquals("{\"ok\":true}", cache.get("k"))
    }

    @Test
    fun `expired entries are removed from the store`() {
        val store = FakeStore()
        val cache = cache(store)
        cache.put("k", "body")
        now += 1_500
        assertNull(cache.get("k"))
        assertNull(store.data["k"])
        assertEquals(0, cache.size())
    }

    @Test
    fun `expired entries from a previous run are pruned on construction`() {
        val store = FakeStore(mapOf("old" to "1000|stale", "new" to "${now - 10}|fresh"))
        val cache = cache(store)
        assertEquals(1, cache.size())
        assertNull(store.data["old"])
        assertEquals("fresh", cache.get("new"))
    }

    @Test
    fun `malformed entries are dropped on construction`() {
        val store = FakeStore(mapOf("bad" to "not-a-timestamp"))
        val cache = cache(store)
        assertEquals(0, cache.size())
        assertEquals(0, store.data.size)
    }

    @Test
    fun `keeps at most maxEntries oldest first`() {
        val store = FakeStore()
        val cache = cache(store, maxEntries = 2)
        cache.put("a", "1")
        cache.put("b", "2")
        cache.put("c", "3")
        assertEquals(2, cache.size())
        assertNull(store.data["a"])
        assertEquals("2", cache.get("b"))
        assertEquals("3", cache.get("c"))
    }

    @Test
    fun `skips bodies above the size cap`() {
        val store = FakeStore()
        val cache = cache(store)
        cache.put("big", "x".repeat(200_000))
        assertEquals(0, cache.size())
        assertEquals(0, store.writes)
    }

    @Test
    fun `overwriting a key writes once and keeps one entry`() {
        val store = FakeStore()
        val cache = cache(store)
        cache.put("k", "v1")
        cache.put("k", "v2")
        assertEquals(1, cache.size())
        assertEquals("v2", cache.get("k"))
    }
}
