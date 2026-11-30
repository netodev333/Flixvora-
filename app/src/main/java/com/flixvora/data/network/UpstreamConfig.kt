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

    private fun normalize(raw: String?): String? = raw
        ?.trim()
        ?.removePrefix("https://")
        ?.removePrefix("http://")
        ?.trimEnd('/')
        ?.substringBefore('/')
        ?.takeIf { it.isNotBlank() && it.contains('.') }
}
