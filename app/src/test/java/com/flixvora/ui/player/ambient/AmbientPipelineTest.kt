package com.flixvora.ui.player.ambient

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.exp

/**
 * The ambient effect is a chain of small numeric passes. These cover the passes themselves, which
 * is where a wrong constant turns a glow into a strobe or a black band.
 */
class AmbientPipelineTest {

    @Test
    fun `decimation averages a 3x3 block in linear light`() {
        val grey = 0xFF808080.toInt()
        val src = IntArray(96 * 54) { grey }
        val out = FloatArray(32 * 18 * 3)
        decimateToLinear(src, out)

        val expected = srgbToLinear(0x80)
        for (i in out.indices) {
            assertTrue("cell $i = ${out[i]}", abs(out[i] - expected) < 1e-5f)
        }
    }

    @Test
    fun `decimation mixes channels in linear light, not gamma`() {
        // Alternating red and blue rows: every 3x3 block holds two red rows and one blue row.
        // Mixing the encoded bytes would land on (2*255)/3 = 170; mixing in linear light must land
        // on 2/3 of full intensity, which encodes far brighter. A gamma mix dims saturated cuts.
        val src = IntArray(96 * 54) { i ->
            if ((i / 96) % 2 == 0) 0xFFFF0000.toInt() else 0xFF0000FF.toInt()
        }
        val out = FloatArray(32 * 18 * 3)
        decimateToLinear(src, out)

        assertEquals(2f / 3f, out[0], 1e-4f)
        assertEquals(0f, out[1], 1e-6f)
        assertEquals(1f / 3f, out[2], 1e-4f)
        assertTrue("linear mixing must beat a gamma average", linearToSrgb(out[0]) > 200)
    }

    @Test
    fun `box blur spreads a single hot cell without moving the total`() {
        val w = 8
        val h = 8
        val buf = FloatArray(w * h * 3)
        val scratch = FloatArray(w * h * 3)
        buf[(3 * w + 4) * 3] = 1f

        val before = buf.sum()
        boxBlurLinear(buf, scratch, w, h, radius = 1, passes = 1)
        val after = buf.sum()

        assertEquals("energy must be preserved", before, after, 1e-4f)
        assertTrue("the centre must dim", buf[(3 * w + 4) * 3] < 1f)
        assertTrue("a neighbour must light up", buf[(3 * w + 5) * 3] > 0f)
    }

    @Test
    fun `smoothing walks toward the target and stops at it`() {
        val current = floatArrayOf(0f, 0f, 0f)
        val target = floatArrayOf(1f, 0.5f, 0f)

        assertTrue(step(current, target, alpha = 0.5f))
        assertEquals(0.5f, current[0], 1e-6f)
        assertEquals(0.25f, current[1], 1e-6f)

        // Repeated steps converge and then report no movement, which is what parks the emitter.
        var moved = true
        var guard = 0
        while (moved && guard++ < 200) moved = step(current, target, alpha = 0.5f)

        assertEquals(1f, current[0], 1e-6f)
        assertEquals(0.5f, current[1], 1e-6f)
        assertFalse(step(current, target, alpha = 0.5f))
    }

    @Test
    fun `frame change detection ignores a still shot and catches a cut`() {
        val frame = IntArray(96 * 54) { 0xFF203040.toInt() }
        val same = frame.copyOf()
        assertEquals(0, meanAbsDiff(frame, same))

        val cut = IntArray(96 * 54) { 0xFFB0A090.toInt() }
        assertTrue(meanAbsDiff(cut, frame) >= FRAME_CHANGE_THRESHOLD)
    }

    @Test
    fun `encode applies the gain and keeps alpha opaque`() {
        val grid = floatArrayOf(1f, 1f, 1f)
        val out = IntArray(1)
        encodeToPixels(grid, out, gain = 0.28f)

        assertEquals(0xFF, (out[0] ushr 24) and 0xFF)
        val channel = (out[0] shr 16) and 0xFF
        assertTrue("a full-white frame must stay dim, not clip", channel in 120..160)
    }

    @Test
    fun `srgb round trip is lossless for every byte`() {
        for (b in 0..255) {
            val linear = srgbToLinear(b)
            assertEquals("byte $b", b, linearToSrgb(linear))
        }
    }

    @Test
    fun `a cut lands in a third of a second, not a second and a half`() {
        // 60 ms ticks through a 120 ms filter: 1 - exp(-0.5) = 0.393 per tick.
        val current = FloatArray(3)
        val target = floatArrayOf(0.9f, 0.4f, 0.1f)
        val alpha = 1f - exp(-60f / 120f)
        repeat(6) { step(current, target, alpha) }
        for (i in target.indices) {
            assertTrue("channel $i still ${current[i]}", abs(current[i] - target[i]) < 0.06f)
        }
    }

    @Test
    fun `a strobe cannot flash the room faster than the cap`() {
        val white = FloatArray(3) { 1f }
        val black = FloatArray(3)
        var luma = meanLuma(black)
        var previous = luma
        repeat(20) { i ->
            val grid = (if (i % 2 == 0) white else black).copyOf()
            luma = limitLumaSlew(grid, luma, dtMs = 60, maxRatePerSec = 1.8f)
            assertTrue("jumped by ${abs(luma - previous)}", abs(luma - previous) <= 0.1081f)
            previous = luma
        }
        assertTrue(luma in 0f..1f)
    }
}
