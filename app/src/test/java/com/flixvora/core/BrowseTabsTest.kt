package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BrowseTabsTest {

    @Test
    fun `each chip maps to the catalogue tab it loads`() {
        assertEquals(BrowseTabs.MOVIES, BrowseTabs.tabIdFor("Movies"))
        assertEquals(BrowseTabs.WEB_SERIES, BrowseTabs.tabIdFor("Web Series"))
        assertEquals(BrowseTabs.ANIME, BrowseTabs.tabIdFor("Anime"))
    }

    @Test
    fun `an unknown chip still opens a real tab`() {
        assertEquals(BrowseTabs.MOVIES, BrowseTabs.tabIdFor("Trending"))
        assertEquals(BrowseTabs.MOVIES, BrowseTabs.tabIdFor(""))
    }
}
