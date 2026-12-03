package com.flixvora.data.model

/**
 * One episode in the download sheet, with the tiers it can be fetched at.
 *
 * A season download needs a real answer per episode: which sizes are available and what each one
 * costs, so the sheet can show "720p · 350 MB" next to every episode and the user can tick the ones
 * they actually want instead of being handed the whole season.
 */
data class EpisodeDownloadRow(
    val season: Int,
    val episodeNumber: Int,
    val title: String,
    val tiers: List<DownloadTier> = emptyList(),
) {
    /** [tiers] is best-first, so the first entry is the largest one the source can serve. */
    val bestHeight: Int get() = tiers.firstOrNull()?.height ?: 0
}
