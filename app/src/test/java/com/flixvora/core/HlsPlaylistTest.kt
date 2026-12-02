package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HlsPlaylistTest {

    private val master = """
        #EXTM3U
        #EXT-X-STREAM-INF:BANDWIDTH=800000,RESOLUTION=640x360,CODECS="avc1.42e01e,mp4a.40.2"
        low/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=2400000,RESOLUTION=1280x720,AUDIO="aud",CODECS="avc1.4d401f,mp4a.40.2"
        720/index.m3u8
        #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080,CODECS="avc1.640028,mp4a.40.2"
        https://cdn.example.com/1080/index.m3u8
    """.trimIndent()

    @Test
    fun `master playlists are recognised and parsed`() {
        assertTrue(HlsPlaylist.isMaster(master))
        val variants = HlsPlaylist.parseMaster(master, "https://cdn.example.com/show/master.m3u8")
        assertEquals(3, variants.size)
        assertEquals(360, variants[0].height)
        assertEquals("https://cdn.example.com/show/low/index.m3u8", variants[0].url)
        assertEquals(720, variants[1].height)
        assertEquals("aud", variants[1].audioGroup)
        assertEquals("https://cdn.example.com/1080/index.m3u8", variants[2].url)
    }

    @Test
    fun `requested tier is an upper bound, not a target to overshoot`() {
        val variants = HlsPlaylist.parseMaster(master, "https://cdn.example.com/show/master.m3u8")
        assertEquals(1080, HlsPlaylist.selectVariant(variants, 1080)?.height)
        // 720p here only exists as video plus an external audio group, so the muxed pool is
        // 360 and 1080; a 720p request must not spend 1080p data and settles on 360p.
        assertEquals(360, HlsPlaylist.selectVariant(variants, 720)?.height)
        // No tier asked: highest bandwidth, not the first line.
        assertEquals(1080, HlsPlaylist.selectVariant(variants, 0)?.height)
    }

    @Test
    fun `variant with muxed audio is preferred over an external audio rendition`() {
        val variants = HlsPlaylist.parseMaster(master, "https://cdn.example.com/master.m3u8")
        val picked = HlsPlaylist.selectVariant(variants, 720)
        assertTrue(picked?.hasMuxedAudio == true)
        assertEquals(360, picked!!.height)
    }

    @Test
    fun `tier above every rendition falls back to the smallest one`() {
        val onlyHigh = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=2400000,RESOLUTION=1280x720
            720/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=5000000,RESOLUTION=1920x1080
            1080/index.m3u8
        """.trimIndent()
        val variants = HlsPlaylist.parseMaster(onlyHigh, "https://cdn.example.com/master.m3u8")
        // Nothing is at or below 480p, so the cheapest rendition above the cap is used.
        assertEquals(720, HlsPlaylist.selectVariant(variants, 480)?.height)
    }

    @Test
    fun `480p request never picks a higher rendition when a lower one exists`() {
        val ladder = """
            #EXTM3U
            #EXT-X-STREAM-INF:BANDWIDTH=900000,RESOLUTION=640x360
            360/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=3000000,RESOLUTION=1280x720
            720/index.m3u8
            #EXT-X-STREAM-INF:BANDWIDTH=5300000,RESOLUTION=1920x1080
            1080/index.m3u8
        """.trimIndent()
        val variants = HlsPlaylist.parseMaster(ladder, "https://cdn.example.com/master.m3u8")
        assertEquals(360, HlsPlaylist.selectVariant(variants, 480)?.height)
        assertEquals(720, HlsPlaylist.selectVariant(variants, 720)?.height)
        assertEquals(360, HlsPlaylist.selectVariant(variants, 400)?.height)
        assertEquals(1080, HlsPlaylist.selectVariant(variants, 2000)?.height)
    }

    @Test
    fun `media playlist keeps map, keys and byte ranges`() {
        val media = """
            #EXTM3U
            #EXT-X-VERSION:7
            #EXT-X-TARGETDURATION:6
            #EXT-X-MEDIA-SEQUENCE:42
            #EXT-X-MAP:URI="init.mp4",BYTERANGE="720@0"
            #EXT-X-KEY:METHOD=AES-128,URI="key.bin",IV=0x0000000000000000000000000000002A
            #EXTINF:6.0,
            #EXT-X-BYTERANGE:1000@720
            seg1.m4s
            #EXTINF:6.0,
            #EXT-X-BYTERANGE:900
            seg1.m4s
            #EXT-X-ENDLIST
        """.trimIndent()
        val playlist = HlsPlaylist.parseMedia(media, "https://cdn.example.com/v/index.m3u8")

        assertFalse(playlist.isLive)
        assertEquals(HlsContainer.FMP4, playlist.container)
        assertEquals(2, playlist.segments.size)

        val first = playlist.segments[0]
        assertEquals("https://cdn.example.com/v/seg1.m4s", first.url)
        assertEquals(42, first.sequence)
        assertEquals(HlsByteRange(1000, 720), first.byteRange)
        assertEquals("https://cdn.example.com/v/init.mp4", first.initSegment?.url)
        assertEquals(HlsByteRange(720, 0), first.initSegment?.byteRange)
        assertEquals("AES-128", first.key?.method)
        assertEquals("https://cdn.example.com/v/key.bin", first.key?.uri)
        assertEquals("0x0000000000000000000000000000002A", first.key?.ivHex)

        // The implicit range form continues where the previous segment of the same URI ended.
        assertEquals(HlsByteRange(900, 1720), playlist.segments[1].byteRange)
        assertEquals(43, playlist.segments[1].sequence)
    }

    @Test
    fun `mpeg-ts playlist is detected and live playlists are not marked finished`() {
        val media = """
            #EXTM3U
            #EXT-X-TARGETDURATION:4
            #EXTINF:4.0,
            seg0.ts
            #EXTINF:4.0,
            seg1.ts
        """.trimIndent()
        val playlist = HlsPlaylist.parseMedia(media, "https://cdn.example.com/live/index.m3u8")
        assertEquals(HlsContainer.MPEG_TS, playlist.container)
        assertTrue(playlist.isLive)
        assertNull(playlist.segments[0].key)
        assertNull(playlist.segments[0].initSegment)
        assertEquals(8.0, playlist.totalDurationSeconds, 0.001)
    }

    @Test
    fun `method NONE clears an earlier key`() {
        val media = """
            #EXTM3U
            #EXT-X-KEY:METHOD=AES-128,URI="key.bin"
            #EXTINF:4.0,
            a.ts
            #EXT-X-KEY:METHOD=NONE
            #EXTINF:4.0,
            b.ts
        """.trimIndent()
        val playlist = HlsPlaylist.parseMedia(media, "https://cdn.example.com/v/index.m3u8")
        assertEquals("AES-128", playlist.segments[0].key?.method)
        assertNull(playlist.segments[1].key)
    }

    @Test
    fun `quoted attribute values keep their commas`() {
        val attrs = HlsPlaylist.attributes("BANDWIDTH=1,CODECS=\"avc1,mp4a\",RESOLUTION=1x1")
        assertEquals("avc1,mp4a", attrs["CODECS"])
        assertEquals("1x1", attrs["RESOLUTION"])
    }

    @Test
    fun `tier heights`() {
        assertEquals(720, HlsPlaylist.heightOf("720p"))
        assertEquals(0, HlsPlaylist.heightOf("Auto"))
        assertEquals(0, HlsPlaylist.heightOf(null))
    }
}
