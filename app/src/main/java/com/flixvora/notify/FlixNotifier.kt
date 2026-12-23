package com.flixvora.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.flixvora.MainActivity
import com.flixvora.R
import com.flixvora.data.preferences.PreferencesManager
import com.flixvora.data.repository.MovieRepository
import com.flixvora.data.local.MovieDatabase
import com.flixvora.data.network.MovieBoxRetrofitClient

/**
 * Local delivery for the MovieBox message inbox. The catalogue exposes no push
 * registration endpoint, so new inbox rows are polled and surfaced as system
 * notifications instead of being fabricated.
 */
object FlixNotifier {
    const val CHANNEL_INBOX = "flixvora_inbox"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_INBOX) != null) return
        val channel = NotificationChannel(
            CHANNEL_INBOX,
            "MovieBox messages",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "New messages, releases and account notices"
        }
        manager.createNotificationChannel(channel)
    }

    fun showMessages(context: Context, titles: List<Pair<String, String>>) {
        if (titles.isEmpty()) return
        ensureChannel(context)
        val openApp = PendingIntent.getActivity(
            context,
            7001,
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (titles.size == 1) {
            val (title, body) = titles.first()
            post(context, openApp, title, body, NOTIFICATION_ID)
            return
        }

        val style = NotificationCompat.InboxStyle()
        titles.take(5).forEach { (title, body) -> style.addLine(if (body.isBlank()) title else "$title · $body") }
        val first = titles.first()
        val builder = NotificationCompat.Builder(context, CHANNEL_INBOX)
            .setSmallIcon(R.drawable.ic_stat_flixvora)
            .setContentTitle("${titles.size} new messages")
            .setContentText(first.first)
            .setStyle(style)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        notify(context, NOTIFICATION_ID, builder.build())
    }

    private fun post(context: Context, pending: PendingIntent, title: String, body: String, id: Int) {
        val builder = NotificationCompat.Builder(context, CHANNEL_INBOX)
            .setSmallIcon(R.drawable.ic_stat_flixvora)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
        notify(context, id, builder.build())
    }

    private fun notify(context: Context, id: Int, notification: android.app.Notification) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) return
        runCatching { NotificationManagerCompat.from(context).notify(id, notification) }
    }

    private const val NOTIFICATION_ID = 7101
}

object FlixRepositories {
    fun build(context: Context): Pair<MovieRepository, PreferencesManager> {
        val prefs = PreferencesManager(context)
        val repository = MovieRepository(
            MovieBoxRetrofitClient.getApi(prefs),
            MovieDatabase.getDatabase(context).movieDao(),
            prefs
        )
        return repository to prefs
    }
}
