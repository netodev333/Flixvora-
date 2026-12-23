package com.flixvora.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ServerReadinessTest {

    @Test
    fun `returns true without waiting when the port already answers`() {
        var sleeps = 0
        val ready = ServerReadiness.await(
            sleep = { sleeps++ },
            canConnect = { true }
        )
        assertTrue(ready)
        assertEquals(0, sleeps)
    }

    @Test
    fun `polls until the port accepts a connection`() {
        var attempts = 0
        var clock = 0L
        val ready = ServerReadiness.await(
            timeoutMs = 1_000L,
            intervalMs = 100L,
            sleep = { clock += it },
            now = { clock },
            canConnect = { ++attempts >= 4 }
        )
        assertTrue(ready)
        assertEquals(4, attempts)
    }

    @Test
    fun `gives up after the budget`() {
        var clock = 0L
        var attempts = 0
        val ready = ServerReadiness.await(
            timeoutMs = 300L,
            intervalMs = 100L,
            sleep = { clock += it },
            now = { clock },
            canConnect = { attempts++; false }
        )
        assertFalse(ready)
        assertTrue(attempts > 1)
    }

    @Test
    fun `a throwing probe counts as not ready`() {
        var clock = 0L
        val ready = ServerReadiness.await(
            timeoutMs = 200L,
            intervalMs = 100L,
            sleep = { clock += it },
            now = { clock },
            canConnect = { error("connection refused") }
        )
        assertFalse(ready)
    }

    private fun assertEquals(expected: Int, actual: Int) =
        org.junit.Assert.assertEquals(expected.toLong(), actual.toLong())
}
