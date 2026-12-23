package com.flixvora.core.sfx

import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadFeedbackTest {

    private fun task(id: String, status: DownloadStatus) = DownloadTask(
        id = id,
        titleId = "t-$id",
        title = "Title $id",
        subtitle = "S1 E1",
        posterUrl = "",
        sizeMb = 300,
        progress = if (status == DownloadStatus.COMPLETED) 100 else 40,
        quality = "720p",
        status = status,
        chunks = emptyList(),
    )

    @Test
    fun `finishing a download announces it once`() {
        val before = listOf(task("a", DownloadStatus.DOWNLOADING))
        val after = listOf(task("a", DownloadStatus.COMPLETED))
        assertEquals(listOf(Sfx.DOWNLOAD_DONE), DownloadFeedback.events(before, after))
    }

    @Test
    fun `a failure is announced and a completion is not repeated`() {
        val before = listOf(task("a", DownloadStatus.COMPLETED), task("b", DownloadStatus.DOWNLOADING))
        val after = listOf(task("a", DownloadStatus.COMPLETED), task("b", DownloadStatus.FAILED))
        assertEquals(listOf(Sfx.DOWNLOAD_FAILED), DownloadFeedback.events(before, after))
    }

    @Test
    fun `progress ticks and pauses are silent`() {
        val before = listOf(task("a", DownloadStatus.DOWNLOADING))
        val after = listOf(task("a", DownloadStatus.PAUSED))
        assertTrue(DownloadFeedback.events(before, after).isEmpty())
    }

    @Test
    fun `the first snapshot never announces anything`() {
        // The list is empty on the very first emission: a completed download restored from disk
        // would otherwise chime on every app start.
        val after = listOf(task("a", DownloadStatus.COMPLETED), task("b", DownloadStatus.FAILED))
        assertTrue(DownloadFeedback.events(emptyList(), after).isEmpty())
    }

    @Test
    fun `a download that appears already finished is silent`() {
        val before = listOf(task("a", DownloadStatus.DOWNLOADING))
        val after = listOf(task("a", DownloadStatus.DOWNLOADING), task("new", DownloadStatus.COMPLETED))
        assertTrue(DownloadFeedback.events(before, after).isEmpty())
    }

    @Test
    fun `two downloads finishing together both sound`() {
        val before = listOf(task("a", DownloadStatus.DOWNLOADING), task("b", DownloadStatus.DOWNLOADING))
        val after = listOf(task("a", DownloadStatus.COMPLETED), task("b", DownloadStatus.COMPLETED))
        assertEquals(
            listOf(Sfx.DOWNLOAD_DONE, Sfx.DOWNLOAD_DONE),
            DownloadFeedback.events(before, after),
        )
    }
}
