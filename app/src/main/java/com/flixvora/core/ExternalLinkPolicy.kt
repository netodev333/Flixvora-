package com.flixvora.core

/** Only web links may be handed to ACTION_VIEW; intent:, market: and file: are refused. */
object ExternalLinkPolicy {
    fun isSafe(url: String?): Boolean {
        val value = url?.trim().orEmpty()
        if (value.isEmpty()) return false
        val uri = runCatching { java.net.URI(value) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", true) && !uri.scheme.equals("http", true)) return false
        return !uri.host.isNullOrBlank()
    }
}
