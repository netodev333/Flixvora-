package com.flixvora.data.network

/**
 * Update manifests may publish an absolute APK URL (GitHub releases) or a path
 * relative to the manifest itself (self-hosted `version.json`). Resolving here
 * keeps a self-hosted manifest working when it moves host.
 */
object ManifestUrl {

    fun resolve(baseUrl: String, candidate: String?): String? {
        val value = candidate?.trim().orEmpty()
        if (value.isEmpty()) return null
        val resolved = if (value.startsWith("https://", true)) {
            value
        } else if (value.contains("://")) {
            return null
        } else {
            runCatching { java.net.URI(baseUrl).resolve(value).toString() }.getOrNull() ?: return null
        }
        return resolved.takeIf { it.startsWith("https://", ignoreCase = true) }
    }
}
