package com.flixvora.core

/**
 * Catalogue tab ids, kept out of the view model so a "See all" tap can open the same list the
 * tab chip shows instead of guessing an id at the call site.
 */
object BrowseTabs {
    const val MOVIES = 1
    const val WEB_SERIES = 5
    const val ANIME = 8

    fun tabIdFor(category: String): Int = when (category) {
        "Movies" -> MOVIES
        "Web Series" -> WEB_SERIES
        "Anime" -> ANIME
        else -> MOVIES
    }
}
