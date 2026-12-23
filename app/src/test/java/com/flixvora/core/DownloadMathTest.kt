package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadMathTest {

    @Test
    fun `percent handles unknown totals`() {
        assertEquals(0, DownloadMath.percent(0, 0))
        assertEquals(0, DownloadMath.percent(500, 0))
        assertEquals(50, DownloadMath.percent(500, 1000))
        assertEquals(100, DownloadMath.percent(2000, 1000))
    }

    @Test
    fun `one honest chunk instead of six invented ones`() {
        val chunk = DownloadMath.singleChunk(
            totalBytes = 10L * 1024 * 1024,
            downloadedBytes = 5L * 1024 * 1024,
            completed = false
        )
        assertEquals(0, chunk.chunkIndex)
        assertEquals(0, chunk.startMb)
        assertEquals(10, chunk.endMb)
        assertEquals(5, chunk.downloadedMb)
        assertFalse(chunk.completed)
    }

    @Test
    fun `completed download fills the chunk`() {
        val chunk = DownloadMath.singleChunk(4L * 1024 * 1024, 1L * 1024 * 1024, completed = true)
        assertEquals(4, chunk.downloadedMb)
        assertTrue(chunk.completed)
    }

    @Test
    fun `downloaded bytes never exceed the reported size`() {
        val chunk = DownloadMath.singleChunk(2L * 1024 * 1024, 9L * 1024 * 1024, completed = false)
        assertEquals(2, chunk.downloadedMb)
        assertTrue(chunk.completed)
    }

    @Test
    fun `auto delete needs the toggle and 95 percent watched`() {
        assertFalse(AutoDeletePolicy.shouldDelete(false, 600_000, 600_000))
        assertFalse(AutoDeletePolicy.shouldDelete(true, 569_000, 600_000))
        assertTrue(AutoDeletePolicy.shouldDelete(true, 570_000, 600_000))
        assertTrue(AutoDeletePolicy.shouldDelete(true, 600_000, 600_000))
    }

    @Test
    fun `auto delete ignores unknown durations`() {
        assertFalse(AutoDeletePolicy.shouldDelete(true, 0, 0))
        assertFalse(AutoDeletePolicy.shouldDelete(true, 1000, -1))
    }
}
