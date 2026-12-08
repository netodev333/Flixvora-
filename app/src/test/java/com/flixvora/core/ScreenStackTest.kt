package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * What is drawn and what back pops have to be the same list, in the same order. Every rule here
 * pins a bug that shipped: a detail that wiped the category page under it, a title opened from My
 * list behind the list itself, and a tab tap that changed a tab hidden behind an overlay.
 */
class ScreenStackTest {

    private fun screen(
        overlay: AppOverlay = AppOverlay.NONE,
        detailOpen: Boolean = false,
        browseOpen: Boolean = false,
    ) = ScreenStack.resolve(overlay, detailOpen, browseOpen)

    @Test
    fun `nothing open shows the tabs`() {
        assertEquals(AppScreen.TABS, screen())
    }

    @Test
    fun `detail is drawn above browse`() {
        assertEquals(AppScreen.DETAIL, screen(detailOpen = true, browseOpen = true))
    }

    @Test
    fun `browse is drawn above the tabs`() {
        assertEquals(AppScreen.BROWSE, screen(browseOpen = true))
    }

    @Test
    fun `a title opened from an overlay is drawn above it`() {
        AppOverlay.entries.filter { it != AppOverlay.NONE }.forEach { overlay ->
            assertEquals(
                "detail must win over $overlay",
                AppScreen.DETAIL,
                screen(overlay = overlay, detailOpen = true, browseOpen = true),
            )
        }
    }

    @Test
    fun `overlays are drawn above browse and the tabs`() {
        AppOverlay.entries.filter { it != AppOverlay.NONE }.forEach { overlay ->
            assertEquals(overlay.name, screen(overlay = overlay).name)
            assertEquals(overlay.name, screen(overlay = overlay, browseOpen = true).name)
        }
    }

    @Test
    fun `closing detail reveals the overlay underneath`() {
        assertEquals(AppScreen.WATCHLIST, screen(overlay = AppOverlay.WATCHLIST))
    }

    @Test
    fun `closing detail reveals the category page underneath`() {
        assertEquals(AppScreen.BROWSE, screen(browseOpen = true))
    }
}
