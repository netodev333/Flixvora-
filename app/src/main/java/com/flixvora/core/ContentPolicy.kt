package com.flixvora.core

/**
 * Keeps the catalogue to films, anime and series.
 *
 * The upstream feed mixes three kinds of rows into every tab: real titles, portrait rows of
 * actors ("Indian Stars" — deep links to `/movie/staff`), and community clips such as cricket
 * highlights (deep links to `/post/detailVideo`). Only the first kind belongs on screen; people
 * show up inside a title's detail page, and clips/sport are out of scope entirely.
 */
object ContentPolicy {

    private val sportsWords = Regex(
        "(?i)\\b(cricket|ipl|t20|odi|innings|wicket|wickets|stumps|highlights|football|soccer|" +
            "kabaddi|sports?|fifa|wwe|wrestling|olympic|olympics)\\b"
    )

    private val personLinks = listOf("/movie/staff", "/staff/", "type=/staff")
    private val communityLinks = listOf("/post/", "/community/", "detailvideo")

    /** A rail of people: "Indian Stars", "Popular Celebrities", "Cast & Crew". */
    fun isPeopleRow(title: String): Boolean {
        val text = title.trim().lowercase()
        if (text.isEmpty()) return false
        return text.contains("celebrity") ||
            text.contains("celebrities") ||
            text.endsWith(" stars") ||
            text.contains("star cast") ||
            text.contains("cast & crew") ||
            text.contains("actors") ||
            text.contains("actresses")
    }

    fun isSportsText(text: String): Boolean = sportsWords.containsMatchIn(text)

    /** Whole rows that must never become a rail. */
    fun isBlockedRowTitle(title: String): Boolean = isPeopleRow(title) || isSportsText(title)

    /** Deep links that point at a person or a community clip instead of a title. */
    fun isBlockedLink(link: String?): Boolean {
        val value = link?.trim()?.lowercase() ?: return false
        if (value.isEmpty()) return false
        return personLinks.any { value.contains(it) } || communityLinks.any { value.contains(it) }
    }

    /** A single title: sports coverage is out of scope, whatever tab it arrived on. */
    fun isBlockedSubject(name: String, genres: List<String> = emptyList()): Boolean =
        isSportsText(name) || genres.any { isSportsText(it) }
}
