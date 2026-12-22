package com.flixvora.core

/**
 * Builds the small "year · rating · genre" line under a title.
 *
 * The catalogue answers with placeholders when it has no value ("-", "0"), and those
 * were reaching the screen: the hero printed "- · ONA" and poster cards printed
 * "0 · -". Everything that joins meta parts goes through here so the separator never
 * leads or trails and a placeholder never counts as a value.
 */
object MetaLine {

    private const val SEPARATOR = " · "

    /** A year of 0 means "unknown"; printing it reads like a real release year. */
    fun year(value: Int): String? = if (value > 0) value.toString() else null

    /** Ratings arrive as "8.4", "0" or "-" depending on the source. */
    fun rating(value: String?): String? = value
        ?.trim()
        ?.takeIf { it.isNotEmpty() && it != "-" && it.toDoubleOrNull()?.let { n -> n > 0 } != false }

    fun join(vararg parts: String?): String = parts
        .mapNotNull { it?.trim() }
        .filter { it.isNotEmpty() && it != "-" && it.toDoubleOrNull()?.let { n -> n > 0 } != false }
        .joinToString(SEPARATOR)
}
