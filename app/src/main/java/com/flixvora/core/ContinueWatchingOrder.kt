package com.flixvora.core

/**
 * Ordering for the "Continue watching" rail.
 *
 * The rail was sorted by percent watched, so a nearly finished title from last
 * week outranked the one the user stopped an hour ago. Recency wins; percent is
 * only a tie-break for titles the history does not know about.
 */
object ContinueWatchingOrder {

    fun <T> byRecency(
        items: List<T>,
        recencyIds: List<String>,
        idOf: (T) -> String,
        progressOf: (T) -> Int?
    ): List<T> {
        if (items.size < 2) return items
        val rank = HashMap<String, Int>(recencyIds.size)
        recencyIds.forEachIndexed { index, id -> if (!rank.containsKey(id)) rank[id] = index }
        val unknown = Int.MAX_VALUE
        return items.sortedWith(
            compareBy(
                { rank[idOf(it)] ?: unknown },
                { -(progressOf(it) ?: 0) }
            )
        )
    }
}
