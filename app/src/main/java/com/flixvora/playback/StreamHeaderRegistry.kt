package com.flixvora.playback

import java.util.concurrent.ConcurrentHashMap

/**
 * CDN streams often require Cookie/Referer per stream URL. MediaItem cannot carry HTTP
 * headers, so the background service resolves them from this registry at request time.
 */
object StreamHeaderRegistry {
    private val headersByUrl = ConcurrentHashMap<String, Map<String, String>>()

    fun remember(url: String, headers: Map<String, String>) {
        if (url.isBlank()) return
        if (headers.isEmpty()) headersByUrl.remove(url) else headersByUrl[url] = headers
    }

    fun forUrl(url: String): Map<String, String> = headersByUrl[url].orEmpty()
}
