package com.flixvora.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.flixvora.MainActivity
import com.flixvora.R
import com.flixvora.data.local.HistoryEntity
import org.json.JSONArray

/**
 * Widgets cannot hit the network themselves, so the app publishes a small text
 * snapshot into shared preferences whenever a feed loads and the widgets render
 * from that snapshot.
 */
object WidgetSnapshots {
    private const val PREFS = "flixvora_prefs"
    private const val KEY_TRENDING = "widget_trending_lines"
    private const val KEY_TRENDING_TITLE = "widget_trending_title"
    private const val KEY_HISTORY = "widget_history_rows"

    data class HistoryRow(
        val subjectId: String,
        val title: String,
        val detail: String,
        val posterUrl: String
    )

    fun saveHistory(context: Context, history: List<HistoryEntity>) {
        val array = JSONArray()
        history.take(24).forEach { entity ->
            val progress = if (entity.totalTime > 0) {
                ((entity.seeTime * 100) / entity.totalTime).coerceIn(0, 100)
            } else 0
            val detail = buildString {
                if (entity.isTvShow && entity.season > 0) append("S${entity.season} E${entity.episode} · ")
                append("$progress% watched")
            }
            array.put(
                org.json.JSONObject()
                    .put("id", entity.subjectId)
                    .put("title", entity.name)
                    .put("detail", detail)
                    .put("poster", entity.poster)
            )
        }
        prefs(context).edit().putString(KEY_HISTORY, array.toString()).apply()
    }

    /** Null means the app has not published a history snapshot yet. */
    fun historyRows(context: Context): List<HistoryRow>? {
        val raw = prefs(context).getString(KEY_HISTORY, null) ?: return null
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(
                        HistoryRow(
                            subjectId = item.optString("id"),
                            title = item.optString("title"),
                            detail = item.optString("detail"),
                            posterUrl = item.optString("poster"),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun saveTrending(context: Context, title: String, lines: List<String>) {
        write(context, KEY_TRENDING, KEY_TRENDING_TITLE, title, lines)
        TrendingWidgetProvider.refresh(context)
    }

    fun trendingLines(context: Context): List<String> = read(context, KEY_TRENDING)

    fun trendingTitle(context: Context): String =
        prefs(context).getString(KEY_TRENDING_TITLE, null) ?: context.getString(R.string.widget_trending_title)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun write(context: Context, key: String, titleKey: String, title: String, lines: List<String>) {
        prefs(context).edit()
            .putString(key, lines.take(3).joinToString("\n"))
            .putString(titleKey, title)
            .apply()
    }

    private fun read(context: Context, key: String): List<String> =
        prefs(context).getString(key, null)
            ?.lines()
            ?.filter { it.isNotBlank() }
            ?: emptyList()
}

internal fun buildTextWidget(
    context: Context,
    layoutId: Int,
    title: String,
    emptyText: String,
    lines: List<String>
): RemoteViews {
    val views = RemoteViews(context.packageName, layoutId)
    views.setTextViewText(R.id.widget_title, title)
    val slots = intArrayOf(R.id.widget_line1, R.id.widget_line2, R.id.widget_line3)
    slots.forEachIndexed { index, id ->
        views.setTextViewText(id, lines.getOrElse(index) { "" })
    }
    views.setTextViewText(R.id.widget_empty, if (lines.isEmpty()) emptyText else "")
    views.setViewVisibility(R.id.widget_empty, if (lines.isEmpty()) android.view.View.VISIBLE else android.view.View.GONE)

    val open = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    views.setOnClickPendingIntent(R.id.widget_root, open)
    return views
}

internal fun updateAll(context: Context, provider: Class<out AppWidgetProvider>, layoutId: Int,
                       title: String, emptyText: String, lines: List<String>) {
    val manager = AppWidgetManager.getInstance(context)
    val ids = manager.getAppWidgetIds(ComponentName(context, provider))
    ids.forEach { manager.updateAppWidget(it, buildTextWidget(context, layoutId, title, emptyText, lines)) }
}
