package com.flixvora.core

import java.util.Locale

/**
 * Sizes for the storage meter and download rows.
 *
 * Sizes were printed as whole megabytes, so a 4 GB download read "4096 MB".
 */
object ByteSize {

    private const val MB_PER_GB = 1024

    /** Formats a size that is already in whole megabytes. */
    fun fromMb(mb: Int): String {
        if (mb < MB_PER_GB) return "$mb MB"
        val gb = mb.toDouble() / MB_PER_GB
        val text = String.format(Locale.US, "%.1f", gb)
        // "4.0 GB" reads worse than "4 GB"; keep one decimal only when it says something.
        val trimmed = if (text.endsWith(".0")) text.dropLast(2) else text
        return "$trimmed GB"
    }

    fun fromBytes(bytes: Long): String = fromMb((bytes / (1024L * 1024L)).toInt())

    /** Sizes are unknown until the download is resolved; 0 means "not known yet". */
    fun fromMbOrNull(mb: Int): String? = if (mb > 0) fromMb(mb) else null
}
