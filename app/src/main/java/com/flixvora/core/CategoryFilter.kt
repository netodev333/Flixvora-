package com.flixvora.core

import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle

/**
 * Keeps a Home chip honest: the Anime chip lists anime, Movies lists films, Web Series lists
 * series, and only Trending shows everything.
 *
 * The catalogue tabs are not clean feeds — a tab can return a title of another kind — so the
 * chip filters what it was given instead of trusting the tab it asked.
 */
object CategoryFilter {

    fun categoryOf(chip: String): MediaCategory? = when (chip) {
        "Movies" -> MediaCategory.MOVIE
        "Anime" -> MediaCategory.ANIME
        "Web Series" -> MediaCategory.SERIES
        else -> null
    }

    fun matches(item: MediaTitle, chip: String): Boolean =
        categoryOf(chip)?.let { it == item.category } ?: true

    fun apply(items: List<MediaTitle>, chip: String): List<MediaTitle> =
        if (categoryOf(chip) == null) items else items.filter { matches(it, chip) }
}
