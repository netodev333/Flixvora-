package com.flixvora.widget

import com.flixvora.core.ProfileVisibility
import com.flixvora.data.ProfileType
import com.flixvora.data.local.HistoryEntity

/** One row of the "Continue watching" widget. */
internal data class WidgetRow(
    val subjectId: String,
    val title: String,
    val detail: String,
    val posterUrl: String
)

/**
 * Turns watch history into widget rows.
 *
 * The widget renders on the launcher, outside the app's own filtering, so it applies the profile
 * rule itself; it always renders the Safe rule because it cannot ask for the PIN. Kept free of
 * Android types so the row copy (progress, S/E prefix) can be tested without a device.
 */
internal object WidgetRows {

    fun from(
        history: List<HistoryEntity>,
        restrictedIds: Set<String>,
        profile: ProfileType = ProfileType.SAFE
    ): List<WidgetRow> = history
        .filter { entity -> ProfileVisibility.isVisibleById(entity.subjectId, restrictedIds, profile) }
        .map { entity ->
            WidgetRow(
                subjectId = entity.subjectId,
                title = entity.name,
                detail = detailOf(entity),
                posterUrl = entity.poster
            )
        }

    fun detailOf(entity: HistoryEntity): String {
        val progress = if (entity.totalTime > 0) {
            ((entity.seeTime * 100) / entity.totalTime).coerceIn(0, 100)
        } else {
            0
        }
        return buildString {
            if (entity.isTvShow && entity.season > 0) append("S${entity.season} E${entity.episode} · ")
            append("$progress% watched")
        }
    }
}
