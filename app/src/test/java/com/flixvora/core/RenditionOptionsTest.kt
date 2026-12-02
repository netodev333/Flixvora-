package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RenditionOptionsTest {

    private fun variant(height: Int, audioGroup: String? = null, bandwidth: Long = 1_000_000) =
        HlsVariant(
            url = "https://cdn.example/$height/index.m3u8",
            bandwidth = bandwidth,
            width = height * 16 / 9,
            height = height,
            audioGroup = audioGroup,
        )

    @Test
    fun `single rendition master offers no fake choice`() {
        // AniFam ships exactly this ladder for most titles.
        assertTrue(RenditionOptions.selectable(listOf(variant(480))).isEmpty())
        assertTrue(RenditionOptions.labels(listOf(variant(480))).isEmpty())
    }

    @Test
    fun `multi rendition master is offered best first`() {
        val labels = RenditionOptions.labels(
            listOf(variant(480), variant(1080), variant(720))
        )
        assertEquals(listOf("1080p", "720p", "480p"), labels)
    }

    @Test
    fun `variants behind an external audio group are skipped`() {
        val labels = RenditionOptions.labels(
            listOf(variant(1080, audioGroup = "aac"), variant(720, audioGroup = "aac"), variant(480))
        )
        assertTrue(labels.isEmpty())
    }

    @Test
    fun `duplicate heights collapse to the higher bitrate`() {
        val selected = RenditionOptions.selectable(
            listOf(variant(720, bandwidth = 900_000), variant(720, bandwidth = 2_400_000), variant(360))
        )
        assertEquals(2, selected.size)
        assertEquals(2_400_000L, selected.first { it.height == 720 }.bandwidth)
    }
}
