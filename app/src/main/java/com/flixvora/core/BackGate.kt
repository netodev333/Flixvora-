package com.flixvora.core

/**
 * One gesture pops one layer.
 *
 * Predictive back can hand the same press to the app twice (once when the gesture starts, once when
 * it completes), and a repeated delivery used to read as "the user pressed back again" - which is
 * how a single back from a title could close the app instead of returning to the feed.
 */
object BackGate {

    /** Two pops closer than this are one gesture. */
    const val GESTURE_GAP_MS = 250L

    fun isRepeat(nowMs: Long, lastPopMs: Long): Boolean =
        lastPopMs != 0L && nowMs - lastPopMs in 0 until GESTURE_GAP_MS
}
