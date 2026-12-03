package com.flixvora.widget

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.flixvora.R
import com.flixvora.core.ProfileVisibility
import com.flixvora.data.ProfileType
import com.flixvora.data.preferences.PreferencesManager

class ContinueWatchingWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        ContinueWatchingFactory(applicationContext)
}

private data class WidgetRow(
    val subjectId: String,
    val title: String,
    val detail: String,
    val posterUrl: String
)

private class ContinueWatchingFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var rows: List<WidgetRow> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        // The widget renders on the home screen, outside the app's own filtering:
        // it has to apply the profile rule itself or a Kids profile sees adult
        // history through the widget.
        val prefs = PreferencesManager(context)
        val profile = ProfileType.entries.firstOrNull { it.id == prefs.lastProfileId } ?: ProfileType.MAIN
        val restricted = prefs.restrictedTitleIds
        val unlocked = prefs.adultContentEnabled
        rows = context.recentHistory(12)
            .filter { entity ->
                ProfileVisibility.isVisibleById(entity.subjectId, restricted, profile, unlocked)
            }
            .map { entity ->
                val progress = if (entity.totalTime > 0) {
                    ((entity.seeTime * 100) / entity.totalTime).coerceIn(0, 100)
                } else 0
                val detail = buildString {
                    if (entity.isTvShow && entity.season > 0) append("S${entity.season} E${entity.episode} · ")
                    append("$progress% watched")
                }
                WidgetRow(
                    subjectId = entity.subjectId,
                    title = entity.name,
                    detail = detail,
                    posterUrl = entity.poster
                )
            }
        // Fetch posters here, off the row path: getViewAt must not block on HTTP.
        WidgetPosters.prefetch(rows.map { it.posterUrl })
    }

    override fun onDestroy() {
        rows = emptyList()
    }

    override fun getCount(): Int = rows.size

    override fun getViewAt(position: Int): RemoteViews? {
        val row = rows.getOrNull(position) ?: return null
        val views = RemoteViews(context.packageName, R.layout.widget_continue_item)
        views.setTextViewText(R.id.item_title, row.title)
        views.setTextViewText(R.id.item_progress, row.detail)

        val bitmap = WidgetPosters.cached(row.posterUrl)
        if (bitmap != null) {
            views.setImageViewBitmap(R.id.item_poster, bitmap)
        } else {
            views.setImageViewResource(R.id.item_poster, android.R.color.transparent)
        }

        val fillIn = Intent().apply { data = Uri.parse("flixvora://detail/title/${row.subjectId}") }
        views.setOnClickFillInIntent(R.id.item_poster, fillIn)
        views.setOnClickFillInIntent(R.id.item_title, fillIn)
        return views
    }

    override fun getLoadingView(): RemoteViews? = null

    override fun getViewTypeCount(): Int = 1

    override fun getItemId(position: Int): Long = position.toLong()

    override fun hasStableIds(): Boolean = false
}
