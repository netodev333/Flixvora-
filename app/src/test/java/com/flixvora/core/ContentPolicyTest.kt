package com.flixvora.core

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
        assertTrue(ContentPolicy.isBlockedSubject("2nd inning highlights | Pakistan vs Australia"))
        assertTrue(ContentPolicy.isBlockedSubject("IPL 2026 Final"))
        assertTrue(ContentPolicy.isBlockedSubject("Match 3 Odi Series 2026"))
        assertTrue(ContentPolicy.isBlockedSubject("Random Title", listOf("Sports")))
        assertTrue(ContentPolicy.isBlockedSubject("Random Title", listOf("Cricket")))
    }

    @Test
    fun realTitlesSurviveTheSportsCheck() {
        assertFalse(ContentPolicy.isBlockedSubject("Nosferatu"))
        assertFalse(ContentPolicy.isBlockedSubject("Kramer vs. Kramer"))
        assertFalse(ContentPolicy.isBlockedSubject("The Match"))
        assertFalse(ContentPolicy.isBlockedSubject("Black Clover", listOf("Anime", "Action")))
    }

    @Test
    fun personAndCommunityLinksAreBlocked() {
        assertTrue(ContentPolicy.isBlockedLink("oneroom://com.community.oneroom?type=/movie/staff&id=2096560681788000944"))
        assertTrue(ContentPolicy.isBlockedLink("oneroom://com.community.oneroom?type=/post/detailVideo&id=6466882231419259304"))
        assertFalse(ContentPolicy.isBlockedLink("oneroom://com.community.oneroom?type=/movie/detail&id=123"))
        assertFalse(ContentPolicy.isBlockedLink(null))
        assertFalse(ContentPolicy.isBlockedLink(""))
    }
}
