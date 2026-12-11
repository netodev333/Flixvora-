package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinLockoutTest {

    @Test
    fun an_open_keypad_has_no_countdown() {
        assertNull(PinLockout.secondsLeft(0L))
        assertNull(PinLockout.secondsLeft(-1L))
    }

    @Test
    fun the_first_backoff_reads_as_half_a_minute() {
        assertEquals(30, PinLockout.secondsLeft(29_400L))
        assertEquals(1, PinLockout.secondsLeft(1L))
    }

    @Test
    fun the_second_backoff_reads_as_five_minutes() {
        assertEquals(300, PinLockout.secondsLeft(299_500L))
    }
}
