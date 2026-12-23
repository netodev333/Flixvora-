package com.flixvora.core

import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle

/**
 * Keeps a search page to titles that actually relate to the query.
 *
 * The upstream search is a fuzzy full-text match over its whole catalogue, so a query like
 * "cricket" came back with unrelated films and the list looked random. Every hit is scored on
 * title, genre and synopsis; anything below [MIN_SCORE] is dropped, and a query that names a
 * type ("anime", "web series") or an audio track ("hindi dubbed") filters on that facet.
 */
object SearchRelevance {

    /** A hit needs at least a weak title or genre match to be shown. */
    const val MIN_SCORE = 20

    private val stopWords = setOf(
        "the", "a", "an", "of", "in", "on", "for", "and", "to", "with", "at", "by", "is", "are",
        "watch", "online", "download", "full", "hd", "new", "best", "top", "all", "free",
        "stream", "streaming",
    )

    private val typeFacets = mapOf(
        "movie" to MediaCategory.MOVIE,
        "movies" to MediaCategory.MOVIE,
        "film" to MediaCategory.MOVIE,
        "films" to MediaCategory.MOVIE,
        "series" to MediaCategory.SERIES,
        "show" to MediaCategory.SERIES,
        "shows" to MediaCategory.SERIES,
        "tv" to MediaCategory.SERIES,
        "web" to MediaCategory.SERIES,
        "anime" to MediaCategory.ANIME,
        "animation" to MediaCategory.ANIME,
        "cartoon" to MediaCategory.ANIME,
    )

    /** Words that ask for a dubbed audio track rather than a title. */
    private val dubWords = setOf(
        "dub", "dubs", "dubbed", "dubbing", "hindi", "tamil", "telugu", "malayalam", "audio",
    )

    fun matches(item: MediaTitle, query: String): Boolean {
        val words = contentWords(query)
        if (words.isEmpty()) return false
        return scoreOf(item, normalize(query), words) >= MIN_SCORE
    }

    /** Related titles only, best match first. */
    fun rank(items: List<MediaTitle>, query: String): List<MediaTitle> {
        val normalized = normalize(query)
        val words = contentWords(query)
        if (normalized.isBlank() || words.isEmpty()) return emptyList()
        return items
            .distinctBy { it.id }
            .map { it to scoreOf(it, normalized, words) }
            .filter { it.second >= MIN_SCORE }
            .sortedWith(
                compareByDescending<Pair<MediaTitle, Int>> { it.second }
                    .thenByDescending { ratingOf(it.first) }
                    .thenBy { it.first.title.lowercase() }
            )
            .map { it.first }
    }

    private fun scoreOf(item: MediaTitle, normalized: String, words: List<String>): Int {
        val title = normalize(item.title)
        val typeFacet = words.firstNotNullOfOrNull { typeFacets[it] }
        val wantsDub = words.any { it in dubWords }

        // An explicit facet is a filter, not a hint: "anime" must not return live-action films.
        if (typeFacet != null && item.category != typeFacet) return 0
        if (wantsDub && !hasDub(item)) return 0

        var score = when {
            title == normalized -> 100
            title.startsWith(normalized) -> 80
            title.contains(normalized) -> 60
            else -> {
                val titleWords = title.split(' ')
                val hits = words.count { word -> titleWords.any { it.startsWith(word) } }
                45 * hits / words.size
            }
        }
        if (words.any { word -> item.genres.any { it.lowercase().contains(word) } }) score += 25
        if (words.all { it.length >= 3 && haystack(item).contains(it) }) score += 25
        if (typeFacet != null) score += 20
        if (wantsDub) score += 15
        return score
    }

    private fun haystack(item: MediaTitle): String =
        (listOf(item.title, item.synopsis, item.editorialTagline) +
            item.genres +
            item.cast.map { it.name }).joinToString(" ").lowercase()

    private fun hasDub(item: MediaTitle): Boolean =
        item.audioTracks.any { it.language.contains("dub", ignoreCase = true) }

    private fun contentWords(query: String): List<String> =
        normalize(query).split(' ').filter { it.isNotBlank() && it !in stopWords }

    internal fun normalize(raw: String): String =
        raw.lowercase()
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun ratingOf(item: MediaTitle): Double = item.rating.toDoubleOrNull() ?: 0.0
}
