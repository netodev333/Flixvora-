package com.flixvora.core

/**
 * Owns one long-lived object (the on-device API proxy) for the whole process.
 *
 * The proxy used to be started in `MainActivity.onCreate` and stopped in
 * `onDestroy`, so every rotation killed the server, cancelled in-flight
 * catalogue requests and minted a new LAN token. Holding it here makes start
 * idempotent and keeps it alive across Activity recreation.
 *
 * A failed bind used to be invisible: the instance stayed cached, so every later
 * `acquire()` handed back a server that was not listening and nothing retried.
 */
class ServerLifecycle<T>(
    private val create: () -> T,
    private val start: (T) -> Boolean,
    private val stop: (T) -> Unit,
    private val isRunning: (T) -> Boolean = { true }
) {

    private var instance: T? = null

    /**
     * Returns a server that is listening, starting or restarting it as needed.
     * Returns null when the bind failed, so the next call can try again instead
     * of handing back a dead instance.
     */
    @Synchronized
    fun acquire(): T? {
        val existing = instance
        if (existing != null && isRunning(existing)) return existing
        if (existing != null) {
            // A stopped server keeps its cancelled scope: restart needs a fresh one.
            runCatching { stop(existing) }
            instance = null
        }
        val created = existing ?: create()
        if (!start(created)) return null
        instance = created
        return created
    }

    @Synchronized
    fun current(): T? = instance?.takeIf { isRunning(it) }

    @Synchronized
    fun release() {
        instance?.let { stop(it) }
        instance = null
    }
}
