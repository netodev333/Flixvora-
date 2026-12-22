package com.flixvora.core

import com.flixvora.data.ProfileType

/**
 * Single source of truth for "may this profile see this title".
 *
 * There are two profiles. Safe mode never shows a restricted title, whatever the age rating
 * says, and needs no password to enter. Adult (18+) shows everything. The profile *is* the
 * permission: an `adultUnlocked` flag used to travel beside it and the two drifted, which is
 * how restricted rows reached the safe surfaces.
 *
 * The catalogue filter, the deep-link guard, history, watchlist, downloads, search and the
 * shuffled deck all ask this one question.
 */
object ProfileVisibility {

    private val blockedAgeRatings = setOf(
        "R", "NC-17", "X", "XXX", "A", "18+", "18", "TV-MA", "TV-MA-S", "MA", "MATURE",
    )

    fun isVisible(profile: ProfileType, isRestricted: Boolean, ageRating: String): Boolean =
        when (profile) {
            ProfileType.SAFE -> !isRestricted && ageRating !in blockedAgeRatings
            ProfileType.ADULT -> true
        }

    /**
     * Id-only variant for rows that no longer carry a full title (history, favourites,
     * downloads). [restrictedIds] is the durable set the catalogue recorded, so the answer does
     * not depend on the title still being loaded.
     */
    fun isVisibleById(id: String, restrictedIds: Set<String>, profile: ProfileType): Boolean =
        profile == ProfileType.ADULT || id !in restrictedIds

    /**
     * Row-level rule used by every list the UI renders. A title counts as restricted when the
     * feed flagged it *or* when the durable id set recorded it earlier: the second signal
     * survives a title dropping out of the feed.
     */
    fun isVisible(
        profile: ProfileType,
        rowId: String,
        rowRestricted: Boolean,
        rowAgeRating: String,
        restrictedIds: Set<String>
    ): Boolean = isVisible(
        profile = profile,
        isRestricted = rowRestricted || rowId in restrictedIds,
        ageRating = rowAgeRating
    )

    /**
     * Filters any row list with the one rule. Lists are filtered when they are read, not when
     * they are loaded: a profile switch used to leave the rails, rankings, browse pages and
     * search hits that were fetched under the previous profile on screen until the next reload.
     */
    fun <T> visible(
        rows: List<T>,
        profile: ProfileType,
        restrictedIds: Set<String>,
        idOf: (T) -> String,
        restrictedOf: (T) -> Boolean,
        ageRatingOf: (T) -> String
    ): List<T> = rows.filter { row ->
        isVisible(
            profile = profile,
            rowId = idOf(row),
            rowRestricted = restrictedOf(row),
            rowAgeRating = ageRatingOf(row),
            restrictedIds = restrictedIds
        )
    }
}
