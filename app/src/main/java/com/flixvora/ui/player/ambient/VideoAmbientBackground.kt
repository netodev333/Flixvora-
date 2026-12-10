package com.flixvora.ui.player.ambient

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.flixvora.ui.design.FlixColor
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/** Latest smoothed frame. */
data class AmbientFrameState(
    val frame: ImageBitmap? = null,
    /** False once capture has been found permanently impossible, e.g. a protected surface. */
    val supported: Boolean = true,
)

/**
 * Samples the picture that is actually playing and hands back a tiny blurred frame.
 *
 * The glow follows the film instead of the poster: a scene that cuts to a blue night turns the
 * room blue, and a bright sky spills warm light around the frame.
 */
@UnstableApi
@Composable
fun rememberAmbientFrame(
    playerView: PlayerView?,
    active: Boolean,
    isPlayingProvider: () -> Boolean = { playerView?.player?.isPlaying == true },
): AmbientFrameState {
    var state by remember { mutableStateOf(AmbientFrameState()) }
    val currentIsPlayingProvider by rememberUpdatedState(isPlayingProvider)
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(active, playerView, lifecycleOwner) {
        if (!active || playerView == null) {
            state = AmbientFrameState()
            return@LaunchedEffect
        }
        // Gated on STARTED: background audio keeps the composition alive and the player playing, so
        // without this the loop kept running a GPU readback every cadence with the screen off.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val pipeline = AmbientPipeline()
            // coroutineScope, not a bare launch pair: it suspends until both loops finish, so the
            // pipeline is never abandoned while either loop can still touch its buffers.
            coroutineScope {
                launch { pipeline.runCapture(playerView, currentIsPlayingProvider) }
                launch { pipeline.runSmoothing { state = it } }
            }
        }
    }

    return state
}

// A touch more light through the band, spread over a longer ramp: stronger in the middle of the
// band and softer where it meets the picture, which is what made the old edge read as a line.
private const val AMBIENT_EDGE_ALPHA = 0.64f

/**
 * The spill under the stage is a light, not a band: the sample carries the band gain (0.34), so it
 * is lifted and saturated before it lands on the page. Fading to nothing at the bottom keeps it a
 * glow instead of a coloured block.
 */
private const val AMBIENT_SPILL_ALPHA = 0.64f
private const val AMBIENT_SPILL_LIFT = 1.65f
private const val AMBIENT_SPILL_SATURATION = 1.2f
private const val AMBIENT_EDGE_KNEE = 0.28f
private const val AMBIENT_EDGE_TAIL = 0.70f

/**
 * The glow itself: the sampled frame cropped to the whole stage, with a scrim that fades the
 * letterbox bands so the picture keeps its own edges.
 */
@Composable
fun VideoAmbientBackground(
    frame: ImageBitmap?,
    videoAspect: Float?,
    modifier: Modifier = Modifier,
    /** False draws the picture only: the stage puts its light below the frame instead. */
    bands: Boolean = true,
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(FlixColor.bg),
    ) {
        val reveal by animateFloatAsState(
            targetValue = if (frame != null) 1f else 0f,
            animationSpec = tween(durationMillis = 420),
            label = "ambientReveal",
        )
        if (frame != null) {
            Image(
                bitmap = frame,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                filterQuality = FilterQuality.Low,
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = reveal },
            )
        }
        if (bands) {
            AmbientEdgeMask(
                videoAspect = videoAspect,
                modifier = Modifier.matchParentSize(),
            )
        }
    }
}

/**
 * Kept separate from the frame so a new frame recomposes only the [Image]; the mask's draw cache
 * is rebuilt solely when the fitted video rectangle changes.
 */
@Composable
private fun AmbientEdgeMask(videoAspect: Float?, modifier: Modifier = Modifier) {
    val scrim = FlixColor.bg
    Box(
        modifier = modifier.drawWithCache {
            val aspect = videoAspect?.takeIf { it > 0f } ?: (16f / 9f)
            val w = size.width
            val h = size.height
            val vw = minOf(w, h * aspect)
            val vh = vw / aspect
            val left = (w - vw) / 2f
            val right = left + vw
            val top = (h - vh) / 2f
            val bottom = top + vh

            // Four stops instead of three: the light has to fall away from the picture edge, not
            // end in a visible line where the band meets the frame.
            val edge = scrim.copy(alpha = AMBIENT_EDGE_ALPHA)
            val knee = scrim.copy(alpha = AMBIENT_EDGE_ALPHA * 0.45f)
            val tail = scrim.copy(alpha = AMBIENT_EDGE_ALPHA * 0.10f)
            val outIn = arrayOf(0f to edge, AMBIENT_EDGE_KNEE to knee, AMBIENT_EDGE_TAIL to tail, 1f to Color.Transparent)
            val inOut = arrayOf(
                0f to Color.Transparent,
                1f - AMBIENT_EDGE_TAIL to tail,
                1f - AMBIENT_EDGE_KNEE to knee,
                1f to edge,
            )

            val leftBrush = if (left > 0f) Brush.horizontalGradient(*outIn, startX = 0f, endX = left) else null
            val rightBrush = if (right < w) Brush.horizontalGradient(*inOut, startX = right, endX = w) else null
            val topBrush = if (top > 0f) Brush.verticalGradient(*outIn, startY = 0f, endY = top) else null
            val bottomBrush = if (bottom < h) Brush.verticalGradient(*inOut, startY = bottom, endY = h) else null

            onDrawBehind {
                leftBrush?.let { drawRect(it, size = Size(left, h)) }
                rightBrush?.let { drawRect(it, topLeft = Offset(right, 0f), size = Size(w - right, h)) }
                topBrush?.let { drawRect(it, size = Size(w, top)) }
                bottomBrush?.let { drawRect(it, topLeft = Offset(0f, bottom), size = Size(w, h - bottom)) }
            }
        },
    )
}

/**
 * The stage's light, spilling out of the bottom of the mini player onto the page below.
 *
 * The frame is cropped and faded downwards, so the page it lands on stays readable while the
 * colour still follows the scene. It is drawn outside the player's bounds on purpose: the mini
 * player is a small frame, and the light belongs on the page under it, not inside the picture.
 */
/** Which way the light leaves the picture. */
enum class AmbientSpillFade { Down, Up }

@Composable
fun AmbientSpill(
    frame: ImageBitmap?,
    modifier: Modifier = Modifier,
    height: Dp = 240.dp,
    fade: AmbientSpillFade = AmbientSpillFade.Down,
) {
    if (frame == null) return
    val reveal by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 420),
        label = "ambientSpill",
    )
    val lift = remember {
        ColorFilter.colorMatrix(
            ColorMatrix().apply {
                setToSaturation(AMBIENT_SPILL_SATURATION)
                this *= ColorMatrix().apply {
                    setToScale(AMBIENT_SPILL_LIFT, AMBIENT_SPILL_LIFT, AMBIENT_SPILL_LIFT, 1f)
                }
            }
        )
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height),
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer {
                    alpha = AMBIENT_SPILL_ALPHA * reveal
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    // Full strength straight under the picture, then out. Ramping in first (the
                    // old fix for a hard top edge) also killed the first two centimetres, which is
                    // the part the viewer actually sees.
                    drawRect(
                        brush = Brush.verticalGradient(
                            *when (fade) {
                                // Strong where it meets the picture, out by the far edge.
                                AmbientSpillFade.Down -> arrayOf(
                                    0.00f to Color.Black.copy(alpha = 0.88f),
                                    0.22f to Color.Black.copy(alpha = 0.74f),
                                    0.52f to Color.Black.copy(alpha = 0.44f),
                                    0.80f to Color.Black.copy(alpha = 0.16f),
                                    1.00f to Color.Transparent,
                                )
                                // The strip above the frame: out at the top of the screen.
                                AmbientSpillFade.Up -> arrayOf(
                                    0.00f to Color.Transparent,
                                    0.20f to Color.Black.copy(alpha = 0.16f),
                                    0.48f to Color.Black.copy(alpha = 0.44f),
                                    0.78f to Color.Black.copy(alpha = 0.74f),
                                    1.00f to Color.Black.copy(alpha = 0.88f),
                                )
                            },
                        ),
                        blendMode = BlendMode.DstIn,
                    )
                    // No side mask: the light has to run the full width of the page under the
                    // frame. Fading it in from the edges left the last centimetre on both sides
                    // dark, which read as the glow stopping halfway.
                },
        ) {
            Image(
                bitmap = frame,
                contentDescription = null,
                // Filled, not cropped: the band is far wider than it is tall, and cropping would
                // cut the sample down to one row of pixels.
                contentScale = ContentScale.FillBounds,
                colorFilter = lift,
                // Medium (mipmapped) instead of Low: the sample is 32x18, and the softer upscale is
                // what turns it into light instead of a visible grid of blocks.
                filterQuality = FilterQuality.Medium,
                modifier = Modifier
                    .matchParentSize()
                    // Mirrored on its own layer, never on the mask above: flipping the whole layer
                    // flipped the fade too, which is what left the light dark where it met the
                    // picture and bright at the wrong end.
                    .graphicsLayer { scaleY = -1f },
            )
        }
    }
}
