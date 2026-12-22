package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentPolicyTest {

    @Test
    fun peopleRowsAreDropped() {
        assertTrue(ContentPolicy.isPeopleRow("Indian Stars"))
        assertTrue(ContentPolicy.isPeopleRow("Popular Celebrities"))
        assertTrue(ContentPolicy.isPeopleRow("Cast & Crew"))
        assertTrue(ContentPolicy.isPeopleRow("Top Actors"))
        assertTrue(ContentPolicy.isPeopleRow("People you follow"))
    }

    @Test
    fun contentRowsSurviveThePeopleCheck() {
        assertFalse(ContentPolicy.isPeopleRow("Star Wars Collection"))
        assertFalse(ContentPolicy.isPeopleRow("Trending Movies"))
        assertFalse(ContentPolicy.isPeopleRow("Top Anime"))
        assertFalse(ContentPolicy.isPeopleRow(""))
    }

    @Test
    fun sportsRowsAndTitlesAreDropped() {
        assertTrue(ContentPolicy.isBlockedRowTitle("Cricket Viral Shorts"))
        assertTrue(ContentPolicy.isSportsText("2nd inning highlights | Pakistan vs Australia"))
        assertTrue(ContentPolicy.isSportsText("IPL 2026 Final"))
        assertTrue(ContentPolicy.isSportsText("Match 3 ODI Series 2026"))
        assertTrue(ContentPolicy.isSportsText("Kabbadi Semi Final"))
    }

    @Test
    fun realTitlesSurviveTheSportsCheck() {
        assertFalse(ContentPolicy.isSportsText("Nosferatu"))
        assertFalse(ContentPolicy.isSportsText("Kramer vs. Kramer"))
        assertFalse(ContentPolicy.isSportsText("The Match"))
        assertFalse(ContentPolicy.isSportsText("Black Clover"))
    }

    @Test
    fun shortDramaAndKidsRowsAreDropped() {
        assertTrue(ContentPolicy.isBlockedRowTitle("\uD83D\uDD25Hot Short TV"))
        assertTrue(ContentPolicy.isBlockedRowTitle("Short dramas"))
        assertTrue(ContentPolicy.isBlockedRowTitle("Preschool Songs & Early Learning"))
        assertTrue(ContentPolicy.isBlockedRowTitle("Hindi, English and Numbers"))
        assertTrue(ContentPolicy.isBlockedRowTitle("Nursery Rhymes"))
        assertTrue(ContentPolicy.isBlockedRowTitle("Kids Cartoons"))
        assertFalse(ContentPolicy.isBlockedRowTitle("Top Anime"))
        assertFalse(ContentPolicy.isBlockedRowTitle("Bollywood"))
    }

    @Test
    fun kidsSongsAndShortsAreOutOfScope() {
        assertTrue(ContentPolicy.isOutOfScope("Wheels on the Bus", listOf("Nursery Rhymes")))
        assertTrue(ContentPolicy.isOutOfScope("Five Little Ducks", listOf("Cartoon")))
        assertTrue(ContentPolicy.isOutOfScope("Hot Short TV: My Boss", emptyList()))
        assertFalse(ContentPolicy.isOutOfScope("Frozen", listOf("Animation", "Family")))
        assertFalse(ContentPolicy.isOutOfScope("Interstellar", listOf("Sci-Fi", "Drama")))
        assertFalse(ContentPolicy.isOutOfScope("Jujutsu Kaisen", listOf("Anime", "Action")))
        assertTrue(ContentPolicy.isOutOfScope("Baby Shark", emptyList(), subjectType = 5))
        assertFalse(ContentPolicy.isOutOfScope("Dune", listOf("Sci-Fi"), subjectType = 1))
    }

    @Test
    fun promoAndLiveRowTypesAreDropped() {
        assertTrue(ContentPolicy.isBlockedRowType("SPORT_LIVE"))
        assertTrue(ContentPolicy.isBlockedRowType("SINGLE_IMAGE"))
        assertTrue(ContentPolicy.isBlockedRowType("FILTER"))
        assertTrue(ContentPolicy.isBlockedRowType("BANNER"))
        assertFalse(ContentPolicy.isBlockedRowType("SUBJECTS_MOVIE"))
        assertFalse(ContentPolicy.isBlockedRowType("CUSTOM"))
        assertFalse(ContentPolicy.isBlockedRowType("RANKING_LIST_MULTI_TAB"))
    }

    @Test
    fun personAndCommunityLinksAreBlocked() {
        assertTrue(ContentPolicy.isBlockedLink("oneroom://com.community.oneroom?type=/movie/staff&id=2096560681788000944"))
        assertTrue(ContentPolicy.isBlockedLink("oneroom://com.community.oneroom?type=/post/detailVideo&id=6466882231419259304"))
        assertFalse(ContentPolicy.isBlockedLink("oneroom://com.community.oneroom?type=/movie/detail&id=123"))
        assertFalse(ContentPolicy.isBlockedLink(null))
        assertFalse(ContentPolicy.isBlockedLink(""))
    }

    @Test
    fun youtubeLinksAndTitlesAreOutOfScope() {
        assertTrue(ContentPolicy.isBlockedLink("https://www.youtube.com/watch?v=abc"))
        assertTrue(ContentPolicy.isBlockedLink("https://youtu.be/abc"))
        assertTrue(ContentPolicy.isYouTubeText("YouTube Music"))
        assertTrue(ContentPolicy.isOutOfScope("YouTube highlights"))
        assertTrue(ContentPolicy.isBlockedRowTitle("YouTube clips"))
        assertFalse(ContentPolicy.isBlockedLink("oneroom://com.community.oneroom?type=/movie/detail&id=123"))
        assertFalse(ContentPolicy.isOutOfScope("Interstellar", listOf("Sci-Fi")))
    }

    @Test
    fun portraitOnlyRecordsArePeople() {
        // What a staff item looks like after parsing: name + portrait, no metadata at all.
        assertTrue(ContentPolicy.isPersonLike("Shah Rukh Khan", emptyList(), null, null, ""))
        assertTrue(ContentPolicy.isPersonLike("2nd inning highlights", emptyList(), null, null, ""))
        // A real title always carries something.
        assertFalse(ContentPolicy.isPersonLike("Nosferatu", listOf("Horror"), null, null, ""))
        assertFalse(ContentPolicy.isPersonLike("Nosferatu", emptyList(), "2024", null, ""))
        assertFalse(ContentPolicy.isPersonLike("Nosferatu", emptyList(), null, "7.4", ""))
        assertFalse(ContentPolicy.isPersonLike("Nosferatu", emptyList(), null, null, "A gothic tale."))
        assertFalse(ContentPolicy.isPersonLike("Some Show", emptyList(), null, null, "", seasons = 2))
    }

    @Test
    fun dropPeopleKeepsTitlesAndRemovesPortraits() {
        val items = listOf(
            ContentPolicy.PersonShape("Shah Rukh Khan"),
            ContentPolicy.PersonShape("Deepika Padukone"),
            ContentPolicy.PersonShape("Nosferatu", listOf("Horror"), "2024", "7.4", "A gothic tale."),
            ContentPolicy.PersonShape("Dune: Part Two", listOf("Sci-Fi"), "2024", "8.6", "")
        )
        val kept = ContentPolicy.dropPeople(items) { it }
        assertEquals(listOf("Nosferatu", "Dune: Part Two"), kept.map { it.name })
    }

    @Test
    fun onlyFilmSeriesAndAnimeCategoriesReachTheUi() {
        assertTrue(ContentPolicy.isAllowedTitle("Interstellar", listOf("Sci-Fi"), "MOVIE"))
        assertTrue(ContentPolicy.isAllowedTitle("Jujutsu Kaisen", listOf("Anime"), "ANIME"))
        assertTrue(ContentPolicy.isAllowedTitle("The Bear", listOf("Drama"), "SERIES"))
        assertFalse(ContentPolicy.isAllowedTitle("Some Clip", listOf("Music"), "LIVE"))
        assertFalse(ContentPolicy.isAllowedTitle("Cricket highlights", listOf("Sports"), "MOVIE"))
        assertFalse(ContentPolicy.isAllowedTitle("YouTube compilation", listOf("Comedy"), "MOVIE"))
    }

    @Test
    fun clipsAndUnknownSubjectTypesAreOutOfScope() {
        assertTrue(ContentPolicy.isOutOfScope("IPL 2026 Final", listOf("Sports")))
        assertTrue(ContentPolicy.isOutOfScope("A clip", emptyList(), subjectType = 3))
        assertFalse(ContentPolicy.isOutOfScope("Dune", listOf("Sci-Fi"), subjectType = 2))
    }

    @Test
    fun animeTagWinsOverAnimationTag() {
        assertTrue(ContentPolicy.isCartoon(listOf("Animation", "Family")))
        assertFalse(ContentPolicy.isCartoon(listOf("Animation", "Anime")))
        assertFalse(ContentPolicy.isCartoon(listOf("Anime")))
    }

    @Test
    fun clipLikeIdsNeverReachACard() {
        assertTrue(ContentPolicy.isOutOfScopeId("post_123"))
        assertTrue(ContentPolicy.isOutOfScopeId("ugc_123"))
        assertTrue(ContentPolicy.isOutOfScopeId("sport_match_1"))
        assertTrue(ContentPolicy.isOutOfScopeId("tv_channel_9"))
        assertFalse(ContentPolicy.isOutOfScopeId("123456"))
        assertFalse(ContentPolicy.isOutOfScopeId("anifam_42"))
    }
}
