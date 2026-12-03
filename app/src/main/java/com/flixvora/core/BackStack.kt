package com.flixvora.core

/**
 * One layer of the app's UI stack, top-most first. Kept out of the ViewModel so the
 * ordering can be tested without Android: a screen that is drawn on top must be the
 * first thing the system back button pops, otherwise back exits the app while that
 * screen is still visible.
 */
enum class BackLayer {
    PIN_DIALOG,
    WATCH_PARTY,
    STREAM_RESOLVER,
    PLAYER,
    DETAIL,
    BROWSE,
    TV_MODE,
    TAB,
    HOME_FILTERS,
    ROOT
}

object BackStack {

    fun topLayer(
        pinDialogOpen: Boolean,
        watchPartyOpen: Boolean,
        streamResolverOpen: Boolean,
        playerOpen: Boolean,
        detailOpen: Boolean,
        browseOpen: Boolean,
        tvMode: Boolean,
        tabIsHome: Boolean,
        searchActive: Boolean,
        homeFiltersActive: Boolean,
    ): BackLayer = when {
        pinDialogOpen -> BackLayer.PIN_DIALOG
        watchPartyOpen -> BackLayer.WATCH_PARTY
        streamResolverOpen -> BackLayer.STREAM_RESOLVER
        playerOpen -> BackLayer.PLAYER
        detailOpen -> BackLayer.DETAIL
        browseOpen -> BackLayer.BROWSE
        tvMode -> BackLayer.TV_MODE
        !tabIsHome -> BackLayer.TAB
        searchActive || homeFiltersActive -> BackLayer.HOME_FILTERS
        else -> BackLayer.ROOT
    }
}
