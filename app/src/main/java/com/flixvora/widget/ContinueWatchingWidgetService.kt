package com.flixvora.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.flixvora.R
import com.flixvora.data.ProfileType
import com.flixvora.data.preferences.PreferencesManager

class ContinueWatchingWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        ContinueWatchingFactory(applicationContext)
}

private class ContinueWatchingFactory(private val context: Context) : RemoteViewsService.RemoteViewsFactory {

    private var rows: List<WidgetRow> = emptyList()

    override fun onCreate() = Unit

    override fun onDataSetChanged() {
        // The widget renders on the home screen, outside the app's own filtering:
        // it has to apply the profile rule itself or a Kids profile sees adult
        // history through the widget. It also cannot ask for the PIN, so it always
        // renders the Safe rule, whatever profile the app is in.
        val restricted = PreferencesManager(context).restrictedTitleIds
        rows = WidgetRows.from(context.recentHistory(12), restricted, ProfileType.SAFE)
        // Posters are fetched in the background; the rows that have one already cached draw it
        // now, and the rest trigger one re-render when the batch lands.
        WidgetPosters.prefetchAsync(rows.map { it.posterUrl }) { notifyRowsChanged() }
    }

    private fun notifyRowsChanged() {
        runCatching {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, ContinueWatchingWidgetProvider::class.java)
            )
            if (ids.isNotEmpty()) manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        }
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
