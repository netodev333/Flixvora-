package com.flixvora.ui.screens

import com.flixvora.data.EpisodeItem

/**
 * One download as the sheet describes it.
 *
 * The download sheet used to pass a bare quality string, so the audio language and the subtitle
 * choice had nowhere to live and were silently dropped. Keeping them together here means the
 * queue, the notification and the saved file all agree on what was asked for.
 */
data class DownloadRequest(
    /** Tier label the user picked ("1080p", "Auto · Best available"), or blank for the default. */
    val quality: String = "",
    /** Audio language to pin ("Hindi"), or blank to take whatever the source defaults to. */
    val audioLanguage: String = "",
    /**
     * Subtitle language to save next to the media, or blank for no subtitles. Blank is a real
     * choice — the sheet has an explicit "no subtitles" option, not just a missing one.
     */
    val subtitleLanguage: String = "",
    /** Series only: when true, every ticked episode of [season] is queued. */
    val wholeSeason: Boolean = false,
    val season: Int = 0,
    /** Series only, when [wholeSeason] is false: the single episode to fetch. */
    val episode: EpisodeItem? = null,
    /**
     * Series only: the episodes the user ticked, at the tier chosen for that episode.
     *
     * "Download the whole season" used to mean "all of it at one quality". The sheet now lists each
     * episode with its own tier rows and lets the user pick, so the selection has to travel with
     * the request: episode number -> tier label.
     */
    val selectedEpisodes: List<EpisodeSelection> = emptyList(),
) {
    /** One ticked episode and the tier chosen for it. */
    data class EpisodeSelection(
        val season: Int,
        val episodeNumber: Int,
        val title: String,
        val quality: String,
    )
}
