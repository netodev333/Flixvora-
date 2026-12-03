package com.flixvora.core

import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle

/**
 * Local stand-in for the catalogue tab feed behind the Home category chips.
 *
 * `tab-operating` answers 403 outside supported regions, so a chip that only asked the
 * network emptied the feed even though the app already held a usable catalogue.
 */
object CategoryFallback {
    private val asianGenres = listOf(
        "korean", "japanese", "chinese", "thai", "asian", "kdrama", "cdrama", "jdrama",
    )

    fun pick(items: List<MediaTitle>, category: String): List<MediaTitle> {
        val picked = when (category) {
            "Movies" -> items.filter { it.category == MediaCategory.MOVIE }
            "TV Shows" -> items.filter { it.category == MediaCategory.SERIES }
            "Anime" -> items.filter { it.category == MediaCategory.ANIME }
            "Asian" -> items.filter { isAsian(it) }
            else -> emptyList()
        }
        return picked.distinctBy { it.id }
    }

    private fun isAsian(item: MediaTitle): Boolean {
        if (item.category == MediaCategory.ANIME) return true
        val haystack = (item.genres + item.title).joinToString(" ").lowercase()
        return asianGenres.any { haystack.contains(it) }
    }
}
