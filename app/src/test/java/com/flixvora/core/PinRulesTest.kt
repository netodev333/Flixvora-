package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The reported bug: the setup screen took 4-6 digits but the unlock dialog stopped at 4, so a
 * 6-digit PIN could be created and never entered again. Both screens now share these rules.
 */
class PinRulesTest {

    @Test
    fun `a six digit pin survives the input filter`() {
        assertEquals("654321", PinRules.normalize("654321"))
    }

    @Test
    fun `every length the setup screen accepts also validates for unlock`() {
        listOf("1234", "12345", "123456").forEach { pin ->
            assertTrue("$pin should be accepted", PinRules.isValid(PinRules.normalize(pin)))
        }
    }

    @Test
    fun `shorter than four digits and longer than six are rejected`() {
        assertFalse(PinRules.isValid("123"))
        assertFalse(PinRules.isValid(""))
        assertFalse(PinRules.isValid("1234567"))
        assertEquals("123456", PinRules.normalize("1234567"))
    }

    @Test
    fun `non digits never reach the field`() {
        assertEquals("1234", PinRules.normalize("12a3b4"))
    }

    @Test
    fun `a six digit pin verifies against its stored hash`() {
        val stored = PinPolicy.hash("246810", "salt", iterations = 1_000)
        assertTrue(PinPolicy.verify("246810", stored))
        assertFalse(PinPolicy.verify("24681", stored))
    }
}
