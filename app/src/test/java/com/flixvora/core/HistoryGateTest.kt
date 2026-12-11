package com.flixvora.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryGateTest {

    @Test
    fun `a failed stream that never started writes no history`() {
        assertFalse(HistoryGate.shouldRecord(0L, 7_200_000L))
        assertFalse(HistoryGate.shouldRecord(1_000L, 7_200_000L))
        assertFalse(HistoryGate.shouldRecord(4_999L, 7_200_000L))
    }

    @Test
    fun `real playback is recorded`() {
        assertTrue(HistoryGate.shouldRecord(5_000L, 7_200_000L))
        assertTrue(HistoryGate.shouldRecord(600_000L, 7_200_000L))
    }

    @Test
    fun `an unknown duration is not recorded`() {
        assertFalse(HistoryGate.shouldRecord(60_000L, 0L))
        assertFalse(HistoryGate.shouldRecord(60_000L, -1L))
    }
}
