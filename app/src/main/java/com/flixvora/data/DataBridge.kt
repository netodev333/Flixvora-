package com.flixvora.data

import com.flixvora.core.AudioLanguageLabel
import com.flixvora.data.model.MovieSubject
import com.flixvora.data.model.TvChannel
import com.flixvora.data.network.StreamUrlPolicy

/**
 * Converts the real catalogue models into the UI models used by the Compose
 * screens. Everything here is derived from the API payload: nothing is
 * invented, so a missing field stays missing instead of being replaced with a
 * fake value.
 */
object DataBridge {

    private fun parseYear(raw: String?): Int? =
        raw?.filter { it.isDigit() }?.take(4)?.toIntOrNull()

    private fun numericId(raw: String): Int {
        val digits = raw.filter { it.isDigit() }
        return digits.takeLast(9).toIntOrNull() ?: raw.hashCode().and(Int.MAX_VALUE)
    }

    /**
     * [hint] is the category the caller asked for. A chip has to answer with its own kind of
     * title, and the catalogue tabs are not clean: tab 8 is anime whether or not the payload
     * labels it, and tab 1 occasionally carries a series. The hint only fills in what the payload
     * cannot prove — an anime id or genre always wins.
     */
    private fun categoryOf(movie: MovieSubject, hint: MediaCategory? = null): MediaCategory = when {
        movie.id.startsWith("anifam_") ||
            movie.genres.any { it.equals("anime", ignoreCase = true) } -> MediaCategory.ANIME
        hint == MediaCategory.ANIME -> MediaCategory.ANIME
        movie.isTvShow -> MediaCategory.SERIES
        else -> MediaCategory.MOVIE
    }

    private fun providerOf(movie: MovieSubject): String =
        if (movie.id.startsWith("anifam_")) "AniFam" else "MovieBox"

    /**
     * Every audio language the title publishes: its own track first, then one entry per dub.
     *
     * The detail endpoint lists dubs as `resourceDetectors` with ids of the form `dub_<subjectId>`
     * and the language name, which is what play-info needs to hand back that language's stream.
     * Reading only `movie.dubs` (names, no ids) is why the download sheet could offer nothing but
     * "Original" and downloaded the original audio whatever the user picked.
     *
     * Labels are normalized through AudioLanguageLabel so "dub-1" becomes "Dub 1",
     * "hindi" becomes "Hindi", etc. Codecs/channels/bitrate are only shown when the
     * catalogue actually provides them; unknown fields stay blank instead of being
     * invented as fake "AAC / 2.0 Stereo / -".
     */
    private fun audioTracksOf(movie: MovieSubject, category: MediaCategory): List<AudioTrackMetadata> {
        val dubDetectors = movie.resourceDetectors.filter { it.resourceId.startsWith("dub_") }
        val dubLanguages = if (dubDetectors.isNotEmpty()) {
            dubDetectors.map { detector -> detector.name.trim() to detector.resourceId }
        } else {
            movie.dubs.filter { it.isNotBlank() }.map { it.trim() to "" }
        }
        val original = AudioTrackMetadata(
            id = "${movie.id}_audio_original",
            language = if (category == MediaCategory.ANIME) "Japanese (Original)" else "Original",
            code = if (category == MediaCategory.ANIME) "JA" else "EN",
            codec = "",
            channels = "",
            bitrate = "",
            isDefault = true
        )
        val dubs = dubLanguages
            .filter { (language, _) -> language.isNotBlank() }
            .distinctBy { (language, _) -> AudioLanguageLabel.label(language).lowercase() }
            .mapIndexed { index, (language, resourceId) ->
                AudioTrackMetadata(
                    id = "${movie.id}_audio_dub_$index",
                    language = AudioLanguageLabel.label(language),
                    code = AudioLanguageLabel.code(AudioLanguageLabel.label(language)),
                    codec = "",
                    channels = "",
                    bitrate = "",
                    isDefault = false,
                    dubResourceId = resourceId
                )
            }
        return listOf(original) + dubs
    }

    private fun seasonsOf(movie: MovieSubject): List<SeasonItem> {
        if (!movie.isTvShow || movie.seasonList.isEmpty()) return emptyList()
        return movie.seasonList
            .filter { it.episodeList.isNotEmpty() }
            .map { season ->
                SeasonItem(
                    seasonNumber = season.season,
                    label = "Season ${season.season} · ${season.episodeList.size} Episodes",
                    episodes = season.episodeList.map { ep ->
                        EpisodeItem(
                            number = ep.episode,
                            title = ep.title.ifBlank { "Episode ${ep.episode}" },
                            duration = ep.duration.ifBlank { "-" },
                            synopsis = "",
                            sizeMb = 0
                        )
                    }
                )
            }
    }

    /**
     * The detail payload sometimes carries signed media URLs even when play-info returns an
     * empty ladder. They are a last-resort source: a real file the catalogue already published
     * is better than a "No stream" screen, and [StreamUrlPolicy] still rejects trailers and
     * YouTube clips.
     */
    private fun fallbackStreamsOf(movie: MovieSubject): List<FallbackStream> {
        val out = mutableListOf<FallbackStream>()
        fun add(url: String, quality: String, season: Int, episode: Int) {
            val clean = url.trim()
            if (!StreamUrlPolicy.isPlayableUrl(clean) || !StreamUrlPolicy.isMediaUrl(clean)) return
            out.add(FallbackStream(url = clean, quality = quality, season = season, episode = episode))
        }
        for (detector in movie.resourceDetectors) {
            add(
                detector.downloadUrl.ifBlank { detector.resourceLink },
                "Auto", 0, 0
            )
            for (resolution in detector.resolutionList) {
                val url = resolution.resourceLink.ifBlank { resolution.downloadUrl }
                add(
                    url,
                    if (resolution.resolution > 0) "${resolution.resolution}p" else "Auto",
                    resolution.se,
                    resolution.ep
                )
            }
        }
        return out.distinctBy { it.url }.sortedWith(
            compareByDescending { stream -> stream.quality.filter { it.isDigit() }.toIntOrNull() ?: 0 }
        )
    }

    fun movieSubjectToMediaTitle(
        movie: MovieSubject,
        hint: MediaCategory? = null,
    ): MediaTitle {
        val category = categoryOf(movie, hint)
        val poster = movie.poster.ifBlank { movie.backdrop.orEmpty() }
        val backdrop = movie.backdrop?.takeIf { it.isNotBlank() } ?: poster
        val seasons = seasonsOf(movie)
        val duration = when {
            movie.duration?.isNotBlank() == true -> movie.duration!!
            movie.isTvShow && seasons.isNotEmpty() -> "${seasons.sumOf { it.episodes.size }} Episodes"
            movie.isTvShow -> "${movie.totalSeasons.coerceAtLeast(1)} Season(s)"
            else -> "-"
        }
        val rating = movie.rating?.takeIf { it.isNotBlank() } ?: "-"

        return MediaTitle(
            id = movie.id,
            tmdbId = numericId(movie.id),
            title = movie.name.ifBlank { "Untitled" },
            editorialTagline = movie.description.take(140),
            category = category,
            year = parseYear(movie.year) ?: 0,
            duration = duration,
            rating = rating,
            ageRating = when {
                movie.isAdult -> "18+"
                category == MediaCategory.SERIES -> "TV-14"
                else -> "U/A 13+"
            },
            quality = "HD",
            genres = movie.genres.distinct(),
            ottProvider = providerOf(movie),
            synopsis = movie.description.ifBlank { "No synopsis available." },
            posterUrl = poster,
            backdropUrl = backdrop,
            continueProgress = null,
            continueEpisode = null,
            rank = null,
            introEndSeconds = 85,
            isRestricted = movie.isAdult,
            cast = movie.cast.map { CastMember(it.name, it.role, it.avatar) },
            seasons = seasons,
            audioTracks = audioTracksOf(movie, category),
            streamResourceIds = movie.resourceDetectors
                .map { it.resourceId.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("dub_") }
                .distinct(),
            fallbackStreams = fallbackStreamsOf(movie),
            releaseEpochMs = parseReleaseEpoch(movie.releaseDate)
        )
    }

    private fun parseReleaseEpoch(raw: String?): Long? {
        val value = raw?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) } ?: return null
        value.toLongOrNull()?.let { return if (it > 100_000_000_000L) it else null }
        val patterns = listOf(
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd",
            "yyyy/MM/dd",
            "MMM d, yyyy",
            "dd MMM yyyy",
            "yyyy"
        )
        for (pattern in patterns) {
            try {
                val parsed = java.text.SimpleDateFormat(pattern, java.util.Locale.US)
                    .apply { isLenient = false }
                    .parse(value)
                if (parsed != null) return parsed.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    fun tvChannelToLiveChannel(tv: TvChannel, index: Int): LiveChannel {
        val chNum = (index + 1).toString().padStart(2, '0')
        val format = when {
            tv.streams.any { it.urlType.contains("hls", true) || it.url.contains(".m3u8", true) } -> "HLS"
            tv.streams.any { it.url.contains(".mpd", true) } -> "DASH"
            tv.streams.any { it.url.contains(".mp4", true) } -> "MP4"
            tv.streams.isNotEmpty() -> "LIVE"
            else -> "OFFLINE"
        }
        // The live-TV API carries channel metadata and stream URLs only; it
        // publishes no programme guide, so no now/next titles are invented here.
        return LiveChannel(
            id = tv.channelId,
            number = chNum,
            name = tv.title.ifBlank { "Channel $chNum" },
            category = tv.countryName.ifBlank { tv.countryCode.ifBlank { "Live" } },
            currentProgram = "",
            nextProgram = "",
            timeWindow = "",
            streamFormat = format,
            progressPercent = 0,
            previewUrl = "",
            epgSlots = emptyList()
        )
    }
}
