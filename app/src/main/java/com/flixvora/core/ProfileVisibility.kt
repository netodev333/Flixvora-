package com.flixvora.core

import com.flixvora.data.ProfileType

/**
 * Single source of truth for "may this profile see this title".
 *
 * The catalogue filter, the Kids deep-link guard, history, watchlist and
 * download lists all ask the same question, so they must not each carry their
 * own copy of the rule: the copies drifted and five surfaces leaked adult
 * titles into a Kids profile.
 */
object ProfileVisibility {

    private val blockedAgeRatings = setOf("R", "TV-MA", "18+")

    fun isVisible(
        profile: ProfileType,
        adultUnlocked: Boolean,
        isRestricted: Boolean,
        ageRating: String
    ): Boolean = when (profile) {
        ProfileType.KIDS -> !isRestricted && ageRating !in blockedAgeRatings
        ProfileType.MAIN -> adultUnlocked || !isRestricted
        ProfileType.ADULT -> true
    }

    /**
     * Id-only variant for rows that no longer carry a full title (history,
     * favorites, downloads). [restrictedIds] is the durable set the catalogue
     * recorded, so the answer does not depend on the title still being loaded.
     */
    fun isVisibleById(
        id: String,
        restrictedIds: Set<String>,
        profile: ProfileType,
        adultUnlocked: Boolean
    ): Boolean = when (profile) {
        ProfileType.ADULT -> true
        ProfileType.MAIN -> adultUnlocked || id !in restrictedIds
        ProfileType.KIDS -> id !in restrictedIds
    }

    /**
     * Row-level rule used by every list the UI renders. A title counts as
     * restricted when the feed flagged it *or* when the durable id set recorded
     * it earlier: the second signal survives a title dropping out of the feed.
     */
    fun isVisible(
        profile: ProfileType,
        adultUnlocked: Boolean,
        rowId: String,
        rowRestricted: Boolean,
        rowAgeRating: String,
        restrictedIds: Set<String>
    ): Boolean = isVisible(
        profile = profile,
        adultUnlocked = adultUnlocked,
        isRestricted = rowRestricted || rowId in restrictedIds,
        ageRating = rowAgeRating
    )

    /**
     * Filters any row list with the one rule. Lists are filtered when they are
     * read, not when they are loaded: a profile switch used to leave the rails,
     * rankings, browse pages and search hits that were fetched under the previous
     * profile on screen until the next reload.
     */
    fun <T> visible(
        rows: List<T>,
        profile: ProfileType,
        adultUnlocked: Boolean,
        restrictedIds: Set<String>,
        idOf: (T) -> String,
        restrictedOf: (T) -> Boolean,
        ageRatingOf: (T) -> String
    ): List<T> = rows.filter { row ->
        isVisible(
            profile = profile,
            adultUnlocked = adultUnlocked,
            rowId = idOf(row),
            rowRestricted = restrictedOf(row),
            rowAgeRating = ageRatingOf(row),
            restrictedIds = restrictedIds
        )
    }
}
