package com.flixvora.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.view.WindowManager
import android.view.accessibility.AccessibilityManager

import com.flixvora.core.AudioTrackPicker
import com.flixvora.core.LanguageCodes
import com.flixvora.core.PlaybackSpinner
import com.flixvora.core.PlayerControls
import com.flixvora.core.PlayerOrientation
import com.flixvora.core.PlayerOrientationPolicy
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.Sfx
import com.flixvora.ui.design.AmbientSideGlow
import com.flixvora.ui.design.rememberArtworkColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.res.stringResource
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.flixvora.data.model.SubtitleItem
import com.flixvora.data.AudioTrackMetadata
import com.flixvora.data.EpisodeItem
import com.flixvora.data.MediaTitle
import com.flixvora.data.PlayerSession
import com.flixvora.data.StreamSource
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.theme.LocalAccentTheme
import kotlinx.coroutines.delay
import kotlin.math.abs

private const val CONTROLS_TIMEOUT_MS = 3000L
private const val SEEK_STEP_MS = 10_000L
private const val NEXT_EPISODE_WINDOW_MS = 30_000L
private const val RESUME_THRESHOLD_MS = 60_000L
private const val BOOST_SPEED = 2f
private const val BOOST_WINDOW_MS = 5000L
private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

private enum class SheetTab(val label: String) {
    EPISODES("Episodes"),
    AUDIO("Audio"),
    SUBTITLES("Subtitles"),
    QUALITY("Quality"),
    SPEED("Speed"),
}

private data class TrackOption(
    val id: String,
    val label: String,
    val group: Tracks.Group,
    val index: Int,
    val language: String? = null,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlixPlayerOverlay(
    session: PlayerSession,
    title: MediaTitle? = null,
    resumeMs: Long = 0L,
    sources: List<StreamSource> = emptyList(),
    activeSourceId: String = "",
    autoplayEnabled: Boolean = true,
    subtitleSizeSp: Int = 16,
    preferredSubtitleLanguage: String = "",
    /**
     * Highest video height the player may use, taken from the stream quality the user picked.
     * Without this ExoPlayer's adaptive selector is free to stay on a 360p rendition while the
     * UI says 1080p, which is exactly the complaint: "I chose 1080p but it looks like 360p".
     */
    preferredVideoHeight: Int = 0,
    /** Light spilled from the poster on both edges of the picture. Off means a plain black frame. */
    ambientGradient: Boolean = true,
    onClose: () -> Unit,
    onEnterPip: () -> Unit,
    onNotify: (String) -> Unit,
    onPlayerError: () -> Boolean = { false },
    onProgress: (Long, Long) -> Unit = { _, _ -> },
    onPlayEpisode: (Int, EpisodeItem) -> Unit = { _, _ -> },
    onSelectSource: (StreamSource) -> Unit = {},
    onAutoplayChange: (Boolean) -> Unit = {},
    onMinimizeToAudio: () -> Unit = {},
    onSelectAudioLanguage: (AudioTrackMetadata) -> Unit = {},
    /** Download the stream currently playing; null hides the action (e.g. offline playback). */
    onDownload: (() -> Unit)? = null,
    /** True while a Cast receiver is connected; the phone must stay silent then. */
    castActive: Boolean = false,
    /** Reports the phone's position so a later cast starts where the viewer is. */
    onCastProgress: (Long, Long) -> Unit = { _, _ -> },
    onCastSetPlaying: (Boolean) -> Unit = {},
    onStopCast: () -> Unit = {},
) {
    val context = LocalContext.current
    val accent = LocalAccentTheme.current

    var error by remember(session.streamUrl) { mutableStateOf<String?>(null) }
    // Not keyed on the stream: an audio-language swap re-creates the whole composition scope
    // under a new key, which used to set this to true again *after* the player had already
    // reported READY. Nothing set it back, so the spinner sat on top of playing video forever.
    var buffering by remember { mutableStateOf(true) }
    // Short buffers (a language swap, a seek) must not flash a spinner over a playing picture.
    var spinnerVisible by remember { mutableStateOf(false) }
    var audioOnly by remember(session.subjectId) { mutableStateOf(session.audioOnly) }
    // A "Music" genre tag can belong to a musical film, so the audio surface offers a way
    // back to the video once the stream proves it carries one.
    var hasVideoTrack by remember(session.streamUrl) { mutableStateOf(false) }
    var prefersVideo by remember(session.streamUrl) { mutableStateOf(false) }
    // True once any renderer has reported video for this stream. ExoPlayer re-reads the
    // playlist after a seek and briefly announces a track list with no video group, which used
    // to flip the surface to the audio-only layout mid-playback: the picture disappeared, the
    // audio kept going. Latch it instead of trusting the latest snapshot.
    var sawVideoTrack by remember(session.streamUrl) { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(true) }
    val feedback = LocalFeedback.current
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    // A screen reader cannot reach controls that auto-hide after three seconds.
    val accessibilityOn = remember(context) {
        (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)
            ?.isEnabled == true
    }
    var locked by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }
    var speed by remember { mutableFloatStateOf(1f) }
    var boosting by remember { mutableStateOf(false) }
    var subtitlesOn by remember(session.subjectId) {
        mutableStateOf(session.subtitleTracks.isNotEmpty() || !session.subtitleUrl.isNullOrBlank())
    }
    var autoplayNext by remember(autoplayEnabled) { mutableStateOf(autoplayEnabled) }
    var showSheet by remember { mutableStateOf(false) }
    // Keyed on the title, not the stream: a language swap reloads the manifest, and resetting the
    // measured size to 0 rotated the player back to portrait mid-playback.
    var videoWidth by remember(session.subjectId) { mutableIntStateOf(0) }
    var videoHeight by remember(session.subjectId) { mutableIntStateOf(0) }
    var resizeMode by remember(session.subjectId) { mutableIntStateOf(PlayerOrientationPolicy.RESIZE_FIT) }
    // The receiver's own play state is not reported back, so the button tracks
    // what this screen last asked for instead of pretending to know.
    var castPaused by remember { mutableStateOf(false) }
    var sheetTab by remember { mutableStateOf(SheetTab.EPISODES) }
    var sheetSeason by remember(session.season) { mutableIntStateOf(session.season) }
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    // Set when the picker asks for a language that only exists in another stream; the reloaded
    // manifest is then pinned to that language instead of falling back to its first track.
    var pendingAudioLanguage by remember { mutableStateOf<String?>(null) }
    var textTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var activeAudio by remember { mutableStateOf("") }
    var activeText by remember { mutableStateOf("") }
    // Resume is applied automatically; the notice below is the only UI, so dismissing it can
    // never drop the stored position the way the old blocking dialog did.
    var showResumeNotice by remember(session.streamUrl) {
        mutableStateOf(session.startPositionMs <= 0L && resumeMs >= RESUME_THRESHOLD_MS)
    }

    // One player for the whole overlay. Rebuilding it per streamUrl (which is what an audio
    // language change does) meant tearing down the surface and leaving the viewer on the last
    // frame while the new stream played to nobody. The player now swaps media in place and
    // resumes at the same position, so the picture keeps coming.
    val player = remember { ExoPlayer.Builder(context).build() }

    fun buildMediaItem(stream: PlayerSession): MediaItem {
        val itemBuilder = MediaItem.Builder().setUri(stream.streamUrl)
        val tracks = stream.subtitleTracks
            .filter { it.url.isNotBlank() }
            .ifEmpty {
                stream.subtitleUrl?.takeIf { it.isNotBlank() }
                    ?.let { listOf(SubtitleItem(language = "English", url = it)) }
                    .orEmpty()
            }
        if (tracks.isNotEmpty()) {
            val preferred = subtitleLanguageCode(preferredSubtitleLanguage)
            itemBuilder.setSubtitleConfigurations(
                tracks.map { track ->
                    val isPreferred = preferred != null &&
                        (subtitleLanguageCode(track.language) == preferred ||
                            track.language.equals(preferredSubtitleLanguage, ignoreCase = true))
                    MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(track.url))
                        .setMimeType(
                            if (track.url.endsWith(".vtt", ignoreCase = true)) {
                                MimeTypes.TEXT_VTT
                            } else {
                                MimeTypes.APPLICATION_SUBRIP
                            }
                        )
                        .setLanguage(subtitleLanguageCode(track.language) ?: "en")
                        .setLabel(track.language)
                        .setSelectionFlags(
                            if (isPreferred) C.SELECTION_FLAG_DEFAULT else C.SELECTION_FLAG_AUTOSELECT
                        )
                        .build()
                },
            )
        }
        return itemBuilder.build()
    }

    fun mediaSourceFor(stream: PlayerSession): MediaSource {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("ExoPlayerLib/2.18.7")
            .setAllowCrossProtocolRedirects(true)
        if (stream.headers.isNotEmpty()) {
            httpFactory.setDefaultRequestProperties(stream.headers)
        }
        // DefaultDataSource routes file:/content: URIs to local readers and only uses the HTTP
        // factory for network URLs; handing a file: URI to the HTTP factory fails playback.
        val dataFactory = DefaultDataSource.Factory(context, httpFactory)
        return DefaultMediaSourceFactory(dataFactory).createMediaSource(buildMediaItem(stream))
    }

    LaunchedEffect(session.streamUrl, session.headers) {
        // Overrides name track groups of the stream being replaced; keeping them would leave the
        // new stream with no usable selection.
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .clearOverrides()
            .build()
        // playWhenReady survives a media swap, so only the first load decides it: swapping a
        // language must not start playback behind a viewer who had paused.
        val firstLoad = player.currentMediaItem == null
        player.setMediaSource(mediaSourceFor(session), session.startPositionMs.coerceAtLeast(0L))
        applyVideoHeightCap(player, preferredVideoHeight)
        // The receiver is playing; starting the phone too gave double audio.
        if (firstLoad) player.playWhenReady = !castActive
        player.prepare()
    }

    val nextEpisode = remember(title, session.season, session.episode) {
        nextEpisodeOf(title, session.season, session.episode)
    }

    fun readTracks(tracks: Tracks) {
        val audio = mutableListOf<TrackOption>()
        val text = mutableListOf<TrackOption>()
        tracks.groups.forEach { group ->
            if (!group.isSupported) return@forEach
            for (index in 0 until group.length) {
                val format = group.getTrackFormat(index)
                val option = TrackOption(
                    id = "${group.mediaTrackGroup.id}:$index",
                    label = format.label
                        ?: format.language
                        ?: when (group.type) {
                            C.TRACK_TYPE_AUDIO -> "Audio ${audio.size + 1}"
                            else -> "Track ${text.size + 1}"
                        },
                    group = group,
                    index = index,
                    language = format.language,
                )
                when (group.type) {
                    C.TRACK_TYPE_AUDIO -> audio += option
                    C.TRACK_TYPE_TEXT -> text += option
                }
            }
        }
        audioTracks = audio
        textTracks = text
        activeAudio = audio.firstOrNull { it.group.isTrackSelected(it.index) }?.id.orEmpty()
        activeText = text.firstOrNull { it.group.isTrackSelected(it.index) }?.id.orEmpty()

        // A dub reload lands on a manifest that may carry several tracks; pin the one the user
        // asked for instead of letting the first group win.
        val wanted = pendingAudioLanguage
        if (wanted != null && audio.isNotEmpty()) {
            val matchIndex = com.flixvora.core.AudioTrackPicker.indexOf(
                wanted,
                audio.map { it.language ?: it.label },
            )
            val match = matchIndex?.let { audio[it] }
            if (match != null) {
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setOverrideForType(TrackSelectionOverride(match.group.mediaTrackGroup, match.index))
                    .build()
                activeAudio = match.id
            }
            pendingAudioLanguage = null
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                if (!onPlayerError()) {
                    error = when (e.errorCode) {
                        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ->
                            "This stream is unavailable right now. Retry, or pick another channel or source."
                        else -> e.message ?: "Playback failed"
                    }
                    buffering = false
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
                // Only a stream that is actually playing and still has no video is audio-only.
                // Deciding this from the first track snapshot swapped the video surface for the
                // audio one mid-playback, which looked like "the picture froze and never came
                // back" right after an audio-language switch.
                if (playbackState == Player.STATE_READY && !sawVideoTrack && videoWidth == 0 &&
                    !session.audioOnly && !prefersVideo
                ) {
                    audioOnly = true
                }
                if (playbackState == Player.STATE_ENDED && autoplayNext) {
                    nextEpisode?.let { (season, episode) -> onPlayEpisode(season, episode) }
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                videoWidth = videoSize.width
                videoHeight = videoSize.height
            }

            override fun onTracksChanged(tracks: Tracks) {
                readTracks(tracks)
                val hasVideo = tracks.groups.any { it.type == C.TRACK_TYPE_VIDEO }
                // Only ever upgrade. A seek re-reads the manifest and ExoPlayer can publish a
                // group set without the video group for a moment; treating that as "audio only"
                // removed the PlayerView and left the user with sound over a frozen picture.
                if (hasVideo) {
                    sawVideoTrack = true
                    hasVideoTrack = true
                }
                // audioOnly decides which surface is mounted, so it must not be recomputed from
                // a transient track snapshot. It changes only on an explicit user action.
                if (prefersVideo) audioOnly = false
            }
        }
        player.addListener(listener)
        onDispose {
            onProgress(player.currentPosition, player.duration.coerceAtLeast(0))
            player.removeListener(listener)
            player.release()
        }
    }

    val activity = remember(context) { context.findPlayerActivity() }
    val orientation = PlayerOrientationPolicy.orientation(
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        audioOnly = audioOnly,
    )

    // A television is landscape by definition and cannot be rotated, so the request is skipped
    // there instead of pinning the whole activity.
    val rotatable = remember(context) {
        !context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
    LaunchedEffect(activity, orientation, rotatable) {
        if (!rotatable) return@LaunchedEffect
        activity?.requestedOrientation = when (orientation) {
            PlayerOrientation.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            PlayerOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    // Immersive playback, and the screen must not sleep mid-film (MovieBox player spec:
    // "16:9 landscape; keep screen on").
    val windowController = remember(activity) {
        activity?.window?.let { WindowInsetsControllerCompat(it, it.decorView) }
    }
    DisposableEffect(activity, windowController) {
        val window = activity?.window
        val decor = window?.decorView
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        fun immersive() {
            windowController?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            windowController?.hide(WindowInsetsCompat.Type.systemBars())
        }
        immersive()
        // A rotation, a sheet, the PiP transition and permission dialogs all hand the bars back,
        // and hiding once at first composition left the status bar and the navigation buttons on
        // screen for the whole film. Re-apply whenever the window is ours again; a swipe still
        // brings them back temporarily, which is how the viewer asks for them.
        val observer = decor?.viewTreeObserver
        val focusListener = android.view.ViewTreeObserver.OnWindowFocusChangeListener { hasFocus ->
            if (hasFocus) immersive()
        }
        observer?.addOnWindowFocusChangeListener(focusListener)
        onDispose {
            observer?.removeOnWindowFocusChangeListener(focusListener)
            windowController?.show(WindowInsetsCompat.Type.systemBars())
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // The forced landscape rotation re-shows the bars on most devices; hide them once it settles.
    LaunchedEffect(windowController, orientation) {
        delay(350)
        windowController?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowController?.hide(WindowInsetsCompat.Type.systemBars())
    }

    LaunchedEffect(player) {
        val duration = player.duration
        if (resumeMs > 0 && (duration <= 0 || resumeMs < duration - 10_000L)) player.seekTo(resumeMs)
        player.setPlaybackSpeed(speed)
    }

    // The quality sheet can hand the player a new tier without recreating it, so the cap has to
    // follow the parameter rather than being applied once in the remember block.
    LaunchedEffect(player, preferredVideoHeight) {
        applyVideoHeightCap(player, preferredVideoHeight)
    }

    LaunchedEffect(player, castActive) {
        if (castActive) {
            player.pause()
        } else if (!player.isPlaying && error == null) {
            player.play()
        }
    }

    // Keeps the cast start position in step with the phone, so picking a device
    // mid-film resumes on the TV instead of restarting from zero.
    LaunchedEffect(player) {
        while (true) {
            onCastProgress(player.currentPosition.coerceAtLeast(0L), player.duration.coerceAtLeast(0L))
            delay(2000)
        }
    }

    LaunchedEffect(showResumeNotice) {
        if (showResumeNotice) {
            delay(8000)
            showResumeNotice = false
        }
    }

    LaunchedEffect(player, subtitlesOn, preferredSubtitleLanguage) {
        val preferred = subtitleLanguageCode(preferredSubtitleLanguage)
        player.trackSelectionParameters = player.trackSelectionParameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitlesOn)
            .apply { if (preferred != null) setPreferredTextLanguage(preferred) }
            .build()
    }

    LaunchedEffect(player) {
        while (true) {
            delay(500)
            if (!dragging) positionMs = player.currentPosition.coerceAtLeast(0)
            durationMs = player.duration.coerceAtLeast(0)
            // The player is the only truth for "is it waiting for data"; reading it on a timer
            // means the spinner cannot outlive the buffer, whatever the callback order was.
            buffering = player.playbackState == Player.STATE_BUFFERING
        }
    }

    // Only a buffer that lasts long enough to be noticed gets a spinner, and it clears the moment
    // playback resumes.
    LaunchedEffect(buffering, error) {
        if (buffering && error == null) {
            delay(PlaybackSpinner.DELAY_MS)
            spinnerVisible = PlaybackSpinner.shouldShow(buffering, error, PlaybackSpinner.DELAY_MS)
        } else {
            spinnerVisible = false
        }
    }

    LaunchedEffect(player, session.subjectId) {
        if (session.subjectId.isBlank() || session.isLive) return@LaunchedEffect
        while (true) {
            delay(15_000)
            val duration = player.duration
            if (duration > 0) onProgress(player.currentPosition, duration)
        }
    }

    LaunchedEffect(controlsVisible, interactionTick, isPlaying, accessibilityOn) {
        if (controlsVisible && PlayerControls.autoHide(isPlaying, accessibilityOn)) {
            delay(CONTROLS_TIMEOUT_MS)
            controlsVisible = false
        }
    }

    LaunchedEffect(boosting) {
        if (boosting) {
            delay(BOOST_WINDOW_MS)
            boosting = false
            player.setPlaybackSpeed(speed)
        }
    }

    val glow = rememberArtworkColors(
        url = title?.backdropUrl?.takeIf { it.isNotBlank() } ?: title?.posterUrl,
        seed = title?.id ?: session.subjectId.ifBlank { session.title },
    )

    val showControls = PlayerControls.visible(controlsVisible, isPlaying, accessibilityOn)
    val remainingMs = (durationMs - positionMs).coerceAtLeast(0)
    val showNextCard = nextEpisode != null &&
        durationMs > 0 &&
        remainingMs in 1..NEXT_EPISODE_WINDOW_MS

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .semantics {
                if (!showControls) {
                    contentDescription = "Playing ${session.title}. Double tap to show controls"
                    onClick(label = "Show player controls") {
                        controlsVisible = true
                        interactionTick++
                        true
                    }
                }
            }
    ) {
        if (audioOnly) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                title?.posterUrl?.takeIf { it.isNotBlank() }?.let { poster ->
                    AsyncImage(
                        model = poster,
                        contentDescription = title.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color.Black.copy(alpha = 0.35f),
                                        Color.Black.copy(alpha = 0.92f),
                                    )
                                )
                            )
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.s5),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.MusicNote,
                            contentDescription = null,
                            tint = accent.primary,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.audio),
                            color = accent.primary,
                            fontSize = FlixType.caption,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Spacer(Modifier.height(FlixDimen.s3))
                    Text(
                        text = title?.title ?: session.title,
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(FlixDimen.s4))
                    Slider(
                        value = if (dragging) dragValue
                        else if (durationMs > 0) (positionMs.toFloat() / durationMs).coerceIn(0f, 1f) else 0f,
                        onValueChange = { dragValue = it; dragging = true },
                        onValueChangeFinished = {
                            player.seekTo((durationMs * dragValue).toLong())
                            dragging = false
                        },
                        valueRange = 0f..1f,
                        colors = SliderDefaults.colors(
                            thumbColor = accent.primary,
                            activeTrackColor = accent.primary,
                            inactiveTrackColor = FlixColor.border,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(formatClock(positionMs), color = FlixColor.textSecondary, fontSize = FlixType.micro)
                        Text(formatClock(durationMs), color = FlixColor.textSecondary, fontSize = FlixType.micro)
                    }
                    Spacer(Modifier.height(FlixDimen.s3))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s4),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(
                            onClick = { player.seekTo((player.currentPosition - 15_000L).coerceAtLeast(0)) },
                            modifier = Modifier.semantics { contentDescription = "Rewind 15 seconds" },
                        ) {
                            Text(stringResource(R.string.lbl_15s), color = Color.White, fontSize = FlixType.caption, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = {
                                feedback.play(if (player.isPlaying) Sfx.PAUSE else Sfx.PLAY_START)
                                feedback.haptic(FlixHaptic.MEDIUM)
                                if (player.isPlaying) player.pause() else player.play()
                            },
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(FlixDimen.pill))
                                .background(accent.primary),
                        ) {
                            Icon(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = accent.onPrimary,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        IconButton(
                            onClick = { player.seekTo(player.currentPosition + 15_000L) },
                            modifier = Modifier.semantics { contentDescription = "Forward 15 seconds" },
                        ) {
                            Text(stringResource(R.string.lbl_15s_2), color = Color.White, fontSize = FlixType.caption, fontWeight = FontWeight.Bold)
                        }
                    }
                    Spacer(Modifier.height(FlixDimen.s3))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = { speed = if (speed >= 2f) 1f else speed + 0.25f; player.setPlaybackSpeed(speed) }) {
                            Icon(Icons.Filled.Speed, contentDescription = null, tint = accent.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (speed == 1f) "Speed" else "${speed}x",
                                color = accent.primary,
                                fontSize = FlixType.caption,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (hasVideoTrack) {
                            TextButton(onClick = {
                                prefersVideo = true
                                audioOnly = false
                            }) {
                                Icon(Icons.Filled.Tv, contentDescription = null, tint = accent.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(stringResource(R.string.watch_video),
                                    color = accent.primary,
                                    fontSize = FlixType.caption,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        TextButton(onClick = onMinimizeToAudio) {
                            Icon(Icons.Filled.Headphones, contentDescription = null, tint = accent.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.background),
                                color = accent.primary,
                                fontSize = FlixType.caption,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        } else AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    subtitleView?.setStyle(
                        CaptionStyleCompat(
                            android.graphics.Color.WHITE,
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT,
                            CaptionStyleCompat.EDGE_TYPE_OUTLINE,
                            android.graphics.Color.BLACK,
                            null,
                        ),
                    )
                    subtitleView?.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, subtitleSizeSp.toFloat())
                }
            },
            update = { view ->
                // A new streamUrl builds a new ExoPlayer; without re-binding here the PlayerView
                // kept rendering the released one, so the last frame stayed on screen while the
                // new stream played to nobody. That is the "only the picture shows" report.
                if (view.player !== player) view.player = player
                view.resizeMode = resizeMode
                view.subtitleView?.setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, subtitleSizeSp.toFloat())
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (ambientGradient) {
            AmbientSideGlow(
                colors = glow,
                // Audio mode already fades the poster to black; the glow would fight that fade.
                intensity = if (audioOnly) 0.6f else 1f,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // The PlayerView interop view is hit before its parent, so a gesture handler on the
        // parent Box never sees the tap. This layer sits above the video and below the controls.
        Box(
            Modifier
                .fillMaxSize()
                .pointerInput(locked) {
                    detectTapGestures(
                        onTap = {
                            if (!locked) {
                                controlsVisible = !controlsVisible
                                interactionTick++
                            }
                        },
                        onDoubleTap = { offset ->
                            if (locked) return@detectTapGestures
                            val seekBy = if (offset.x < size.width / 2) -SEEK_STEP_MS else SEEK_STEP_MS
                            player.seekTo((player.currentPosition + seekBy).coerceAtLeast(0))
                            controlsVisible = true
                            interactionTick++
                        },
                        onLongPress = {
                            if (locked) return@detectTapGestures
                            boosting = true
                            player.setPlaybackSpeed(BOOST_SPEED)
                            controlsVisible = true
                            interactionTick++
                        },
                    )
                },
        )

        if (spinnerVisible && error == null) {
            CircularProgressIndicator(
                color = accent.primary,
                modifier = Modifier.align(Alignment.Center).size(36.dp),
            )
        }

        if (boosting) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = FlixDimen.s4)
                    .clip(RoundedCornerShape(FlixDimen.pill))
                    .background(Color.Black.copy(alpha = 0.6f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(stringResource(R.string.lbl_2_speed), color = FlixColor.textPrimary, fontSize = FlixType.caption, fontWeight = FontWeight.Bold)
            }
        }

        error?.let { message ->
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(FlixDimen.s6)
                    .background(FlixColor.scrim, RoundedCornerShape(FlixDimen.radiusMd))
                    .padding(FlixDimen.s5),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.playback_error), color = FlixColor.textPrimary, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(FlixDimen.s2))
                Text(message, color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
                Spacer(Modifier.height(FlixDimen.s3))
                Button(
                    onClick = {
                        error = null
                        buffering = true
                        player.prepare()
                    },
                    shape = RoundedCornerShape(FlixDimen.radiusSm),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = accent.onPrimary,
                    ),
                ) { Text(stringResource(R.string.retry)) }
            }
        }

        AnimatedVisibility(
            visible = showControls && error == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))),
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(190.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))),
                )

                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = FlixDimen.s2, vertical = FlixDimen.s1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onClose, modifier = Modifier.size(FlixDimen.minTouch)) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Close player", tint = FlixColor.textPrimary)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            session.title,
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.bodyMd,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (session.subtitle.isNotBlank()) {
                            Text(
                                session.subtitle,
                                color = FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (onDownload != null) {
                        IconButton(onClick = onDownload, modifier = Modifier.size(FlixDimen.minTouch)) {
                            Icon(
                                Icons.Filled.Download,
                                contentDescription = "Download this video",
                                tint = FlixColor.textPrimary,
                            )
                        }
                    }
                    CastRouteButton(Modifier.size(36.dp))
                    IconButton(onClick = onEnterPip, modifier = Modifier.size(FlixDimen.minTouch)) {
                        Icon(Icons.Filled.Tv, contentDescription = "Picture in picture", tint = FlixColor.textPrimary)
                    }
                }

                if (castActive) {
                    Column(
                        Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.playing_on_tv),
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.bodyMd,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(FlixDimen.s3))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(FlixDimen.s6),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircleControl(size = 64.dp, filled = true, onClick = {
                                castPaused = !castPaused
                                onCastSetPlaying(!castPaused)
                            }) {
                                Icon(
                                    imageVector = if (castPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (castPaused) "Play on TV" else "Pause on TV",
                                    tint = accent.onPrimary,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            CircleControl(onClick = onStopCast) {
                                Icon(
                                    Icons.Filled.Tv,
                                    contentDescription = "Stop casting",
                                    tint = FlixColor.textPrimary,
                                )
                            }
                        }
                        Spacer(Modifier.height(FlixDimen.s3))
                        Text(stringResource(R.string.use_the_tv_remote_to_seek_stop_casting_to_play_o),
                            color = FlixColor.textSecondary,
                            fontSize = FlixType.caption,
                        )
                    }
                } else Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(FlixDimen.s6),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleControl(label = "Rewind 10 seconds", onClick = {
                        player.seekTo((player.currentPosition - SEEK_STEP_MS).coerceAtLeast(0))
                        interactionTick++
                    }) {
                        Text(stringResource(R.string.lbl_10), color = FlixColor.textPrimary, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                    CircleControl(size = 64.dp, filled = true, onClick = {
                        feedback.play(if (player.isPlaying) Sfx.PAUSE else Sfx.PLAY_START)
                        feedback.haptic(FlixHaptic.MEDIUM)
                        if (player.isPlaying) player.pause() else player.play()
                        interactionTick++
                    }) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = accent.onPrimary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    CircleControl(label = "Forward 10 seconds", onClick = {
                        player.seekTo(player.currentPosition + SEEK_STEP_MS)
                        interactionTick++
                    }) {
                        Text(stringResource(R.string.lbl_10_2), color = FlixColor.textPrimary, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                }

                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s1),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!session.isLive && durationMs > 0) {
                            Text(formatTime(positionMs), color = FlixColor.textPrimary, fontSize = FlixType.caption)
                            Slider(
                                value = if (dragging) dragValue else (positionMs.toFloat() / durationMs).coerceIn(0f, 1f),
                                onValueChange = {
                                    dragging = true
                                    dragValue = it
                                    interactionTick++
                                },
                                onValueChangeFinished = {
                                    player.seekTo((durationMs * dragValue).toLong())
                                    dragging = false
                                    interactionTick++
                                },
                                modifier = Modifier.weight(1f).padding(horizontal = FlixDimen.s2),
                                colors = SliderDefaults.colors(
                                    thumbColor = accent.primary,
                                    activeTrackColor = accent.primary,
                                    inactiveTrackColor = FlixColor.border,
                                ),
                            )
                            Text(formatTime(durationMs), color = FlixColor.textSecondary, fontSize = FlixType.caption)
                        } else {
                            Text(stringResource(R.string.live),
                                color = accent.primary,
                                fontSize = FlixType.caption,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FlixDimen.radiusXs))
                                    .background(accent.primary.copy(alpha = 0.16f))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                            Spacer(Modifier.weight(1f))
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (nextEpisode != null) {
                            PlayerIconButton(Icons.Filled.SkipNext, "Next episode") {
                                onPlayEpisode(nextEpisode.first, nextEpisode.second)
                            }
                        }
                        if (title?.seasons?.isNotEmpty() == true) {
                            PlayerIconButton(Icons.Filled.ViewList, "Episodes") {
                                sheetTab = SheetTab.EPISODES
                                showSheet = true
                                interactionTick++
                            }
                        }
                        if (audioTracks.size > 1 || session.audioTracks.size > 1) {
                            PlayerIconButton(Icons.Filled.VolumeUp, "Audio language") {
                                sheetTab = SheetTab.AUDIO
                                showSheet = true
                                interactionTick++
                            }
                        }
                        PlayerIconButton(Icons.Filled.Subtitles, "Subtitles") {
                            sheetTab = SheetTab.SUBTITLES
                            showSheet = true
                            interactionTick++
                        }
                        if (sources.isNotEmpty()) {
                            PlayerIconButton(Icons.Filled.Tune, "Quality") {
                                sheetTab = SheetTab.QUALITY
                                showSheet = true
                                interactionTick++
                            }
                        }
                        PlayerIconButton(Icons.Filled.Speed, "Playback speed") {
                            sheetTab = SheetTab.SPEED
                            showSheet = true
                            interactionTick++
                        }
                        PlayerIconButton(
                            Icons.Filled.AspectRatio,
                            "Aspect ratio: ${PlayerOrientationPolicy.resizeModeLabel(resizeMode)}",
                        ) {
                            resizeMode = PlayerOrientationPolicy.nextResizeMode(resizeMode)
                            interactionTick++
                        }
                        IconButton(
                            onClick = {
                                locked = true
                                controlsVisible = false
                            },
                            modifier = Modifier.size(FlixDimen.minTouch),
                        ) {
                            Icon(Icons.Filled.LockOpen, contentDescription = "Lock controls", tint = FlixColor.textPrimary)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showNextCard && error == null && !locked,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = FlixDimen.screenPadding, bottom = if (showControls) 108.dp else FlixDimen.s4),
        ) {
            Row(
                Modifier
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(FlixColor.scrim)
                    .padding(FlixDimen.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.width(150.dp)) {
                    Text(stringResource(R.string.up_next), color = FlixColor.textTertiary, fontSize = FlixType.micro)
                    Text(
                        nextEpisode?.second?.title ?: "",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(FlixDimen.s2))
                Switch(
                    checked = autoplayNext,
                    onCheckedChange = {
                        autoplayNext = it
                        onAutoplayChange(it)
                    },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = accent.onPrimary,
                        checkedTrackColor = accent.primary,
                        uncheckedThumbColor = FlixColor.textTertiary,
                        uncheckedTrackColor = FlixColor.raised,
                    ),
                )
                Spacer(Modifier.width(FlixDimen.s1))
                nextEpisode?.let { (season, episode) ->
                    Button(
                        onClick = { onPlayEpisode(season, episode) },
                        shape = RoundedCornerShape(FlixDimen.radiusSm),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.primary,
                            contentColor = accent.onPrimary,
                        ),
                    ) { Text(stringResource(R.string.play), fontSize = FlixType.caption, fontWeight = FontWeight.Bold) }
                }
            }
        }

        if (locked) {
            IconButton(
                onClick = {
                    locked = false
                    controlsVisible = true
                    interactionTick++
                },
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(FlixDimen.s4)
                    .size(44.dp)
                    .clip(RoundedCornerShape(FlixDimen.pill))
                    .background(FlixColor.scrim),
            ) {
                Icon(Icons.Filled.Lock, contentDescription = "Unlock controls", tint = FlixColor.textPrimary)
            }
        }
    }

    if (showResumeNotice) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Surface(
            color = FlixColor.card.copy(alpha = 0.92f),
            shape = RoundedCornerShape(FlixDimen.s2),
            modifier = Modifier.padding(top = FlixDimen.s6, start = FlixDimen.s4, end = FlixDimen.s4),
        ) {
            Row(
                Modifier.padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s1),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                Text(
                    "Resumed at ${formatTime(resumeMs)}",
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.bodySm,
                )
                TextButton(onClick = {
                    player.seekTo(0)
                    showResumeNotice = false
                }) { Text(stringResource(R.string.start_over), color = accent.primary, fontWeight = FontWeight.Bold) }
            }
        }
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = FlixColor.card,
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                SheetTab.entries.forEach { tab ->
                    if (tab == SheetTab.AUDIO && audioTracks.size <= 1 && session.audioTracks.size <= 1) return@forEach
                    val selected = tab == sheetTab
                    Text(
                        tab.label,
                        color = if (selected) accent.onPrimary else FlixColor.textSecondary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .background(if (selected) accent.primary else FlixColor.raised)
                            .clickable { sheetTab = tab }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    )
                }
            }
            Spacer(Modifier.height(FlixDimen.s3))
            when (sheetTab) {
                SheetTab.EPISODES -> EpisodesSheet(
                    title = title,
                    currentSeason = session.season,
                    currentEpisode = session.episode,
                    selectedSeason = sheetSeason,
                    onSeasonChange = { sheetSeason = it },
                    onPlay = { season, episode ->
                        showSheet = false
                        onPlayEpisode(season, episode)
                    },
                )
                SheetTab.AUDIO -> AudioLanguageList(
                    languages = session.audioTracks,
                    activeLanguageId = session.audioTracks.firstOrNull { it.isDefault }?.id.orEmpty(),
                    inStream = audioTracks,
                    activeStreamId = activeAudio,
                    onSelectLanguage = { track ->
                        showSheet = false
                        // The manifest already carries this language: re-select the track in
                        // place so the picture never stops. Only a real dub (a separate stream)
                        // has to reload, and then it resumes at the same position.
                        val matchIndex = AudioTrackPicker.indexOf(
                            track.language,
                            audioTracks.map { it.language ?: it.label },
                        )
                        val inStreamMatch = matchIndex?.let { audioTracks[it] }
                        if (inStreamMatch != null) {
                            player.trackSelectionParameters = player.trackSelectionParameters
                                .buildUpon()
                                .setOverrideForType(
                                    TrackSelectionOverride(inStreamMatch.group.mediaTrackGroup, inStreamMatch.index)
                                )
                                .build()
                            activeAudio = inStreamMatch.id
                            pendingAudioLanguage = null
                            onNotify("Audio: ${track.language}")
                        } else {
                            pendingAudioLanguage = track.language
                            onSelectAudioLanguage(track)
                        }
                    },
                    onSelectStream = { option ->
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.index))
                            .build()
                        activeAudio = option.id
                        showSheet = false
                    },
                )
                SheetTab.SUBTITLES -> Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding)) {
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.subtitles), color = FlixColor.textPrimary, fontSize = FlixType.bodyMd)
                            Text(
                                when {
                                    !subtitlesOn -> "Off"
                                    activeText.isNotEmpty() -> textTracks.firstOrNull { it.id == activeText }?.label ?: "On"
                                    !session.subtitleUrl.isNullOrBlank() -> "External"
                                    else -> "On"
                                },
                                color = FlixColor.textTertiary,
                                fontSize = FlixType.caption,
                            )
                        }
                        Switch(
                            checked = subtitlesOn,
                            onCheckedChange = { subtitlesOn = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = accent.onPrimary,
                                checkedTrackColor = accent.primary,
                                uncheckedThumbColor = FlixColor.textTertiary,
                                uncheckedTrackColor = FlixColor.raised,
                            ),
                        )
                    }
                    if (!session.subtitleUrl.isNullOrBlank() && textTracks.none { it.label == "External" }) {
                        Text(stringResource(R.string.external_subtitle_track_loaded_from_this_source),
                            color = FlixColor.textTertiary,
                            fontSize = FlixType.micro,
                        )
                    }
                    if (textTracks.isEmpty()) {
                        Text(stringResource(R.string.this_stream_has_no_embedded_subtitle_tracks),
                            color = FlixColor.textSecondary,
                            fontSize = FlixType.bodySm,
                            modifier = Modifier.padding(vertical = FlixDimen.s2),
                        )
                    } else {
                        textTracks.forEach { option ->
                            TrackRow(
                                label = option.label,
                                selected = option.id == activeText,
                                onClick = {
                                    player.trackSelectionParameters = player.trackSelectionParameters
                                        .buildUpon()
                                        .setOverrideForType(TrackSelectionOverride(option.group.mediaTrackGroup, option.index))
                                        .build()
                                    activeText = option.id
                                    subtitlesOn = true
                                },
                            )
                        }
                    }
                    Spacer(Modifier.height(FlixDimen.s6))
                }
                SheetTab.QUALITY -> Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding)) {
                    if (sources.isEmpty()) {
                        Text(stringResource(R.string.quality_list_unavailable_for_this_stream), color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
                        Spacer(Modifier.height(FlixDimen.s6))
                    } else {
                        sources.forEach { source ->
                            val selected = source.id == activeSourceId
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(FlixDimen.radiusSm))
                                    .clickable {
                                        onSelectSource(source)
                                        showSheet = false
                                    }
                                    .padding(vertical = FlixDimen.s3, horizontal = FlixDimen.s2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        "${source.quality} · ${source.provider}",
                                        color = if (selected) accent.primary else FlixColor.textPrimary,
                                        fontSize = FlixType.bodyMd,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    )
                                    Text(
                                        "${source.protocol} · ${source.pingMs} ms · ${source.bitrateMbps} Mbps",
                                        color = FlixColor.textTertiary,
                                        fontSize = FlixType.micro,
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = accent.primary)
                                }
                            }
                        }
                    }
                }
                SheetTab.SPEED -> Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding)) {
                    SPEEDS.forEach { option ->
                        val selected = abs(option - speed) < 0.01f
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(FlixDimen.radiusSm))
                                .clickable {
                                    speed = option
                                    player.setPlaybackSpeed(option)
                                    showSheet = false
                                }
                                .padding(horizontal = FlixDimen.s2),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${formatSpeed(option)}x",
                                color = if (selected) accent.primary else FlixColor.textPrimary,
                                fontSize = FlixType.bodyMd,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                            Spacer(Modifier.weight(1f))
                            if (selected) Text(stringResource(R.string.current), color = accent.primary, fontSize = FlixType.micro)
                        }
                    }
                    Spacer(Modifier.height(FlixDimen.s4))
                }
            }
        }
    }
}

/**
 * Audio languages published by the catalogue, then any extra tracks baked into the manifest.
 *
 * A dub is a separate catalogue subject, so picking one reloads the stream through play-info;
 * the in-stream rows below only re-select a track the current manifest already carries.
 */
@Composable
private fun AudioLanguageList(
    languages: List<AudioTrackMetadata>,
    activeLanguageId: String,
    inStream: List<TrackOption>,
    activeStreamId: String,
    onSelectLanguage: (AudioTrackMetadata) -> Unit,
    onSelectStream: (TrackOption) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding)) {
        if (languages.isEmpty() && inStream.isEmpty()) {
            Text("This stream has a single audio track", color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
            Spacer(Modifier.height(FlixDimen.s6))
            return@Column
        }
        if (languages.isNotEmpty()) {
            Text("Audio language", color = FlixColor.textTertiary, fontSize = FlixType.caption)
            languages.forEach { track ->
                TrackRow(label = "${track.language}  ·  ${track.codec}", selected = track.id == activeLanguageId) {
                    onSelectLanguage(track)
                }
            }
            Spacer(Modifier.height(FlixDimen.s3))
        }
        if (inStream.size > 1) {
            Text("Tracks in this stream", color = FlixColor.textTertiary, fontSize = FlixType.caption)
            inStream.forEach { option ->
                TrackRow(label = option.label, selected = option.id == activeStreamId) { onSelectStream(option) }
            }
        }
        Spacer(Modifier.height(FlixDimen.s4))
    }
}

@Composable
private fun TrackList(
    tracks: List<TrackOption>,
    activeId: String,
    emptyText: String,
    onSelect: (TrackOption) -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding)) {
        if (tracks.isEmpty()) {
            Text(emptyText, color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
            Spacer(Modifier.height(FlixDimen.s6))
        } else {
            tracks.forEach { option ->
                TrackRow(label = option.label, selected = option.id == activeId) { onSelect(option) }
            }
            Spacer(Modifier.height(FlixDimen.s4))
        }
    }
}

@Composable
private fun TrackRow(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(FlixDimen.radiusSm))
            .clickable(onClick = onClick)
            .padding(horizontal = FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = if (selected) accent.primary else FlixColor.textPrimary,
            fontSize = FlixType.bodyMd,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.weight(1f),
        )
        if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun PlayerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(40.dp)) {
        Icon(icon, contentDescription = description, tint = FlixColor.textPrimary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun EpisodesSheet(
    title: MediaTitle?,
    currentSeason: Int,
    currentEpisode: Int,
    selectedSeason: Int,
    onSeasonChange: (Int) -> Unit,
    onPlay: (Int, EpisodeItem) -> Unit,
) {
    val accent = LocalAccentTheme.current
    val seasons = title?.seasons.orEmpty()
    if (seasons.isEmpty()) {
        Text(stringResource(R.string.no_episode_list_for_this_title),
            color = FlixColor.textSecondary,
            fontSize = FlixType.bodySm,
            modifier = Modifier.padding(horizontal = FlixDimen.screenPadding),
        )
        Spacer(Modifier.height(FlixDimen.s6))
        return
    }
    val season = seasons.firstOrNull { it.seasonNumber == selectedSeason } ?: seasons.first()
    Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding)) {
        if (seasons.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                items(seasons) { item ->
                    val active = item.seasonNumber == season.seasonNumber
                    Text(
                        item.label.ifBlank { "Season ${item.seasonNumber}" },
                        color = if (active) accent.onPrimary else FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .background(if (active) accent.primary else FlixColor.raised)
                            .clickable { onSeasonChange(item.seasonNumber) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
            Spacer(Modifier.height(FlixDimen.s2))
        }
        LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
            items(season.episodes) { episode ->
                val isCurrent = season.seasonNumber == currentSeason && episode.number == currentEpisode
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .clip(RoundedCornerShape(FlixDimen.radiusSm))
                        .background(if (isCurrent) FlixColor.raised else Color.Transparent)
                        .clickable { onPlay(season.seasonNumber, episode) }
                        .padding(horizontal = FlixDimen.s2, vertical = FlixDimen.s1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        episode.number.toString(),
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        modifier = Modifier.width(24.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            episode.title,
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.bodySm,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(episode.duration, color = FlixColor.textTertiary, fontSize = FlixType.micro)
                    }
                    Icon(
                        Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = accent.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(FlixDimen.s4))
    }
}

private fun formatSpeed(value: Float): String =
    if (value % 1f == 0f) value.toInt().toString() else value.toString()

private fun nextEpisodeOf(title: MediaTitle?, seasonNumber: Int, episodeNumber: Int): Pair<Int, EpisodeItem>? {
    val seasons = title?.seasons.orEmpty()
    if (seasons.isEmpty()) return null
    val seasonIndex = seasons.indexOfFirst { it.seasonNumber == seasonNumber }.takeIf { it >= 0 } ?: 0
    val season = seasons[seasonIndex]
    val episodeIndex = season.episodes.indexOfFirst { it.number == episodeNumber }
    if (episodeIndex >= 0) {
        season.episodes.getOrNull(episodeIndex + 1)?.let { return season.seasonNumber to it }
    }
    val nextSeason = seasons.getOrNull(seasonIndex + 1) ?: return null
    val first = nextSeason.episodes.firstOrNull() ?: return null
    return nextSeason.seasonNumber to first
}

@Composable
private fun CircleControl(
    size: androidx.compose.ui.unit.Dp = 52.dp,
    filled: Boolean = false,
    label: String? = null,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val accent = LocalAccentTheme.current
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(FlixDimen.pill))
            .background(if (filled) accent.primary else Color.Black.copy(alpha = 0.55f))
            .border(1.dp, if (filled) Color.Transparent else FlixColor.border, RoundedCornerShape(FlixDimen.pill))
            .then(if (label == null) Modifier else Modifier.semantics { contentDescription = label })
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

private fun formatTime(ms: Long): String {
    val total = ms / 1000
    val hours = total / 3600
    val minutes = (total % 3600) / 60
    val seconds = total % 60
    return if (hours > 0) {
        "%d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%d:%02d".format(minutes, seconds)
    }
}

/**
 * Pins the adaptive selector to [height] (or below) so the rendition the user picked is the one
 * actually decoded.
 *
 * `maxVideoSize` is the only way to keep ABR from dropping to a lower tier on a whim while the
 * quality sheet still claims 1080p. A height of 0 means "no preference": the cap is cleared and
 * ExoPlayer picks freely, which is what live channels and unresolved sources need.
 */
private fun applyVideoHeightCap(player: androidx.media3.exoplayer.ExoPlayer, height: Int) {
    val current = player.trackSelectionParameters
    player.trackSelectionParameters = if (height <= 0) {
        current.buildUpon().clearVideoSizeConstraints().build()
    } else {
        current.buildUpon()
            .setMaxVideoSize(Int.MAX_VALUE, height)
            .setMinVideoSize(0, 0)
            .build()
    }
}

/** Maps a display language ("English", "Hindi") to an ISO-639 code ExoPlayer understands. */
private fun subtitleLanguageCode(language: String): String? = LanguageCodes.codeOf(language)

/** mm:ss for the audio surface. */
private fun formatClock(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}

/** Unwraps the Activity that owns the player window, or null in previews/tests. */
private fun Context.findPlayerActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return current as? Activity
}
