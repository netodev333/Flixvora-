package com.flixvora.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.flixvora.R

/** Trending community clips snapshot taken from the shorts feed. */
class TrendingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        render(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        render(context)
    }

    companion object {
        private const val ACTION_REFRESH = "com.flixvora.widget.ACTION_TRENDING_REFRESH"

        fun render(context: Context) = updateAll(
            context = context,
            provider = TrendingWidgetProvider::class.java,
            layoutId = R.layout.widget_trending,
            title = WidgetSnapshots.trendingTitle(context),
            emptyText = context.getString(R.string.widget_trending_empty),
            lines = WidgetSnapshots.trendingLines(context)
        )

        fun refresh(context: Context) {
            runCatching {
                context.sendBroadcast(Intent(context, TrendingWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH
                })
            }
        }
    }
}
