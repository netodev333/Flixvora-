package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageSizingTest {

    @Test
    fun `already small images decode at full size`() {
        assertEquals(1, ImageSizing.sampleSizeFor(200, 300, 240, 360))
        assertEquals(1, ImageSizing.sampleSizeFor(240, 360, 240, 360))
    }

    @Test
    fun `large posters are downsampled by powers of two`() {
        assertEquals(2, ImageSizing.sampleSizeFor(480, 720, 240, 360))
        assertEquals(4, ImageSizing.sampleSizeFor(960, 1440, 240, 360))
        assertEquals(4, ImageSizing.sampleSizeFor(1080, 1620, 240, 360))
        assertEquals(8, ImageSizing.sampleSizeFor(2160, 3240, 240, 360))
    }

    @Test
    fun `never returns zero and survives bad bounds`() {
        assertEquals(1, ImageSizing.sampleSizeFor(0, 0, 240, 360))
        assertEquals(1, ImageSizing.sampleSizeFor(-1, 100, 240, 360))
        assertEquals(1, ImageSizing.sampleSizeFor(1080, 1620, 0, 0))
        assertEquals(1, ImageSizing.sampleSizeFor(10, 10, 240, 360))
    }

    @Test
    fun `decoded size stays at or above the target`() {
        val source = 1080 to 1620
        val sample = ImageSizing.sampleSizeFor(source.first, source.second, 240, 360)
        assertEquals(true, source.first / sample >= 240)
        assertEquals(true, source.second / sample >= 360)
    }
}
