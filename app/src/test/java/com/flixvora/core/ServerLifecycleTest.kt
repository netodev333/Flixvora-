package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ServerLifecycleTest {

    private class FakeServer(val id: Int) {
        var starts = 0
        var stops = 0
        var running = false
    }

    private fun lifecycle(startResult: () -> Boolean = { true }):
        Pair<ServerLifecycle<FakeServer>, MutableList<FakeServer>> {
        val created = mutableListOf<FakeServer>()
        var next = 0
        val holder = ServerLifecycle(
            create = { FakeServer(next++).also { created += it } },
            start = { server ->
                server.starts++
                server.running = startResult()
                server.running
            },
            stop = { server ->
                server.stops++
                server.running = false
            },
            isRunning = { it.running }
        )
        return holder to created
    }

    @Test
    fun `acquire starts the server exactly once`() {
        val (holder, created) = lifecycle()
        val first = holder.acquire()
        val second = holder.acquire()
        assertSame(first, second)
        assertEquals(1, created.size)
        assertEquals(1, first?.starts)
    }

    @Test
    fun `current is null until acquired`() {
        val (holder, _) = lifecycle()
        assertNull(holder.current())
        holder.acquire()
        assertEquals(0, holder.current()?.id)
    }

    @Test
    fun `release stops once and allows a fresh server`() {
        val (holder, created) = lifecycle()
        val first = holder.acquire()
        holder.release()
        assertEquals(1, first?.stops)
        assertNull(holder.current())
        val second = holder.acquire()
        assertEquals(2, created.size)
        assertEquals(1, second?.starts)
    }

    @Test
    fun `releasing twice does not double stop`() {
        val (holder, _) = lifecycle()
        val server = holder.acquire()
        holder.release()
        holder.release()
        assertEquals(1, server?.stops)
    }

    @Test
    fun `a failed bind is not cached and the next acquire retries`() {
        var succeed = false
        val created = mutableListOf<FakeServer>()
        val holder = ServerLifecycle(
            create = { FakeServer(created.size).also { created += it } },
            start = { server ->
                server.starts++
                server.running = succeed
                server.running
            },
            stop = { it.stops++ },
            isRunning = { it.running }
        )

        assertNull(holder.acquire())
        assertNull(holder.current())

        succeed = true
        val retried = holder.acquire()
        assertNotNull(retried)
        assertSame(retried, holder.current())
        // The dead instance is dropped, so the retry builds a fresh one.
        assertEquals(2, created.size)
        assertEquals(1, retried?.starts)
    }

    @Test
    fun `a server that stopped is restarted instead of returned dead`() {
        val (holder, _) = lifecycle()
        val server = holder.acquire()
        // The accept loop died: the instance is alive but no longer listening.
        server?.running = false
        val again = holder.acquire()
        assertSame(server, again)
        assertEquals(2, again?.starts)
        assertEquals(1, again?.stops)
    }
}
