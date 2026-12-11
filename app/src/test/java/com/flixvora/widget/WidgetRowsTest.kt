package com.flixvora.widget

import com.flixvora.data.ProfileType
import com.flixvora.data.local.HistoryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The widget draws on the launcher, where the app's own filters do not run, and it builds its
 * rows on the binder thread. These cases pin both the copy and the profile rule.
 */
class WidgetRowsTest {

    private fun entity(
        id: String = "movie_1",
        name: String = "Blue Hour",
        isTvShow: Boolean = false,
        season: Int = 0,
        episode: Int = 0,
        seeTime: Long = 0L,
        totalTime: Long = 0L
    ) = HistoryEntity(
        id = id,
        subjectId = id,
        name = name,
        poster = "https://cdn.example/$id.jpg",
        isTvShow = isTvShow,
        season = season,
        episode = episode,
        seeTime = seeTime,
        totalTime = totalTime
    )

    @Test
    fun a_movie_row_shows_only_the_progress() {
        val rows = WidgetRows.from(listOf(entity(seeTime = 1_200, totalTime = 2_400)), emptySet())
        assertEquals("50% watched", rows.single().detail)
    }

    @Test
    fun an_episode_row_carries_its_season_and_episode() {
        val rows = WidgetRows.from(
            listOf(entity(isTvShow = true, season = 2, episode = 7, seeTime = 300, totalTime = 600)),
            emptySet()
        )
        assertEquals("S2 E7 · 50% watched", rows.single().detail)
    }

    @Test
    fun an_unknown_duration_reads_as_zero_instead_of_dividing_by_zero() {
        val rows = WidgetRows.from(listOf(entity(seeTime = 5_000, totalTime = 0)), emptySet())
        assertEquals("0% watched", rows.single().detail)
    }

    @Test
    fun progress_never_exceeds_a_hundred_percent() {
        val rows = WidgetRows.from(listOf(entity(seeTime = 9_000, totalTime = 1_000)), emptySet())
        assertEquals("100% watched", rows.single().detail)
    }

    @Test
    fun a_restricted_title_never_reaches_the_launcher() {
        val rows = WidgetRows.from(
            listOf(entity(id = "adult_1"), entity(id = "safe_1")),
            restrictedIds = setOf("adult_1")
        )
        assertEquals(listOf("safe_1"), rows.map { it.subjectId })
    }

    @Test
    fun the_widget_row_keeps_the_poster_for_the_offline_cache() {
        val row = WidgetRows.from(listOf(entity(id = "movie_9")), emptySet()).single()
        assertTrue(row.posterUrl.endsWith("movie_9.jpg"))
        assertEquals("Blue Hour", row.title)
    }

    @Test
    fun the_widget_always_renders_the_safe_rule() {
        val hidden = WidgetRows.from(listOf(entity(id = "adult_1")), setOf("adult_1"), ProfileType.SAFE)
        val shown = WidgetRows.from(listOf(entity(id = "adult_1")), setOf("adult_1"), ProfileType.ADULT)
        assertEquals(0, hidden.size)
        assertEquals(1, shown.size)
    }
}
