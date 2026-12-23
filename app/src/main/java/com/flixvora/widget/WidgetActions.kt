package com.flixvora.widget

/**
 * Broadcast actions the widgets listen for.
 *
 * These strings also appear in `AndroidManifest.xml` (`<intent-filter>` of each
 * provider). Keeping the only Kotlin copy here means a typo cannot silently
 * stop a widget from refreshing — the manifest is the one place that has to
 * match, and it is checked when the provider is registered.
 */
object WidgetActions {
    /** Watch history changed: the "Continue watching" rows are stale. */
    const val HISTORY_CHANGED = "com.flixvora.widget.ACTION_HISTORY_CHANGED"

    /** A new sports snapshot is available. */
    const val SPORT_REFRESH = "com.flixvora.widget.ACTION_SPORT_REFRESH"

    /** A new trending-shorts snapshot is available. */
    const val TRENDING_REFRESH = "com.flixvora.widget.ACTION_TRENDING_REFRESH"
}
