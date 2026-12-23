package com.flixvora.core

/**
 * What to hand the Cast receiver when the user picks a device.
 *
 * The cast button used to open the chooser and connect, then load nothing, so
 * the TV sat on the idle screen while the phone kept playing. These are the
 * pure decisions behind the load request; [com.flixvora.cast.CastController]
 * does the actual RemoteMediaClient call.
 */
object CastMediaPolicy {

    data class LoadRequest(
        val url: String,
        val title: String,
        val subtitle: String,
        val contentType: String,
        val headers: Map<String, String>,
        val positionMs: Long = 0L
    )

    fun contentTypeFor(url: String): String {
        val proxied = if (url.contains("/cast-proxy", ignoreCase = true)) {
            runCatching {
                java.net.URLDecoder.decode(
                    url.substringAfter("url=", "").substringBefore("&"),
                    "UTF-8"
                )
            }.getOrDefault(url)
        } else url
        val path = proxied.substringBefore('?').substringBefore('#').lowercase()
        return when {
            path.endsWith(".m3u8") -> "application/x-mpegURL"
            path.endsWith(".mpd") -> "application/dash+xml"
            path.endsWith(".ism") || path.contains(".ism/manifest") -> "application/vnd.ms-sstr+xml"
            path.endsWith(".mp4") || path.endsWith(".m4v") -> "video/mp4"
            path.endsWith(".webm") -> "video/webm"
            path.endsWith(".ts") -> "video/mp2t"
            path.endsWith(".mkv") -> "video/x-matroska"
            path.endsWith(".m4a") || path.endsWith(".aac") -> "audio/mp4"
            path.endsWith(".mp3") -> "audio/mpeg"
            else -> "video/*"
        }
    }

    fun shouldLoad(sessionActive: Boolean, url: String): Boolean =
        sessionActive && url.isNotBlank() && (url.startsWith("http://") || url.startsWith("https://"))

    /** `file://` downloads and unresolved sessions cannot be played by the receiver. */
    fun isCastable(streamUrl: String): Boolean =
        streamUrl.startsWith("http://") || streamUrl.startsWith("https://")

    /**
     * Where the receiver starts. Live streams have no timeline, and a stale
     * position past the end would make the receiver finish immediately.
     */
    fun resumePositionMs(positionMs: Long, durationMs: Long, isLive: Boolean): Long {
        if (isLive) return 0L
        val position = positionMs.coerceAtLeast(0L)
        if (durationMs <= 0L) return position
        return position.coerceAtMost((durationMs - 5_000L).coerceAtLeast(0L))
    }

    /** The CDN cookie the catalogue hands out, if any. */
    fun cookieOf(headers: Map<String, String>): String =
        headers.entries.firstOrNull { it.key.equals("Cookie", ignoreCase = true) }?.value.orEmpty()

    /**
     * LAN URL the receiver can fetch through the on-device proxy.
     *
     * The receiver is a separate device: it cannot send the CDN's Cookie or the
     * app's User-Agent, so a direct URL 403s for protected streams. The proxy
     * adds both and is gated by the LAN token.
     */
    fun proxyUrl(
        wifiIp: String,
        port: Int,
        targetUrl: String,
        cookie: String,
        token: String
    ): String {
        val encodedUrl = java.net.URLEncoder.encode(targetUrl, "UTF-8")
        val encodedCookie = java.net.URLEncoder.encode(cookie, "UTF-8")
        val encodedToken = java.net.URLEncoder.encode(token, "UTF-8")
        // The token is a path segment, never a query parameter: query strings end up in
        // Referer headers and proxy logs. The server redacts this segment before logging.
        return "http://$wifiIp:$port/cast-proxy/$encodedToken?url=$encodedUrl&cookie=$encodedCookie"
    }

    /**
     * URL to hand the receiver: the LAN proxy when the phone knows its own
     * address, the raw URL otherwise (public streams still play).
     */
    fun receiverUrl(
        streamUrl: String,
        wifiIp: String?,
        port: Int,
        cookie: String,
        token: String
    ): String = if (!wifiIp.isNullOrBlank() && token.isNotBlank()) {
        proxyUrl(wifiIp, port, streamUrl, cookie, token)
    } else {
        streamUrl
    }

    fun buildRequest(
        url: String,
        title: String,
        subtitle: String = "",
        headers: Map<String, String> = emptyMap(),
        positionMs: Long = 0L
    ): LoadRequest = LoadRequest(
        url = url,
        title = title.ifBlank { "Flixvora" },
        subtitle = subtitle,
        contentType = contentTypeFor(url),
        headers = headers.filterKeys { it.isNotBlank() },
        positionMs = positionMs
    )
}
