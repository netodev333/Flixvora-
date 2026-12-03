package com.flixvora.core

/**
 * Media URLs on a sports match page, which is HTML/JSON with no schema.
 *
 * Mirrors are common, so every candidate is returned instead of the first match: a
 * single dead CDN entry used to look like "no stream". Extension-less HLS
 * (`/hls/live/abc`, `…/live/12345`) is kept; page assets are rejected so a tracking
 * pixel never becomes a "stream".
 */
object SportStreamCandidates {

    private val ASSET = Regex(".*\\.(css|js|png|jpe?g|gif|svg|ico|woff2?|ttf|json|html?|php)(\\?.*)?$")
    private val URL = Regex("https?://[^\\s\"'<>]+")

    fun candidates(body: String): List<String> =
        URL.findAll(body.replace("\\/", "/"))
            .map { it.value.trimEnd('.', ',', ';', ')') }
            .filter { looksLikeMedia(it) }
            .distinct()
            .sortedByDescending { if (it.contains(".m3u8", true)) 1 else 0 }
            .toList()

    fun looksLikeMedia(url: String): Boolean {
        val lower = url.lowercase()
        if (ASSET.matches(lower)) return false
        if (lower.contains(".m3u8") || lower.contains(".mp4") || lower.contains(".flv")) return true
        return lower.contains("/hls/") || lower.contains("/live/") ||
            lower.contains("/stream/") || lower.contains("m3u8")
    }
}
