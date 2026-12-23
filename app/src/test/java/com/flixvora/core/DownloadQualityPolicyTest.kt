package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadQualityPolicyTest {

    @Test
    fun `settings words map to a real play-info tier`() {
        assertEquals("1080p", DownloadQualityPolicy.apiQuality("Highest"))
        assertEquals("1080p", DownloadQualityPolicy.apiQuality("Auto"))
        assertEquals("480p", DownloadQualityPolicy.apiQuality("Lowest"))
        assertEquals("480p", DownloadQualityPolicy.apiQuality("Data saver"))
        assertEquals("1080p", DownloadQualityPolicy.apiQuality(""))
        assertEquals("1080p", DownloadQualityPolicy.apiQuality(null))
    }

    @Test
    fun `low and medium settings pick their own tiers instead of the default`() {
        assertEquals("480p", DownloadQualityPolicy.apiQuality("Low"))
        assertEquals("720p", DownloadQualityPolicy.apiQuality("Medium"))
        assertEquals("1080p", DownloadQualityPolicy.apiQuality("High"))
        assertEquals("720p", DownloadQualityPolicy.apiQuality("Medium", dataSaver = false))
        // Data saver still wins over an explicit high tier, but never over a lower one.
        assertEquals("480p", DownloadQualityPolicy.apiQuality("Medium", dataSaver = true))
        assertEquals("480p", DownloadQualityPolicy.apiQuality("Low", dataSaver = true))
    }

    @Test
    fun `sheet labels carrying a size keep their tier`() {
        assertEquals("720p", DownloadQualityPolicy.apiQuality("720p · 480 MB"))
        assertEquals("1080p", DownloadQualityPolicy.apiQuality("1080p"))
        assertEquals("480p", DownloadQualityPolicy.apiQuality("480P"))
    }

    @Test
    fun `bare heights are rounded to a known tier`() {
        assertEquals("1080p", DownloadQualityPolicy.apiQuality("1080"))
        assertEquals("1080p", DownloadQualityPolicy.apiQuality("1000"))
        assertEquals("480p", DownloadQualityPolicy.apiQuality("500"))
    }

    @Test
    fun `data saver caps a high choice but keeps a low one`() {
        assertEquals("480p", DownloadQualityPolicy.apiQuality("1080p", dataSaver = true))
        assertEquals("480p", DownloadQualityPolicy.apiQuality("Highest", dataSaver = true))
        assertEquals("360p", DownloadQualityPolicy.apiQuality("360p", dataSaver = true))
    }
}
