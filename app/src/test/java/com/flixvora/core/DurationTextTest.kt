package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

class DurationTextTest {

    @Test
    fun `zero and negative are zero minutes`() {
        assertEquals("0 min", DurationText.fromMinutes(0))
        assertEquals("0 min", DurationText.fromMinutes(-5))
    }

    @Test
    fun `under an hour stays in minutes`() {
        assertEquals("1 min", DurationText.fromMinutes(1))
        assertEquals("45 min", DurationText.fromMinutes(45))
        assertEquals("59 min", DurationText.fromMinutes(59))
    }

    @Test
    fun `whole hours drop the minutes`() {
        assertEquals("1h", DurationText.fromMinutes(60))
        assertEquals("10h", DurationText.fromMinutes(600))
    }

    @Test
    fun `hours and minutes are padded`() {
        assertEquals("1h 05m", DurationText.fromMinutes(65))
        assertEquals("2h 30m", DurationText.fromMinutes(150))
    }
}
