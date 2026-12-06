package com.flixvora.core

import com.flixvora.data.MediaTitle

/**
 * Local filters for a catalogue chip.
 *
 * The grid is paged, so filtering what is already loaded answers instantly and asks the catalogue
 * for nothing. Options come from the titles themselves, so a chip never offers a genre that would
 * come back empty.
 */
object CategoryGridFilter {
    const val ALL = "All"
    private const val MAX_GENRE_OPTIONS = 3

    fun options(items: List<MediaTitle>): List<String> {
        val top = items.flatMap { it.genres }
            .filter { it.isNotBlank() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(MAX_GENRE_OPTIONS)
            .map { it.key }
        return listOf(ALL) + top
    }

    fun apply(items: List<MediaTitle>, option: String): List<MediaTitle> =
        if (option == ALL || option.isBlank()) items
        else items.filter { item -> item.genres.any { it.equals(option, ignoreCase = true) } }
}
