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
    fun pick(items: List<MediaTitle>, category: String): List<MediaTitle> {
        val picked = when (category) {
            "Movies" -> items.filter { it.category == MediaCategory.MOVIE }
            "Web Series" -> items.filter { it.category == MediaCategory.SERIES }
            "Anime" -> items.filter { it.category == MediaCategory.ANIME }
            else -> emptyList()
        }
        return picked.distinctBy { it.id }
    }
}
