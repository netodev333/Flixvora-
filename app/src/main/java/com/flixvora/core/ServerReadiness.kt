package com.flixvora.core

/**
 * Waits for the on-device proxy to accept connections before the first catalogue
 * call.
 *
 * `start()` binds the socket on a background coroutine, so a cold start could
 * fire the first request into a port nobody was listening on and report a
 * connection error for a server that came up milliseconds later.
 */
object ServerReadiness {

    const val DEFAULT_TIMEOUT_MS = 3_000L
    const val DEFAULT_INTERVAL_MS = 100L

    /**
     * Polls [canConnect] until it returns true or the budget runs out. Returns
     * whether the server answered, so callers can surface a real error instead
     * of guessing.
     */
    fun await(
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        intervalMs: Long = DEFAULT_INTERVAL_MS,
        sleep: (Long) -> Unit = { Thread.sleep(it) },
        now: () -> Long = { System.currentTimeMillis() },
        canConnect: () -> Boolean
    ): Boolean {
        if (runCatching(canConnect).getOrDefault(false)) return true
        val deadline = now() + timeoutMs
        while (now() < deadline) {
            sleep(intervalMs)
            if (runCatching(canConnect).getOrDefault(false)) return true
        }
        return false
    }
}
