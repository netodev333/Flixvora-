package com.flixvora.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Sizes shown in the download sheet have to follow the chosen format, which means every tier of
 * every episode is costed from the same rule. These cases pin that rule.
 */
class DownloadTierSizeTest {

    @Test
    fun `an unknown total size yields no number at all`() {
        val row = EpisodeDownloadRow(
            season = 1,
            episodeNumber = 1,
            title = "Pilot",
            tiers = listOf(DownloadTier("1080p", 1080, 0L), DownloadTier("720p", 720, 0L)),
        )
        assertEquals(0L, row.tiers.first().sizeBytes)
        assertEquals(1080, row.bestHeight)
    }

    @Test
    fun `the best tier is the tallest one`() {
        val row = EpisodeDownloadRow(
            season = 2,
            episodeNumber = 7,
            title = "Finale",
            tiers = listOf(DownloadTier("1080p", 1080, 1_400L), DownloadTier("480p", 480, 300L)),
        )
        assertEquals(1080, row.bestHeight)
        assertEquals(1_400L, row.tiers.first().sizeBytes)
    }

    @Test
    fun `a tier list survives being built from a single stream`() {
        // What the catalogue actually answers: one stream, a ladder, one size.
        val stream = StreamItem(
            quality = "1080p",
            url = "https://example.test/v.m3u8",
            resolutionsRaw = "480,720,1080",
            sizeRaw = "1000000",
        )
        val top = stream.heights.max()
        val tiers = stream.heights.map { height ->
            DownloadTier(
                label = "${height}p",
                height = height,
                sizeBytes = estimateTierSize(stream.sizeBytes, height, top),
            )
        }
        assertEquals(listOf("1080p", "720p", "480p"), tiers.map { it.label })
        assertTrue(tiers.all { it.sizeBytes > 0 })
        assertEquals(stream.sizeBytes, tiers.first().sizeBytes)
        assertTrue(tiers[1].sizeBytes < tiers[0].sizeBytes)
        assertTrue(tiers[2].sizeBytes < tiers[1].sizeBytes)
    }

    @Test
    fun `scaling is monotonic and never invents a size`() {
        val total = 1_000_000L
        assertEquals(total, estimateTierSize(total, 1080, 1080))
        assertTrue(estimateTierSize(total, 720, 1080) < total)
        assertTrue(estimateTierSize(total, 720, 1080) > estimateTierSize(total, 480, 1080))
        assertEquals(0L, estimateTierSize(0L, 720, 1080))
        assertEquals(0L, estimateTierSize(total, 0, 1080))
    }
}
