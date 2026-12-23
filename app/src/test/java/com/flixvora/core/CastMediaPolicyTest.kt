package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CastMediaPolicyTest {

    @Test
    fun `content type follows the stream container`() {
        assertEquals("application/x-mpegURL", CastMediaPolicy.contentTypeFor("https://cdn/x/master.m3u8?token=1"))
        assertEquals("application/dash+xml", CastMediaPolicy.contentTypeFor("https://cdn/x/manifest.mpd"))
        assertEquals("video/mp4", CastMediaPolicy.contentTypeFor("https://cdn/x/movie.mp4"))
        assertEquals("video/webm", CastMediaPolicy.contentTypeFor("https://cdn/x/clip.webm"))
        assertEquals("video/mp2t", CastMediaPolicy.contentTypeFor("https://cdn/x/seg.ts"))
        assertEquals("audio/mp4", CastMediaPolicy.contentTypeFor("https://cdn/x/song.m4a"))
        assertEquals("video/*", CastMediaPolicy.contentTypeFor("https://cdn/x/stream"))
    }

    @Test
    fun `proxy url content type follows the wrapped stream`() {
        val proxy = CastMediaPolicy.proxyUrl(
            wifiIp = "192.168.1.7",
            port = 3000,
            targetUrl = "https://cdn/x/master.m3u8?token=a",
            cookie = "",
            token = "tok",
        )
        assertEquals("application/x-mpegURL", CastMediaPolicy.contentTypeFor(proxy))
    }

    @Test
    fun `only http urls load on an active session`() {
        assertTrue(CastMediaPolicy.shouldLoad(true, "https://cdn/x.m3u8"))
        assertTrue(CastMediaPolicy.shouldLoad(true, "http://192.168.1.5:3000/cast-proxy/tok?url=x"))
        assertFalse(CastMediaPolicy.shouldLoad(false, "https://cdn/x.m3u8"))
        assertFalse(CastMediaPolicy.shouldLoad(true, ""))
        assertFalse(CastMediaPolicy.shouldLoad(true, "file:///data/user/0/x.mp4"))
    }

    @Test
    fun `offline files are not castable`() {
        assertTrue(CastMediaPolicy.isCastable("https://cdn/x.m3u8"))
        assertFalse(CastMediaPolicy.isCastable("file:///data/user/0/com.flixvora/files/x.mp4"))
        assertFalse(CastMediaPolicy.isCastable("content://media/1"))
        assertFalse(CastMediaPolicy.isCastable(""))
    }

    @Test
    fun `resume position is clamped and live streams start at zero`() {
        assertEquals(0L, CastMediaPolicy.resumePositionMs(120_000L, 600_000L, isLive = true))
        assertEquals(120_000L, CastMediaPolicy.resumePositionMs(120_000L, 600_000L, isLive = false))
        assertEquals(0L, CastMediaPolicy.resumePositionMs(-5L, 600_000L, isLive = false))
        assertEquals(120_000L, CastMediaPolicy.resumePositionMs(120_000L, 0L, isLive = false))
        // A position past the end would make the receiver finish immediately.
        assertEquals(595_000L, CastMediaPolicy.resumePositionMs(900_000L, 600_000L, isLive = false))
        assertEquals(0L, CastMediaPolicy.resumePositionMs(10_000L, 2_000L, isLive = false))
    }

    @Test
    fun `cookie is read case-insensitively`() {
        assertEquals("a=1; b=2", CastMediaPolicy.cookieOf(mapOf("cookie" to "a=1; b=2")))
        assertEquals("a=1", CastMediaPolicy.cookieOf(mapOf("Cookie" to "a=1", "Referer" to "x")))
        assertEquals("", CastMediaPolicy.cookieOf(mapOf("Referer" to "x")))
    }

    @Test
    fun `proxy url encodes the target and carries the lan token`() {
        val url = CastMediaPolicy.proxyUrl(
            wifiIp = "192.168.1.7",
            port = 3000,
            targetUrl = "https://cdn/x/master.m3u8?token=a b&x=1",
            cookie = "sid=1; ref=https://y",
            token = "abc123"
        )
        assertTrue(url.startsWith("http://192.168.1.7:3000/cast-proxy/abc123?url="))
        assertFalse(url.contains("token=abc123"))
        assertFalse(url.contains(" "))
        assertTrue(url.contains("token%3Da+b%26x%3D1") || url.contains("token%3Da%20b%26x%3D1"))
        assertTrue(url.contains("sid%3D1"))
    }

    @Test
    fun `receiver url falls back to the raw stream without a lan address`() {
        assertEquals(
            "https://cdn/x.m3u8",
            CastMediaPolicy.receiverUrl("https://cdn/x.m3u8", null, 3000, "", "tok")
        )
        assertEquals(
            "https://cdn/x.m3u8",
            CastMediaPolicy.receiverUrl("https://cdn/x.m3u8", "192.168.1.7", 3000, "", "")
        )
        assertTrue(
            CastMediaPolicy.receiverUrl("https://cdn/x.m3u8", "192.168.1.7", 3000, "", "tok")
                .startsWith("http://192.168.1.7:3000/cast-proxy/tok?")
        )
    }

    @Test
    fun `request carries a fallback title and drops blank headers`() {
        val request = CastMediaPolicy.buildRequest(
            url = "https://cdn/x.m3u8",
            title = "",
            subtitle = "S1 · Ep2",
            headers = mapOf("Referer" to "https://example.com", "" to "nope")
        )
        assertEquals("Flixvora", request.title)
        assertEquals("S1 · Ep2", request.subtitle)
        assertEquals(1, request.headers.size)
        assertEquals("application/x-mpegURL", request.contentType)
        assertEquals(0L, request.positionMs)
    }
}
