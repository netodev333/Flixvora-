package com.flixvora.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.RemoteViews
import android.widget.Toast
import com.flixvora.MainActivity
import com.flixvora.R
import com.flixvora.core.ImageSizing
import com.flixvora.data.local.HistoryEntity
import com.flixvora.data.local.MovieDatabase
import kotlinx.coroutines.runBlocking

/** "Continue watching" home-screen widget backed by the Room watch history. */
class ContinueWatchingWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, buildViews(context)) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_HISTORY_CHANGED) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ContinueWatchingWidgetProvider::class.java))
            ids.forEach { manager.updateAppWidget(it, buildViews(context)) }
        }
    }

    // The service-backed adapter is deprecated in favour of RemoteCollectionItems,
    // which is a static list; these rows come from a live Room query.
    @Suppress("DEPRECATION")
    private fun buildViews(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_continue)
        val serviceIntent = Intent(context, ContinueWatchingWidgetService::class.java)
        views.setRemoteAdapter(R.id.widget_list, serviceIntent)
        views.setEmptyView(R.id.widget_list, R.id.widget_empty)

        val template = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
        views.setPendingIntentTemplate(R.id.widget_list, template)
        return views
    }

    companion object {
        val ACTION_HISTORY_CHANGED = WidgetActions.HISTORY_CHANGED

        fun refresh(context: Context) {
            runCatching {
                context.sendBroadcast(Intent(context, ContinueWatchingWidgetProvider::class.java).apply {
                    action = ACTION_HISTORY_CHANGED
                })
            }
        }
    }
}

/** Quick-launch widget: Movies, Anime, Web Series and Downloads. */
class QuickLaunchWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { id -> appWidgetManager.updateAppWidget(id, buildViews(context)) }
    }

    private fun buildViews(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_quick_launch)
        listOf(
            R.id.quick_movies to "flixvora://browse?tab=1&label=Movies",
            R.id.quick_anime to "flixvora://browse?tab=8&label=Anime",
            R.id.quick_series to "flixvora://browse?tab=5&label=Web Series",
            R.id.quick_downloads to "flixvora://downloads"
        ).forEachIndexed { index, (viewId, route) ->
            views.setOnClickPendingIntent(viewId, launchIntent(context, route, 100 + index))
        }
        return views
    }

    private fun launchIntent(context: Context, route: String, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            data = Uri.parse(route)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

/**
 * Poster bitmaps for the widget rows.
 *
 * Rows are ~120x180dp, but posters used to be decoded at their stored size
 * (1080x1620 is ~7 MB each) and kept forever in an unbounded map. Now they are
 * downsampled to the row size and held in a small LRU.
 */
internal object WidgetPosters {
    private const val MAX_ENTRIES = 24
    private const val TARGET_WIDTH_PX = 240
    private const val TARGET_HEIGHT_PX = 360

    private val cache = object : LinkedHashMap<String, Bitmap>(MAX_ENTRIES, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Bitmap>?): Boolean =
            size > MAX_ENTRIES
    }

    /** Cache-only read for the row builder: no network on the binder thread. */
    @Synchronized
    fun cached(url: String): Bitmap? = if (url.isBlank()) null else cache[url]

    /** Fetches and downsamples one poster. Call off the main thread. */
    fun load(url: String): Bitmap? {
        if (url.isBlank()) return null
        cached(url)?.let { return it }
        val bitmap = runCatching {
            val request = okhttp3.Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13)")
                .build()
            okhttp3.OkHttpClient.Builder()
                .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .readTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
                .build()
                .newCall(request)
                .execute()
                .use { response -> if (response.isSuccessful) response.body?.bytes()?.let(::decode) else null }
        }.getOrNull() ?: return null
        put(url, bitmap)
        return bitmap
    }

    private fun decode(bytes: ByteArray): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val sample = ImageSizing.sampleSizeFor(
            sourceWidth = bounds.outWidth,
            sourceHeight = bounds.outHeight,
            targetWidth = TARGET_WIDTH_PX,
            targetHeight = TARGET_HEIGHT_PX
        )
        return BitmapFactory.decodeByteArray(
            bytes,
            0,
            bytes.size,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }

    @Synchronized
    fun put(url: String, bitmap: Bitmap) {
        cache[url] = bitmap
    }

    /**
     * Warms the cache for a batch of urls off the binder thread.
     *
     * The row factory runs on the app's main thread, so waiting here used to freeze the app for
     * the whole budget (up to 3 s of HTTP) every time the launcher asked for data. The batch now
     * runs in the background and [onDone] reports how many posters became available, which is the
     * only case worth re-rendering for.
     */
    fun prefetchAsync(urls: List<String>, budgetMs: Long = 3_000L, onDone: (Int) -> Unit = {}) {
        val pending = urls.distinct().filter { cached(it) == null }
        if (pending.isEmpty() || !running.compareAndSet(false, true)) return
        val deadline = System.currentTimeMillis() + budgetMs
        val loaded = java.util.concurrent.atomic.AtomicInteger()
        // The orchestrator is its own thread: queueing the fan-out on [pool] would let the
        // workers starve behind the task that waits for them.
        orchestrator.execute {
            try {
                val workers = pending.map { url ->
                    pool.submit {
                        if (System.currentTimeMillis() < deadline && load(url) != null) loaded.incrementAndGet()
                    }
                }
                workers.forEach { worker -> runCatching { worker.get(budgetMs, java.util.concurrent.TimeUnit.MILLISECONDS) } }
            } finally {
                running.set(false)
                if (loaded.get() > 0) runCatching { onDone(loaded.get()) }
            }
        }
    }

    private val running = java.util.concurrent.atomic.AtomicBoolean(false)
    private val orchestrator = java.util.concurrent.Executors.newSingleThreadExecutor()
    private val pool = java.util.concurrent.Executors.newFixedThreadPool(3)
}

private val widgetIo = java.util.concurrent.Executors.newSingleThreadExecutor()

/**
 * Watch history for the widget, read off the binder thread.
 *
 * Room only offers a suspending query, and the row factory calls this on the app's main thread,
 * so the query is handed to a worker and awaited with a hard cap: a slow disk makes the widget
 * show nothing for a moment instead of freezing the app.
 */
internal fun Context.recentHistory(limit: Int, waitMs: Long = 2_000L): List<HistoryEntity> {
    val task = widgetIo.submit(java.util.concurrent.Callable {
        runBlocking { MovieDatabase.getDatabase(this@recentHistory).movieDao().recentHistory(limit) }
    })
    return runCatching { task.get(waitMs, java.util.concurrent.TimeUnit.MILLISECONDS) }
        .getOrElse {
            task.cancel(true)
            emptyList()
        }
}

internal fun toast(context: Context, msg: String) {
    runCatching { Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
}
