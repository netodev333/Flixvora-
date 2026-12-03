package com.flixvora.data.model

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Guards the one thing that kept the download sheet from offering more than one quality: the
 * catalogue returns a single stream and states its ladder in a comma-separated `resolutions`
 * string, plus a byte-count `size`. None of it used to be read.
 */
class StreamItemTiersTest {

    private val moshi = Moshi.Builder().build()

    /**
     * Parses a stream the way the network layer hands one over: as a member of `streamList`, which
     * is what [com.flixvora.data.model.PlayInfo] declares. Going through `fromJsonValue` on a bare
     * map would skip the type adapter's own null checks.
     */
    private fun parse(streamJson: String): StreamItem {
        val json = """{"streamList":[$streamJson],"subTitleList":[]}"""
        return moshi.adapter(com.flixvora.data.model.PlayInfo::class.java)
            .fromJson(json)!!.streamList.first()
    }

    @Test
    fun `comma separated resolutions become heights, best first`() {
        val stream = parse("""{"quality":"1080p","url":"https://x/v.m3u8","resolutions":"480,720,1080","size":"824720"}""")
        assertEquals(listOf(1080, 720, 480), stream.heights)
        assertEquals(824720L, stream.sizeBytes)
    }

    @Test
    fun `spaces and duplicates do not confuse the ladder`() {
        val stream = parse("""{"quality":"720p","url":"https://x/v.m3u8","resolutions":" 720 , 480 ,720 "}""")
        assertEquals(listOf(720, 480), stream.heights)
    }

    @Test
    fun `a stream with no resolutions list still yields its own tier`() {
        val stream = parse("""{"quality":"1080p","url":"https://x/v.m3u8"}""")
        assertEquals(listOf(1080), stream.heights)
        assertEquals(0L, stream.sizeBytes)
    }

    @Test
    fun `a human size label parses when the byte count is absent`() {
        val stream = parse("""{"quality":"720p","url":"https://x/v.m3u8","sizeLabel":"1.5 GB"}""")
        assertEquals((1.5 * 1024 * 1024 * 1024).toLong(), stream.sizeBytes)
    }

    @Test
    fun `garbage sizes degrade to unknown instead of throwing`() {
        val stream = parse("""{"quality":"480p","url":"https://x/v.m3u8","size":"not a number","resolutions":"abc"}""")
        assertEquals(0L, stream.sizeBytes)
        assertEquals(listOf(480), stream.heights)
    }

    @Test
    fun `sizes scale down with the tier`() {
        // The real fixture: one 824 KB stream advertising 480/720/1080. A 480p row must not claim
        // the whole stream's size.
        val stream = parse("""{"quality":"1080p","url":"https://x/v.m3u8","resolutions":"480,720,1080","size":"824720"}""")
        val sizes = stream.heights.map { height ->
            val top = stream.heights.max()
            if (height >= top) stream.sizeBytes
            else (stream.sizeBytes * (height.toDouble() / top) * (height.toDouble() / top)).toLong()
        }
        assertTrue("larger tiers must never be smaller", sizes.zipWithNext().all { it.first >= it.second })
        assertEquals(stream.sizeBytes, sizes.first())
        assertTrue("480p must be cheaper than 1080p", sizes.last() < sizes.first())
    }
}
