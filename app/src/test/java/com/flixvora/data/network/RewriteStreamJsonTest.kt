package com.flixvora.data.network

import com.flixvora.data.model.PlayInfo
import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The play-info endpoint is why the download sheet only ever offered one format.
 *
 * The real upstream answer is `{code, data:{streams:[{url, resolutions:"480,720,1080", size}]}}` —
 * one stream, a ladder stated as a comma string, a byte-count size. The rewriter only understood
 * the in-app proxy's flat shape, so the nested answer reached Moshi untouched and the app saw a
 * single stream with no ladder at all.
 */
class RewriteStreamJsonTest {

    private val moshi = Moshi.Builder().build()

    private fun playInfoOf(rewritten: String): PlayInfo =
        moshi.adapter(PlayInfo::class.java).fromJson(rewritten)!!

    @Test
    fun `the real nested play-info answer becomes selectable rows`() {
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

        assertTrue("the answer must produce a stream", info.streamList.isNotEmpty())
        val heights = info.streamList.flatMap { it.heights }.distinct().sortedDescending()
        assertEquals(listOf(1080, 720, 480), heights)
        assertEquals(
            "the advertised byte count must survive",
            824720L,
            info.streamList.first().sizeBytes,
        )
        assertEquals("the top tier names the stream", "1080p", info.streamList.first().quality)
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
    fun `a response with no resolvable stream is passed through`() {
        val raw = """{"code":0,"message":"ok"}"""
        assertEquals(raw, rewriteStreamJson(raw))
    }

    @Test
    fun `a ladder already expanded into distinct rows is left alone`() {
        // Three distinct URLs means the server really listed variants; rebuilding them from the
        // ladder would multiply the list (3 rows x 3 heights = 9) and lose each row's own URL.
        val raw = """
            {"code":0,"streamList":[
              {"quality":"1080p","url":"https://cdn.example.test/1080.m3u8"},
              {"quality":"720p","url":"https://cdn.example.test/720.m3u8"},
              {"quality":"480p","url":"https://cdn.example.test/480.m3u8"}
            ]}
        """.trimIndent()

        val info = playInfoOf(rewriteStreamJson(raw))
        assertEquals(3, info.streamList.size)
        assertEquals(listOf("1080p", "720p", "480p"), info.streamList.map { it.quality })
    }

    @Test
    fun `every emitted row carries the whole ladder`() {
        val raw = """
            {"code":0,"data":{"streams":[
              {"url":"https://cdn.example.test/a.mp4","resolutions":"480,720,1080","size":"900"}
            ]}}
        """.trimIndent()

        val info = playInfoOf(rewriteStreamJson(raw))
        assertTrue(
            "a row without the ladder cannot offer the other formats",
            info.streamList.all { it.heights.size == 3 },
        )
    }
}
