package com.flixvora.core

import com.flixvora.data.MediaTitle

/**
 * Merges one catalogue page into the list already on screen.
 *
 * Pages overlap: the proxy fans one request out to several upstream pages and the same subject
 * can come back twice. So the count of new ids, not the page size, is the only honest signal that
 * more titles exist — a page that adds nothing ends the scroll instead of looping on the same ids.
 */
object CategoryPaging {

    data class Merged(val items: List<MediaTitle>, val added: Int)

    fun merge(previous: List<MediaTitle>, page: List<MediaTitle>): Merged {
        val items = (previous + page).distinctBy { it.id }
        return Merged(items, items.size - previous.size)
    }
}
