package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Back must pop the screen the user can see. The browse screen is drawn over the
 * tab content, so it has to come before TAB and can never fall through to ROOT —
 * that fall-through is what made back exit the app from a visible screen.
 */
class BackStackTest {

    private fun layer(
        pinDialogOpen: Boolean = false,
        watchPartyOpen: Boolean = false,
        streamResolverOpen: Boolean = false,
        playerOpen: Boolean = false,
        detailOpen: Boolean = false,
        overlayOpen: Boolean = false,
        browseOpen: Boolean = false,
        tabIsHome: Boolean = true,
        searchActive: Boolean = false,
        homeFiltersActive: Boolean = false,
    ) = BackStack.topLayer(
        pinDialogOpen = pinDialogOpen,
        watchPartyOpen = watchPartyOpen,
        streamResolverOpen = streamResolverOpen,
        playerOpen = playerOpen,
        detailOpen = detailOpen,
        overlayOpen = overlayOpen,
        browseOpen = browseOpen,
        tabIsHome = tabIsHome,
        searchActive = searchActive,
        homeFiltersActive = homeFiltersActive
    )

    @Test
    fun `browse on home pops browse not the app`() {
        assertEquals(BackLayer.BROWSE, layer(browseOpen = true))
    }

    @Test
    fun `browse on another tab still pops browse first`() {
        assertEquals(BackLayer.BROWSE, layer(browseOpen = true, tabIsHome = false))
    }

    @Test
    fun `detail and player stay above browse`() {
        assertEquals(BackLayer.DETAIL, layer(browseOpen = true, detailOpen = true))
        assertEquals(BackLayer.PLAYER, layer(browseOpen = true, detailOpen = true, playerOpen = true))
    }

    @Test
    fun `dialogs stay on top of everything`() {
        val everything = layer(
            pinDialogOpen = true,
            watchPartyOpen = true,
            streamResolverOpen = true,
            playerOpen = true,
            detailOpen = true,
            browseOpen = true,
            tabIsHome = false,
            searchActive = true,
            homeFiltersActive = true
        )
        assertEquals(BackLayer.PIN_DIALOG, everything)
        assertEquals(BackLayer.WATCH_PARTY, layer(watchPartyOpen = true, streamResolverOpen = true, playerOpen = true))
        assertEquals(BackLayer.STREAM_RESOLVER, layer(streamResolverOpen = true, playerOpen = true))
        assertEquals(BackLayer.PLAYER, layer(playerOpen = true, detailOpen = true))
    }

    @Test
    fun `detail pops before the overlay it was opened from`() {
        assertEquals(BackLayer.DETAIL, layer(detailOpen = true, overlayOpen = true))
    }

    @Test
    fun `overlay pops before browse and the tab`() {
        assertEquals(BackLayer.OVERLAY, layer(overlayOpen = true, browseOpen = true, tabIsHome = false))
    }

    @Test
    fun `dialogs and the player pop before an overlay`() {
        assertEquals(BackLayer.PIN_DIALOG, layer(pinDialogOpen = true, overlayOpen = true))
        assertEquals(BackLayer.STREAM_RESOLVER, layer(streamResolverOpen = true, overlayOpen = true))
        assertEquals(BackLayer.PLAYER, layer(playerOpen = true, overlayOpen = true))
    }

    @Test
    fun `tab pops before home filters`() {
        assertEquals(BackLayer.TAB, layer(tabIsHome = false, searchActive = true, homeFiltersActive = true))
    }

    @Test
    fun `search and filters pop on home`() {
        assertEquals(BackLayer.HOME_FILTERS, layer(searchActive = true))
        assertEquals(BackLayer.HOME_FILTERS, layer(homeFiltersActive = true))
    }

    @Test
    fun `home root is the only layer that exits`() {
        assertEquals(BackLayer.ROOT, layer())
    }
}
