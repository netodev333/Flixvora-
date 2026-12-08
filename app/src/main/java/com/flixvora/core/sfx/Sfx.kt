package com.flixvora.core.sfx

/**
 * Every sound the app can make. [minGapMs] is the shortest interval between two plays of the same
 * event: a fling through a rail fires the scroll event dozens of times a second, and without a floor
 * the result is a stutter, not feedback.
 */
enum class Sfx(val group: SfxGroup, val minGapMs: Long) {
    /** Opening a card, a chip, a row. The most repeated sound in the app. */
    TAP(SfxGroup.TAPS, 90),

    /** Bottom-bar tab change: shorter and higher than [TAP] so it does not sound like opening a title. */
    TAB_TICK(SfxGroup.TAPS, 45),

    /** Switches and chips inside a settings card. */
    TOGGLE(SfxGroup.TAPS, 60),

    /** A poster rail stepped by one card. */
    RAIL_SWIPE(SfxGroup.SCROLL, 130),

    /** The hero deck stepped by one card. */
    CARD_SWIPE(SfxGroup.SCROLL, 150),

    /** A pager (browse pages, search tabs) settled on a new page. */
    PAGE_SWIPE(SfxGroup.SCROLL, 160),

    /** A grid scrolled by one row. Deliberately the quietest clip in the set. */
    GRID_SCROLL(SfxGroup.SCROLL, 140),

    /** The search field took focus or a query was submitted. */
    SEARCH_OPEN(SfxGroup.ACTIONS, 250),

    /** Saved to My List. */
    WISHLIST_ADD(SfxGroup.ACTIONS, 250),

    /** Removed from My List, a download deleted, history cleared. */
    REMOVE(SfxGroup.ACTIONS, 200),

    /** Adult mode unlocked, Safe mode entered. */
    PROFILE_SWITCH(SfxGroup.ACTIONS, 300),

    /** A download was queued. */
    DOWNLOAD_START(SfxGroup.DOWNLOADS, 300),

    /** A download finished. */
    DOWNLOAD_DONE(SfxGroup.DOWNLOADS, 600),

    /** A download failed. */
    DOWNLOAD_FAILED(SfxGroup.DOWNLOADS, 800),

    /** A newer build is available. */
    UPDATE_AVAILABLE(SfxGroup.ALERTS, 1500),

    /** Playback started or resumed. */
    PLAY_START(SfxGroup.ALERTS, 250),

    /** Playback paused. */
    PAUSE(SfxGroup.ALERTS, 250),

    /** The parental PIN was accepted. */
    PIN_OK(SfxGroup.ALERTS, 400),

    /** The parental PIN was rejected, or a PIN entry was too short. */
    PIN_ERROR(SfxGroup.ALERTS, 400);

    /** True for the short, bright clips that fire on every touch; they also get a light haptic. */
    val isTapLike: Boolean
        get() = this == TAP || this == TAB_TICK || this == TOGGLE
}

/**
 * Sound groups, so a user can silence scrolling without silencing downloads. A group switch is
 * finer-grained than the master switch but still one row per idea.
 */
enum class SfxGroup {
    TAPS,
    SCROLL,
    ACTIONS,
    DOWNLOADS,
    ALERTS;

    val label: String
        get() = when (this) {
            TAPS -> "Taps"
            SCROLL -> "Scroll and swipe"
            ACTIONS -> "Actions"
            DOWNLOADS -> "Downloads"
            ALERTS -> "Alerts"
        }

    val description: String
        get() = when (this) {
            TAPS -> "Cards, tabs and switches"
            SCROLL -> "Rails, the hero deck and grids"
            ACTIONS -> "Search, My List, profile switch"
            DOWNLOADS -> "Start, finish and failure"
            ALERTS -> "Update, playback and PIN"
        }
}

/** Haptic strengths, matching the waveform table in [FlixFeedback]. */
enum class FlixHaptic {
    /** A tap on a card or chip. */
    LIGHT,

    /** Play, pull to refresh: something with weight started. */
    MEDIUM,

    /** A long press or a destructive confirm. */
    HEAVY,

    /** Moving between tabs or chips: the "detent" feel. */
    SELECTION,

    /** Saved, downloaded, unlocked. */
    SUCCESS,

    /** Worth a look: update available, download failed. */
    WARNING,

    /** Refused: wrong PIN, blocked action. */
    ERROR
}
