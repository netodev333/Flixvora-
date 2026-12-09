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
import com.flixvora.ui.player.PlayerMode
import com.flixvora.ui.player.formatPlayerSpeed
import com.flixvora.ui.player.PlayerModePolicy
import com.flixvora.ui.player.PlayerSettingsSheet
import com.flixvora.ui.player.PlayerSheetState
import com.flixvora.ui.player.PlayerTrackOption
import com.flixvora.ui.player.ambient.VideoAmbientBackground
import com.flixvora.ui.player.ambient.rememberAmbientFrame
import com.flixvora.ui.design.rememberArtworkColors
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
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
    /** Live light sampled from the picture and spilled around it. Off means a plain black frame. */
    ambientGradient: Boolean = true,
    /** Stage (portrait frame under the status bar) or the immersive landscape surface. */
    mode: PlayerMode = PlayerMode.STAGE,
    onModeChange: (PlayerMode) -> Unit = {},
    onAmbientChange: (Boolean) -> Unit = {},
    onSubtitleSizeChange: (Int) -> Unit = {},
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

    // The ambient sampler reads the surface the picture is drawn on, so the view has to be
    // reachable from the composition that draws the glow behind it.
    var playerViewRef by remember { mutableStateOf<PlayerView?>(null) }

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
    val fullscreen = mode == PlayerMode.FULLSCREEN
    val orientation = PlayerOrientationPolicy.orientation(
        videoWidth = videoWidth,
        videoHeight = videoHeight,
        audioOnly = audioOnly,
        reelSurface = !fullscreen,
    )

    // A television is landscape by definition and cannot be rotated, so the request is skipped
    // there instead of pinning the whole activity.
    val rotatable = remember(context) {
        !context.packageManager.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
    }
    LaunchedEffect(activity, orientation, rotatable, fullscreen) {
        if (!rotatable) return@LaunchedEffect
        activity?.requestedOrientation = when {
            // The stage is a frame inside the page, so it never turns the phone.
            !fullscreen -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            orientation == PlayerOrientation.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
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
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    DisposableEffect(activity, windowController, fullscreen) {
        val window = activity?.window
        val decor = window?.decorView
        fun immersive() {
            if (!fullscreen) return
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
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // The forced landscape rotation re-shows the bars on most devices; hide them once it settles.
    LaunchedEffect(windowController, orientation, fullscreen) {
        if (!fullscreen) return@LaunchedEffect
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

    val ambientActive = ambientGradient && !audioOnly && !castActive
    val ambientFrame = rememberAmbientFrame(
        playerView = playerViewRef,
        active = ambientActive,
        isPlayingProvider = { player.isPlaying },
    )

    val showControls = PlayerControls.visible(controlsVisible, isPlaying, accessibilityOn)
    val remainingMs = (durationMs - positionMs).coerceAtLeast(0)
    val showNextCard = nextEpisode != null &&
        durationMs > 0 &&
        remainingMs in 1..NEXT_EPISODE_WINDOW_MS

    Box(
        Modifier
            .then(
                if (fullscreen) {
                    Modifier.fillMaxSize()
                } else {
                    // The stage keeps the stream's own shape so the page stays readable underneath.
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(
                            if (videoWidth > 0 && videoHeight > 0) videoWidth.toFloat() / videoHeight
                            else 16f / 9f
                        )
                }
            )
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
        } else {
            if (ambientActive) {
                // Drawn before the surface: the video punches a hole through the window, so this
                // only shows in the bands around the picture, which is the spill we want.
                VideoAmbientBackground(
                    frame = ambientFrame.frame,
                    videoAspect = if (videoWidth > 0 && videoHeight > 0) {
                        videoWidth.toFloat() / videoHeight
                    } else null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            AndroidView(
            // The stage keeps a thin band above and below the picture for the glow to spill into;
            // fullscreen lets the bands appear on their own when the film is wider than the screen.
            modifier = Modifier.fillMaxSize().padding(vertical = if (fullscreen) 0.dp else 10.dp),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    playerViewRef = this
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
            )
            // The glow is the picture, nothing else. The poster wash used to sit under it and
            // tinted the bands with colours that were never on screen; it is only used for audio,
            // where there is no frame to sample.
            if (ambientGradient && audioOnly) {
                AmbientSideGlow(
                    colors = glow,
                    intensity = 0.6f,
                    modifier = Modifier.fillMaxSize(),
                )
            }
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
                // The stage is a short frame, so its scrims are bands rather than a full-screen wash.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(if (fullscreen) 0.26f else 0.42f)
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent))),
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(if (fullscreen) 0.36f else 0.55f)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f)))),
                )

                // Top row. The stage keeps it to four controls; the rest of the player's actions
                // live in the strip below and in the settings sheet, so nothing is stacked twice.
                Row(
                    Modifier
                        .fillMaxWidth()
                        .then(if (fullscreen) Modifier.statusBarsPadding() else Modifier)
                        .padding(
                            horizontal = if (fullscreen) FlixDimen.s2 else FlixDimen.s1,
                            vertical = if (fullscreen) 0.dp else 2.dp,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(if (fullscreen) FlixDimen.minTouch else 36.dp),
                    ) {
                        Icon(
                            Icons.Filled.ArrowBack,
                            contentDescription = "Close player",
                            tint = FlixColor.textPrimary,
                            modifier = Modifier.size(if (fullscreen) 24.dp else 20.dp),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text(
                            session.title,
                            color = FlixColor.textPrimary,
                            fontSize = if (fullscreen) FlixType.bodyMd else FlixType.bodySm,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (fullscreen && session.subtitle.isNotBlank()) {
                            Text(
                                session.subtitle,
                                color = FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    if (fullscreen && onDownload != null) {
                        IconButton(onClick = onDownload, modifier = Modifier.size(FlixDimen.minTouch)) {
                            Icon(
                                Icons.Filled.Download,
                                contentDescription = "Download this video",
                                tint = FlixColor.textPrimary,
                            )
                        }
                    }
                    if (fullscreen) {
                        CastRouteButton(Modifier.size(36.dp))
                        IconButton(onClick = onEnterPip, modifier = Modifier.size(FlixDimen.minTouch)) {
                            Icon(
                                Icons.Filled.Tv,
                                contentDescription = "Picture in picture",
                                tint = FlixColor.textPrimary,
                            )
                        }
                    }
                    PlayerIconButton(Icons.Filled.Tune, "Player settings") {
                        showSheet = true
                        interactionTick++
                    }
                    PlayerIconButton(
                        if (fullscreen) Icons.Filled.FullscreenExit else Icons.Filled.Fullscreen,
                        if (fullscreen) "Leave fullscreen" else "Fullscreen",
                    ) {
                        interactionTick++
                        onModeChange(PlayerModePolicy.next(mode))
                    }
                }

                if (castActive) {
                    Column(
                        Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            stringResource(R.string.playing_on_tv),
                            color = FlixColor.textPrimary,
                            fontSize = if (fullscreen) FlixType.bodyMd else FlixType.bodySm,
                            fontWeight = FontWeight.Bold,
                        )
                        Spacer(Modifier.height(if (fullscreen) FlixDimen.s3 else FlixDimen.s2))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(FlixDimen.s6),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircleControl(size = if (fullscreen) 64.dp else 48.dp, filled = true, onClick = {
                                castPaused = !castPaused
                                onCastSetPlaying(!castPaused)
                            }) {
                                Icon(
                                    imageVector = if (castPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = if (castPaused) "Play on TV" else "Pause on TV",
                                    tint = accent.onPrimary,
                                    modifier = Modifier.size(if (fullscreen) 30.dp else 22.dp),
                                )
                            }
                            CircleControl(size = if (fullscreen) 52.dp else 40.dp, onClick = onStopCast) {
                                Icon(
                                    Icons.Filled.Tv,
                                    contentDescription = "Stop casting",
                                    tint = FlixColor.textPrimary,
                                    modifier = Modifier.size(if (fullscreen) 24.dp else 18.dp),
                                )
                            }
                        }
                        if (fullscreen) {
                            Spacer(Modifier.height(FlixDimen.s3))
                            Text(
                                stringResource(R.string.use_the_tv_remote_to_seek_stop_casting_to_play_o),
                                color = FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                            )
                        }
                    }
                } else if (fullscreen) {
                    // The stage has no centre transport: its picture is short and the strip below
                    // already carries play, seek and every option.
                    Row(
                        Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s6),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircleControl(label = "Rewind 10 seconds", onClick = {
                            player.seekTo((player.currentPosition - SEEK_STEP_MS).coerceAtLeast(0))
                            interactionTick++
                        }) {
                            Text(
                                stringResource(R.string.lbl_10),
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodySm,
                                fontWeight = FontWeight.Bold,
                            )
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
                            Text(
                                stringResource(R.string.lbl_10_2),
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodySm,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        // The stage is not at the bottom of the window, so the gesture-bar inset
                        // belongs to fullscreen only.
                        .then(if (fullscreen) Modifier.navigationBarsPadding() else Modifier)
                        .padding(
                            start = if (fullscreen) FlixDimen.screenPadding else FlixDimen.s2,
                            end = if (fullscreen) FlixDimen.screenPadding else FlixDimen.s2,
                            top = if (fullscreen) FlixDimen.s1 else 2.dp,
                            bottom = if (fullscreen) FlixDimen.s1 else 4.dp,
                        ),
                ) {
                    val trackColors = SliderDefaults.colors(
                        thumbColor = accent.primary,
                        activeTrackColor = accent.primary,
                        inactiveTrackColor = FlixColor.border,
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (!session.isLive) {
                            Text(
                                formatTime(positionMs),
                                color = FlixColor.textPrimary,
                                fontSize = if (fullscreen) FlixType.caption else FlixType.micro,
                            )
                            Slider(
                                value = when {
                                    dragging -> dragValue
                                    durationMs > 0 -> (positionMs.toFloat() / durationMs).coerceIn(0f, 1f)
                                    else -> 0f
                                },
                                enabled = durationMs > 0,
                                onValueChange = {
                                    dragging = true
                                    dragValue = it
                                    interactionTick++
                                },
                                onValueChangeFinished = {
                                    if (durationMs > 0) player.seekTo((durationMs * dragValue).toLong())
                                    dragging = false
                                    interactionTick++
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = FlixDimen.s2)
                                    .then(if (fullscreen) Modifier else Modifier.height(28.dp)),
                                colors = trackColors,
                                // A thin track: the stock pill is 16dp tall and eats the stage.
                                track = { sliderState ->
                                    SliderDefaults.Track(
                                        sliderState = sliderState,
                                        modifier = Modifier.height(4.dp),
                                        colors = trackColors,
                                        enabled = durationMs > 0,
                                    )
                                },
                            )
                            Text(
                                formatTime(durationMs),
                                color = FlixColor.textSecondary,
                                fontSize = if (fullscreen) FlixType.caption else FlixType.micro,
                            )
                        } else {
                            Text(
                                stringResource(R.string.live),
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
                    // One strip of actions. It scrolls, so a narrow stage can never push a control
                    // off the edge or wrap the row onto the picture.
                    val stripIcon = if (fullscreen) 40.dp else 36.dp
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = if (fullscreen) Arrangement.End else Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (!fullscreen) {
                            PlayerIconButton(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (isPlaying) "Pause" else "Play",
                                size = stripIcon,
                            ) {
                                feedback.play(if (player.isPlaying) Sfx.PAUSE else Sfx.PLAY_START)
                                if (player.isPlaying) player.pause() else player.play()
                                interactionTick++
                            }
                            PlayerIconButton(Icons.Filled.FastRewind, "Rewind 10 seconds", size = stripIcon) {
                                player.seekTo((player.currentPosition - SEEK_STEP_MS).coerceAtLeast(0))
                                interactionTick++
                            }
                            PlayerIconButton(Icons.Filled.FastForward, "Forward 10 seconds", size = stripIcon) {
                                player.seekTo(player.currentPosition + SEEK_STEP_MS)
                                interactionTick++
                            }
                        }
                        if (!fullscreen && speed != 1f) {
                            Text(
                                "${formatPlayerSpeed(speed)}x",
                                color = accent.primary,
                                fontSize = FlixType.micro,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FlixDimen.pill))
                                    .background(accent.primary.copy(alpha = 0.18f))
                                    .clickable {
                                        showSheet = true
                                        interactionTick++
                                    }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        if (nextEpisode != null) {
                            PlayerIconButton(Icons.Filled.SkipNext, "Next episode", size = stripIcon) {
                                onPlayEpisode(nextEpisode.first, nextEpisode.second)
                            }
                        }
                        if (title?.seasons?.isNotEmpty() == true) {
                            PlayerIconButton(Icons.Filled.ViewList, "Episodes", size = stripIcon) {
                                showSheet = true
                                interactionTick++
                            }
                        }
                        if (session.audioTracks.size > 1) {
                            PlayerIconButton(Icons.Filled.VolumeUp, "Audio language", size = stripIcon) {
                                showSheet = true
                                interactionTick++
                            }
                        }
                        PlayerIconButton(Icons.Filled.Subtitles, "Subtitles", size = stripIcon) {
                            showSheet = true
                            interactionTick++
                        }
                        if (sources.isNotEmpty()) {
                            PlayerIconButton(Icons.Filled.Tune, "Quality", size = stripIcon) {
                                showSheet = true
                                interactionTick++
                            }
                        }
                        if (fullscreen) {
                            PlayerIconButton(Icons.Filled.Speed, "Playback speed", size = stripIcon) {
                                showSheet = true
                                interactionTick++
                            }
                            PlayerIconButton(
                                Icons.Filled.AspectRatio,
                                "Aspect ratio: ${PlayerOrientationPolicy.resizeModeLabel(resizeMode)}",
                                size = stripIcon,
                            ) {
                                resizeMode = PlayerOrientationPolicy.nextResizeMode(resizeMode)
                                interactionTick++
                            }
                        }
                        IconButton(
                            onClick = {
                                locked = true
                                controlsVisible = false
                            },
                            modifier = Modifier.size(stripIcon),
                        ) {
                            Icon(
                                Icons.Filled.LockOpen,
                                contentDescription = "Lock controls",
                                tint = FlixColor.textPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showNextCard && error == null && !locked && fullscreen,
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
        // Pinned to the player frame, not to the window: in the stage the notice must sit on the
        // picture instead of floating over the page below it.
        Box(
            Modifier.then(
                if (fullscreen) {
                    Modifier.fillMaxSize()
                } else {
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(
                            if (videoWidth > 0 && videoHeight > 0) videoWidth.toFloat() / videoHeight
                            else 16f / 9f
                        )
                }
            ),
            contentAlignment = Alignment.TopCenter,
        ) {
        Surface(
            color = FlixColor.card.copy(alpha = 0.92f),
            shape = RoundedCornerShape(FlixDimen.s2),
            modifier = Modifier.padding(
                top = if (fullscreen) FlixDimen.s6 else FlixDimen.s2,
                start = FlixDimen.s4,
                end = FlixDimen.s4,
            ),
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
            PlayerSettingsSheet(
                state = PlayerSheetState(
                    speed = speed,
                    sources = sources,
                    activeSourceId = activeSourceId,
                    audioLanguages = session.audioTracks,
                    activeAudioLanguageId = session.audioTracks.firstOrNull { it.isDefault }?.id.orEmpty(),
                    inStreamAudio = audioTracks.map {
                        PlayerTrackOption(it.id, it.label, it.language)
                    },
                    activeAudio = activeAudio,
                    textTracks = textTracks.map { PlayerTrackOption(it.id, it.label, it.language) },
                    activeText = activeText,
                    subtitlesOn = subtitlesOn,
                    subtitleSizeSp = subtitleSizeSp,
                    ambient = ambientGradient,
                    autoplayNext = autoplayNext,
                    mode = mode,
                    resizeLabel = PlayerOrientationPolicy.resizeModeLabel(resizeMode),
                    season = session.season,
                    episode = session.episode,
                    hasEpisodes = (title?.seasons?.sumOf { it.episodes.size } ?: 0) > 0,
                    canDownload = onDownload != null,
                ),
                onDismiss = { showSheet = false },
                onSpeedChange = {
                    speed = it
                    player.setPlaybackSpeed(it)
                },
                onSelectSource = {
                    onSelectSource(it)
                    showSheet = false
                },
                onSelectAudioLanguage = {
                    onSelectAudioLanguage(it)
                    showSheet = false
                },
                onSelectAudioTrack = { option ->
                    audioTracks.firstOrNull { it.id == option.id }?.let { track ->
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setOverrideForType(
                                TrackSelectionOverride(track.group.mediaTrackGroup, track.index)
                            )
                            .build()
                        activeAudio = track.id
                    }
                },
                onSelectTextTrack = { option ->
                    textTracks.firstOrNull { it.id == option.id }?.let { track ->
                        player.trackSelectionParameters = player.trackSelectionParameters
                            .buildUpon()
                            .setOverrideForType(
                                TrackSelectionOverride(track.group.mediaTrackGroup, track.index)
                            )
                            .build()
                        activeText = track.id
                        subtitlesOn = true
                    }
                },
                onSubtitlesToggle = { subtitlesOn = it },
                onSubtitleSizeChange = onSubtitleSizeChange,
                onAmbientChange = onAmbientChange,
                onAutoplayChange = {
                    autoplayNext = it
                    onAutoplayChange(it)
                },
                onModeChange = { next ->
                    showSheet = false
                    onModeChange(next)
                },
                onCycleResize = { resizeMode = PlayerOrientationPolicy.nextResizeMode(resizeMode) },
                onPlayEpisode = { season, episodeNumber ->
                    showSheet = false
                    title?.seasons
                        ?.firstOrNull { it.seasonNumber == season }
                        ?.episodes
                        ?.firstOrNull { it.number == episodeNumber }
                        ?.let { onPlayEpisode(season, it) }
                },
                onPip = {
                    showSheet = false
                    onEnterPip()
                },
                onDownload = onDownload,
            )
        }
    }
}

@Composable
private fun PlayerIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    size: androidx.compose.ui.unit.Dp = 40.dp,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, modifier = Modifier.size(size)) {
        Icon(
            icon,
            contentDescription = description,
            tint = FlixColor.textPrimary,
            modifier = Modifier.size(if (size >= 40.dp) 20.dp else 18.dp),
        )
    }
}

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
