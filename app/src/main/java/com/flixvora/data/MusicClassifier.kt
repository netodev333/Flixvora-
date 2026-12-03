package com.flixvora.data

/**
 * Music is not a [MediaCategory], so the Music tab has to be recognised from the
 * catalogue: the tab id (4) and its sections, or a music-ish genre. Kept pure so
 * the rule is unit-tested instead of only exercised on a device.
 */
object MusicClassifier {

    private val GENRE_HINTS = listOf("music", "song", "album", "soundtrack", "concert")

    fun isMusicGenre(genres: List<String>): Boolean {
        val text = genres.joinToString(" ").lowercase()
        return GENRE_HINTS.any { text.contains(it) }
    }

    fun isMusicRail(railId: String): Boolean = railId == "tab_4" || railId.startsWith("tab_4_")
}
