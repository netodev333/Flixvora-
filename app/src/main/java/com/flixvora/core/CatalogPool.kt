package com.flixvora.core

import com.flixvora.data.MediaTitle

/**
 * The lookup pool behind deep links, history and unresolved play sessions.
 *
 * Every search page and deep link appended to it, so a long session kept every
 * title it had ever seen and rebuilt the whole list on each append.
 */
object CatalogPool {

    const val DEFAULT_LIMIT = 600

    /**
     * Appends [extra] to [current], newest copy winning per id, keeping the most
     * recent [limit] entries.
     */
    fun merge(
        current: List<MediaTitle>,
        extra: List<MediaTitle>,
        limit: Int = DEFAULT_LIMIT
    ): List<MediaTitle> {
        if (extra.isEmpty()) return current
        val merged = LinkedHashMap<String, MediaTitle>(current.size + extra.size)
        current.forEach { merged[it.id] = it }
        // Re-inserting moves the entry to the end, so the newest copy is also the
        // newest in the pool.
        extra.forEach { merged.remove(it.id); merged[it.id] = it }
        if (merged.size <= limit) return merged.values.toList()
        return merged.values.toList().takeLast(limit)
    }
}
