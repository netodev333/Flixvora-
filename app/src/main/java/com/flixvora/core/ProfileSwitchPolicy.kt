package com.flixvora.core

import com.flixvora.data.ProfileType

/**
 * What tapping a profile has to do.
 *
 * Safe mode is never locked: a parent who leaves the app in Safe mode must be able to come back
 * to it without the PIN. Adult (18+) is the only locked profile, and when no PIN exists yet the
 * same tap has to create one — an 18+ catalogue that opens without a lock is not a lock.
 */
object ProfileSwitchPolicy {

    enum class Next { SWITCH, ASK_PIN, CREATE_PIN }

    fun next(current: ProfileType, target: ProfileType, hasPin: Boolean): Next = when {
        target == current -> Next.SWITCH
        target != ProfileType.ADULT -> Next.SWITCH
        hasPin -> Next.ASK_PIN
        else -> Next.CREATE_PIN
    }
}
