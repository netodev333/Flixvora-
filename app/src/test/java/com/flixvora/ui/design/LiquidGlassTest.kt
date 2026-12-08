package com.flixvora.ui.design

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LiquidGlassTest {

    private fun fullscreen(width: Int, height: Int, color: Int) = IntArray(width * height) { color }

    @Test
    fun `blur spreads a bright pixel over its neighbours`() {
        val width = 9
        val height = 9
        val pixels = fullscreen(width, height, 0xFF000000.toInt())
        pixels[4 * width + 4] = 0xFFFFFFFF.toInt()
        val scratch = IntArray(pixels.size)

        boxBlur(pixels, scratch, width, height, radius = 2)

        val centre = pixels[4 * width + 4]
        val neighbour = pixels[4 * width + 5]
        assertTrue("centre should darken", (centre and 0xFF) < 0xFF)
        assertTrue("light should reach the neighbour", (neighbour and 0xFF) > 0)
        assertEquals("alpha survives the blur", 0xFF, (centre ushr 24))
        assertTrue("far corner stays black", (pixels[0] and 0xFF) == 0)
    }

    @Test
    fun `blur keeps a flat colour flat`() {
        val pixels = fullscreen(6, 6, 0xFF3366CC.toInt())
        val scratch = IntArray(pixels.size)

        boxBlur(pixels, scratch, 6, 6, radius = 3)

        assertTrue(pixels.all { it == 0xFF3366CC.toInt() })
    }

    @Test
    fun `luminance runs from black to white`() {
        assertEquals(0f, averageLuminance(fullscreen(8, 8, 0xFF000000.toInt())), 0.001f)
        assertEquals(1f, averageLuminance(fullscreen(8, 8, 0xFFFFFFFF.toInt())), 0.001f)
        assertEquals(0f, averageLuminance(IntArray(0)), 0.001f)
    }

    @Test
    fun `the specular spot rests on the selected slot`() {
        assertEquals(1f / 6f, glassLightFraction(0, 3), 0.0001f)
        assertEquals(0.5f, glassLightFraction(1, 3), 0.0001f)
        assertEquals(5f / 6f, glassLightFraction(2, 3), 0.0001f)
        assertEquals(0.5f, glassLightFraction(0, 0), 0.0001f)
        assertEquals(5f / 6f, glassLightFraction(9, 3), 0.0001f)
    }
}
