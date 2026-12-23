package com.flixvora.core

/**
 * Keeps the catalogue to films, anime and series.
 *
 * The upstream feed mixes four kinds of rows into every tab: real titles (`SUBJECTS_MOVIE`,
 * `RANKING_LIST`), portrait rows of actors (`CUSTOM` rows deep-linking to `/movie/staff`), community
 * clips such as cricket highlights (deep links to `/post/detailVideo`), and promo/live rows
 * (`SPORT_LIVE`, `SINGLE_IMAGE`, `FILTER`, `BANNER`). Only the first kind belongs on screen.
 *
 * Person records carry a name and a portrait and nothing else — no genre, year, rating or synopsis —
 * which is what [isPersonLike] keys on, because the deep link is not always present on live payloads.
 */
object ContentPolicy {

    private val sportsWords = Regex(
        "(?i)\\b(cricket|ipl|t20|odi|innings|wicket|wickets|stumps|highlights|football|soccer|" +
            "kabb?a?d{1,2}i|fifa|wwe|wrestling|olympic|olympics|sports?)\\b"
    )

    /** Micro-drama rails: vertical shorts, not films or series. */
    private val shortDramaWords = Regex(
        "(?i)(short\\s*tv|short\\s*dramas?|shortdrama|mini\\s*dramas?|micro\\s*dramas?|hot\\s*short|" +
            "vertical\\s*drama|short\\s*series|shorts)\\b"
    )

    /** Any rail whose name mentions shorts is a micro-drama rail. */
    private val shortRowWords = Regex("(?i)\\bshorts\\b")

    /** Genres that only kids songs and preschool clips carry. */
    private val kidsGenres = setOf(
        "nursery rhymes", "nursery rhyme", "rhymes", "rhyme", "song", "songs", "music video",
        "cartoon", "cartoons", "preschool", "kids", "kids song", "education", "learning"
    )

    private val personLinks = listOf("/movie/staff", "/staff/", "type=/staff")
    private val communityLinks = listOf("/post/", "/community/", "detailvideo")
    private val youtubeLinks = listOf("youtube.com", "youtu.be", "youtube-nocookie.com", "googlevideo.com")

    private val blockedRowTypes = listOf(
        "SPORT", "SINGLE_IMAGE", "FILTER", "APPOINTMENT", "BANNER", "AD_", "PROMOTION"
    )

    /** A rail of people: "Indian Stars", "Popular Celebrities", "Cast & Crew". */
    fun isPeopleRow(title: String): Boolean {
        val text = title.trim().lowercase()
        if (text.isEmpty()) return false
        return text.contains("celebrity") ||
            text.contains("celebrities") ||
            text.endsWith(" stars") ||
            text.contains("stars you") ||
            text.contains("star cast") ||
            text.contains("cast & crew") ||
            text.contains("actors") ||
            text.contains("actresses") ||
            text.contains("people")
    }

    fun isSportsText(text: String): Boolean = sportsWords.containsMatchIn(text)

    fun isShortDramaText(text: String): Boolean = shortDramaWords.containsMatchIn(text)

    /** Western cartoons are tagged "Animation"; anime carries its own "Anime" tag. */
    fun isCartoon(genres: List<String>): Boolean {
        val tags = genres.map { it.trim().lowercase() }
        return "animation" in tags && "anime" !in tags
    }

    fun isKidsGenres(genres: List<String>): Boolean =
        genres.any { it.trim().lowercase() in kidsGenres }

    /** Anything that is not a film, an anime or a web series. */
    fun isOutOfScope(
        name: String,
        genres: List<String> = emptyList(),
        subjectType: Int = 1
    ): Boolean = subjectType !in 0..2 || isSportsText(name) ||
        isShortDramaText(name) || isKidsGenres(genres) || isYouTubeText(name)

    private val clipIdPrefixes = listOf(
        "post_", "ugc_", "clip_", "live_", "sport_", "match_", "tv_", "channel_", "shorts_"
    )

    /** Ids that name a community post, live channel or fixture instead of a catalogue title. */
    fun isOutOfScopeId(id: String): Boolean {
        val value = id.trim().lowercase()
        return clipIdPrefixes.any { value.startsWith(it) }
    }

    /** A YouTube link is a clip, not a catalogue title or stream. */
    fun isYouTubeLink(link: String?): Boolean {
        val value = link?.trim()?.lowercase() ?: return false
        if (value.isEmpty()) return false
        return youtubeLinks.any { value.contains(it) }
    }

    fun isYouTubeText(text: String): Boolean =
        text.contains("youtube", ignoreCase = true)

    /**
     * The final gate before a title reaches a screen. A catalogue row may carry a clip, a
     * person or a stream that is not a film/series/anime even when the upstream row type
     * looked valid, so the UI filters on the mapped title as well as the payload.
     */
    fun isAllowedTitle(name: String, genres: List<String>, category: String): Boolean {
        if (category !in setOf("MOVIE", "ANIME", "SERIES")) return false
        return !isOutOfScope(name, genres)
    }

    /** Whole rows that must never become a rail. */
    fun isBlockedRowTitle(title: String): Boolean =
        isPeopleRow(title) || isSportsText(title) || isShortDramaText(title) ||
            shortRowWords.containsMatchIn(title) || isKidsRow(title) || isYouTubeText(title)

    /** Rails of preschool songs, nursery rhymes and cartoon collections. */
    fun isKidsRow(title: String): Boolean {
        val text = title.trim().lowercase()
        if (text.isEmpty()) return false
        return text.contains("preschool") ||
            text.contains("nursery") ||
            text.contains("rhyme") ||
            text.contains("songs") ||
            text.contains("cartoon") ||
            text.contains("kids") ||
            text.contains("learning") ||
            text.contains("education") ||
            text.contains("numbers") ||
            text.contains("math") ||
            text.contains("alphabets") ||
            text.contains("lullab") ||
            text.contains("poems")
    }

    fun isBlockedRowType(type: String): Boolean {
        val value = type.trim().uppercase()
        if (value.isEmpty()) return false
        return blockedRowTypes.any { value.contains(it) }
    }

    /** Deep links that point at a person or a community clip instead of a title. */
    fun isBlockedLink(link: String?): Boolean {
        val value = link?.trim()?.lowercase() ?: return false
        if (value.isEmpty()) return false
        return personLinks.any { value.contains(it) } ||
            communityLinks.any { value.contains(it) } ||
            youtubeLinks.any { value.contains(it) }
    }

    /**
     * True for a person card: a name and a portrait, with none of the metadata every real title
     * carries. Genres are not consulted here — a sports drama is still a film — so only the
     * complete absence of title metadata counts as a person.
     */
    fun isPersonLike(
        name: String,
        genres: List<String>,
        year: String?,
        rating: String?,
        description: String,
        seasons: Int = 0,
        duration: String? = null,
    ): Boolean {
        if (name.isBlank()) return false
        if (genres.isNotEmpty() || seasons > 0) return false
        if (!year.isNullOrBlank() || !rating.isNullOrBlank() || !duration.isNullOrBlank()) return false
        return description.isBlank()
    }

    data class PersonShape(
        val name: String,
        val genres: List<String> = emptyList(),
        val year: String? = null,
        val rating: String? = null,
        val description: String = "",
        val seasons: Int = 0,
        val duration: String? = null,
    )

    /**
     * Removes person records from a list that mixes them with titles. Every real title upstream
     * carries a genre, a year or a synopsis, so a list without any metadata at all is a people list
     * and is dropped whole.
     */
    fun <T> dropPeople(items: List<T>, metadata: (T) -> PersonShape): List<T> = items.filterNot { item ->
        val shape = metadata(item)
        isPersonLike(
            shape.name, shape.genres, shape.year, shape.rating, shape.description,
            shape.seasons, shape.duration
        )
    }
}
