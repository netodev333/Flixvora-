package com.flixvora.cast

import android.content.Context
import android.util.Log
import com.flixvora.core.CastMediaPolicy
import com.flixvora.data.network.LocalMovieBoxServer
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadOptions
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastSession
import com.google.android.gms.cast.framework.SessionManagerListener
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import java.util.concurrent.CopyOnWriteArraySet

/**
 * Loads the playing title onto the Cast receiver and mirrors transport commands.
 *
 * The route button used to only connect to the device: the receiver stayed on its
 * idle screen while the phone kept playing, because nothing ever called
 * RemoteMediaClient.load(). The URL the receiver gets is the LAN proxy URL: it
 * cannot send the CDN Cookie or the app's User-Agent itself.
 */
object CastController {

    private const val TAG = "CastController"
    private const val PROXY_PORT = 3000

    /** What the receiver should load, including the position to start from. */
    private var pending: CastMediaPolicy.LoadRequest? = null

    @Volatile private var appContext: Context? = null
    @Volatile private var attached = false
    @Volatile private var lastCasting = false

    /** Guards [attach] so concurrent callers start the GMS probe only once. */
    private val attaching = java.util.concurrent.atomic.AtomicBoolean(false)

    private val listeners = CopyOnWriteArraySet<(Boolean) -> Unit>()

    private val sessionListener = object : SessionManagerListener<CastSession> {
        override fun onSessionStarted(session: CastSession, sessionId: String) = loadPending(session)

        override fun onSessionResumed(session: CastSession, wasSuspended: Boolean) = loadPending(session)

        override fun onSessionStartFailed(session: CastSession, error: Int) {
            Log.w(TAG, "Cast session failed to start: $error")
        }

        /**
         * Ending the session drops the pending request: the next connect must not
         * silently resume whatever was cast an hour ago.
         */
        override fun onSessionEnded(session: CastSession, error: Int) {
            pending = null
            appContext?.applicationContext?.let { context ->
                (context as? com.flixvora.FlixvoraApplication)?.server?.enableLan(false)
            }
            publish(false)
        }

        override fun onSessionStarting(session: CastSession) = Unit
        override fun onSessionEnding(session: CastSession) = Unit

        override fun onSessionSuspended(session: CastSession, reason: Int) {
            publish(false)
        }

        override fun onSessionResuming(session: CastSession, sessionId: String) = Unit
        override fun onSessionResumeFailed(session: CastSession, error: Int) = Unit
    }

    /**
     * Registers the listener once; safe to call from every Application start and from any thread.
     *
     * Both the availability probe and `CastContext.getSharedInstance()` are blocking binder
     * calls into Play Services. Called from `Application.onCreate` as this used to be, a broken
     * GMS holds the main thread until the ANR watchdog fires (F-16), so the work is moved off
     * the caller's thread and the app simply runs without Cast if it never succeeds.
     */
    fun attach(context: Context) {
        appContext = context.applicationContext
        if (attached) return
        if (!attaching.compareAndSet(false, true)) return
        val app = context.applicationContext
        Thread({
            try {
                attachBlocking(app)
            } catch (t: Throwable) {
                Log.w(TAG, "Cast unavailable: ${t.message}")
            } finally {
                attaching.set(false)
            }
        }, "cast-attach").start()
    }

    private fun attachBlocking(app: Context) {
        if (!playServicesUsable()) {
            Log.i(TAG, "Cast disabled: Google Play Services is missing or out of date")
            return
        }
        runCatching {
            CastContext.getSharedInstance(app)
                .sessionManager
                .addSessionManagerListener(sessionListener, CastSession::class.java)
            attached = true
        }.onFailure { Log.w(TAG, "Cast unavailable: ${it.message}") }
    }

    /**
     * The Cast stack lives in Play Services. On a de-Googled ROM every cast call ends in the
     * GMS error-resolution path, which is what used to crash the process (bug-audit F-10), so
     * ask before touching it.
     */
    private fun playServicesUsable(): Boolean = runCatching {
        GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(appContext ?: return@runCatching false) ==
            ConnectionResult.SUCCESS
    }.getOrDefault(false)

    /** Reports the current cast state immediately, then on every change. */
    fun addListener(listener: (Boolean) -> Unit) {
        listeners += listener
        listener(isCasting())
    }

    fun removeListener(listener: (Boolean) -> Unit) {
        listeners -= listener
    }

    private fun publish(casting: Boolean) {
        if (casting == lastCasting) return
        lastCasting = casting
        listeners.forEach { runCatching { it(casting) } }
    }

    /**
     * Remembers what is playing and loads it straight away when a receiver is
     * already connected, so tapping a title while casting does not require
     * re-picking the device.
     *
     * @return false when the media cannot be cast at all (offline file).
     */
    fun updateMedia(
        url: String,
        title: String,
        subtitle: String = "",
        headers: Map<String, String> = emptyMap(),
        positionMs: Long = 0L,
        durationMs: Long = 0L,
        isLive: Boolean = false
    ): Boolean {
        if (url.isBlank()) return false
        if (!CastMediaPolicy.isCastable(url)) {
            pending = null
            Log.d(TAG, "Not castable: $url")
            return false
        }
        val receiverUrl = receiverUrlFor(url, headers) ?: run {
            Log.w(TAG, "No LAN address; refusing to cast a stream the TV cannot reach")
            return false
        }
        pending = CastMediaPolicy.buildRequest(
            url = receiverUrl,
            title = title,
            subtitle = subtitle,
            headers = headers,
            positionMs = CastMediaPolicy.resumePositionMs(positionMs, durationMs, isLive)
        )
        currentSession()?.let { loadPending(it) }
        return true
    }

    /** Forgets the pending media without touching a live session. */
    fun clearPending() {
        pending = null
    }

    /** Keeps the start position in sync while the phone plays, before a device is picked. */
    fun updatePosition(positionMs: Long, durationMs: Long, isLive: Boolean) {
        val request = pending ?: return
        pending = request.copy(
            positionMs = CastMediaPolicy.resumePositionMs(positionMs, durationMs, isLive)
        )
    }

    /**
     * The receiver is a different device: it cannot reach 127.0.0.1 and cannot
     * send the CDN Cookie. Route it through the LAN proxy when the phone has an
     * address, otherwise hand over the raw URL so public streams still play.
     */
    private fun receiverUrlFor(url: String, headers: Map<String, String>): String? {
        val context = appContext ?: return null
        val wifiIp = LanAddress.currentIp(context) ?: return null
        (context.applicationContext as? com.flixvora.FlixvoraApplication)?.server?.enableLan(true)
        LocalMovieBoxServer.rememberCastCookie(url, CastMediaPolicy.cookieOf(headers))
        return CastMediaPolicy.receiverUrl(
            streamUrl = url,
            wifiIp = wifiIp,
            port = PROXY_PORT,
            cookie = "",
            token = LocalMovieBoxServer.lanToken()
        )
    }

    private fun currentSession(): CastSession? = runCatching {
        val context = appContext ?: return@runCatching null
        CastContext.getSharedInstance(context).sessionManager.currentCastSession
    }.getOrNull()

    private fun loadPending(session: CastSession) {
        val request = pending ?: return
        if (!CastMediaPolicy.shouldLoad(session.isConnected, request.url)) return
        val client = session.remoteMediaClient ?: return
        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
            putString(MediaMetadata.KEY_TITLE, request.title)
            if (request.subtitle.isNotBlank()) putString(MediaMetadata.KEY_SUBTITLE, request.subtitle)
        }
        val info = MediaInfo.Builder(request.url)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(request.contentType)
            .setMetadata(metadata)
            .build()
        val options = MediaLoadOptions.Builder()
            .setAutoplay(true)
            .setPlayPosition(request.positionMs)
            .build()
        client.load(info, options).setResultCallback { result ->
            if (result.status.isSuccess) {
                publish(true)
            } else {
                Log.w(TAG, "Receiver rejected ${request.title}: ${result.status.statusMessage}")
                publish(false)
            }
        }
    }

    /** A connected receiver counts as casting even while it buffers. */
    fun isCasting(): Boolean = runCatching {
        val session = currentSession() ?: return@runCatching false
        session.isConnected && session.remoteMediaClient != null
    }.getOrDefault(false)

    fun pause() {
        runCatching { currentSession()?.remoteMediaClient?.pause() }
    }

    fun play() {
        runCatching { currentSession()?.remoteMediaClient?.play() }
    }

    fun stopCasting() {
        runCatching { currentSession()?.remoteMediaClient?.stop() }
        pending = null
        appContext?.applicationContext?.let { context ->
            (context as? com.flixvora.FlixvoraApplication)?.server?.enableLan(false)
        }
        publish(false)
    }
}
