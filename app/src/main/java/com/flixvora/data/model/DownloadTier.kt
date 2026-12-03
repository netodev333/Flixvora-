package com.flixvora.data.model

/**
 * One downloadable tier of a title: the label the sheet shows, the height it stands for, and what
 * it will cost in storage.
 *
 * The sheet used to work from a bare `List<String>` of labels, so it could not show a size per
 * tier and could not tell the queue which height to pin. Both live here now.
 *
 * [sizeBytes] is 0 when the catalogue published no size — the row then shows no number instead of
 * inventing one.
 */
data class DownloadTier(
    val label: String,
    val height: Int,
    val sizeBytes: Long = 0L,
)

/**
 * Scales a whole-stream size down to one rendition.
 *
 * Bitrate tracks pixel count, so the squared height ratio is the honest approximation available
 * without downloading every segment index. A zero total (the catalogue said nothing) stays zero so
 * the sheet shows no number rather than an invented one.
 */
fun estimateTierSize(totalBytes: Long, height: Int, topHeight: Int): Long {
    if (totalBytes <= 0L || height <= 0 || topHeight <= 0) return 0L
    if (height >= topHeight) return totalBytes
    val ratio = height.toDouble() / topHeight
    return (totalBytes * ratio * ratio).toLong()
}
