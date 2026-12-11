package com.flixvora.core

/**
 * Maps the language names the catalogue publishes ("Hindi", "Hindi (Dub)") onto the ISO-639-1
 * codes ExoPlayer and the subtitle picker compare against ("hi").
 *
 * This lived as a private function in the player, so the download sheet could not use it and
 * matched languages by raw string equality — "Hindi" and "hi" were different languages there,
 * which is why a download requested in Hindi saved no subtitle at all. One table, two callers.
 */
object LanguageCodes {

    private val DUB_INDEX = Regex("(?i)^dub[\\s_-]*0*(\\d+)$")

    private val BY_LABEL = mapOf(
        "english" to "en", "en" to "en", "eng" to "en",
        "hindi" to "hi", "hi" to "hi", "hin" to "hi",
        "tamil" to "ta", "ta" to "ta", "tam" to "ta",
        "telugu" to "te", "te" to "te", "tel" to "te",
        "malayalam" to "ml", "ml" to "ml", "mal" to "ml",
        "kannada" to "kn", "kn" to "kn", "kan" to "kn",
        "bengali" to "bn", "bn" to "bn", "ben" to "bn",
        "marathi" to "mr", "mr" to "mr", "mar" to "mr",
        "punjabi" to "pa", "pa" to "pa", "pan" to "pa",
        "urdu" to "ur", "ur" to "ur", "urd" to "ur",
        "arabic" to "ar", "ar" to "ar", "ara" to "ar",
        "spanish" to "es", "es" to "es", "spa" to "es",
        "french" to "fr", "fr" to "fr", "fre" to "fr", "fra" to "fr",
        "german" to "de", "de" to "de", "ger" to "de", "deu" to "de",
        "japanese" to "ja", "ja" to "ja", "jpn" to "ja",
        "korean" to "ko", "ko" to "ko", "kor" to "ko",
        "chinese" to "zh", "zh" to "zh", "chi" to "zh", "zho" to "zh",
        "russian" to "ru", "ru" to "ru", "rus" to "ru",
        "portuguese" to "pt", "pt" to "pt", "por" to "pt",
        "indonesian" to "id", "id" to "id", "ind" to "id",
    )

    /**
     * Code for a display label. Parenthesised qualifiers are ignored, so "Hindi (Dub)" is "hi".
     * Unknown labels fall back to their first two letters, which matches how most catalogues
     * already ship the code.
     *
     * A bare dub index ("Dub 1", "dub-2") carries no language, so it has no code: the first-two-
     * letters fallback would make every numbered dub the same language ("du") and a pick of
     * "Dub 2" would match the "Dub 1" track.
     */
    fun codeOf(language: String): String? {
        val key = language.trim().lowercase().substringBefore('(').trim()
        if (key.isEmpty()) return null
        if (DUB_INDEX.matches(key)) return null
        BY_LABEL[key]?.let { return it }
        BY_LABEL[key.removeSuffix(" dub").trim()]?.let { return it }
        return key.take(2).ifBlank { null }
    }

    /** True when two labels name the same language, whether written as name or code. */
    fun same(a: String, b: String): Boolean {
        if (a.trim().equals(b.trim(), ignoreCase = true)) return true
        // "Dub 1" and "dub-1" are the same track written two ways.
        if (AudioLanguageLabel.label(a).equals(AudioLanguageLabel.label(b), ignoreCase = true)) return true
        val left = codeOf(a) ?: return false
        val right = codeOf(b) ?: return false
        return left == right
    }

    private val DISPLAY = mapOf(
        "en" to "English", "hi" to "Hindi", "ta" to "Tamil", "te" to "Telugu",
        "ml" to "Malayalam", "kn" to "Kannada", "bn" to "Bengali", "mr" to "Marathi",
        "pa" to "Punjabi", "ur" to "Urdu", "ar" to "Arabic", "es" to "Spanish",
        "fr" to "French", "de" to "German", "ja" to "Japanese", "ko" to "Korean",
        "zh" to "Chinese", "ru" to "Russian", "pt" to "Portuguese", "id" to "Indonesian",
    )

    /** Human label for a code, so UI rows never show a bare "hi". */
    fun displayName(code: String): String =
        DISPLAY[code.trim().lowercase()] ?: code.trim()
}
