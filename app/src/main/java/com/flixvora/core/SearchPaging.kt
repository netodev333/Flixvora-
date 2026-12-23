package com.flixvora.core

import com.flixvora.data.MediaTitle

/**
 * Page-merge rules for search.
 *
 * The list used to stop growing forever after one race: a page that finished
 * after the query changed returned early and left the "loading more" flag set,
 * which the guard then treated as a request already in flight.
 */
object SearchPaging {

    /** A response belongs to the query it was requested for, not the one on screen now. */
    fun isStale(currentQuery: String, requestedQuery: String): Boolean =
        currentQuery.trim() != requestedQuery.trim()

    /**
     * New list plus whether another page is worth requesting. A page that adds
     * nothing new (an upstream that repeats itself) ends the list instead of
     * paging forever.
     */
    fun merge(current: List<MediaTitle>, incoming: List<MediaTitle>): Pair<List<MediaTitle>, Boolean> {
        if (incoming.isEmpty()) return current to false
        val merged = (current + incoming).distinctBy { it.id }
        return merged to (merged.size > current.size)
    }
}
