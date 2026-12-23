package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The gradient is only as good as these numbers: too strict and every show glows grey, too loose
 * and a white title card turns the whole player pink.
 */
class ArtworkPaletteTest {

    private fun pixels(vararg colors: Int, repeat: Int = 40): IntArray =
        IntArray(colors.size * repeat) { colors[it / repeat] }

    private fun argb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b

    @Test
    fun `a red poster glows red`() {
        val colors = ArtworkPalette.from(pixels(argb(190, 30, 40)))
        assertNotNull(colors)
        val (hue, saturation, _) = ArtworkPalette.toHsv(colors!!.primary)
        assertTrue("hue $hue should be red", hue < 20f || hue > 340f)
        assertTrue("saturation $saturation", saturation > 0.5f)
    }

    @Test
    fun `black letterboxing and white text do not decide the colour`() {
        val poster = pixels(
            argb(0, 0, 0),
            argb(255, 255, 255),
            argb(20, 90, 200),
            repeat = 100,
        )
        val colors = ArtworkPalette.from(poster)!!
        val (hue, _, _) = ArtworkPalette.toHsv(colors.primary)
        assertTrue("hue $hue should be blue", hue in 190f..250f)
    }

    @Test
    fun `a grey still has no colour to show`() {
        assertNull(ArtworkPalette.from(pixels(argb(120, 120, 120), argb(70, 72, 74))))
        assertNull(ArtworkPalette.from(IntArray(0)))
    }

    @Test
    fun `the second colour is a different light, not a copy`() {
        val colors = ArtworkPalette.from(
            pixels(argb(200, 40, 40), argb(40, 200, 60), repeat = 60)
        )!!
        val (hueA, _, _) = ArtworkPalette.toHsv(colors.primary)
        val (hueB, _, _) = ArtworkPalette.toHsv(colors.secondary)
        val distance = kotlin.math.abs(hueA - hueB)
        val circular = minOf(distance, 360f - distance)
        assertTrue("hues $hueA and $hueB are too close", circular > 40f)
    }

    @Test
    fun `the deep shade is darker than the primary`() {
        val colors = ArtworkPalette.from(pixels(argb(180, 60, 200)))!!
        val (_, _, primaryValue) = ArtworkPalette.toHsv(colors.primary)
        val (_, _, deepValue) = ArtworkPalette.toHsv(colors.deep)
        assertTrue("$deepValue should be under $primaryValue", deepValue < primaryValue)
    }

    @Test
    fun `every show gets its own fallback colour`() {
        val a = ArtworkPalette.fallback("tt0111161")
        val b = ArtworkPalette.fallback("tt0068646")
        assertEquals(a, ArtworkPalette.fallback("tt0111161"))
        assertTrue("two ids should not share a colour", a.primary != b.primary)
        val (_, saturation, value) = ArtworkPalette.toHsv(a.primary)
        assertTrue(saturation > 0.5f && value > 0.5f)
    }

    @Test
    fun `hsv round trips`() {
        listOf(argb(255, 0, 0), argb(0, 128, 255), argb(12, 200, 90), argb(240, 240, 20)).forEach { color ->
            val (h, s, v) = ArtworkPalette.toHsv(color)
            val back = ArtworkPalette.hsvToArgb(h, s, v)
            // Float hue through integer channels: a channel may land a step off, never more.
            listOf(16, 8, 0).forEachIndexed { shift, channel ->
                val expected = (color shr channel) and 0xFF
                val actual = (back shr channel) and 0xFF
                assertTrue("channel $shift: $actual vs $expected", kotlin.math.abs(expected - actual) <= 2)
            }
        }
    }
}
