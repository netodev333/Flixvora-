package com.flixvora.core

import com.flixvora.data.DownloadChunk

/**
 * Download numbers the UI can trust.
 *
 * The Downloads card used to invent six parallel chunks out of a single
 * percentage, so a paused transfer animated segments that never existed. The
 * service downloads one stream, so one honest range is what we report.
 */
object DownloadMath {

    fun percent(downloadedBytes: Long, totalBytes: Long): Int {
        if (totalBytes <= 0L) return 0
        return ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
    }

    fun sizeMb(totalBytes: Long): Int =
        if (totalBytes <= 0L) 0 else ((totalBytes / (1024L * 1024L)).toInt()).coerceAtLeast(1)

    fun singleChunk(
        totalBytes: Long,
        downloadedBytes: Long,
        completed: Boolean
    ): DownloadChunk {
        val sizeMb = sizeMb(totalBytes)
        val doneMb = ((downloadedBytes / (1024L * 1024L)).toInt()).coerceIn(0, sizeMb)
        return DownloadChunk(
            chunkIndex = 0,
            startMb = 0,
            endMb = sizeMb,
            downloadedMb = if (completed) sizeMb else doneMb,
            completed = completed || doneMb >= sizeMb,
            speedMbps = 0f
        )
    }
}

/** "Auto-delete watched episodes" only deletes when the setting is on and the title is finished. */
object AutoDeletePolicy {

    const val WATCHED_PERCENT = 95

    fun shouldDelete(enabled: Boolean, positionMs: Long, durationMs: Long): Boolean {
        if (!enabled || durationMs <= 0L) return false
        val percent = (positionMs * 100) / durationMs
        return percent >= WATCHED_PERCENT
    }
}
