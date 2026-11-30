package com.flixvora.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.flixvora.service.PlaybackMediaSessionService

/**
 * Binds to [PlaybackMediaSessionService] so audio keeps playing (with the system media
 * notification) while the in-app player overlay is closed.
 */
object BackgroundAudio {

    /** One queued track: already-resolved stream URL plus the title shown on the lock screen. */
    data class Track(val url: String, val title: String, val headers: Map<String, String>)

    private var controller: MediaController? = null
    private var pendingRequest: (() -> Unit)? = null
    var isPlaying: Boolean = false
        private set

    fun play(
        context: Context,
        streamUrl: String,
        title: String,
        headers: Map<String, String>,
        playWhenReady: Boolean = true,
    ) {
        playQueue(context, listOf(Track(streamUrl, title, headers)), 0, playWhenReady)
    }

    /**
     * Hands a whole queue to the media session, so the lock-screen and headset controls can
     * skip tracks instead of only pausing the one item that was pushed.
     */
    fun playQueue(
        context: Context,
        tracks: List<Track>,
        startIndex: Int,
        playWhenReady: Boolean = true,
    ) {
        val playable = tracks.filter { it.url.isNotBlank() }
        if (playable.isEmpty()) return
        playable.forEach { StreamHeaderRegistry.remember(it.url, it.headers) }
        val start = startIndex.coerceIn(0, playable.lastIndex)
        withController(context) { ctrl ->
            ctrl.setMediaItems(
                playable.map { PlaybackMediaSessionService.buildMediaItem(it.url, it.title) },
                start,
                0L,
            )
            ctrl.prepare()
            ctrl.playWhenReady = playWhenReady
            isPlaying = playWhenReady
        }
    }

    fun toggle() {
        controller?.let { ctrl ->
            if (ctrl.isPlaying || ctrl.playWhenReady) {
                ctrl.pause()
                isPlaying = false
            } else {
                ctrl.play()
                isPlaying = true
            }
        }
    }

    fun stop() {
        controller?.let { ctrl ->
            ctrl.stop()
            ctrl.clearMediaItems()
        }
        isPlaying = false
    }

    fun release() {
        controller?.release()
        controller = null
        isPlaying = false
    }

    private fun withController(context: Context, block: (MediaController) -> Unit) {
        controller?.let {
            block(it)
            return
        }
        pendingRequest = { controller?.let(block) }
        val appContext = context.applicationContext
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackMediaSessionService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener(
            {
                controller = runCatching { future.get() }.getOrNull()
                controller?.addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(playing: Boolean) {
                        isPlaying = playing
                    }
                })
                pendingRequest?.invoke()
                pendingRequest = null
            },
            androidx.core.content.ContextCompat.getMainExecutor(appContext),
        )
    }
}
