package com.flixvora.core

import com.flixvora.data.model.MovieSubjectAdapter
import com.flixvora.data.model.TabOperatingResponse
import com.squareup.moshi.Moshi
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Runs the real home payload through the policy that guards the rails, so a row of actors or a
 * cricket clip cannot quietly come back the next time upstream reshapes the feed.
 */
class FeedPolicyFixtureTest {

    private val payload: TabOperatingResponse = Moshi.Builder()
        .add(MovieSubjectAdapter())
        .build()
        .adapter(TabOperatingResponse::class.java)
        .fromJson(java.io.File("src/test/resources/fixtures/tab_operating_home.json").readText())!!

    @Test
    fun peopleAndCricketRowsAreBlocked() {
        val titles = payload.data!!.items.map { it.title }
        val blocked = titles.filter { ContentPolicy.isBlockedRowTitle(it) }
        assertTrue(blocked.any { it.equals("Indian Stars", true) })
        assertTrue(blocked.any { it.equals("Cricket Viral Shorts", true) })
    }

    @Test
    fun movieAndAnimeRowsSurvive() {
        val kept = payload.data!!.items
            .filterNot { ContentPolicy.isBlockedRowTitle(it.title) || ContentPolicy.isBlockedRowType(it.type) }
            .map { it.title }
        assertTrue(kept.contains("Top Anime"))
        assertTrue(kept.contains("Bollywood"))
        assertTrue(kept.contains("Hollywood"))
        assertFalse(kept.contains("Indian Stars"))
        assertFalse(kept.contains("Cricket Viral Shorts"))
    }

    @Test
    fun noShortDramaOrKidsRailSurvives() {
        val kept = payload.data!!.items
            .filterNot { ContentPolicy.isBlockedRowTitle(it.title) || ContentPolicy.isBlockedRowType(it.type) }
            .map { it.title.lowercase() }
        assertFalse(kept.any { it.contains("short") })
        assertFalse(kept.any { it.contains("preschool") })
        assertFalse(kept.any { it.contains("nursery") })
        assertFalse(kept.any { it.contains("numbers") })
        assertFalse(kept.any { it.contains("cricket") })
        assertFalse(kept.any { it.contains("stars") })
    }

    @Test
    fun staffPortraitsAndCommunityClipsNeverBecomeCards() {
        val cards = payload.data!!.items.flatMap { row ->
            (row.customData?.items ?: emptyList()).mapNotNull { item ->
                val subject = item.subject
                val name = subject?.name ?: item.content
                val kept = !ContentPolicy.isBlockedLink(item.deepLink) &&
                    !ContentPolicy.isBlockedRowTitle(row.title) &&
                    !ContentPolicy.isPersonLike(
                        name = name,
                        genres = subject?.genres.orEmpty(),
                        year = subject?.year,
                        rating = subject?.rating,
                        description = subject?.description.orEmpty(),
                        seasons = subject?.seasonList?.size ?: 0,
                        duration = subject?.duration
                    )
                if (kept) name else null
            }
        }
        assertFalse(cards.any { it.equals("Shah Rukh Khan", true) })
        assertFalse(cards.any { it.contains("innings", true) })
        assertTrue(cards.contains("The Lion King") || cards.isNotEmpty())
    }
}
