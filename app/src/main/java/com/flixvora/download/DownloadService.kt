package com.flixvora.download

import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.flixvora.data.preferences.PreferencesManager

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.flixvora.R
import com.flixvora.core.HlsByteRange
import com.flixvora.core.HlsContainer
import com.flixvora.core.HlsCrypto
import com.flixvora.core.HlsPlaylist
import com.flixvora.core.MediaFormat
import com.flixvora.core.MediaSignature
import com.flixvora.data.castle.CastleNetworkClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.TimeUnit

/** Lifecycle states for a queued/active download. */
object DownloadStatus {
    const val QUEUED = 0
    const val RUNNING = 1
    const val PAUSED = 2
    const val COMPLETED = 3
    const val FAILED = 4
}

/** One download request, persisted to disk so it survives process death. */
data class DownloadTask(
    val id: Long,
    val title: String,
    val subjectId: String = "",
    val streamUrl: String,
    val cookies: String,
    val isHls: Boolean,
    val posterUrl: String,
    /** Subtitle track to save next to the media, or blank to download without one. */
    val subtitleUrl: String = "",
    /** Language label of [subtitleUrl], shown in the downloads list and in the player. */
    val subtitleLanguage: String = "",
    /** Tier the user asked for, replaced by the served rendition once the playlist is read. */
    var quality: String = "",
    /** Set when the user explicitly allowed this one download over a metered network. */
    var allowMetered: Boolean = false,
    var downloadedBytes: Long = 0L,
    var totalBytes: Long = 0L,
    var status: Int = DownloadStatus.QUEUED,
    var error: String? = null,
    /** Automatic retries already used for transient network failures. */
    var autoRetries: Int = 0,
    /** Extension of the finished file, taken from its bytes ("ts", "mp4", …). */
    var savedExtension: String = "",
    /** File offset right after the last segment that was checkpointed. */
    var safeOffset: Long = 0L,
    // HLS resume state
    var mediaUrl: String = "",
    var segmentIndex: Int = 0,
    var totalSegments: Int = 0
) {
    val progress: Int
        get() = when {
            totalBytes > 0 -> ((downloadedBytes * 100) / totalBytes).toInt().coerceIn(0, 100)
            // HLS: the final size is unknown until every segment lands, so report
            // progress from the segment index instead of leaving it stuck at 0%.
            totalSegments > 0 -> ((segmentIndex * 100) / totalSegments).coerceIn(0, 100)
            else -> 0
        }
}

/** Immutable view of the queue; [revision] bumps on every change so observers re-read. */
data class DownloadSnapshot(val revision: Long, val tasks: List<DownloadTask>)

/**
 * Runs downloads in a foreground service so they keep going when the app is
 * backgrounded or the screen is off. The previous implementation lived in the
 * ViewModel scope: leaving the app silently cancelled the job, deleted the
 * partial `.part` file, and forced a restart from zero — which is exactly why
 * data was consumed without any download ever finishing.
 *
 * Downloads run strictly one at a time. Progress and the queue are persisted,
 * and partial episodes resume from where they stopped instead of re-downloading.
 */
class DownloadService : Service() {

    companion object {
        private const val TAG = "DownloadService"
        private const val CHANNEL_ID = "flixvora_download_channel"
        private const val NOTIFICATION_ID = 4001
        private const val STATE_FILE = "download_queue.json"
        /** Two parallel transfers: enough to keep the link busy, few enough to keep the
         *  per-task progress bookkeeping and the Wi-Fi-only gate honest. */
        private const val MAX_CONCURRENT_DOWNLOADS = 2

        /** Anything smaller than this cannot be a playable episode, so it is an error body. */
        private const val MIN_PLAYABLE_BYTES = 8L * 1024

        /** How often a failed segment may re-read the playlist for fresh signed URLs. */
        private const val MAX_PLAYLIST_REFRESHES = 3

        private const val PLAYLIST_ATTEMPTS = 3
        private const val SEGMENT_ATTEMPTS = 4

        /** How often a running download writes its resume checkpoint to the queue file. */
        private const val CHECKPOINT_INTERVAL_MS = 3000L

        /** Whole-task retries after a network drop, resuming from the bytes already saved. */
        private const val MAX_AUTO_RETRIES = 2

        const val ACTION_START = "com.flixvora.download.START"
        const val ACTION_PAUSE = "com.flixvora.download.PAUSE"
        const val ACTION_RESUME = "com.flixvora.download.RESUME"
        const val ACTION_CANCEL = "com.flixvora.download.CANCEL"
        const val ACTION_STOP = "com.flixvora.download.STOP"

        /** Marker on a task the pump parked because the network is metered. */
        const val WAITING_FOR_WIFI = "Waiting for Wi-Fi"

        const val EXTRA_ID = "id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_URL = "url"
        const val EXTRA_COOKIES = "cookies"
        const val EXTRA_IS_HLS = "is_hls"
        const val EXTRA_POSTER = "poster"
        const val EXTRA_QUALITY = "quality"
        const val EXTRA_SUBJECT = "subject_id"
        const val EXTRA_SUBTITLE_URL = "subtitle_url"
        const val EXTRA_SUBTITLE_LANGUAGE = "subtitle_language"

        private val _snapshot = MutableStateFlow(DownloadSnapshot(0L, emptyList()))

        /** Queued + active + paused tasks, oldest first. Completed ones drop out. */
        val snapshots: StateFlow<DownloadSnapshot> = _snapshot

        fun enqueue(context: Context, task: DownloadTask): Boolean {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_ID, task.id)
                putExtra(EXTRA_TITLE, task.title)
                putExtra(EXTRA_URL, task.streamUrl)
                putExtra(EXTRA_COOKIES, task.cookies)
                putExtra(EXTRA_IS_HLS, task.isHls)
                putExtra(EXTRA_QUALITY, task.quality)
                putExtra(EXTRA_POSTER, task.posterUrl)
                putExtra(EXTRA_SUBJECT, task.subjectId)
                putExtra(EXTRA_SUBTITLE_URL, task.subtitleUrl)
                putExtra(EXTRA_SUBTITLE_LANGUAGE, task.subtitleLanguage)
            }
            return startSafely(context, intent)
        }

        fun pause(context: Context, id: Long) = send(context, id, ACTION_PAUSE)
        fun resume(context: Context, id: Long) = send(context, id, ACTION_RESUME)
        fun cancel(context: Context, id: Long) = send(context, id, ACTION_CANCEL)

        /**
         * Restarts the service on app launch if a previous session left downloads
         * unfinished, so a killed process resumes instead of silently losing the
         * queue. Safe to call on every launch: it no-ops when nothing is pending.
         */
        fun resumePendingIfAny(context: Context) {
            // Also starts for completed-only state files: the service is what hydrates the
            // Downloads list, so without it finished downloads vanish on a cold start.
            val pending = try {
                val file = File(context.filesDir, STATE_FILE)
                if (!file.exists()) false
                else JSONArray(file.readText()).let { arr ->
                    (0 until arr.length()).any { i ->
                        val row = arr.getJSONObject(i)
                        val st = row.optInt("status")
                        st == DownloadStatus.QUEUED || st == DownloadStatus.RUNNING ||
                            st == DownloadStatus.COMPLETED ||
                            row.optString("error") == WAITING_FOR_WIFI
                    }
                }
            } catch (_: Exception) {
                false
            }
            if (pending) {
                startSafely(
                    context,
                    Intent(context, DownloadService::class.java).apply { action = ACTION_START }
                )
            }
        }

        /**
         * Deletes finished files for a title whose name starts with [title], used by the
         * "auto-delete watched downloads" setting.
         */
        fun deleteDownloadedFilesFor(context: Context, title: String) {
            val prefix = title.replace(Regex("[^a-zA-Z0-9.-]"), "_")
            val dirs = listOfNotNull(
                runCatching {
                    java.io.File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        "Flixvora"
                    )
                }.getOrNull(),
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)?.let { java.io.File(it, "Flixvora") },
                java.io.File(context.filesDir, "Flixvora")
            )
            dirs.forEach { dir ->
                dir.listFiles()?.forEach { file ->
                    if (file.isFile && file.name.startsWith(prefix)) file.delete()
                }
            }
        }

        /** Extensions a finished download can have: HLS keeps its real container. */
        private val MEDIA_EXTENSIONS = listOf("mp4", "ts", "m4a", "mkv", "webm", "mov", "m4v")

        fun resolveLocalFile(context: Context, title: String): java.io.File? {
            val base = title.replace(Regex("[^a-zA-Z0-9.-]"), "_")
            val dirs = listOfNotNull(
                runCatching {
                    java.io.File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        "Flixvora",
                    )
                }.getOrNull(),
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)?.let { java.io.File(it, "Flixvora") },
                java.io.File(context.filesDir, "Flixvora"),
            )
            return dirs.asSequence()
                .flatMap { dir -> MEDIA_EXTENSIONS.asSequence().map { java.io.File(dir, "$base.$it") } }
                .firstOrNull { it.exists() && it.length() > 0 }
        }

        /**
         * Subtitle sidecar saved next to a finished download, if the user asked for one.
         *
         * Named `<title>.<language>.vtt` when the file was written, so the language is read back
         * from the name instead of being persisted twice.
         */
        fun resolveLocalSubtitle(context: Context, title: String): Pair<String, java.io.File>? {
            val base = title.replace(Regex("[^a-zA-Z0-9.-]"), "_")
            val dirs = listOfNotNull(
                runCatching {
                    java.io.File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        "Flixvora",
                    )
                }.getOrNull(),
                context.getExternalFilesDir(Environment.DIRECTORY_MOVIES)?.let { java.io.File(it, "Flixvora") },
                java.io.File(context.filesDir, "Flixvora"),
            )
            val prefix = "$base."
            val candidates = dirs.asSequence()
                .flatMap { dir -> dir.listFiles().orEmpty().asSequence() }
                .filter { file ->
                    file.isFile && file.name.startsWith(prefix) &&
                        file.name.endsWith(".vtt", ignoreCase = true) && file.length() > 0
                }
                .toList()
            val file = candidates.firstOrNull() ?: return null
            val language = file.name.removeSuffix(".vtt")
                .removeSuffix(".VTT")
                .removePrefix(prefix)
                .replace('_', ' ')
                .ifBlank { "Subtitle" }
            return language to file
        }

        private fun send(context: Context, id: Long, action: String) {
            val intent = Intent(context, DownloadService::class.java).apply {
                this.action = action
                putExtra(EXTRA_ID, id)
            }
            startSafely(context, intent)
        }

        private fun startSafely(context: Context, intent: Intent): Boolean {
            return try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed to start DownloadService", e)
                false
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val taskList = java.util.concurrent.CopyOnWriteArrayList<DownloadTask>()
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        // 30s cut off segments on slow mobile links; a timeout here used to fail the whole
        // task after most of the episode was already on disk.
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val workers = mutableListOf<Job>()
    private var wakeLock: PowerManager.WakeLock? = null
    private var lastPublish = 0L
    private var lastCheckpointAt = 0L

    /**
     * Ids the workers should stop. Pausing/cancelling adds one instead of cancelling a
     * worker, so the pump stays alive and keeps draining the rest of the queue. A set,
     * because two downloads can run at once and each abort must hit only its own task.
     */
    private val abortTaskIds = java.util.concurrent.ConcurrentHashMap.newKeySet<Long>()

    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private class DownloadAborted : Exception("aborted")

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        if (taskList.isEmpty()) {
            taskList.addAll(loadPersisted().withoutShadowedRows())
            publish(force = true)
        }
        acquireWakeLock()
        registerNetworkCallback()
    }

    /**
     * A task parked for "Waiting for Wi-Fi" used to stay parked until the user
     * tapped resume, even after Wi-Fi came back: nothing watched the network.
     */
    private fun registerNetworkCallback() {
        if (networkCallback != null) return
        val manager = getSystemService(ConnectivityManager::class.java) ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                if (!isMetered()) resumeWifiWaiting()
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                if (caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)) {
                    resumeWifiWaiting()
                }
            }
        }
        runCatching {
            manager.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }
    }

    private fun resumeWifiWaiting() {
        val waiting = synchronized(taskList) {
            taskList.filter { it.status == DownloadStatus.PAUSED && it.error == WAITING_FOR_WIFI }
                .onEach {
                    it.status = DownloadStatus.QUEUED
                    it.error = null
                }
        }
        if (waiting.isEmpty()) return
        publish(force = true)
        persist()
        ensureWorker()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Promote to foreground immediately so the OS never kills us mid-download.
        if (!startForegroundCompat(buildNotification(null))) {
            stopSelf()
            return START_NOT_STICKY
        }

        when (intent?.action) {
            ACTION_START -> {
                val id = intent.getLongExtra(EXTRA_ID, -1L)
                val url = intent.getStringExtra(EXTRA_URL).orEmpty()
                if (id > 0 && url.isNotBlank()) {
                    addTask(
                        DownloadTask(
                            id = id,
                            title = intent.getStringExtra(EXTRA_TITLE).orEmpty(),
                            streamUrl = url,
                            cookies = intent.getStringExtra(EXTRA_COOKIES).orEmpty(),
                            isHls = intent.getBooleanExtra(EXTRA_IS_HLS, false),
                            posterUrl = intent.getStringExtra(EXTRA_POSTER).orEmpty(),
                            quality = intent.getStringExtra(EXTRA_QUALITY).orEmpty(),
                            subjectId = intent.getStringExtra(EXTRA_SUBJECT).orEmpty(),
                            subtitleUrl = intent.getStringExtra(EXTRA_SUBTITLE_URL).orEmpty(),
                            subtitleLanguage = intent.getStringExtra(EXTRA_SUBTITLE_LANGUAGE).orEmpty()
                        )
                    )
                }
            }
            ACTION_PAUSE -> setPaused(intent.getLongExtra(EXTRA_ID, -1L))
            ACTION_RESUME -> setResumed(intent.getLongExtra(EXTRA_ID, -1L))
            ACTION_CANCEL -> cancelTask(intent.getLongExtra(EXTRA_ID, -1L))
            ACTION_STOP -> {
                stopEverything()
                return START_NOT_STICKY
            }
        }

        ensureWorker()
        return START_STICKY
    }

    override fun onDestroy() {
        networkCallback?.let { callback ->
            runCatching {
                getSystemService(ConnectivityManager::class.java)?.unregisterNetworkCallback(callback)
            }
        }
        networkCallback = null
        releaseWakeLock()
        scope.cancel()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ queue

    private fun addTask(task: DownloadTask) {
        if (taskList.any { it.id == task.id }) return
        // Re-downloading a title used to leave the old Failed/Paused row beside the new one,
        // so the same episode appeared both finished and broken in the Downloads list.
        val stale = taskList.filter {
            it.title == task.title && it.status != DownloadStatus.RUNNING && it.status != DownloadStatus.QUEUED
        }
        if (stale.isNotEmpty()) {
            taskList.removeAll(stale)
            stale.forEach { abortTaskIds -= it.id }
        }
        taskList.add(task)
        publish(force = true)
        persist()
    }

    private fun setPaused(id: Long) {
        val task = taskList.find { it.id == id } ?: return
        if (task.status == DownloadStatus.RUNNING) {
            task.status = DownloadStatus.PAUSED
            abortTaskIds += id
        } else if (task.status == DownloadStatus.QUEUED) {
            task.status = DownloadStatus.PAUSED
        }
        publish(force = true)
        persist()
    }

    private fun setResumed(id: Long) {
        val task = taskList.find { it.id == id } ?: return
        if (task.status == DownloadStatus.PAUSED || task.status == DownloadStatus.FAILED) {
            task.status = DownloadStatus.QUEUED
            // Tapping a "Waiting for Wi-Fi" row is an explicit "use this network" request.
            if (task.error == WAITING_FOR_WIFI) task.allowMetered = true
            task.error = null
            publish(force = true)
            persist()
            ensureWorker()
        }
    }

    private fun cancelTask(id: Long) {
        val task = taskList.find { it.id == id } ?: return
        if (task.status == DownloadStatus.RUNNING) {
            task.status = DownloadStatus.PAUSED // stop the loop before we delete
            abortTaskIds += id
        }
        deletePartFile(task)
        // A finished download only has the media file left; without this the mp4
        // stayed on disk after the row was removed.
        if (task.status == DownloadStatus.COMPLETED) deleteDownloadedFilesFor(this, task.title)
        taskList.removeAll { it.id == id }
        publish(force = true)
        persist()
    }

    private fun ensureWorker() {
        synchronized(workers) {
            workers.removeAll { it.isCompleted }
            while (workers.size < MAX_CONCURRENT_DOWNLOADS) {
                workers += scope.launch { runPump() }
            }
        }
    }

    /** Claims one queued task atomically; two pumps must never pick the same row. */
    private fun claimNextTask(): DownloadTask? = synchronized(taskList) {
        taskList.firstOrNull { it.status == DownloadStatus.QUEUED }?.also {
            it.status = DownloadStatus.RUNNING
        }
    }

    private val prefs by lazy { PreferencesManager(this) }

    private fun isMetered(): Boolean {
        val manager = getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = manager.activeNetwork?.let { manager.getNetworkCapabilities(it) } ?: return true
        return !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }

    private suspend fun runPump() {
        while (scope.isActive) {
            if (wakeLock?.isHeld != true) acquireWakeLock()
            val next = claimNextTask()
            if (next == null) {
                android.os.Handler(android.os.Looper.getMainLooper()).post {
                    val parked = taskList.any { it.error == WAITING_FOR_WIFI }
                    if (!parked && taskList.none { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.RUNNING }) {
                        stopEverything()
                    }
                }
                return
            }
            if (prefs.storageWifiOnly && isMetered() && !next.allowMetered) {
                next.status = DownloadStatus.PAUSED
                next.error = WAITING_FOR_WIFI
                publish(force = true)
                persist()
                return
            }
            publish(force = true)

            try {
                if (next.isHls) downloadHls(next) else downloadDirect(next)
                if (next.status == DownloadStatus.RUNNING) {
                    next.status = DownloadStatus.COMPLETED
                    next.totalBytes = next.downloadedBytes.coerceAtLeast(next.totalBytes)
                    // Kept in the list: the Downloads screen reads completed rows from here.
                }
            } catch (e: DownloadAborted) {
                // Pause/cancel already set the correct state; keep the .part file
                // so resuming never re-downloads what we already have. The pump
                // keeps running so the rest of the queue still drains.
                abortTaskIds -= next.id
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val transient = e is java.io.IOException
                if (transient && next.autoRetries < MAX_AUTO_RETRIES) {
                    next.autoRetries++
                    Log.w(TAG, "Network drop, resuming ${next.title} (${next.autoRetries}/$MAX_AUTO_RETRIES): ${e.message}")
                    next.status = DownloadStatus.QUEUED
                    next.error = null
                    publish(force = true)
                    persist()
                    kotlinx.coroutines.delay(3000L * next.autoRetries)
                } else {
                    Log.e(TAG, "Download failed: ${next.title}", e)
                    next.status = DownloadStatus.FAILED
                    next.error = e.message
                }
            } finally {
                publish(force = true)
                persist()
            }
        }
    }

    // -------------------------------------------------------------- downloads

    private suspend fun downloadDirect(task: DownloadTask) {
        if (task.streamUrl.contains(".mpd", ignoreCase = true)) {
            throw Exception("DASH downloads are not supported")
        }
        val dir = storageDir()
        val safeTitle = sanitize(task.title)
        // The part file keeps no extension: the container is decided from the bytes at
        // the end, so a wrong guess can no longer orphan a finished file.
        val part = partFileFor(dir, safeTitle)

        var existing = if (part.exists()) part.length() else 0L
        val requestBuilder = Request.Builder().url(task.streamUrl)
        applyHeaders(requestBuilder, task)
        if (existing > 0) requestBuilder.header("Range", "bytes=$existing-")

        client.newCall(requestBuilder.build()).execute().use { resp ->
            // A stale or changed remote file answers 416 or a range that starts elsewhere.
            // Restarting from zero is the only way out; retrying the same offset never succeeds.
            if (resp.code == 416 && existing > 0) {
                part.delete()
                task.downloadedBytes = 0L
                return downloadDirect(task)
            }
            val contentRange = resp.header("Content-Range").orEmpty()
            if (existing > 0 && resp.code == 206 && contentRange.isNotBlank() &&
                !contentRange.startsWith("bytes $existing-")
            ) {
                part.delete()
                task.downloadedBytes = 0L
                return downloadDirect(task)
            }
            if (!resp.isSuccessful) throw Exception("HTTP ${resp.code}")
            val body = resp.body ?: throw Exception("Empty response")
            val contentType = resp.header("Content-Type").orEmpty().lowercase()
            if (contentType.startsWith("text/") || contentType.contains("html") || contentType.contains("json")) {
                // A CDN error page arrives as a perfectly valid 200 response; saving it would
                // hand the user a 0-byte "video" that can never play.
                throw Exception("CDN returned ${contentType.ifBlank { "non-media data" }} instead of video")
            }

            val append = resp.code == 206 && existing > 0
            if (!append) {
                existing = 0L
                task.downloadedBytes = 0L
            }
            val contentLength = body.contentLength()
            task.totalBytes = if (contentLength > 0) existing + contentLength else 0L
            requireFreeSpace(dir, if (contentLength > 0) contentLength else 64L * 1024 * 1024)

            RandomAccessFile(part, "rw").use { raf ->
                if (!append) raf.setLength(0)
                raf.seek(existing)
                body.byteStream().use { input ->
                    val buffer = ByteArray(128 * 1024)
                    while (true) {
                        if (!scope.isActive || task.status != DownloadStatus.RUNNING || task.id in abortTaskIds) {
                            throw DownloadAborted()
                        }
                        val read = input.read(buffer)
                        if (read < 0) break
                        raf.write(buffer, 0, read)
                        task.downloadedBytes += read
                        publish()
                    }
                }
            }
        }

        if (part.length() == 0L) throw Exception("Downloaded file is empty")
        finalizeDownload(part, dir, safeTitle, MediaFormat.ofExtension(directExtension(task.streamUrl)), task)
        if (task.totalBytes <= 0) task.totalBytes = task.downloadedBytes
    }

    private fun directExtension(url: String): String {
        val path = url.substringBefore('?').substringBefore('#')
        val suffix = path.substringAfterLast('.', "").lowercase()
        return when (suffix) {
            "mp4", "mkv", "webm", "mov", "m4v", "ts" -> suffix
            else -> "mp4"
        }
    }

    /**
     * Downloads an HLS asset as one playable file.
     *
     * The playlist is parsed with [HlsPlaylist] so the rendition is the requested one, fMP4
     * `EXT-X-MAP` initialisation segments lead the file, `EXT-X-BYTERANGE` segments are fetched
     * as ranges and `AES-128` segments are decrypted. Without those the download either produced
     * a file that could not be opened or failed outright, which is what made every title look
     * undownloadable.
     */
    private suspend fun downloadHls(task: DownloadTask) {
        val headers = headersFor(task)

        var mediaUrl = task.mediaUrl
        if (mediaUrl.isBlank()) {
            val first = fetchText(task.streamUrl, headers)
            mediaUrl = resolveMediaUrl(task, task.streamUrl, first, task.quality)
            task.mediaUrl = mediaUrl
        }

        var mediaText = fetchText(mediaUrl, headers)
        if (HlsPlaylist.isMaster(mediaText)) {
            val nested = resolveMediaUrl(task, mediaUrl, mediaText, task.quality)
            mediaUrl = nested
            task.mediaUrl = nested
            mediaText = fetchText(nested, headers)
        }

        val playlist = HlsPlaylist.parseMedia(mediaText, mediaUrl)
        if (playlist.segments.isEmpty()) throw Exception("No video segments in the playlist")
        if (playlist.segments.any { it.key?.isSampleAes == true }) {
            throw Exception("Stream is DRM protected (SAMPLE-AES) and cannot be saved")
        }

        val dir = storageDir()
        val safeTitle = sanitize(task.title)
        val part = partFileFor(dir, safeTitle)
        val fallbackFormat = when (playlist.container) {
            HlsContainer.FMP4 -> MediaFormat.MP4
            HlsContainer.MPEG_TS, HlsContainer.UNKNOWN -> MediaFormat.MPEG_TS
        }

        task.totalSegments = playlist.segments.size
        var resumeIndex = task.segmentIndex.coerceIn(0, playlist.segments.size)
        if (resumeIndex > 0 && task.totalSegments > 0 && task.totalSegments != playlist.segments.size) {
            resumeIndex = 0
            task.segmentIndex = 0
            task.downloadedBytes = 0L
            task.safeOffset = 0L
        }
        if (resumeIndex > 0) {
            // A stale index (no .part) or a changed init segment would splice two different
            // fMP4 headers into one file, so those resumes restart instead of guessing.
            val mapChanged = playlist.segments.take(resumeIndex)
                .any { it.initSegment != playlist.segments[resumeIndex - 1].initSegment }
            if (!part.exists() || part.length() == 0L || mapChanged) {
                resumeIndex = 0
                task.segmentIndex = 0
                task.downloadedBytes = 0L
            }
        }

        requireFreeSpace(dir, 64L * 1024 * 1024)
        val keys = HashMap<String, ByteArray>()
        var writtenInit = playlist.segments.firstOrNull()?.initSegment
        var segments = playlist.segments
        var refreshes = 0

        RandomAccessFile(part, "rw").use { raf ->
            if (resumeIndex == 0) {
                raf.setLength(0)
                task.downloadedBytes = 0L
                writtenInit = null
            } else {
                // Append from the last checkpoint, not from wherever the file happens to end:
                // a kill between a write and its checkpoint left bytes past the counter, and
                // re-downloading from the counter duplicated those segments into the container.
                if (task.safeOffset in 1..raf.length()) raf.setLength(task.safeOffset)
                raf.seek(raf.length())
                task.segmentIndex = resumeIndex
                task.downloadedBytes = raf.length()
            }

            var i = resumeIndex
            while (i < segments.size) {
                if (!scope.isActive || task.status != DownloadStatus.RUNNING || task.id in abortTaskIds) {
                    throw DownloadAborted()
                }
                val segment = segments[i]

                val init = segment.initSegment
                if (init != null && init != writtenInit) {
                    var initBytes = fetchBytes(init.url, headers, init.byteRange)
                        ?: throw Exception("Initialisation segment failed")
                    initBytes = decryptInitIfEncrypted(initBytes, segment.key, segment.sequence, keys, headers)
                    raf.write(initBytes)
                    task.downloadedBytes += initBytes.size
                    writtenInit = init
                }

                val fetched = fetchBytes(segment.url, headers, segment.byteRange)
                if (fetched == null) {
                    // Signed CDN URLs expire while a long title is downloading. Re-reading the
                    // playlist hands the remaining segments fresh signatures instead of failing
                    // at the last segment and throwing away everything already on disk.
                    if (refreshes < MAX_PLAYLIST_REFRESHES) {
                        refreshes++
                        val fresh = runCatching {
                            HlsPlaylist.parseMedia(fetchText(mediaUrl, headers), mediaUrl)
                        }.getOrNull()
                        if (fresh != null && fresh.segments.size == segments.size) {
                            Log.i(TAG, "Playlist refreshed after segment ${i + 1} failed (retry $refreshes)")
                            segments = fresh.segments
                            continue
                        }
                    }
                    throw Exception("Segment ${i + 1} of ${segments.size} failed after 3 attempts")
                }
                var bytes = fetched

                val key = segment.key
                if (key != null && key.isAes128) {
                    val keyUri = key.uri ?: throw Exception("Encrypted segment has no key URI")
                    val keyBytes = keys.getOrPut(keyUri) {
                        fetchBytes(keyUri, headers, null) ?: throw Exception("AES key download failed")
                    }
                    bytes = try {
                        HlsCrypto.decrypt(bytes, keyBytes, HlsCrypto.ivFor(key, segment.sequence))
                    } catch (e: Exception) {
                        throw Exception("Could not decrypt segment ${i + 1}: ${e.message}")
                    }
                }

                if (MediaSignature.looksLikeText(bytes)) {
                    throw Exception("Segment ${i + 1} returned a web page instead of media")
                }
                raf.write(bytes)
                task.segmentIndex = i + 1
                task.safeOffset = raf.filePointer
                task.totalSegments = segments.size
                task.downloadedBytes = raf.filePointer
                publish()
                val now = System.currentTimeMillis()
                if (now - lastCheckpointAt > CHECKPOINT_INTERVAL_MS) {
                    lastCheckpointAt = now
                    persist()
                }
                i++
            }
        }

        if (part.length() == 0L) throw Exception("Downloaded file is empty")
        finalizeDownload(part, dir, safeTitle, fallbackFormat, task)
        task.totalBytes = task.downloadedBytes
    }

    /**
     * `EXT-X-MAP` payloads are usually plain, but some CDNs encrypt them with the active
     * `EXT-X-KEY`. Decrypting only when the bytes are not already a media signature keeps
     * both kinds of playlist working.
     */
    private fun decryptInitIfEncrypted(
        bytes: ByteArray,
        key: com.flixvora.core.HlsKey?,
        sequence: Int,
        keys: HashMap<String, ByteArray>,
        headers: Map<String, String>,
    ): ByteArray {
        if (key == null || !key.isAes128) return bytes
        if (MediaSignature.looksLikeIsoBmff(bytes) || MediaSignature.looksLikeMpegTs(bytes)) return bytes
        val keyUri = key.uri ?: return bytes
        val keyBytes = runCatching { keys.getOrPut(keyUri) { fetchBytes(keyUri, headers, null) ?: ByteArray(0) } }
            .getOrNull()?.takeIf { it.size == 16 } ?: return bytes
        return runCatching { HlsCrypto.decrypt(bytes, keyBytes, HlsCrypto.ivFor(key, sequence)) }
            .getOrDefault(bytes)
    }

    /** Master playlist -> the rendition the user asked for (highest when no tier is given). */
    private fun resolveMediaUrl(task: DownloadTask, masterUrl: String, text: String, quality: String?): String {
        if (!HlsPlaylist.isMaster(text)) return masterUrl
        val variants = HlsPlaylist.parseMaster(text, masterUrl)
        Log.i(TAG, "HLS variants: " + variants.joinToString { "${it.height}p@${it.bandwidth}${if (it.hasMuxedAudio) "" else "(ext-audio)"}" })
        val variant = HlsPlaylist.selectVariant(variants, HlsPlaylist.heightOf(quality))
            ?: throw Exception("Playlist advertises no usable rendition")
        Log.i(TAG, "HLS rendition ${variant.width}x${variant.height} (${variant.bandwidth} bps) for ${quality.orEmpty().ifBlank { "best" }}")
        if (variant.height > 0) task.quality = "${variant.height}p"
        return variant.url
    }

    /**
     * Names a finished download after the container it really is, and only rejects bytes that
     * cannot be video at all.
     *
     * The old check compared the file against the container *guessed from the playlist* and
     * threw away a fully downloaded title when the guess was wrong (fMP4 served under `.ts`
     * URLs, signed URLs without a suffix, encrypted `EXT-X-MAP`). Every one of those cases
     * ended as "downloaded 100%, then Failed".
     */
    private fun finalizeDownload(
        part: File,
        dir: File,
        safeTitle: String,
        fallback: MediaFormat,
        task: DownloadTask,
    ): File {
        val length = part.length()
        if (length < MIN_PLAYABLE_BYTES) {
            throw Exception("Download stopped at ${length / 1024} KB — the server closed the transfer early")
        }
        val head = MediaSignature.head(part)
            ?: throw Exception("Downloaded file could not be read back")
        if (MediaSignature.looksLikeText(head)) {
            throw Exception("Server returned a web page instead of video")
        }
        var format = MediaSignature.of(head)
        if (format == MediaFormat.UNKNOWN) {
            // Unknown signature: keep the playlist's own answer instead of failing the download.
            format = fallback
            Log.w(TAG, "Unrecognised container for $safeTitle, saving as .${format.extension}")
        }
        val target = File(dir, "$safeTitle.${format.extension}")
        dir.listFiles()?.forEach { stale ->
            if (stale.isFile && stale != part && stale.name != target.name &&
                stale.name.startsWith("$safeTitle.") &&
                MEDIA_EXTENSIONS.any { stale.name.endsWith(".$it", ignoreCase = true) }
            ) {
                // A leftover from an earlier attempt with another container (e.g. .ts next to
                // the real .mp4) would shadow the new file in the Downloads list.
                stale.delete()
            }
        }
        finalizeFile(part, target)
        task.savedExtension = format.extension
        saveSubtitleIfRequested(dir, safeTitle, task)
        Log.i(TAG, "Saved $safeTitle as ${format.extension} (${length / (1024 * 1024)} MB)")
        return target
    }

    /**
     * Saves the subtitle the user picked in the download sheet next to the media file, as
     * `<title>.<lang>.vtt`.
     *
     * A failure here must not fail the download: the video is already on disk and is worth
     * keeping even when the subtitle host is down. The task keeps [DownloadTask.subtitleUrl]
     * blank after a failed save so the UI can say the subtitles are missing.
     */
    private fun saveSubtitleIfRequested(dir: File, safeTitle: String, task: DownloadTask) {
        val url = task.subtitleUrl
        if (url.isBlank()) return
        val language = task.subtitleLanguage.ifBlank { "subtitle" }
        val safeLanguage = language.replace(Regex("[^A-Za-z0-9]+"), "_").trim('_').ifBlank { "subtitle" }
        val target = File(dir, "$safeTitle.$safeLanguage.vtt")
        runCatching {
            val request = Request.Builder().url(url).get().apply {
                task.cookies.takeIf { it.isNotBlank() }?.let { header("Cookie", it) }
            }.build()
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) error("subtitle HTTP ${response.code}")
                val body = response.body?.string().orEmpty()
                if (body.isBlank()) error("subtitle body was empty")
                target.writeText(body)
            }
            Log.i(TAG, "Saved subtitle ${target.name}")
        }.onFailure { e ->
            Log.w(TAG, "Subtitle download failed for $safeTitle: ${e.message}")
            runCatching { target.delete() }
            task.error = task.error ?: "Subtitle not saved"
        }
    }

    private fun finalizeFile(part: File, target: File) {
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            // copyTo needs a second copy on disk; when storage is full that is what turned a
            // finished download into "failed" with nothing to show for the data spent.
            try {
                part.copyTo(target, overwrite = true)
                part.delete()
            } catch (e: Exception) {
                target.delete()
                throw Exception(if (isOutOfSpace(e)) "Not enough free storage to save the file" else e.message ?: "Could not save the file")
            }
        }
    }

    private fun isOutOfSpace(error: Throwable): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is java.io.IOException && current.message?.contains("ENOSPC", true) == true) return true
            current = current.cause
        }
        return false
    }

    /**
     * Reads a playlist. Retried because a single timeout used to fail the whole download
     * before the first segment was even fetched, on exactly the flaky mobile links people
     * download on.
     */
    private fun fetchText(url: String, headers: Map<String, String>): String {
        CastleNetworkClient.getInMemoryPlaylist(url)?.let { return String(it, Charsets.UTF_8) }
        var lastError: Exception? = null
        for (attempt in 1..PLAYLIST_ATTEMPTS) {
            try {
                val builder = Request.Builder().url(url)
                headers.forEach { (k, v) -> builder.header(k, v) }
                client.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) throw Exception("HTTP ${resp.code} for playlist")
                    return resp.body?.string() ?: throw Exception("Empty playlist body")
                }
            } catch (e: DownloadAborted) {
                throw e
            } catch (e: Exception) {
                lastError = e
                Log.w(TAG, "playlist attempt $attempt failed: ${e.message}")
            }
            if (attempt < PLAYLIST_ATTEMPTS) Thread.sleep(1200L * attempt)
        }
        throw Exception("Could not read the stream playlist (${lastError?.message ?: "network error"})")
    }

    /**
     * Fetches one resource, honouring an `EXT-X-BYTERANGE` range. Returns null after three
     * attempts so the caller can fail with the segment number instead of a generic IO error.
     */
    private fun fetchBytes(url: String, headers: Map<String, String>, range: HlsByteRange?): ByteArray? {
        var attempt = 0
        var lastError: Exception? = null
        val wantsRange = range != null && range.length > 0
        CastleNetworkClient.getInMemoryPlaylist(url)?.let { data ->
            if (!wantsRange) return data
            val start = range!!.offset.toInt().coerceIn(0, data.size)
            val end = (start + range.length).toInt().coerceAtMost(data.size)
            return data.copyOfRange(start, end)
        }
        while (attempt < SEGMENT_ATTEMPTS) {
            attempt++
            try {
                val builder = Request.Builder().url(url)
                headers.forEach { (k, v) -> builder.header(k, v) }
                if (wantsRange) {
                    builder.header("Range", "bytes=${range!!.offset}-${range.offset + range.length - 1}")
                }
                client.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        lastError = Exception("HTTP ${resp.code}")
                        // 4xx means the signed URL died, not a flaky link: let the caller
                        // refresh the playlist instead of hammering the same dead URL.
                        if (resp.code in 400..499) return null
                        return@use
                    }
                    val body = resp.body ?: run {
                        lastError = Exception("empty body")
                        return@use
                    }
                    val bytes = body.bytes()
                    if (wantsRange && bytes.size > range!!.length) {
                        // The CDN ignored the range header and sent the whole resource.
                        val start = range.offset.toInt().coerceIn(0, bytes.size)
                        val end = (start + range.length).toInt().coerceAtMost(bytes.size)
                        return bytes.copyOfRange(start, end)
                    }
                    return bytes
                }
            } catch (e: DownloadAborted) {
                throw e
            } catch (e: Exception) {
                lastError = e
            }
            if (attempt < SEGMENT_ATTEMPTS) Thread.sleep(800L * attempt)
        }
        Log.w(TAG, "fetch failed: ${lastError?.message} ($url)")
        return null
    }

    private fun applyHeaders(builder: Request.Builder, task: DownloadTask) {
        headersFor(task).forEach { (k, v) -> builder.header(k, v) }
    }

    /** Builds the request headers the CDN expects (UA always; Referer/Cookie as needed). */
    private fun headersFor(task: DownloadTask): Map<String, String> {
        val headers = LinkedHashMap<String, String>()
        val host = task.streamUrl.lowercase()
        val isAnifamHost = host.contains("dramahot") || host.contains("zokoanime") ||
            host.contains("megaplay")
        // Match the player's User-Agent per provider: MovieBox CDNs reject the
        // plain okhttp UA, while the anifam/dramahot CDN expects it.
        headers["User-Agent"] = if (isAnifamHost) {
            "okhttp/4.12.0"
        } else {
            "MovieBoxPro/16.2.1 (Android 14; com.community.mbox.in)"
        }

        val cookies = task.cookies
        if (cookies.isNotEmpty()) {
            val looksLikeHeaderBag = cookies.contains("=") &&
                (cookies.contains("Referer=") || cookies.contains("Origin=") ||
                    cookies.contains("User-Agent=") || cookies.contains("X-"))
            if (looksLikeHeaderBag) {
                cookies.split(";").forEach { pair ->
                    val parts = pair.split("=", limit = 2)
                    if (parts.size == 2) headers[parts[0].trim()] = parts[1].trim()
                }
            } else {
                headers["Cookie"] = cookies
            }
        }

        // The dramahot/zokoanime HLS CDN returns 403 without a Referer.
        if (isAnifamHost && !headers.containsKey("Referer")) {
            headers["Referer"] = "https://zokoanime.video/"
        }
        return headers
    }

    // -------------------------------------------------------------- helpers

    private fun requireFreeSpace(dir: File, needed: Long) {
        val free = dir.usableSpace
        if (free > 0 && free < needed.coerceAtLeast(64L * 1024 * 1024)) {
            throw Exception("Not enough free storage (${free / (1024 * 1024)} MB available)")
        }
    }

    private fun storageDir(): File {
        try {
            val pubDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                "Flixvora"
            )
            if (pubDir.exists() || pubDir.mkdirs()) {
                val test = File(pubDir, ".test_${System.currentTimeMillis()}")
                if (test.createNewFile()) {
                    test.delete()
                    return pubDir
                }
            }
        } catch (_: Throwable) {}
        try {
            val appExt = getExternalFilesDir(Environment.DIRECTORY_MOVIES)
            if (appExt != null) {
                val appDir = File(appExt, "Flixvora")
                if (appDir.exists() || appDir.mkdirs()) return appDir
            }
        } catch (_: Throwable) {}
        val internalDir = File(filesDir, "Flixvora")
        if (!internalDir.exists()) internalDir.mkdirs()
        return internalDir
    }

    private fun sanitize(title: String): String = title.replace(Regex("[^a-zA-Z0-9.-]"), "_")

    /**
     * The single `.part` file a title downloads into.
     *
     * Earlier builds named it after a guessed extension (`Title.ts.part`), so an existing
     * partial is adopted instead of being abandoned when the guess changes between attempts.
     */
    private fun partFileFor(dir: File, safeTitle: String): File {
        val canonical = File(dir, "$safeTitle.part")
        if (canonical.exists()) return canonical
        val legacy = dir.listFiles()?.firstOrNull {
            it.isFile && it.name.startsWith("$safeTitle.") && it.name.endsWith(".part")
        }
        if (legacy != null && legacy.absolutePath != canonical.absolutePath) {
            if (legacy.renameTo(canonical)) return canonical
            return legacy
        }
        return canonical
    }

    private fun deletePartFile(task: DownloadTask) {
        try {
            val prefix = sanitize(task.title)
            storageDir().listFiles()?.forEach { file ->
                if (file.isFile && file.name.startsWith("$prefix.") && file.name.endsWith(".part")) {
                    file.delete()
                }
            }
        } catch (_: Throwable) {}
    }

    private fun publish(force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastPublish < 400) return
        lastPublish = now
        _snapshot.value = DownloadSnapshot(_snapshot.value.revision + 1, taskList.toList())
        updateNotification()
    }

    // -------------------------------------------------------------- persistence

    private fun persist() {
        try {
            val arr = JSONArray()
            taskList.forEach { t ->
                arr.put(JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("streamUrl", t.streamUrl)
                    put("cookies", t.cookies)
                    put("isHls", t.isHls)
                    put("posterUrl", t.posterUrl)
                    put("subjectId", t.subjectId)
                    put("downloadedBytes", t.downloadedBytes)
                    put("totalBytes", t.totalBytes)
                    put("status", if (t.status == DownloadStatus.RUNNING) DownloadStatus.QUEUED else t.status)
                    put("quality", t.quality)
                    put("allowMetered", t.allowMetered)
                    put("mediaUrl", t.mediaUrl)
                    put("segmentIndex", t.segmentIndex)
                    put("totalSegments", t.totalSegments)
                    put("error", t.error.orEmpty())
                    put("savedExtension", t.savedExtension)
                    put("subtitleUrl", t.subtitleUrl)
                    put("subtitleLanguage", t.subtitleLanguage)
                    put("safeOffset", t.safeOffset)
                    put("autoRetries", t.autoRetries)
                })
            }
            val target = File(filesDir, STATE_FILE)
            val temp = File(filesDir, "$STATE_FILE.tmp")
            temp.writeText(arr.toString())
            if (!temp.renameTo(target)) {
                target.writeText(arr.toString())
                temp.delete()
            }
        } catch (e: Exception) {
            Log.w(TAG, "persist failed: ${e.message}")
        }
    }

    /**
     * Drops rows that a finished download of the same title already covers. A failed attempt
     * that was later downloaded successfully used to stay in the queue forever, so one episode
     * showed up as both "Failed" and "Completed" after every restart.
     */
    private fun List<DownloadTask>.withoutShadowedRows(): List<DownloadTask> {
        val finished = filter { it.status == DownloadStatus.COMPLETED }.map { it.title }.toSet()
        if (finished.isEmpty()) return this
        return filterNot { it.status != DownloadStatus.COMPLETED && it.title in finished }
    }

    private fun loadPersisted(): List<DownloadTask> {
        return try {
            val file = File(filesDir, STATE_FILE)
            if (!file.exists()) return emptyList()
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.getJSONObject(i)
                val storedStatus = o.optInt("status")
                // A task that was mid-download when the process died is stored as
                // QUEUED and resumes automatically; an explicitly paused or failed
                // task stays paused so it does not start on its own; a completed
                // task is restored as-is so the Downloads list survives restarts.
                val restoredStatus = when (storedStatus) {
                    DownloadStatus.COMPLETED -> DownloadStatus.COMPLETED
                    DownloadStatus.FAILED -> DownloadStatus.FAILED
                    DownloadStatus.PAUSED -> DownloadStatus.PAUSED
                    else -> DownloadStatus.QUEUED
                }
                DownloadTask(
                    id = o.optLong("id"),
                    title = o.optString("title"),
                    streamUrl = o.optString("streamUrl"),
                    cookies = o.optString("cookies"),
                    isHls = o.optBoolean("isHls"),
                    posterUrl = o.optString("posterUrl"),
                    subjectId = o.optString("subjectId"),
                    downloadedBytes = o.optLong("downloadedBytes"),
                    totalBytes = o.optLong("totalBytes"),
                    status = restoredStatus,
                    quality = o.optString("quality"),
                    savedExtension = o.optString("savedExtension"),
                    subtitleUrl = o.optString("subtitleUrl"),
                    subtitleLanguage = o.optString("subtitleLanguage"),
                    safeOffset = o.optLong("safeOffset"),
                    autoRetries = o.optInt("autoRetries"),
                    allowMetered = o.optBoolean("allowMetered"),
                    mediaUrl = o.optString("mediaUrl"),
                    segmentIndex = o.optInt("segmentIndex"),
                    totalSegments = o.optInt("totalSegments")
                ).also { task ->
                    // Keep the "parked for Wi-Fi" marker: a restored task that lost it
                    // looked like a user pause and never resumed on its own.
                    if (restoredStatus == DownloadStatus.PAUSED) {
                        task.error = o.optString("error").takeIf { it == WAITING_FOR_WIFI }
                    } else if (restoredStatus == DownloadStatus.FAILED) {
                        task.error = o.optString("error").ifBlank { "Download failed" }
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "loadPersisted failed: ${e.message}")
            emptyList()
        }
    }

    // -------------------------------------------------------------- notification

    private fun buildNotification(task: DownloadTask?): Notification {
        val active = task ?: taskList.firstOrNull { it.status == DownloadStatus.RUNNING }
        val parked = taskList.firstOrNull { it.error == WAITING_FOR_WIFI }
        val text = when {
            active == null && parked != null -> "Waiting for Wi-Fi · ${parked.title}"
            active == null -> "Preparing downloads…"
            active.totalBytes > 0 -> "${active.progress}% • ${active.title}"
            else -> "Downloading ${active.title}"
        }
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Flixvora downloads")
            .setContentText(text)
            .setSmallIcon(R.drawable.ic_stat_flixvora)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        if (active != null && active.totalBytes > 0) {
            builder.setProgress(100, active.progress, false)
        } else {
            builder.setProgress(0, 0, true)
        }
        return builder.build()
    }

    private fun updateNotification() {
        try {
            val manager = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager ?: return
            manager.notify(NOTIFICATION_ID, buildNotification(null))
        } catch (_: Throwable) {}
    }

    private fun startForegroundCompat(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "startForeground failed", e)
            false
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Downloads",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows progress while episodes download in the background"
                setShowBadge(false)
            }
            (getSystemService(NOTIFICATION_SERVICE) as? NotificationManager)
                ?.createNotificationChannel(channel)
        }
    }

    private fun stopEverything() {
        persist()
        releaseWakeLock()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Throwable) {}
        stopSelf()
    }

    private fun acquireWakeLock() {
        try {
            val pm = getSystemService(POWER_SERVICE) as? PowerManager ?: return
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Flixvora:DownloadWakeLock").apply {
                setReferenceCounted(false)
                acquire(2 * 60 * 60 * 1000L)
            }
        } catch (e: Exception) {
            Log.w(TAG, "wakeLock failed: ${e.message}")
        }
    }

    private fun releaseWakeLock() {
        try {
            if (wakeLock?.isHeld == true) wakeLock?.release()
        } catch (_: Throwable) {}
        wakeLock = null
    }
}
