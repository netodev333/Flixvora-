package com.flixvora.core

/**
 * Splits an incoming link into "which screen" and "which title".
 *
 * The old title lookup fell back to the last path segment for every link, so
 * `flixvora://shorts` asked the catalogue for a title called "shorts".
 */
object DeepLinkParser {

    private const val BROWSE_TAB = "4"
    private const val BROWSE_LABEL = "Music"

    /** Widget and shortcut entry points: flixvora://shorts, flixvora://browse?tab=4&label=Music. */
    fun route(scheme: String?, host: String?, query: (String) -> String?): String? {
        if (scheme == null || !scheme.equals("flixvora", true)) return null
        val target = host?.lowercase() ?: return null
        return when (target) {
            "browse" -> "browse:${query("tab") ?: BROWSE_TAB}:${query("label") ?: BROWSE_LABEL}"
            "detail" -> null
            else -> target
        }
    }

    /** Title ids arrive as ?title=, ?id=, ?subjectId= or as the last path segment of a detail link. */
    fun titleId(host: String?, pathSegments: List<String>, query: (String) -> String?): String? {
        listOf("title", "id", "subjectId").forEach { key ->
            query(key)?.takeIf { it.isNotBlank() }?.let { return it }
        }
        val segments = pathSegments.filter { it.isNotBlank() }
        val first = segments.firstOrNull()?.lowercase()
        val pathCarriesId = host?.lowercase() == "detail" || first == "detail" || first == "title"
        if (!pathCarriesId) return null
        return segments.lastOrNull()
    }
}
