package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SportStreamCandidatesTest {

    private val page = """
        <html><head>
        <link rel="stylesheet" href="https://cdn.example/site.css">
        <script src="https://cdn.example/app.js"></script>
        </head><body>
        <img src="https://cdn.example/pixel.png">
        <script>
        var hls = "https:\/\/live.example.com\/hls\/abc123\/index.m3u8?token=xyz";
        var noExt = "https://live.example.com/hls/live/abc123";
        var backup = "https://backup.example.com/stream/9876";
        </script>
        </body></html>
    """.trimIndent()

    @Test
    fun `keeps hls mp4 flv and extension-less hls shapes`() {
        val found = SportStreamCandidates.candidates(page)
        assertTrue(found.any { it.contains("index.m3u8") })
        assertTrue(found.any { it.endsWith("/hls/live/abc123") })
        assertTrue(found.any { it.contains("/stream/9876") })
    }

    @Test
    fun `drops page assets`() {
        val found = SportStreamCandidates.candidates(page)
        assertTrue(found.none { it.endsWith(".css") || it.endsWith(".js") || it.endsWith(".png") })
    }

    @Test
    fun `m3u8 candidates sort ahead of everything else`() {
        val found = SportStreamCandidates.candidates(page)
        assertTrue(found.first().contains(".m3u8"))
    }

    @Test
    fun `duplicate urls are collapsed`() {
        val twice = """
            "https://cdn.example/a.m3u8" "https://cdn.example/a.m3u8"
        """.trimIndent()
        assertEquals(listOf("https://cdn.example/a.m3u8"), SportStreamCandidates.candidates(twice))
    }

    @Test
    fun `a page without media yields nothing`() {
        assertTrue(SportStreamCandidates.candidates("<html><body>No stream yet</body></html>").isEmpty())
    }
}
