package com.flixvora.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import com.flixvora.R

/** Upcoming fixtures snapshot taken from the sports feed. */
class SportScheduleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        render(context)
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        render(context)
    }

    companion object {
        private const val ACTION_REFRESH = "com.flixvora.widget.ACTION_SPORT_REFRESH"

        fun render(context: Context) = updateAll(
            context = context,
            provider = SportScheduleWidgetProvider::class.java,
            layoutId = R.layout.widget_sport,
            title = WidgetSnapshots.sportTitle(context),
            emptyText = context.getString(R.string.widget_sport_empty),
            lines = WidgetSnapshots.sportLines(context)
        )

        fun refresh(context: Context) {
            runCatching {
                context.sendBroadcast(Intent(context, SportScheduleWidgetProvider::class.java).apply {
                    action = ACTION_REFRESH
                })
            }
        }
    }
}
