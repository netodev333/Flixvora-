package com.flixvora.core

/**
 * Bounded, access-ordered response cache.
 *
 * The proxy used an unbounded map plus a SharedPreferences file that grew for
 * the life of the install: entries were never evicted and expired bodies were
 * never deleted, so the prefs XML was parsed and rewritten in full on every
 * write. This keeps the hot tier small and lets the disk tier ask what is worth
 * persisting.
 */
class LruResponseCache(
    private val maxEntries: Int = 200,
    private val maxBytes: Int = 8 * 1024 * 1024,
    private val ttlMs: Long = 300_000L,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    private class Entry(val body: String, val storedAt: Long, val bytes: Int)

    private val map = object : LinkedHashMap<String, Entry>(16, 0.75f, true) {}

    private var byteSize = 0

    @Synchronized
    fun get(key: String): String? {
        val entry = map[key] ?: return null
        if (clock() - entry.storedAt >= ttlMs) {
            map.remove(key)
            byteSize -= entry.bytes
            return null
        }
        return entry.body
    }

    @Synchronized
    fun put(key: String, body: String) {
        val bytes = body.length * 2
        map.remove(key)?.let { byteSize -= it.bytes }
        if (bytes > maxBytes) return
        map[key] = Entry(body, clock(), bytes)
        byteSize += bytes
        trim()
    }

    private fun trim() {
        val iterator = map.entries.iterator()
        while ((map.size > maxEntries || byteSize > maxBytes) && iterator.hasNext()) {
            val entry = iterator.next()
            byteSize -= entry.value.bytes
            iterator.remove()
        }
    }

    @Synchronized
    fun pruneExpired(): Int {
        val now = clock()
        var removed = 0
        val iterator = map.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if (now - entry.value.storedAt >= ttlMs) {
                byteSize -= entry.value.bytes
                iterator.remove()
                removed++
            }
        }
        return removed
    }

    @Synchronized
    fun clear() {
        map.clear()
        byteSize = 0
    }

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun byteSize(): Int = byteSize

    /** Oldest (least recently used) first; the disk tier drops these keys first. */
    @Synchronized
    fun keysOldestFirst(): List<String> = map.keys.toList()

    /** What the disk tier may persist: small enough to keep prefs writes cheap. */
    fun shouldPersist(body: String, maxBodyBytes: Int = 256 * 1024): Boolean = body.length * 2 <= maxBodyBytes
}
