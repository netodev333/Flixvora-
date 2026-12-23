package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinPolicyTest {

    @Test
    fun `hash and verify round trip with a cheap iteration count`() {
        val stored = PinPolicy.hash("1234", "somesalt", iterations = 1_000)
        assertTrue(PinPolicy.verify("1234", stored))
        assertFalse(PinPolicy.verify("4321", stored))
    }

    @Test
    fun `every allowed pin length round trips`() {
        // The setup screen accepts 4 to 6 digits, so verification must too.
        listOf("1234", "12345", "123456").forEach { pin ->
            val stored = PinPolicy.hash(pin, "salt", iterations = 1_000)
            assertTrue("$pin should verify", PinPolicy.verify(pin, stored))
            assertFalse(PinPolicy.verify(pin.dropLast(1), stored))
        }
    }

    @Test
    fun `stored format carries scheme, iterations and salt`() {
        val stored = PinPolicy.hash("1234", "abc123", iterations = 2_000)
        val parts = stored.split('$')
        assertEquals(4, parts.size)
        assertEquals("pbkdf2sha1", parts[0])
        assertEquals("2000", parts[1])
        assertEquals("abc123", parts[2])
    }

    @Test
    fun `same pin with different salts produces different hashes`() {
        val a = PinPolicy.hash("1234", PinPolicy.newSalt(), iterations = 1_000)
        val b = PinPolicy.hash("1234", PinPolicy.newSalt(), iterations = 1_000)
        assertNotEquals(a, b)
        assertTrue(PinPolicy.verify("1234", a))
        assertTrue(PinPolicy.verify("1234", b))
    }

    @Test
    fun `legacy unsalted sha256 still verifies`() {
        // Exactly the old on-device format: sha256("flixvora::" + pin).
        val legacy = java.security.MessageDigest.getInstance("SHA-256")
            .digest("flixvora::1234".toByteArray())
            .joinToString("") { "%02x".format(it) }
        assertTrue(PinPolicy.verify("1234", legacy))
        assertFalse(PinPolicy.verify("9999", legacy))
        assertTrue(PinPolicy.needsUpgrade(legacy))
    }

    @Test
    fun `salted hashes do not need an upgrade`() {
        assertFalse(PinPolicy.needsUpgrade(PinPolicy.hash("1234", iterations = 1_000)))
        assertFalse(PinPolicy.needsUpgrade(null))
    }

    @Test
    fun `blank or malformed stored values never verify`() {
        assertFalse(PinPolicy.verify("1234", null))
        assertFalse(PinPolicy.verify("1234", ""))
        assertFalse(PinPolicy.verify("1234", "pbkdf2sha1\$notanumber\$salt\$hash"))
    }

    @Test
    fun `limiter locks for 30 seconds after five wrong pins`() {
        var now = 0L
        val limiter = PinAttemptLimiter(clock = { now })
        repeat(4) { assertEquals(0L, limiter.registerFailure()) }
        assertEquals(30_000L, limiter.registerFailure())
        assertTrue(limiter.isLocked())
        now += 30_000L
        assertFalse(limiter.isLocked())
    }

    @Test
    fun `limiter escalates to five minutes after ten wrong pins`() {
        var now = 0L
        val limiter = PinAttemptLimiter(clock = { now })
        repeat(9) { limiter.registerFailure() }
        now += 30_000L
        assertEquals(300_000L, limiter.registerFailure())
        assertEquals(10, limiter.failureCount())
    }

    @Test
    fun `limiter restores a persisted lockout`() {
        var now = 1_000L
        val limiter = PinAttemptLimiter(
            clock = { now },
            initialFailures = 5,
            initialLockedUntil = now + 30_000L,
        )
        assertTrue(limiter.isLocked())
        assertEquals(5, limiter.failureCount())
        assertEquals(now + 30_000L, limiter.lockedUntilMs())
        now += 31_000L
        assertFalse(limiter.isLocked())
    }

    @Test
    fun `limiter reset clears the lockout`() {
        var now = 0L
        val limiter = PinAttemptLimiter(clock = { now })
        repeat(5) { limiter.registerFailure() }
        assertTrue(limiter.isLocked())
        limiter.reset()
        assertFalse(limiter.isLocked())
        assertEquals(0, limiter.failureCount())
    }
}
