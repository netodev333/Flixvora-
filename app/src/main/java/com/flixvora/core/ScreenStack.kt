package com.flixvora.core

/**
 * Everything that can be drawn over the tab content. Kept next to [ScreenStack] so the ordering
 * can be tested without Compose: this is the list that decides what a tap and a back press act on.
 */
enum class AppOverlay { NONE, SEARCH, HISTORY, SETTINGS, INBOX, BROWSE, RANK, DIAGNOSTICS, WATCHLIST }

/** The one screen that is drawn right now. */
enum class AppScreen { SEARCH, HISTORY, SETTINGS, RANK, DIAGNOSTICS, INBOX, WATCHLIST, DETAIL, BROWSE, TABS }

/**
 * Resolves what to draw from the state the app already holds.
 *
 * Two rules, both of which were bugs once:
 *
 * 1. Detail is on top of every overlay. Tapping a title in My list, in search results or in the
 *    rank list used to change a detail nobody could see, because the overlay stayed above it.
 * 2. Overlays are on top of browse, and browse is on top of the tabs.
 * 3. Detail sits above browse, and the browse page stays loaded underneath, so back returns to the
 *    category the user was reading instead of the tab root with the feed at the top.
 */
object ScreenStack {

    fun resolve(overlay: AppOverlay, detailOpen: Boolean, browseOpen: Boolean): AppScreen = when {
        detailOpen -> AppScreen.DETAIL
        overlay == AppOverlay.SEARCH -> AppScreen.SEARCH
        overlay == AppOverlay.HISTORY -> AppScreen.HISTORY
        overlay == AppOverlay.SETTINGS -> AppScreen.SETTINGS
        overlay == AppOverlay.RANK -> AppScreen.RANK
        overlay == AppOverlay.DIAGNOSTICS -> AppScreen.DIAGNOSTICS
        overlay == AppOverlay.INBOX -> AppScreen.INBOX
        overlay == AppOverlay.WATCHLIST -> AppScreen.WATCHLIST
        overlay == AppOverlay.BROWSE -> AppScreen.BROWSE
        browseOpen -> AppScreen.BROWSE
        else -> AppScreen.TABS
    }
}
