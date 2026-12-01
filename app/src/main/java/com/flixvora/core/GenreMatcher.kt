package com.flixvora.core

/**
 * Turns a free-text search box entry into a genre query.
 *
 * The hint under the search box promises *"a genre like Action"*, but both upstreams only do
 * title matching, so `action` used to return the two titles with the word in their name. When the
 * query names a genre this decides which genre it means, and the ViewModel then asks the genre
 * endpoints instead of (only) the text search.
 */
object GenreMatcher {

    /** Genres the two catalogues label titles with, spelled the way the UI spells them. */
    val known: List<String> = listOf(
        "Action", "Action & Adventure", "Adventure", "Animation", "Anime", "Biography",
        "Comedy", "Crime", "Documentary", "Drama", "Family", "Fantasy", "History",
        "Horror", "Kids", "Music", "Musical", "Mystery", "Reality", "Romance",
        "Sci-Fi", "Science Fiction", "Slice of Life", "Sport", "Sports", "Supernatural",
        "Suspense", "Thriller", "War", "Western"
    )

    /** Spellings a user is likely to type that are not the canonical label. */
    private val aliases = mapOf(
        "sci fi" to "Sci-Fi",
        "scifi" to "Sci-Fi",
        "science fiction" to "Sci-Fi",
        "sf" to "Sci-Fi",
        "rom com" to "Romance",
        "romantic" to "Romance",
        "action adventure" to "Action & Adventure",
        "action and adventure" to "Action & Adventure",
        "slice of life" to "Slice of Life",
        "sport" to "Sports",
        "anime" to "Anime",
        "cartoon" to "Animation",
        "cartoons" to "Animation",
        "true story" to "Biography",
        "biopic" to "Biography",
        "murder mystery" to "Mystery"
    )

    /** Canonical genre the query names, or null when the box holds a title/year instead. */
    fun genreOf(query: String): String? {
        val q = normalize(query)
        if (q.length < 3) return null
        aliases[q]?.let { return it }
        known.firstOrNull { normalize(it) == q }?.let { return it }
        // "roman" / "thrill" still mean one thing; only accept an unambiguous prefix.
        return known.filter { normalize(it).startsWith(q) }.singleOrNull()
    }

    fun isGenreQuery(query: String): Boolean = genreOf(query) != null

    /** True when any of the title's genres is the one the query names. */
    fun matches(genres: List<String>, query: String): Boolean {
        val target = genreOf(query) ?: return false
        val wanted = normalize(target)
        return genres.any { genre ->
            val g = normalize(genre)
            g.isNotEmpty() && (g == wanted || g.contains(wanted) || wanted.contains(g))
        }
    }

    private fun normalize(value: String): String =
        value.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
