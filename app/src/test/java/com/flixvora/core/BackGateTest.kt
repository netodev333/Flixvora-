package com.flixvora.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackGateTest {

    @Test
    fun `the first press is never a repeat`() {
        assertFalse(BackGate.isRepeat(nowMs = 5_000L, lastPopMs = 0L))
    }

    @Test
    fun `a second delivery of the same gesture is swallowed`() {
        assertTrue(BackGate.isRepeat(nowMs = 5_100L, lastPopMs = 5_000L))
        assertTrue(BackGate.isRepeat(nowMs = 5_200L, lastPopMs = 5_000L))
    }

    @Test
    fun `a deliberate second press goes through`() {
        assertFalse(BackGate.isRepeat(nowMs = 5_400L, lastPopMs = 5_000L))
    }
}
