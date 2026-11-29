package com.flixvora.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.flixvora.data.PlayerSession
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.theme.LocalAccentTheme
import kotlinx.coroutines.delay

private const val CONTROLS_TIMEOUT_MS = 3000L
private const val SEEK_STEP_MS = 10_000L

/**
 * Media3 playback surface with spec-compliant controls: tap to toggle, auto-hide
 * after 3 s, double-step seek, timeline, lock and PiP.
 */
@Composable
fun FlixPlayerOverlay(
    session: PlayerSession,
    onClose: () -> Unit,
    onEnterPip: () -> Unit,
    onNotify: (String) -> Unit,
    onPlayerError: () -> Boolean = { false },
    onProgress: (Long, Long) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    var error by remember(session.streamUrl) { mutableStateOf<String?>(null) }
    var buffering by remember(session.streamUrl) { mutableStateOf(true) }
    var isPlaying by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableStateOf(0f) }

    val player = remember(session.streamUrl) {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("ExoPlayerLib/2.18.7")
            .setAllowCrossProtocolRedirects(true)
        if (session.headers.isNotEmpty()) {
            httpFactory.setDefaultRequestProperties(session.headers)
        }
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
            .apply {
                val itemBuilder = MediaItem.Builder().setUri(session.streamUrl)
                session.subtitleUrl?.takeIf { it.isNotBlank() }?.let { subtitle ->
                    val mime = if (subtitle.endsWith(".vtt", ignoreCase = true)) {
                        MimeTypes.TEXT_VTT
                    } else {
                        MimeTypes.APPLICATION_SUBRIP
                    }
                    itemBuilder.setSubtitleConfigurations(
                        listOf(
                            MediaItem.SubtitleConfiguration.Builder(android.net.Uri.parse(subtitle))
                                .setMimeType(mime)
                                .setLanguage("en")
                                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                                .build(),
                        ),
                    )
                }
                setMediaItem(itemBuilder.build())
                prepare()
                playWhenReady = true
            }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlayerError(e: PlaybackException) {
                if (!onPlayerError()) {
                    error = e.message ?: "Playback failed"
                    buffering = false
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                buffering = playbackState == Player.STATE_BUFFERING
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }
        }
        player.addListener(listener)
        onDispose {
            onProgress(player.currentPosition, player.duration.coerceAtLeast(0))
            player.removeListener(listener)
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            delay(500)
            if (!dragging) positionMs = player.currentPosition.coerceAtLeast(0)
            durationMs = player.duration.coerceAtLeast(0)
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

    LaunchedEffect(controlsVisible, interactionTick, isPlaying) {
        if (controlsVisible && isPlaying) {
            delay(CONTROLS_TIMEOUT_MS)
            controlsVisible = false
        }
    }

    val accent = LocalAccentTheme.current
    val showControls = controlsVisible || !isPlaying

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                if (!locked) {
                    controlsVisible = !controlsVisible
                    interactionTick++
                }
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    this.player = player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (buffering && error == null) {
            CircularProgressIndicator(
                color = accent.primary,
                modifier = Modifier.align(Alignment.Center).size(36.dp),
            )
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
                Text("Playback error", color = FlixColor.textPrimary, fontWeight = FontWeight.Bold)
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
                ) { Text("Retry") }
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
                        .height(170.dp)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))),
                )

                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = FlixDimen.s2, vertical = FlixDimen.s1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.size(FlixDimen.minTouch),
                    ) {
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
                    IconButton(onClick = onEnterPip, modifier = Modifier.size(FlixDimen.minTouch)) {
                        Icon(Icons.Filled.Tv, contentDescription = "Picture in picture", tint = FlixColor.textPrimary)
                    }
                }

                Row(
                    Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(FlixDimen.s6),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircleControl(onClick = {
                        player.seekTo((player.currentPosition - SEEK_STEP_MS).coerceAtLeast(0))
                        interactionTick++
                    }) {
                        Text("-10", color = FlixColor.textPrimary, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                    CircleControl(
                        size = 64.dp,
                        filled = true,
                        onClick = {
                            if (player.isPlaying) player.pause() else player.play()
                            interactionTick++
                        },
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = accent.onPrimary,
                            modifier = Modifier.size(30.dp),
                        )
                    }
                    CircleControl(onClick = {
                        player.seekTo(player.currentPosition + SEEK_STEP_MS)
                        interactionTick++
                    }) {
                        Text("+10", color = FlixColor.textPrimary, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                }

                Row(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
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
                        Text(
                            "LIVE",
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
}

@Composable
private fun CircleControl(
    size: androidx.compose.ui.unit.Dp = 52.dp,
    filled: Boolean = false,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val accent = LocalAccentTheme.current
    Box(
        Modifier
            .size(size)
            .clip(RoundedCornerShape(FlixDimen.pill))
            .background(if (filled) accent.primary else Color.Black.copy(alpha = 0.55f))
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
