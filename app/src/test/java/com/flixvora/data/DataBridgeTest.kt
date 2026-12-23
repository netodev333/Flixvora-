package com.flixvora.data

import com.flixvora.data.model.EpisodeInfo
import com.flixvora.data.model.MovieSubject
import com.flixvora.data.model.ResourceDetector
import com.flixvora.data.model.ResourceResolution
import com.flixvora.data.model.SeasonInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DataBridgeTest {

    @Test
    fun `maps a movie with real metadata`() {
        val movie = MovieSubject(
            id = "123456",
            name = "Test Movie",
            poster = "https://cdn/poster.jpg",
            description = "A real synopsis",
            rating = "8.2",
            year = "2024",
            genres = listOf("Action", "Drama"),
            isTvShow = false,
            duration = "2h 10m",
            dubs = listOf("Hindi", "Tamil"),
            cast = listOf(com.flixvora.data.model.CastMember("Lead Actor", "Hero"))
        )

        val title = DataBridge.movieSubjectToMediaTitle(movie)

        assertEquals(MediaCategory.MOVIE, title.category)
        assertEquals(2024, title.year)
        assertEquals("8.2", title.rating)
        assertEquals("2h 10m", title.duration)
        assertEquals("MovieBox", title.ottProvider)
        assertEquals(listOf("Action", "Drama"), title.genres)
        assertEquals(1, title.cast.size)
        assertEquals("Lead Actor", title.cast.first().name)
        // Original first, then every dub the title publishes.
        assertEquals(3, title.audioTracks.size)
        assertEquals("Original", title.audioTracks.first().language)
        assertTrue(title.audioTracks.first().isDefault)
        assertEquals(listOf("Hindi", "Tamil"), title.audioTracks.drop(1).map { it.language })
        assertTrue(title.seasons.isEmpty())
    }

    @Test
    fun `maps a series with real seasons and episodes`() {
        val series = MovieSubject(
            id = "777",
            name = "Test Series",
            poster = "https://cdn/series.jpg",
            isTvShow = true,
            totalSeasons = 1,
            seasonList = listOf(
                SeasonInfo(
                    season = 1,
                    episodeList = listOf(
                        EpisodeInfo(episode = 1, title = "Pilot", duration = "45m"),
                        EpisodeInfo(episode = 2, title = "Second", duration = "42m")
                    )
                )
            )
        )

        val title = DataBridge.movieSubjectToMediaTitle(series)

        assertEquals(MediaCategory.SERIES, title.category)
        assertEquals(1, title.seasons.size)
        assertEquals(2, title.seasons.first().episodes.size)
        assertEquals("Pilot", title.seasons.first().episodes.first().title)
        assertEquals("2 Episodes", title.duration)
    }

    @Test
    fun `marks anifam ids as anime provider`() {
        val anime = MovieSubject(
            id = "anifam_99",
            name = "Test Anime",
            poster = "https://cdn/anime.jpg",
            genres = listOf("Anime")
        )

        val title = DataBridge.movieSubjectToMediaTitle(anime)

        assertEquals(MediaCategory.ANIME, title.category)
        assertEquals("AniFam", title.ottProvider)
    }

    @Test
    fun `detail resource urls become fallback streams`() {
        val movie = MovieSubject(
            id = "1654274595068805784",
            name = "Avatar [Hindi]",
            poster = "",
            resourceDetectors = listOf(
                ResourceDetector(
                    resourceId = "2261855097166742456",
                    name = "Server 1",
                    downloadUrl = "https://macdn.hakunaymatata.com/resource/h265/real.mp4?Expires=1",
                    resolutionList = listOf(
                        ResourceResolution(
                            resolution = 1080,
                            resourceLink = "https://macdn.hakunaymatata.com/tran-audio/real-1080.mp4?Expires=1",
                            se = 0,
                            ep = 0,
                        )
                    )
                )
            )
        )

        val title = DataBridge.movieSubjectToMediaTitle(movie)

        assertEquals(listOf("2261855097166742456"), title.streamResourceIds)
        assertTrue(title.fallbackStreams.any { it.quality == "1080p" })
        assertTrue(title.fallbackStreams.all { it.url.startsWith("https://macdn.hakunaymatata.com/") })
    }

    @Test
    fun `dub detectors become audio tracks carrying their play-info resource id`() {
        val movie = MovieSubject(
            id = "4242",
            name = "Dubbed Movie",
            poster = "",
            dubs = listOf("Hindi"),
            resourceDetectors = listOf(
                ResourceDetector(resourceId = "dub_9001", name = "Hindi"),
                ResourceDetector(resourceId = "res_77", name = "Server 1"),
            ),
        )

        val title = DataBridge.movieSubjectToMediaTitle(movie)

        assertEquals("Original", title.audioTracks.first().language)
        assertEquals("", title.audioTracks.first().dubResourceId)
        val hindi = title.audioTracks.first { it.language == "Hindi" }
        assertEquals("dub_9001", hindi.dubResourceId)
    }
}
