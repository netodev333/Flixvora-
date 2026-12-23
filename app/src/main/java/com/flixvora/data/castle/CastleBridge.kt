package com.flixvora.data.castle

import com.flixvora.data.model.CastMember as FlixCastMember
import com.flixvora.data.model.CategorySection as FlixCategorySection
import com.flixvora.data.model.Episode as FlixEpisode
import com.flixvora.data.model.EpisodeInfo as FlixEpisodeInfo
import com.flixvora.data.model.MovieSubject as FlixMovieSubject
import com.flixvora.data.model.PlayInfo as FlixPlayInfo
import com.flixvora.data.model.ResourceDetector as FlixResourceDetector
import com.flixvora.data.model.SeasonInfo as FlixSeasonInfo
import com.flixvora.data.model.StreamItem as FlixStreamItem
import com.flixvora.data.model.SubtitleItem as FlixSubtitleItem

/**
 * Castle speaks the same catalogue model as Flixvora but in its own package. Keeping the
 * conversion in one file means the rest of the app only ever sees Flixvora models.
 */
object CastleBridge {

    fun subject(source: MovieSubject): FlixMovieSubject {
        val id = if (source.id.startsWith("castle_")) source.id else "castle_${source.id}"
        return FlixMovieSubject(
            id = id,
            name = source.name,
            poster = source.poster,
            description = source.description,
            rating = source.rating,
            year = source.year,
            genres = source.genres,
            isTvShow = source.isTvShow,
            totalSeasons = source.totalSeasons.coerceAtLeast(1),
            duration = source.duration,
            cast = source.cast.map { FlixCastMember(it.name, it.role, it.avatar) },
            dubs = source.dubs,
            seasonList = source.seasonList.map(::season),
            resourceDetectors = source.resourceDetectors.map {
                FlixResourceDetector(resourceId = it.resourceId, name = it.name)
            },
            blurHash = source.blurHash,
            averageHue = source.averageHue,
            backdrop = source.backdrop,
            releaseDate = null,
            isAdult = false,
            subjectType = if (source.isTvShow) 2 else 1,
        )
    }

    fun section(source: CategorySection): FlixCategorySection = FlixCategorySection(
        title = source.title,
        type = "SUBJECTS_MOVIE",
        items = source.items.map(::subject),
    )

    fun episode(source: Episode): FlixEpisode = FlixEpisode(
        episodeId = source.episodeId,
        title = source.title,
        episodeNumber = source.episodeNumber,
        seasonNumber = source.seasonNumber,
        duration = source.duration,
        stillPath = source.stillPath,
    )

    fun playInfo(source: PlayInfo): FlixPlayInfo = FlixPlayInfo(
        streamList = source.streamList.map {
            FlixStreamItem(
                quality = it.quality,
                url = it.url,
                sizeLabel = it.size,
                cookie = it.cookie,
            )
        },
        subTitleList = source.subTitleList.map {
            FlixSubtitleItem(language = it.language, url = it.url, format = it.format)
        },
    )

    private fun season(source: SeasonInfo): FlixSeasonInfo = FlixSeasonInfo(
        season = source.season,
        episodeList = source.episodeList.map {
            FlixEpisodeInfo(
                episode = it.episode,
                title = it.title,
                duration = it.duration,
                stillPath = it.stillPath,
            )
        },
        resolutions = source.resolutions,
        resolutionEpCounts = source.resolutionEpCounts,
    )
}
