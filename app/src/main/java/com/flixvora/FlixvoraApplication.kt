package com.flixvora

import android.app.Application
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.flixvora.cast.CastController
import com.flixvora.core.ServerLifecycle
import com.flixvora.core.ServerReadiness
import com.flixvora.core.sfx.FlixFeedback
import com.flixvora.data.network.LocalMovieBoxServer
import com.flixvora.data.network.UpstreamConfig
import com.flixvora.data.preferences.PreferencesManager
import com.flixvora.notify.FlixNotifier
import com.flixvora.notify.NotificationSyncWorker

class FlixvoraApplication : Application() {

    /**
     * The on-device catalogue proxy lives for the whole process.
     *
     * It used to be created in `MainActivity.onCreate` and stopped in
     * `onDestroy`, so rotating the phone killed the server, dropped every
     * in-flight catalogue request and invalidated the LAN token that a TV or
     * download was using.
     */
    private val apiServer = ServerLifecycle(
        create = { LocalMovieBoxServer(this, PORT) },
        start = { it.start() },
        stop = { it.stop() },
        isRunning = { it.isListening() }
    )

    val server: LocalMovieBoxServer?
        get() = apiServer.current()

    /**
     * Re-acquires the proxy. `acquire()` restarts a server whose bind failed, so
     * a port that was briefly busy no longer leaves the app without a catalogue
     * for the rest of the process.
     */
    fun ensureServer(): LocalMovieBoxServer? = apiServer.acquire()

    /**
     * Blocks until the proxy accepts connections, or the budget runs out.
     * Call from a background thread only.
     */
    fun awaitServerReady(timeoutMs: Long = ServerReadiness.DEFAULT_TIMEOUT_MS): Boolean {
        ensureServer()
        return ServerReadiness.await(timeoutMs) {
            java.net.Socket().use { socket ->
                socket.connect(java.net.InetSocketAddress("127.0.0.1", PORT), 300)
            }
            true
        }
    }

    override fun onCreate() {
        super.onCreate()
        FlixNotifier.ensureChannel(this)
        NotificationSyncWorker.schedule(this)
        applySavedLanguage()
        applyUpstreamOverrides()
        // Decoding the clips costs a MediaCodec setup per file, so the engine starts now and
        // preloads off the main thread instead of on the first tap.
        FlixFeedback.applySettings(PreferencesManager(this).sfxSettings)
        FlixFeedback.init(this)
        apiServer.acquire()
        CastController.attach(this)
    }

    /** Seeds the configurable upstream hosts before any request is made. */
    private fun applyUpstreamOverrides() {
        val prefs = PreferencesManager(this)
        UpstreamConfig.apply(
            apiHost = prefs.apiHostOverride.ifBlank { null },
            mediaHost = prefs.mediaHostOverride.ifBlank { null }
        )
    }

    /** Re-applies the language picked in Settings; no-op when it already matches. */
    private fun applySavedLanguage() {
        val tag = runCatching { PreferencesManager(this).appLanguage }.getOrDefault("")
        if (tag.isBlank()) return
        val current = AppCompatDelegate.getApplicationLocales().toLanguageTags()
        if (current == tag) return
        runCatching { AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag)) }
    }

    companion object {
        const val PORT = 3000
    }
}
