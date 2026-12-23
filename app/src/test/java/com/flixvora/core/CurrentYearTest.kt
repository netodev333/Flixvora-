package com.flixvora.core

import java.util.Calendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrentYearTest {

    @Test
    fun `reads the calendar year on every API level`() {
        assertEquals(Calendar.getInstance().get(Calendar.YEAR), CurrentYear.now())
    }

    @Test
    fun `badges this year and last year`() {
        val thisYear = CurrentYear.now()
        assertTrue(CurrentYear.isRecent(thisYear))
        assertTrue(CurrentYear.isRecent(thisYear - 1))
    }

    @Test
    fun `does not badge older or unknown years`() {
        val thisYear = CurrentYear.now()
        assertFalse(CurrentYear.isRecent(thisYear - 2))
        assertFalse(CurrentYear.isRecent(0))
    }
}
