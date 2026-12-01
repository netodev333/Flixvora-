package com.flixvora.core

/**
 * Watch time for the rewards and profile stats.
 *
 * The screens printed raw minutes, so a long history read "600 min watched".
 */
object DurationText {

    fun fromMinutes(totalMinutes: Long): String {
        if (totalMinutes <= 0L) return "0 min"
        if (totalMinutes < 60L) return "$totalMinutes min"
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        if (minutes == 0L) return "${hours}h"
        return "${hours}h ${minutes.toString().padStart(2, '0')}m"
    }
}
