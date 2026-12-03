package com.flixvora.data.network

import com.flixvora.core.HlsPlaylist
import com.flixvora.core.HlsVariant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Reads the real renditions a stream offers.
 *
 * The quality sheet used to trust the tier echoed by the catalogue, which lists 1080p/720p/480p
 * even when the CDN serves a single 480p ladder — the user picked 1080p and got 480p. Asking the
 * master playlist is the only way to know what can actually be played or downloaded.
 */
object PlaylistProbe {

    private val client = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    /** Distinct renditions of [url], best first. Empty when the URL is not an HLS master. */
    suspend fun renditions(url: String, headers: Map<String, String> = emptyMap()): List<HlsVariant> =
        withContext(Dispatchers.IO) {
            if (!url.contains(".m3u8", ignoreCase = true)) return@withContext emptyList()
            val request = Request.Builder().url(url).get().apply {
                headers.forEach { (name, value) -> if (name.isNotBlank()) header(name, value) }
            }.build()
            val text = runCatching {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) "" else response.body?.string().orEmpty()
                }
            }.getOrDefault("")
            if (text.isBlank() || !HlsPlaylist.isMaster(text)) return@withContext emptyList()
            HlsPlaylist.parseMaster(text, url)
                .filter { it.height > 0 }
                .distinctBy { it.height }
                .sortedWith(compareByDescending<HlsVariant> { it.height }.thenByDescending { it.bandwidth })
        }

    /** Heights the stream can really serve, best first. */
    suspend fun heights(url: String, headers: Map<String, String> = emptyMap()): List<Int> =
        renditions(url, headers).map { it.height }
}
