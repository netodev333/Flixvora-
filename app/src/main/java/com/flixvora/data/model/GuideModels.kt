package com.flixvora.data.model

/**
 * One published programme on a live channel.
 *
 * Only filled when the channel payload actually carries a schedule; the
 * catalogue usually ships channel metadata without programmes, in which case
 * the guide stays empty and the UI says so.
 */
data class GuideEntry(
    val title: String,
    val startMs: Long,
    val endMs: Long,
)
