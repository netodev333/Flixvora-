package com.flixvora.ui.player

import com.flixvora.data.EpisodeItem
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.SeasonItem
import com.flixvora.ui.components.PlayerDoubleTap
import com.flixvora.ui.components.doubleTapAction
import com.flixvora.ui.components.nextEpisodeOf
import com.flixvora.ui.components.previousEpisodeOf
import com.flixvora.ui.components.swipeValue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The rules behind the player's gestures, kept out of the pointer callbacks so they can be pinned
 * without a device: which third a double tap landed in, how far a swipe moves a level, and which
 * episode "previous" means at the edges of a season.
 */
class PlayerGestureRulesTest {

    @Test
    fun doubleTapSplitsThePictureIntoThirds() {
        val width = 900
        assertEquals(PlayerDoubleTap.BACK, doubleTapAction(0f, width))
        assertEquals(PlayerDoubleTap.BACK, doubleTapAction(299f, width))
        assertEquals(PlayerDoubleTap.TOGGLE, doubleTapAction(300f, width))
        assertEquals(PlayerDoubleTap.TOGGLE, doubleTapAction(450f, width))
        assertEquals(PlayerDoubleTap.TOGGLE, doubleTapAction(600f, width))
        assertEquals(PlayerDoubleTap.FORWARD, doubleTapAction(601f, width))
        assertEquals(PlayerDoubleTap.FORWARD, doubleTapAction(899f, width))
    }

    @Test
    fun swipeUpFromHalfCoversMostOfTheRangeInOneScreenHeight() {
        // 1000 px of travel over a 1000 px picture is 1.4x the range, so it lands on the top.
        assertEquals(1f, swipeValue(0.5f, 1000f, 1000), 0.0001f)
        assertEquals(0.64f, swipeValue(0.5f, 100f, 1000), 0.0001f)
        assertEquals(0.5f, swipeValue(0.5f, 0f, 1000), 0.0001f)
    }

    @Test
    fun swipeClampsAtBothEnds() {
        assertEquals(0f, swipeValue(0.2f, -800f, 1000), 0.0001f)
        assertEquals(1f, swipeValue(0.9f, 800f, 1000), 0.0001f)
    }

    @Test
    fun swipeOnAZeroHeightSurfaceKeepsTheLevel() {
        assertEquals(0.4f, swipeValue(0.4f, 500f, 0), 0.0001f)
    }

    @Test
    fun previousEpisodeStaysInsideTheSeason() {
        val title = series()
        val previous = previousEpisodeOf(title, 1, 3)
        assertEquals(1, previous?.first)
        assertEquals(2, previous?.second?.number)
    }

    @Test
    fun previousEpisodeFromTheFirstOfASeasonWrapsToTheLastOfTheOneBefore() {
        val previous = previousEpisodeOf(series(), 2, 1)
        assertEquals(1, previous?.first)
        assertEquals(3, previous?.second?.number)
    }

    @Test
    fun previousEpisodeAtTheVeryStartIsNull() {
        assertNull(previousEpisodeOf(series(), 1, 1))
    }

    @Test
    fun previousEpisodeOfATitleWithNoSeasonsIsNull() {
        assertNull(previousEpisodeOf(series().copy(seasons = emptyList()), 1, 1))
    }

    private fun series() = MediaTitle(
        id = "s1",
        tmdbId = 1,
        title = "Pool Night",
        editorialTagline = "",
        category = MediaCategory.ANIME,
        year = 2026,
        duration = "26m",
        rating = "8.1",
        ageRating = "16+",
        quality = "1080p",
        genres = listOf("Mystery"),
        ottProvider = "Flixvora",
        synopsis = "",
        posterUrl = "",
        backdropUrl = "",
        seasons = listOf(
            SeasonItem(
                seasonNumber = 1,
                label = "Season 1",
                episodes = listOf(
                    EpisodeItem(1, "One", "26m", "", 0),
                    EpisodeItem(2, "Two", "26m", "", 0),
                    EpisodeItem(3, "Three", "26m", "", 0),
                ),
            ),
            SeasonItem(
                seasonNumber = 2,
                label = "Season 2",
                episodes = listOf(
                    EpisodeItem(1, "Back again", "26m", "", 0),
                ),
            ),
        ),
    )

    @Test
    fun aSessionThatNamesNoEpisodeStartsAtTheFirstOne() {
        // Play on a series with no saved position opens 0/0. Both buttons used to come out null
        // here, so the pair sat dimmed and did nothing.
        assertNull(previousEpisodeOf(series(), 0, 0))
        assertEquals(1, nextEpisodeOf(series(), 0, 0)?.first)
        assertEquals(2, nextEpisodeOf(series(), 0, 0)?.second?.number)
    }

    @Test
    fun aSingleSeasonTitleStillOffersItsSecondEpisode() {
        val oneSeason = series().copy(seasons = listOf(series().seasons.first()))
        assertEquals(2, nextEpisodeOf(oneSeason, 0, 0)?.second?.number)
        assertNull(previousEpisodeOf(oneSeason, 0, 0))
    }

    @Test
    fun theLastEpisodeOfTheLastSeasonHasNoNext() {
        val last = series().seasons.last()
        val lastNumber = last.episodes.last().number
        assertNull(nextEpisodeOf(series(), last.seasonNumber, lastNumber))
    }
}
