package com.flixvora.data.network

import com.flixvora.data.model.PlayInfo
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The play-info endpoint is the reason the download sheet only ever offered one format.
 *
 * Real upstream answers one stream and states the ladder in `resolutions`; the rewriter that turns
 * that into selectable rows only understood the in-app proxy's flat shape, so a nested answer went
 * through untouched and the app saw a single format. These cases pin both shapes.
 */
class RewriteStreamJsonTest {

    private val moshi = Moshi.Builder().build()

    private fun playInfoOf(rewritten: String): PlayInfo =
        moshi.adapter(PlayInfo::class.java).fromJson(rewritten)!!

    @Test
    fun `the real nested play-info answer becomes selectable rows`() {
        // Shape taken from the recorded fixture: `{code, data:{streams:[{url, resolutions, size}]}}`.
        val raw = """
            {"code":0,"message":"ok","data":{
              "title":"Test",
              "displayResolutions":"480,720,1080",
              "streams":[{
                "format":"MP4",
                "url":"https://cdn.example.test/v.mp4",
                "resolutions":"480,720,1080",
                "size":"824720"
              }]
            }}
        """.trimIndent()

        val info = playInfoOf(rewriteStreamJson(raw))

        assertTrue("the answer must produce streams", info.streamList.isNotEmpty())
        val heights = info.streamList.flatMap { it.heights }.distinct().sortedDescending()
        assertEquals(listOf(1080, 720, 480), heights)
        assertTrue(
            "every row must know the whole ladder so the sheet can offer the other formats",
            info.streamList.all { it.heights.size == 3 },
        )
    }

    @Test
    fun `the flat proxy answer still works`() {
        val raw = """
            {"code":0,"url":"https://cdn.example.test/live.m3u8","cookie":"cf=1",
             "resolutions":"480,720","subTitleList":[{"language":"English","url":"https://cdn.example.test/e.vtt"}]}
        """.trimIndent()

        val info = playInfoOf(rewriteStreamJson(raw))

        assertEquals(listOf(720, 480), info.streamList.first().heights)
        assertEquals("English", info.subTitleList.first().language)
    }

    @Test
    fun `a response with no resolvable stream is passed through, not crashed on`() {
        val raw = """{"code":0,"message":"ok"}"""
        assertEquals(raw, rewriteStreamJson(raw))
    }

    @Test
    fun `a ladder already expanded into rows is left alone`() {
        // Three rows means the server already listed real variants; rewriting them again would
        // multiply the list (3 rows × 3 heights = 9).
        val raw = """
            {"code":0,"streamList":[
              {"quality":"1080p","url":"https://cdn.example.test/1080.m3u8"},
              {"quality":"720p","url":"https://cdn.example.test/720.m3u8"},
              {"quality":"480p","url":"https://cdn.example.test/480.m3u8"}
            ]}
        """.trimIndent()

        val info = playInfoOf(rewriteStreamJson(raw))
        assertEquals(3, info.streamList.size)
        assertEquals(listOf(1080, 720, 480), info.streamList.map { it.heights.first() })
    }
}
