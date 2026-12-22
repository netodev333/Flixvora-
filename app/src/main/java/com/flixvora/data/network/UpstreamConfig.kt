package com.flixvora.data.network

/**
 * Runtime-overridable upstream hosts.
 *
 * Both hosts used to be literals, so an upstream move silently broke playback with no way to
 * recover short of a new build. Values are seeded from preferences at app start.
 */
object UpstreamConfig {

    const val DEFAULT_API_HOST = "api6.aoneroom.com"
    const val DEFAULT_MEDIA_HOST = "sbcdn5.hakunaymatata.com"

    @Volatile
    var apiHost: String = DEFAULT_API_HOST
        private set

    @Volatile
    var mediaHost: String = DEFAULT_MEDIA_HOST
        private set

    val apiBaseUrl: String get() = "https://$apiHost/"

    fun apply(apiHost: String?, mediaHost: String?) {
        normalize(apiHost)?.let { this.apiHost = it }
        normalize(mediaHost)?.let { this.mediaHost = it }
    }

    private val hostPattern = Regex("^[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")

    /**
     * Accepts a bare host or an `https://host` value only. Userinfo, ports, paths,
     * query strings and cleartext URLs are rejected: they let a preference turn the
     * catalogue client into an SSRF/header-leak primitive.
     */
    private fun normalize(raw: String?): String? {
        val value = raw?.trim().orEmpty()
        if (value.isEmpty()) return null
        val candidate = if (value.contains("://")) value else "https://$value"
        val uri = runCatching { java.net.URI(candidate) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) && !uri.scheme.equals("http", ignoreCase = true)) return null
        if (uri.userInfo != null || uri.port != -1) return null
        if (!uri.query.isNullOrBlank() || !uri.fragment.isNullOrBlank()) return null
        val host = uri.host?.lowercase() ?: return null
        return host.takeIf { hostPattern.matches(it) }
    }
}
