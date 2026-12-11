package com.flixvora.core

/**
 * The catalogue names dubs inconsistently ("hindi", "Hindi", "dub-1", "DUB_2"). The download
 * sheet listed them verbatim, so users picked between "dub-1" and "dub-2" with no idea what
 * they were choosing.
 */
object AudioLanguageLabel {

    private val DUB_INDEX = Regex("(?i)^dub[\\s_-]*0*(\\d+)$")

    /** True when the raw value is a numbered dub with no language name ("dub-1"). */
    fun isNumberedDub(raw: String): Boolean = DUB_INDEX.matches(raw.trim())

    fun label(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "Dub"
        DUB_INDEX.matchEntire(trimmed)?.let { match ->
            val index = match.groupValues[1].trimStart('0').ifEmpty { "0" }
            return "Dub $index"
        }
        return trimmed
            .replace('_', ' ')
            .replace('-', ' ')
            .replace(Regex("\\s+"), " ")
            .trim()
            .split(' ')
            .joinToString(" ") { normalizeWord(it) }
    }

    private fun normalizeWord(word: String): String {
        val letters = word.filter { it.isLetter() }
        if (letters.isEmpty()) return word
        // Short all-caps tokens are codes ("EN", "HI") and read wrong as "En".
        if (letters.length <= 3 && letters.all { it.isUpperCase() }) return word
        val lowered = if (letters.all { it.isUpperCase() }) word.lowercase() else word
        val first = lowered.indexOfFirst { it.isLetter() }
        return lowered.substring(0, first) +
            lowered[first].uppercase() +
            lowered.substring(first + 1)
    }

    /** ISO code for the player, or "DUB" when the label only carries an index. */
    fun code(label: String): String {
        LanguageCodes.codeOf(label)?.let { return it.uppercase() }
        if (isNumberedDub(label) || label.trim().startsWith("Dub", ignoreCase = true)) return "DUB"
        return label.trim().take(2).uppercase()
    }
}
