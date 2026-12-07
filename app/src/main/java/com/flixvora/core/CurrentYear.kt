package com.flixvora.core

import java.util.Calendar

/**
 * The current calendar year, without `java.time`.
 *
 * `LocalDate.now().year` needs API 26 and the app ships without core-library desugaring at
 * minSdk 24, so the "NEW" badge on the home rails crashed the screen on Android 7.
 */
object CurrentYear {
    fun now(): Int = Calendar.getInstance().get(Calendar.YEAR)

    /** True for a release from the previous year or later; the badge rule the rails use. */
    fun isRecent(year: Int, window: Int = 1): Boolean {
        if (year <= 0) return false
        return year >= now() - window
    }
}
