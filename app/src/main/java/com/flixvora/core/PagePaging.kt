package com.flixvora.core

/**
 * Merges one page into the list already on screen.
 *
 * The upstream repeats rows across pages, so a full page is not proof that anything new arrived.
 * [added] counts ids that were not present before; zero means the feed is exhausted.
 */
object PagePaging {

    data class Merged<T>(val items: List<T>, val added: Int)

    fun <T> merge(previous: List<T>, page: List<T>, id: (T) -> String): Merged<T> {
        val seen = HashSet<String>(previous.size + page.size)
        val items = ArrayList<T>(previous.size + page.size)
        previous.forEach { item ->
            if (seen.add(id(item))) items += item
        }
        var added = 0
        page.forEach { item ->
            if (seen.add(id(item))) {
                items += item
                added++
            }
        }
        return Merged(items, added)
    }
}
