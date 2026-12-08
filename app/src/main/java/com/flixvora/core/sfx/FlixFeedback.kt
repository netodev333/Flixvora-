package com.flixvora.core.sfx

import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.staticCompositionLocalOf
import com.flixvora.R
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * What the UI talks to. Everything plays through here so a screen never touches SoundPool, and so a
 * test can swap in a recorder ([RecordingFeedback]) and assert what a gesture produced.
 */
interface Feedback {
    fun play(event: Sfx)

    fun haptic(level: FlixHaptic)
}

/** A tap on a card, chip or row: click plus the lightest buzz. */
fun Feedback.tap() {
    play(Sfx.TAP)
    haptic(FlixHaptic.LIGHT)
}

/** Moving between tabs: a higher tick and the detent feel. */
fun Feedback.selection() {
    play(Sfx.TAB_TICK)
    haptic(FlixHaptic.SELECTION)
}

/** A settings switch flipping. */
fun Feedback.toggle() {
    play(Sfx.TOGGLE)
    haptic(FlixHaptic.LIGHT)
}

/** Saved something: two-note bell and a success pattern. */
fun Feedback.saved() {
    play(Sfx.WISHLIST_ADD)
    haptic(FlixHaptic.SUCCESS)
}

/** Deleted something: falling bell, no celebration. */
fun Feedback.removed() {
    play(Sfx.REMOVE)
    haptic(FlixHaptic.LIGHT)
}

/** A refused action: wrong PIN, blocked playback. */
fun Feedback.refused() {
    play(Sfx.PIN_ERROR)
    haptic(FlixHaptic.ERROR)
}

/** Something worth a look: an update, a failed download. */
fun Feedback.warn() {
    play(Sfx.UPDATE_AVAILABLE)
    haptic(FlixHaptic.WARNING)
}

/**
 * The real engine: a preloaded [SoundPool] for the clips and explicit-amplitude vibration
 * waveforms for the haptics. A process-wide singleton, because both pools and vibrators are
 * expensive to build and are wanted by every screen.
 */
object FlixFeedback : Feedback {

    @Volatile
    private var settings: SfxSettings = SfxSettings.DEFAULT

    private val policy = SfxPolicy()
    private val lock = Any()

    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "flix-sfx").apply { isDaemon = true }
    }

    private val soundIds = ConcurrentHashMap<Int, Int>()
    private val loadedIds = ConcurrentHashMap.newKeySet<Int>()

    @Volatile
    private var pool: SoundPool? = null

    @Volatile
    private var initialized = false

    @Volatile
    private var clickStream = 0

    private var audioManager: AudioManager? = null
    private var notificationManager: NotificationManager? = null
    private var vibrator: Vibrator? = null

    /** Robolectric has no SoundPool or Vibrator worth driving; the tests use a fake instead. */
    val isRobolectric: Boolean = Build.FINGERPRINT.equals("robolectric", ignoreCase = true)

    fun applySettings(value: SfxSettings) {
        settings = value.copy(volume = SfxSettings.sanitizeVolume(value.volume))
    }

    fun currentSettings(): SfxSettings = settings

    fun init(context: Context) {
        if (initialized || isRobolectric) return
        synchronized(lock) {
            if (initialized) return
            initialized = true
            val app = context.applicationContext
            audioManager = app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            notificationManager = app.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            vibrator = runCatching {
                if (Build.VERSION.SDK_INT >= 31) {
                    app.getSystemService(VibratorManager::class.java)?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            }.getOrNull()
            // Loading a sample costs a MediaCodec setup. The tap clips are wanted on the very
            // first touch, so they load now; the rest wait out the cold start.
            executor.execute {
                runCatching {
                    val sp = SoundPool.Builder()
                        .setMaxStreams(4)
                        // Media, not sonification: screen recorders capture the media stream, so
                        // tagging these as assistance sounds left every recording silent, and the
                        // media stream is the volume a UI sound belongs to.
                        .setAudioAttributes(
                            AudioAttributes.Builder()
                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                                .build()
                        )
                        .build()
                    sp.setOnLoadCompleteListener { _, sampleId, status ->
                        if (status == 0) loadedIds += sampleId
                    }
                    pool = sp
                    val immediate = listOf(Sfx.TAP, Sfx.TAB_TICK, Sfx.TOGGLE)
                    immediate.forEach { event ->
                        soundIds[event.ordinal] = sp.load(app, rawOf(event), 1)
                    }
                    runCatching { Thread.sleep(PRELOAD_DELAY_MS) }
                    Sfx.entries.filter { it !in immediate }.forEach { event ->
                        soundIds[event.ordinal] = sp.load(app, rawOf(event), 1)
                    }
                }
            }
        }
    }

    override fun play(event: Sfx) {
        if (isRobolectric) return
        val sp = pool ?: return
        val now = SystemClock.elapsedRealtime()
        val snapshot = settings
        synchronized(lock) {
            if (!policy.canPlay(event, now, snapshot, phoneIsQuiet(snapshot))) return
            policy.recordPlay(event, now)
        }
        val sampleId = soundIds[event.ordinal] ?: return
        if (sampleId !in loadedIds) return
        // Volume is applied as a curve, not linearly: at 0.5 the clip should already sound quiet.
        val gain = Math.pow(snapshot.volume.toDouble(), 1.4).toFloat().coerceIn(0f, 1f)
        runCatching {
            if (event.isTapLike) {
                // Two quick taps must not overlap into a buzz.
                if (clickStream != 0) sp.stop(clickStream)
                clickStream = sp.play(sampleId, gain, gain, 1, 0, 1f)
            } else {
                if (clickStream != 0) {
                    sp.stop(clickStream)
                    clickStream = 0
                }
                sp.play(sampleId, gain, gain, 2, 0, 1f)
            }
        }
    }

    override fun haptic(level: FlixHaptic) {
        if (isRobolectric) return
        val now = SystemClock.elapsedRealtime()
        val snapshot = settings
        synchronized(lock) {
            if (!policy.canVibrate(level, now, snapshot)) return
            policy.recordVibrate(now)
        }
        val (timings, amplitudes) = WAVEFORMS.getValue(level)
        val vib = vibrator ?: return
        if (!vib.hasVibrator()) return
        executor.execute {
            runCatching {
                if (Build.VERSION.SDK_INT >= 26) {
                    vib.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vib.vibrate(timings.sum())
                }
            }
        }
    }

    /** Silent or vibrate ringer, or a Do Not Disturb filter that is dropping notifications. */
    private fun phoneIsQuiet(snapshot: SfxSettings): Boolean {
        if (!snapshot.respectSilent) return false
        val ringer = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        val filter = notificationManager?.currentInterruptionFilter
            ?: NotificationManager.INTERRUPTION_FILTER_ALL
        return ringer != AudioManager.RINGER_MODE_NORMAL ||
            (filter != NotificationManager.INTERRUPTION_FILTER_ALL &&
                filter != NotificationManager.INTERRUPTION_FILTER_UNKNOWN)
    }

    /** Static references, so the resource shrinker keeps every clip in release builds. */
    private fun rawOf(event: Sfx): Int = when (event) {
        Sfx.TAP -> R.raw.sfx_tap
        Sfx.TAB_TICK -> R.raw.sfx_tab_tick
        Sfx.TOGGLE -> R.raw.sfx_toggle
        Sfx.RAIL_SWIPE -> R.raw.sfx_rail_swipe
        Sfx.CARD_SWIPE -> R.raw.sfx_card_swipe
        Sfx.PAGE_SWIPE -> R.raw.sfx_nav_swipe
        Sfx.GRID_SCROLL -> R.raw.sfx_grid_scroll
        Sfx.SEARCH_OPEN -> R.raw.sfx_search_open
        Sfx.WISHLIST_ADD -> R.raw.sfx_wishlist_add
        Sfx.REMOVE -> R.raw.sfx_remove
        Sfx.PROFILE_SWITCH -> R.raw.sfx_profile_switch
        Sfx.DOWNLOAD_START -> R.raw.sfx_download_start
        Sfx.DOWNLOAD_DONE -> R.raw.sfx_download_done
        Sfx.DOWNLOAD_FAILED -> R.raw.sfx_download_failed
        Sfx.UPDATE_AVAILABLE -> R.raw.sfx_update
        Sfx.PLAY_START -> R.raw.sfx_play
        Sfx.PAUSE -> R.raw.sfx_pause
        Sfx.PIN_OK -> R.raw.sfx_pin_ok
        Sfx.PIN_ERROR -> R.raw.sfx_pin_error
    }

    /**
     * Explicit amplitudes, the same seven presets the Capacitor Haptics plugin documents. Predefined
     * system effects are avoided on purpose: several OEM skins and a disabled system "touch feedback"
     * setting silence them, and the user then reports the app as having no haptics at all.
     */
    private val WAVEFORMS: Map<FlixHaptic, Pair<LongArray, IntArray>> = mapOf(
        FlixHaptic.SELECTION to (longArrayOf(0, 30) to intArrayOf(0, 120)),
        FlixHaptic.LIGHT to (longArrayOf(0, 50) to intArrayOf(0, 110)),
        FlixHaptic.MEDIUM to (longArrayOf(0, 43) to intArrayOf(0, 180)),
        FlixHaptic.HEAVY to (longArrayOf(0, 60) to intArrayOf(0, 255)),
        FlixHaptic.SUCCESS to (longArrayOf(0, 35, 65, 21) to intArrayOf(0, 250, 0, 180)),
        FlixHaptic.WARNING to (longArrayOf(0, 30, 40, 30) to intArrayOf(0, 255, 0, 255)),
        FlixHaptic.ERROR to (longArrayOf(0, 27, 45, 50) to intArrayOf(0, 120, 0, 250))
    )

    /** Exposed for the resource test: every event must resolve to a bundled clip. */
    fun rawResOf(event: Sfx): Int = rawOf(event)

    private const val PRELOAD_DELAY_MS = 1500L
}

/**
 * The feedback every composable reads. Defaults to the real engine; tests provide a recorder so a
 * gesture's sound and haptic can be asserted without a device.
 */
val LocalFeedback = staticCompositionLocalOf<Feedback> { FlixFeedback }

/** A [Feedback] that only remembers what it was asked to do. */
class RecordingFeedback : Feedback {
    val sounds = mutableListOf<Sfx>()
    val haptics = mutableListOf<FlixHaptic>()

    override fun play(event: Sfx) {
        sounds += event
    }

    override fun haptic(level: FlixHaptic) {
        haptics += level
    }

    fun clear() {
        sounds.clear()
        haptics.clear()
    }
}
