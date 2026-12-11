package com.flixvora.core

/**
 * Decides whether a playhead is worth a History row.
 *
 * The player reports position 0 as soon as a stream is opened, and again when it fails before the
 * first frame. Saving those reports put titles nobody watched into History at 0%.
 */
object HistoryGate {

    const val MIN_POSITION_MS = 5_000L

    fun shouldRecord(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0L && positionMs >= MIN_POSITION_MS
}
