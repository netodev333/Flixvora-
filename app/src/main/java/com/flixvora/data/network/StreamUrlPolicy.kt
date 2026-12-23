package com.flixvora.data.network


/**
 * Pure rules for the media URLs the MovieBox catalogue returns.
 *
 * Kept free of Android context so the decoy detection and the signed-manifest
 * reconstruction can be unit tested against captured responses.
 */
object StreamUrlPolicy {

    private val AUTHORIZED_MEDIA_HOST: String get() = UpstreamConfig.mediaHost

    /**
     * True for the placeholder media served in place of a real stream:
     * deprecation notices and the shared anti-piracy trailer clips.
     */
    fun isDecoyUrl(url: String): Boolean {
        if (url.isEmpty()) return true
        val lower = url.lowercase()
        return lower.contains("macdn.aoneroom.com") ||
            (lower.contains("/other/") && lower.contains("notice.mp4")) ||
            lower.contains("please_update") ||
            lower.contains("update_app") ||
            lower.contains("b164fbfb43") ||
            lower.contains("1c7de0bd3393702d9191801f15f88f8d") ||
            lower.contains("9a0461bc39da389663bf3dbb17091d3f") ||
            lower.contains("80da52722ee7de7a4303290af6783424")
    }

    /** YouTube and its CDNs are never a catalogue stream. */
    fun isYouTubeUrl(url: String): Boolean {
        if (url.isBlank()) return false
        val lower = url.lowercase()
        return lower.contains("youtube.com") ||
            lower.contains("youtu.be") ||
            lower.contains("youtube-nocookie.com") ||
            lower.contains("googlevideo.com") ||
            lower.contains("ytimg.com")
    }

    /** The only URLs the player may receive: real media, never a trailer or a YouTube clip. */
    fun isPlayableUrl(url: String): Boolean =
        url.isNotBlank() && !isDecoyUrl(url) && !isYouTubeUrl(url)

    /** A URL that names a media container, used for detail-payload fallbacks. */
    fun isMediaUrl(url: String): Boolean {
        val lower = url.lowercase()
        return lower.contains(".m3u8") || lower.contains(".mpd") || lower.contains(".mp4") ||
            lower.contains("/videoplayback") || lower.contains("/resource/") ||
            lower.contains("/tran-audio/")
    }

    /**
     * Rebuilds the playable DASH manifest from the CloudFront policy carried in
     * `signCookie`.
     *
     * The catalogue points at a placeholder host but hands out a signed policy
     * whose `Resource` names the real object prefix. The policy is only trusted
     * when it is a single statement under [AUTHORIZED_MEDIA_HOST] and that prefix
     * matches this subject (and its season/episode when the policy names them), so
     * a policy for another title cannot be replayed here.
     *
     * Returns null when no usable policy is present, which is the normal case
     * for a guest session.
     */
    fun authorizedManifestUrl(signCookie: String, subjectId: String, season: Int, episode: Int): String? {
        val policy = policyValue(signCookie) ?: return null
        val decoded = try {
            decodePolicyText(policy)
        } catch (_: Exception) {
            return null
        }
        if (!decoded.contains("Statement")) return null

        val resources = RESOURCE_FIELD.findAll(decoded).map { it.groupValues[1] }.toList()
        if (resources.size != 1) return null
        val resource = resources.single().trim().trim('"')
        if (resource.isEmpty()) return null

        // A policy may point at a directory wildcard (the old shape) or directly at the
        // manifest (the newer shape). Both are signed by CloudFront, so both are usable.
        val base = resource.removeSuffix("*").trimEnd('/')
        val url = parseHttpsUrl(base) ?: return null
        if (url.host != AUTHORIZED_MEDIA_HOST) return null
        if (url.port != 443) return null
        if (url.userInfo.isNotEmpty()) return null
        if (url.query != null || url.fragment != null) return null

        val path = url.path.trimEnd('/')
        if (path.isEmpty()) return null

        // Never replay a policy that names another title or another episode. Some policies
        // omit the numeric pair; those are still accepted when the subject id matches.
        if (path.contains("/dash/")) {
            if (!path.contains("/$subjectId")) return null
            val suffix = path.substringAfter("/$subjectId")
            val numbers = Regex("^_(\\d+)_(\\d+)(?:_|$)").find(suffix)
            if (numbers != null) {
                val s = numbers.groupValues[1].toIntOrNull()
                val e = numbers.groupValues[2].toIntOrNull()
                if (s != season || e != episode) return null
            }
        }

        return when {
            path.endsWith(".mpd", true) || path.endsWith(".m3u8", true) || path.endsWith(".mp4", true) ->
                resource.removeSuffix("*")
            path.contains("/dash/") -> "$base/index_web.mpd"
            else -> "$base/index.m3u8"
        }
    }

    /**
     * The CDN also ships a base64 `urlprefix` in some cookies. It is the directory that
     * contains the manifest, not the manifest itself, and older code appended `.m3u8` even
     * for DASH titles.
     */
    fun manifestFromUrlPrefix(cookie: String): String? {
        val raw = cookie.split(';')
            .map { it.trim() }
            .firstOrNull { it.startsWith("urlprefix=") }
            ?.substringAfter("urlprefix=")
            ?.trim()
            ?.trim('"')
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        val decoded = try {
            String(decodeBase64(raw), Charsets.UTF_8).trim()
        } catch (_: Exception) {
            raw
        }
        val url = decoded.takeIf { it.startsWith("https://", true) } ?: return null
        val base = url.trimEnd('/')
        if (base.isEmpty()) return null
        return when {
            base.endsWith(".mpd", true) || base.endsWith(".m3u8", true) || base.endsWith(".mp4", true) -> base
            base.contains("/dash/") -> "$base/index_web.mpd"
            else -> "$base/index.m3u8"
        }
    }

    private fun policyValue(cookie: String): String? {
        for (key in listOf("CloudFront-Policy=", "Policy=")) {
            val value = cookie.split(';')
                .map { it.trim() }
                .firstOrNull { it.startsWith(key) }
                ?.substringAfter(key)
                ?.trim()
                ?.trim('"')
                ?.takeIf { it.isNotEmpty() }
            if (value != null) return value
        }
        return null
    }

    private fun decodePolicyText(value: String): String {
        val decoded = java.net.URLDecoder.decode(value, "UTF-8")
        return String(decodeBase64(decoded), Charsets.UTF_8)
    }

    private data class ParsedUrl(
        val host: String,
        val port: Int,
        val path: String,
        val userInfo: String,
        val query: String?,
        val fragment: String?
    )

    private fun parseHttpsUrl(raw: String): ParsedUrl? {
        val rest = raw.removePrefix("https://").takeIf { it != raw } ?: return null
        if (rest.isEmpty()) return null

        val fragment = rest.substringAfterLast('#', "").takeIf { '#' in rest }
        val withoutFragment = rest.substringBefore('#')
        val query = withoutFragment.substringAfterLast('?', "").takeIf { '?' in withoutFragment }
        val withoutQuery = withoutFragment.substringBefore('?')

        val slash = withoutQuery.indexOf('/')
        val authority = if (slash >= 0) withoutQuery.take(slash) else withoutQuery
        val path = if (slash >= 0) withoutQuery.drop(slash) else "/"

        val userInfo = authority.substringBefore('@', "").takeIf { '@' in authority } ?: ""
        val hostAndPort = authority.substringAfterLast('@')

        val host: String
        val port: Int
        if (hostAndPort.startsWith("[")) {
            val close = hostAndPort.indexOf(']')
            if (close < 0) return null
            host = hostAndPort.substring(1, close)
            val tail = hostAndPort.drop(close + 1)
            port = when {
                tail.isEmpty() -> 443
                tail.startsWith(":") -> tail.drop(1).toIntOrNull() ?: return null
                else -> return null
            }
        } else {
            val colon = hostAndPort.lastIndexOf(':')
            if (colon >= 0) {
                host = hostAndPort.take(colon)
                port = hostAndPort.drop(colon + 1).toIntOrNull() ?: return null
            } else {
                host = hostAndPort
                port = 443
            }
        }

        if (host.isEmpty()) return null
        if (path.isEmpty() || !path.startsWith("/")) return null

        return ParsedUrl(host, port, path, userInfo, query, fragment)
    }

    /** Standard base64 with the CloudFront URL-safe substitutions. */
    private fun decodeBase64(value: String): ByteArray {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        val normalized = buildString {
            for (ch in value.trim()) {
                when (ch) {
                    '-', '~' -> append('+')
                    '_' -> append('/')
                    '=' -> {}
                    else -> append(ch)
                }
            }
        }
        if (normalized.length % 4 == 1) throw IllegalArgumentException("bad length")

        val out = java.io.ByteArrayOutputStream()
        var buffer = 0
        var bits = 0
        for (ch in normalized) {
            val index = alphabet.indexOf(ch)
            if (index < 0) throw IllegalArgumentException("bad char")
            buffer = (buffer shl 6) or index
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((buffer shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    private val RESOURCE_FIELD = Regex("\"Resource\"\\s*:\\s*\"([^\"]*)\"")

    private val ERROR_CODE = Regex("\"code\"\\s*:\\s*(-?\\d+)")

    /**
     * Whether a proxy response body is real data. A body that carries an error
     * code (406 "find no content", 400 params error, expired token) is a
     * transient upstream failure and must not be cached, or the failure is
     * replayed for the whole cache window after the upstream recovers.
     */
    fun isCacheableBody(body: String): Boolean {
        if (body.isEmpty()) return false
        val code = ERROR_CODE.find(body)?.groupValues?.get(1)?.toIntOrNull() ?: return true
        if (code != 0 && code != 200) return false
        // A "successful" body with no playable stream is exactly the transient answer that
        // must not be pinned for the whole TTL: it turned a one-off upstream hiccup into a
        // streamless title until the cache expired.
        val looksLikePlayInfo = body.contains("streamList") || body.contains("\"streams\"")
        if (looksLikePlayInfo) {
            val hasMediaUrl = body.contains(".m3u8") || body.contains(".mp4") || body.contains(".mpd")
            if (!hasMediaUrl) return false
        }
        return true
    }
}
