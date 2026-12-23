package com.flixvora.core

/**
 * Picks the audio track that carries a catalogue language, so a language change can re-select a
 * track the current manifest already has instead of reloading the whole stream.
 */
object AudioTrackPicker {

    /**
     * Index of the first candidate that names [language], comparing names and ISO codes
     * ("Hindi (Dub)" matches "hi"). Null when the stream does not carry it.
     */
    fun indexOf(language: String, candidates: List<String?>): Int? {
        if (language.isBlank()) return null
        candidates.forEachIndexed { index, candidate ->
            if (candidate != null && LanguageCodes.same(candidate, language)) return index
        }
        return null
    }
}
