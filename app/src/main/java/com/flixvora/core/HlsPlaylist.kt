package com.flixvora.core

import java.net.URI

/** Rendition advertised by an `EXT-X-STREAM-INF` tag. */
data class HlsVariant(
    val url: String,
    val bandwidth: Long = 0L,
    val width: Int = 0,
    val height: Int = 0,
    val audioGroup: String? = null,
    val codecs: String = "",
) {
    /** A variant with no `AUDIO` group carries its own audio track. */
    val hasMuxedAudio: Boolean get() = audioGroup.isNullOrBlank()
}

/** `EXT-X-KEY` state that applies to every following segment until the next key tag. */
data class HlsKey(
    val method: String,
    val uri: String? = null,
    val ivHex: String? = null,
) {
    val isNone: Boolean get() = method.equals("NONE", ignoreCase = true)
    val isAes128: Boolean get() = method.equals("AES-128", ignoreCase = true)
    /** Segments protected by DRM cannot be decrypted here. */
    val isSampleAes: Boolean get() = method.uppercase().startsWith("SAMPLE-AES")
}

/** `EXT-X-MAP`: the initialisation segment fMP4 playlists keep outside the media segments. */
data class HlsInitSegment(val url: String, val byteRange: HlsByteRange? = null)

data class HlsByteRange(val length: Long, val offset: Long)

data class HlsSegment(
    val url: String,
    val sequence: Int,
    val durationSeconds: Double = 0.0,
    val byteRange: HlsByteRange? = null,
    val key: HlsKey? = null,
    val initSegment: HlsInitSegment? = null,
)

enum class HlsContainer(val extension: String) {
    MPEG_TS("ts"),
    FMP4("mp4"),
    UNKNOWN("ts"),
}

data class HlsMediaPlaylist(
    val segments: List<HlsSegment>,
    val isLive: Boolean,
    val container: HlsContainer,
) {
    val totalDurationSeconds: Double get() = segments.sumOf { it.durationSeconds }
}

/**
 * Minimal, dependency-free HLS playlist reader used by the download service.
 *
 * The old downloader only collected non-comment lines, which silently dropped `EXT-X-MAP`
 * (unplayable fMP4), ignored `EXT-X-KEY` (encrypted bytes saved as video), ignored byte ranges
 * (whole file per segment) and always took the first variant of a master playlist (lowest tier).
 */
object HlsPlaylist {

    fun isMaster(text: String): Boolean = text.contains("#EXT-X-STREAM-INF", ignoreCase = true)

    fun parseMaster(text: String, baseUrl: String): List<HlsVariant> {
        val variants = mutableListOf<HlsVariant>()
        var pending: Map<String, String>? = null
        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            if (line.startsWith("#EXT-X-STREAM-INF", ignoreCase = true)) {
                pending = attributes(line.substringAfter(':', ""))
            } else if (!line.startsWith("#")) {
                val attrs = pending
                pending = null
                val parts = attrs?.get("RESOLUTION").orEmpty().split('x', 'X')
                variants += HlsVariant(
                    url = resolve(baseUrl, line),
                    bandwidth = attrs?.get("BANDWIDTH")?.toLongOrNull() ?: 0L,
                    width = parts.getOrNull(0)?.toIntOrNull() ?: 0,
                    height = parts.getOrNull(1)?.toIntOrNull() ?: 0,
                    audioGroup = attrs?.get("AUDIO"),
                    codecs = attrs?.get("CODECS").orEmpty(),
                )
            }
        }
        return variants
    }

    /**
     * Picks the best rendition that does not exceed [targetHeight], so a 480p request can never
     * spend 1080p data. Variants that carry their own audio win over video-only renditions,
     * because a video-only download would be silent; when every muxed rendition is above the
     * cap, the smallest of them is used instead of a silent one at the requested tier.
     */
    fun selectVariant(
        variants: List<HlsVariant>,
        targetHeight: Int = 0,
        preferMuxedAudio: Boolean = true,
    ): HlsVariant? {
        if (variants.isEmpty()) return null
        val pool = if (preferMuxedAudio) variants.filter { it.hasMuxedAudio }.ifEmpty { variants } else variants
        if (targetHeight <= 0) return pool.maxByOrNull { it.bandwidth }
        val withinCap = pool.filter { it.height in 1..targetHeight }
        if (withinCap.isNotEmpty()) {
            return withinCap.maxWithOrNull(compareBy({ it.height }, { it.bandwidth }))
        }
        return pool.filter { it.height > 0 }
            .minWithOrNull(compareBy({ it.height }, { it.bandwidth }))
            ?: pool.maxByOrNull { it.bandwidth }
    }

    fun parseMedia(text: String, baseUrl: String): HlsMediaPlaylist {
        var key: HlsKey? = null
        var init: HlsInitSegment? = null
        var sequence = 0
        var duration = 0.0
        var rangeLength: Long? = null
        var rangeOffset: Long? = null
        var lastRangeUri = ""
        var lastRangeEnd = 0L
        val segments = mutableListOf<HlsSegment>()

        text.lineSequence().forEach { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEach
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE", ignoreCase = true) -> {
                    sequence = line.substringAfter(':').trim().toIntOrNull() ?: 0
                }
                line.startsWith("#EXT-X-KEY", ignoreCase = true) -> {
                    val attrs = attributes(line.substringAfter(':', ""))
                    val method = attrs["METHOD"].orEmpty()
                    key = if (method.isEmpty() || method.equals("NONE", ignoreCase = true)) {
                        null
                    } else {
                        HlsKey(
                            method = method,
                            uri = attrs["URI"]?.let { resolve(baseUrl, it) },
                            ivHex = attrs["IV"],
                        )
                    }
                }
                line.startsWith("#EXT-X-MAP", ignoreCase = true) -> {
                    val attrs = attributes(line.substringAfter(':', ""))
                    val uri = attrs["URI"]?.let { resolve(baseUrl, it) }
                    if (uri != null) {
                        val range = attrs["BYTERANGE"]?.let { spec ->
                            HlsByteRange(
                                length = spec.substringBefore('@').toLongOrNull() ?: 0L,
                                offset = spec.substringAfter('@', "0").toLongOrNull() ?: 0L,
                            )
                        }
                        init = HlsInitSegment(uri, range)
                    }
                }
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    duration = line.substringAfter(':').substringBefore(',').trim().toDoubleOrNull() ?: 0.0
                }
                line.startsWith("#EXT-X-BYTERANGE", ignoreCase = true) -> {
                    val spec = line.substringAfter(':').trim()
                    rangeLength = spec.substringBefore('@').toLongOrNull()
                    rangeOffset = if (spec.contains('@')) spec.substringAfter('@').toLongOrNull() else null
                }
                line.startsWith("#") -> Unit
                else -> {
                    val url = resolve(baseUrl, line)
                    val range = rangeLength?.let { length ->
                        val offset = rangeOffset ?: if (lastRangeUri == url) lastRangeEnd else 0L
                        HlsByteRange(length, offset)
                    }
                    if (range != null) {
                        lastRangeEnd = range.offset + range.length
                        lastRangeUri = url
                    }
                    segments += HlsSegment(
                        url = url,
                        sequence = sequence++,
                        durationSeconds = duration,
                        byteRange = range,
                        key = key,
                        initSegment = init,
                    )
                    rangeLength = null
                    rangeOffset = null
                    duration = 0.0
                }
            }
        }

        val container = when {
            init != null -> HlsContainer.FMP4
            segments.any { it.url.substringBefore('?').endsWith(".m4s", true) } -> HlsContainer.FMP4
            segments.any { it.url.substringBefore('?').endsWith(".ts", true) } -> HlsContainer.MPEG_TS
            else -> HlsContainer.UNKNOWN
        }
        return HlsMediaPlaylist(
            segments = segments,
            isLive = !text.contains("#EXT-X-ENDLIST", ignoreCase = true),
            container = container,
        )
    }

    /** Height of a tier label ("1080p" → 1080), 0 when the label carries no number. */
    fun heightOf(quality: String?): Int =
        Regex("(\\d{3,4})").find(quality.orEmpty())?.groupValues?.get(1)?.toIntOrNull() ?: 0

    /** Splits `KEY=value,KEY="quoted,value"` without breaking on quoted commas. */
    internal fun attributes(raw: String): Map<String, String> {
        val out = LinkedHashMap<String, String>()
        val current = StringBuilder()
        var inQuotes = false
        val parts = mutableListOf<String>()
        raw.forEach { ch ->
            when {
                ch == '"' -> { inQuotes = !inQuotes; current.append(ch) }
                ch == ',' && !inQuotes -> { parts += current.toString(); current.clear() }
                else -> current.append(ch)
            }
        }
        if (current.isNotEmpty()) parts += current.toString()
        parts.forEach { part ->
            val key = part.substringBefore('=', "").trim()
            val value = part.substringAfter('=', "").trim().removeSurrounding("\"")
            if (key.isNotEmpty()) out[key] = value
        }
        return out
    }

    internal fun resolve(baseUrl: String, reference: String): String {
        if (reference.startsWith("http://") || reference.startsWith("https://")) return reference
        return runCatching {
            val base = URI(baseUrl)
            val resolved = base.resolve(reference)
            // URI.resolve drops the base query for a relative path. Signed CDNs put the token
            // there, so carry it across unless the reference supplies its own query.
            if (base.query != null && resolved.query == null && !reference.contains('?')) {
                URI(resolved.scheme, resolved.authority, resolved.path, base.query, resolved.fragment).toString()
            } else {
                resolved.toString()
            }
        }.getOrDefault(reference)
    }
}
