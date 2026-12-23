package com.flixvora.core

/**
 * When the buffering spinner may cover the picture.
 *
 * A language swap or a seek buffers for a fraction of a second; showing a spinner for that reads
 * as "the player broke" and, worse, the old code could leave it on screen for the whole film
 * because the flag was re-created with the new stream after the player had already reported READY.
 */
object PlaybackSpinner {

    /** Buffers shorter than this are not worth covering a playing picture. */
    const val DELAY_MS = 600L

    fun shouldShow(buffering: Boolean, error: String?, waitedMs: Long): Boolean =
        buffering && error == null && waitedMs >= DELAY_MS
}
