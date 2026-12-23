package com.flixvora.core

/** Minimal key/value surface so the disk cache can be unit tested without Android. */
interface KeyValueStore {
    fun readAll(): Map<String, String>
    fun read(key: String): String?
    fun write(key: String, value: String)
    fun remove(key: String)
}

/**
 * Bounded disk tier for the proxy cache.
 *
 * The old code wrote every response body into one SharedPreferences file and
 * never removed anything: the file grew for the life of the install, expired
 * entries stayed forever, and every write re-serialised the whole map. Here the
 * index lives in memory (loaded once), entries expire on read, and the store is
 * trimmed to [maxEntries] oldest-first.
 */
class DiskResponseCache(
    private val store: KeyValueStore,
    private val maxEntries: Int = 60,
    private val maxBodyBytes: Int = 256 * 1024,
    private val ttlMs: Long = 300_000L,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    private val index = LinkedHashMap<String, Long>()

    init {
        store.readAll().forEach { (key, value) ->
            val stamp = value.substringBefore('|').toLongOrNull()
            if (stamp != null) index[key] = stamp else store.remove(key)
        }
        prune()
    }

    fun get(key: String): String? {
        val stamp = index[key] ?: return null
        if (clock() - stamp >= ttlMs) {
            remove(key)
            return null
        }
        val raw = store.read(key) ?: run {
            index.remove(key)
            return null
        }
        return raw.substringAfter('|', "")
    }

    fun put(key: String, body: String) {
        if (body.length * 2 > maxBodyBytes) return
        val now = clock()
        store.write(key, "$now|$body")
        index.remove(key)
        index[key] = now
        trim()
    }

    fun prune(): Int {
        val now = clock()
        var removed = 0
        val expired = index.filterValues { now - it >= ttlMs }.keys.toList()
        expired.forEach { remove(it); removed++ }
        return removed + trim()
    }

    private fun trim(): Int {
        var removed = 0
        val iterator = index.entries.iterator()
        while (index.size > maxEntries && iterator.hasNext()) {
            val entry = iterator.next()
            store.remove(entry.key)
            iterator.remove()
            removed++
        }
        return removed
    }

    private fun remove(key: String) {
        index.remove(key)
        store.remove(key)
    }

    fun clear() {
        index.keys.toList().forEach { store.remove(it) }
        index.clear()
    }

    fun size(): Int = index.size
}
