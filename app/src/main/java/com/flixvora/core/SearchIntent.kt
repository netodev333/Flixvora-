package com.flixvora.core

/**
 * Reads a topic out of a search box entry that names no title.
 *
 * A query like "cricket" or "songs" matches no title in the catalogue, so search came back empty.
 * Those words still say what the user wants to watch, and the catalogue can answer them by genre
 * or by type.
 */
object SearchIntent {

    data class Hint(val genreSlug: String? = null, val type: String? = null)

    private val genreWords = mapOf(
        "cricket" to "sports", "football" to "sports", "soccer" to "sports", "sport" to "sports",
        "sports" to "sports", "match" to "sports", "matches" to "sports", "tournament" to "sports",
        "olympic" to "sports", "olympics" to "sports", "athlete" to "sports",
        "music" to "music", "song" to "music", "songs" to "music", "concert" to "music",
        "band" to "music", "musical" to "music", "singing" to "music",
        "education" to "educational", "educational" to "educational", "study" to "educational",
        "school" to "school", "college" to "school", "student" to "school", "classroom" to "school",
        "game" to "game", "games" to "game", "gaming" to "game", "esports" to "game",
        "history" to "historical", "historical" to "historical", "war" to "military",
        "kids" to "kids", "children" to "kids", "child" to "kids", "cartoon" to "kids",
        "fight" to "martial-arts", "fighting" to "martial-arts", "martial" to "martial-arts",
        "karate" to "martial-arts", "ninja" to "martial-arts",
        "robot" to "mecha", "robots" to "mecha", "mecha" to "mecha",
        "love" to "romance", "romantic" to "romance", "romance" to "romance",
        "horror" to "horror", "scary" to "horror", "ghost" to "horror",
        "comedy" to "comedy", "funny" to "comedy", "action" to "action",
        "fantasy" to "fantasy", "magic" to "magic", "space" to "space",
        "detective" to "detective", "crime" to "detective", "police" to "police",
        "cooking" to "gourmet", "food" to "gourmet", "anime" to "animation",
    )

    private val typeWords = mapOf(
        "movie" to "Movie", "movies" to "Movie", "film" to "Movie", "films" to "Movie",
        "series" to "TV", "show" to "TV", "shows" to "TV", "tv" to "TV", "web" to "TV",
    )

    fun of(query: String): Hint? {
        val words = SearchRelevance.normalize(query).split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return null
        val genre = words.firstNotNullOfOrNull { genreWords[it] }
        val type = words.firstNotNullOfOrNull { typeWords[it] }
        if (genre == null && type == null) return null
        return Hint(genreSlug = genre, type = type)
    }
}
