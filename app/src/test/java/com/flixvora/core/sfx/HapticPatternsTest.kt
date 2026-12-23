package com.flixvora.core.sfx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The haptic shapes are plain data, so their invariants can be checked here instead of by feel on
 * one phone: a malformed waveform either throws at the platform or buzzes at full strength.
 */
class HapticPatternsTest {

    @Test
    fun `every pattern is a valid waveform`() {
        FlixHaptic.entries.forEach { level ->
            HapticStrength.entries.forEach { strength ->
                val (timings, amplitudes) = HapticPatterns.of(level, strength)
                assertEquals("$level/$strength sizes", timings.size, amplitudes.size)
                assertEquals("$level/$strength opens with the delay", 0, amplitudes[0])
                assertEquals("$level/$strength starts at zero delay", 0L, timings[0])
                timings.forEach { assertTrue("$level/$strength negative timing", it >= 0L) }
                // A zero amplitude is a gap between pulses, not a mistake.
                amplitudes.forEach {
                    assertTrue("$level/$strength amplitude in range", it in 0..HapticPatterns.MAX_AMPLITUDE)
                }
                assertTrue("$level/$strength has no pulse", amplitudes.any { it > 0 })
            }
        }
    }

    @Test
    fun `no pattern outlasts a gesture`() {
        FlixHaptic.entries.forEach { level ->
            HapticStrength.entries.forEach { strength ->
                val total = HapticPatterns.totalMs(level, strength)
                assertTrue("$level/$strength is $total ms", total in 1..400)
            }
        }
    }

    @Test
    fun `strength scales the amplitude without clipping the shape`() {
        FlixHaptic.entries.forEach { level ->
            val light = HapticPatterns.of(level, HapticStrength.LIGHT).second.max()
            val medium = HapticPatterns.of(level, HapticStrength.MEDIUM).second.max()
            val strong = HapticPatterns.of(level, HapticStrength.STRONG).second.max()
            assertTrue("$level light < medium", light < medium)
            // Heavy already sits at the ceiling at Medium, so Strong may only match it there.
            assertTrue("$level medium <= strong", medium <= strong)
            assertTrue("$level strong clipped", strong <= HapticPatterns.MAX_AMPLITUDE)
        }
    }

    @Test
    fun `selection is the shortest pulse and heavy the longest single hit`() {
        val selection = HapticPatterns.totalMs(FlixHaptic.SELECTION, HapticStrength.MEDIUM)
        val light = HapticPatterns.totalMs(FlixHaptic.LIGHT, HapticStrength.MEDIUM)
        val heavy = HapticPatterns.totalMs(FlixHaptic.HEAVY, HapticStrength.MEDIUM)
        assertTrue(selection < light)
        assertTrue(light < heavy)
    }

    @Test
    fun `result patterns are multi-pulse so they read as more than a tap`() {
        listOf(FlixHaptic.SUCCESS, FlixHaptic.WARNING, FlixHaptic.ERROR).forEach { level ->
            val timings = HapticPatterns.of(level, HapticStrength.MEDIUM).first
            assertTrue("$level needs two or more pulses", timings.size >= 4)
        }
    }

    @Test
    fun `strength parsing falls back to medium`() {
        assertEquals(HapticStrength.STRONG, HapticStrength.parse("strong"))
        assertEquals(HapticStrength.LIGHT, HapticStrength.parse(" Light "))
        assertEquals(HapticStrength.MEDIUM, HapticStrength.parse(null))
        assertEquals(HapticStrength.MEDIUM, HapticStrength.parse("ludicrous"))
    }

    @Test
    fun `settings keep the chosen strength`() {
        val settings = SfxSettings.DEFAULT.copy(hapticStrength = HapticStrength.STRONG)
        assertEquals(HapticStrength.STRONG, settings.hapticStrength)
        assertEquals(HapticStrength.MEDIUM, SfxSettings.DEFAULT.hapticStrength)
    }
}
