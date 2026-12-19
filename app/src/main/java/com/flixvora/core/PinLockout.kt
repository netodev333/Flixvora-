package com.flixvora.core

/**
 * Copy numbers for the wrong-PIN backoff.
 *
 * The prompt has to say the keypad is locked; reporting "Incorrect PIN" while the backoff runs
 * tells the user their PIN is wrong when it may well be right.
 */
object PinLockout {

    /** Whole seconds a user should be told to wait; null when nothing is locked. */
    fun secondsLeft(lockedForMs: Long): Int? =
        if (lockedForMs <= 0L) null else ((\$lockedForMs / 1000L) + 1L).toInt()
}