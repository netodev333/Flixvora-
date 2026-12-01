package com.flixvora.core

import kotlin.math.max

/**
 * Sample-size maths for widget and list thumbnails.
 *
 * `BitmapFactory` decoded posters at their stored size: a 1080x1620 poster for a
 * 120dp row is ~7 MB of ARGB_8888 heap, twelve of them per widget refresh.
 */
object ImageSizing {

    /** Largest power of two that keeps the decoded bitmap at or above the target. */
    fun sampleSizeFor(
        sourceWidth: Int,
        sourceHeight: Int,
        targetWidth: Int,
        targetHeight: Int
    ): Int {
        if (sourceWidth <= 0 || sourceHeight <= 0) return 1
        if (targetWidth <= 0 || targetHeight <= 0) return 1
        var sample = 1
        while (sourceWidth / (sample * 2) >= targetWidth && sourceHeight / (sample * 2) >= targetHeight) {
            sample *= 2
        }
        return max(1, sample)
    }
}
