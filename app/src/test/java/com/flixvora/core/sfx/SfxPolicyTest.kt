package com.flixvora.core.sfx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The rules that decide whether a gesture is allowed to make a noise. */
class SfxPolicyTest {

    private val settings = SfxSettings.DEFAULT

    @Test
    fun `the same event is rate limited by its own gap`() {
        val policy = SfxPolicy()
        val gap = Sfx.RAIL_SWIPE.minGapMs
        assertTrue(policy.canPlay(Sfx.RAIL_SWIPE, 1_000, settings, phoneQuiet = false))
        policy.recordPlay(Sfx.RAIL_SWIPE, 1_000)
        assertFalse("inside the ${gap}ms rail gap", policy.canPlay(Sfx.RAIL_SWIPE, 1_000 + gap - 10, settings, false))
        assertTrue(policy.canPlay(Sfx.RAIL_SWIPE, 1_000 + gap, settings, phoneQuiet = false))
    }

    @Test
    fun `different events do not rate limit each other`() {
        val policy = SfxPolicy()
        policy.recordPlay(Sfx.TAP, 1_000)
        assertTrue(policy.canPlay(Sfx.TAB_TICK, 1_010, settings, phoneQuiet = false))
        assertFalse(policy.canPlay(Sfx.TAP, 1_010, settings, phoneQuiet = false))
    }

    @Test
    fun `a tap right after a longer sound is swallowed`() {
        val policy = SfxPolicy()
        policy.recordPlay(Sfx.DOWNLOAD_DONE, 5_000)
        assertFalse(policy.canPlay(Sfx.TAP, 5_050, settings, phoneQuiet = false))
        assertTrue(policy.canPlay(Sfx.TAP, 5_200, settings, phoneQuiet = false))
    }

    @Test
    fun `a non tap sound is not swallowed by the suppression window`() {
        val policy = SfxPolicy()
        policy.recordPlay(Sfx.DOWNLOAD_DONE, 5_000)
        assertTrue(policy.canPlay(Sfx.PIN_ERROR, 5_050, settings, phoneQuiet = false))
    }

    @Test
    fun `master switch, zero volume and muted group each silence an event`() {
        val policy = SfxPolicy()
        assertFalse(policy.canPlay(Sfx.TAP, 0, settings.copy(soundEnabled = false), phoneQuiet = false))
        assertFalse(policy.canPlay(Sfx.TAP, 0, settings.copy(volume = 0f), phoneQuiet = false))
        assertFalse(policy.canPlay(Sfx.TAP, 0, settings.withGroup(SfxGroup.TAPS, enabled = false), false))
        assertTrue(policy.canPlay(Sfx.DOWNLOAD_DONE, 0, settings.withGroup(SfxGroup.TAPS, enabled = false), false))
    }

    @Test
    fun `silent mode is honoured only when the user asked for it`() {
        val policy = SfxPolicy()
        assertFalse(policy.canPlay(Sfx.TAP, 0, settings, phoneQuiet = true))
        assertTrue(policy.canPlay(Sfx.TAP, 0, settings.copy(respectSilent = false), phoneQuiet = true))
    }

    @Test
    fun `light haptics are spaced out but success patterns are not`() {
        val policy = SfxPolicy()
        policy.recordVibrate(2_000)
        assertFalse(policy.canVibrate(FlixHaptic.LIGHT, 2_020, settings))
        assertFalse(policy.canVibrate(FlixHaptic.SELECTION, 2_020, settings))
        assertTrue(policy.canVibrate(FlixHaptic.LIGHT, 2_040, settings))
        assertTrue(policy.canVibrate(FlixHaptic.SUCCESS, 2_001, settings))
    }

    @Test
    fun `haptics can be switched off on their own`() {
        val policy = SfxPolicy()
        assertFalse(policy.canVibrate(FlixHaptic.HEAVY, 0, settings.copy(hapticsEnabled = false)))
    }

    @Test
    fun `group toggles round trip through storage`() {
        val muted = setOf(SfxGroup.SCROLL, SfxGroup.ALERTS)
        val encoded = SfxSettings.encodeGroups(muted)
        assertEquals(muted, SfxSettings.parseGroups(encoded))
        assertEquals(emptySet<SfxGroup>(), SfxSettings.parseGroups(null))
        assertEquals(emptySet<SfxGroup>(), SfxSettings.parseGroups("nonsense"))
    }

    @Test
    fun `volume is clamped instead of trusted`() {
        assertEquals(0f, SfxSettings.sanitizeVolume(-3f))
        assertEquals(1f, SfxSettings.sanitizeVolume(9f))
        assertEquals(SfxSettings.DEFAULT.volume, SfxSettings.sanitizeVolume(Float.NaN))
        assertEquals(0.25f, SfxSettings.sanitizeVolume(0.25f))
    }

    @Test
    fun `every event has a gap and a group`() {
        assertTrue(Sfx.TAP.isTapLike)
        assertTrue(Sfx.TAB_TICK.isTapLike)
        assertTrue(Sfx.TOGGLE.isTapLike)
        assertFalse(Sfx.DOWNLOAD_DONE.isTapLike)
        Sfx.entries.forEach { assertTrue("${it.name} has no gap", it.minGapMs > 0) }
        SfxGroup.entries.forEach { group ->
            assertTrue("$group has no event", Sfx.entries.any { it.group == group })
        }
    }
}
