package com.flixvora.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Sizes sit next to every format in the download sheet, so the text has to be honest: a tier with
 * no advertised size shows nothing rather than "0 B".
 */
class FormatDownloadSizeTest {

    @Test
    fun `gigabytes keep one decimal`() {
        assertEquals("1.5 GB", formatDownloadSize((1.5 * 1024 * 1024 * 1024).toLong()))
        assertEquals("1.0 GB", formatDownloadSize(1024L * 1024 * 1024))
    }

    @Test
    fun `megabytes drop the decimal`() {
        assertEquals("824 MB", formatDownloadSize(824L * 1024 * 1024))
        assertEquals("350 MB", formatDownloadSize(350L * 1024 * 1024))
    }

    @Test
    fun `small sizes stay in kilobytes`() {
        assertEquals("640 KB", formatDownloadSize(640L * 1024))
        assertEquals("1 KB", formatDownloadSize(1024))
    }

    @Test
    fun `an unknown size says nothing at all`() {
        assertEquals("", formatDownloadSize(0L))
        assertEquals("", formatDownloadSize(-5L))
    }
}
