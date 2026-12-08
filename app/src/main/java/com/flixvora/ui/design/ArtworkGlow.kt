package com.flixvora.ui.design

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.flixvora.core.ArtworkColors
import com.flixvora.core.ArtworkPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

/**
 * Poster palettes are cheap to compute but not free, and the same poster is asked for on every
 * scroll tick, so results are kept for the session. 96 posters is more than a feed shows at once.
 */
object ArtworkColorCache {
    private val cache = ConcurrentHashMap<String, ArtworkColors>()

    fun get(url: String): ArtworkColors? = cache[url]

    fun put(url: String, colors: ArtworkColors) {
        if (cache.size > 96) cache.clear()
        cache[url] = colors
    }

    fun clear() = cache.clear()
}

/**
 * The colours of one show. Falls back to a per-title colour from the seed, so a poster that is
 * still loading (or has no URL) never leaves the gradient flat.
 */
@Composable
fun rememberArtworkColors(url: String?, seed: String): ArtworkColors {
    val context = LocalContext.current
    val fallback = remember(seed) { ArtworkPalette.fallback(seed) }
    val key = url?.takeIf { it.isNotBlank() } ?: return fallback
    val state = produceState(initialValue = ArtworkColorCache.get(key) ?: fallback, key) {
        if (ArtworkColorCache.get(key) != null) return@produceState
        val loaded = withContext(Dispatchers.IO) { loadColors(context, key) }
        if (loaded != null) {
            ArtworkColorCache.put(key, loaded)
            value = loaded
        }
    }
    return state.value
}

/**
 * Reads a 64x96 copy of the poster and hands the pixels to [ArtworkPalette]. A poster with no
 * colour worth showing (black stills, greyscale) returns null and the fallback colour stays.
 */
private suspend fun loadColors(context: Context, url: String): ArtworkColors? {
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(64, 96)
        .allowHardware(false)
        .build()
    val result = runCatching { context.imageLoader.execute(request) }.getOrNull() as? SuccessResult
        ?: return null
    val bitmap: Bitmap = runCatching {
        val drawable = result.drawable
        if (drawable is BitmapDrawable) drawable.bitmap else drawable.toBitmap(64, 96)
    }.getOrNull() ?: return null
    if (bitmap.width <= 0 || bitmap.height <= 0) return null
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return ArtworkPalette.from(pixels)
}

/**
 * Light on both edges of the player, taken from the title being played. Kept low enough that the
 * picture still reads as the picture: this is spill from the poster, not a filter.
 */
@Composable
fun AmbientSideGlow(colors: ArtworkColors, modifier: Modifier = Modifier, intensity: Float = 1f) {
    val primary = Color(colors.primary)
    val secondary = Color(colors.secondary)
    Box(modifier) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.46f)
                .align(Alignment.CenterStart)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            primary.copy(alpha = 0.34f * intensity),
                            primary.copy(alpha = 0.10f * intensity),
                            Color.Transparent,
                        )
                    )
                )
        )
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(0.46f)
                .align(Alignment.CenterEnd)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color.Transparent,
                            secondary.copy(alpha = 0.10f * intensity),
                            secondary.copy(alpha = 0.34f * intensity),
                        )
                    )
                )
        )
    }
}

/**
 * The reflection is a 32px thumbnail blurred in software and then scaled over the bar. Twelve pixels
 * alone left visible steps where the poster's blocks met; a box blur removes them and costs one
 * decode plus 32x32 of arithmetic per title, which is cheaper than a live RenderEffect.
 */
private const val REFLECTION_SIDE = 32
private const val REFLECTION_BLUR_RADIUS = 4

object BlurredArtworkCache {
    private val cache = ConcurrentHashMap<String, ImageBitmap>()

    fun get(url: String): ImageBitmap? = cache[url]

    fun put(url: String, bitmap: ImageBitmap) {
        if (cache.size > 96) cache.clear()
        cache[url] = bitmap
    }

    fun clear() = cache.clear()
}

/** The poster behind the bar, decoded tiny. Null while it loads, or when there is no poster. */
@Composable
fun rememberBlurredArtwork(url: String?): ImageBitmap? {
    val context = LocalContext.current
    val key = url?.takeIf { it.isNotBlank() } ?: return null
    val state = produceState(initialValue = BlurredArtworkCache.get(key), key) {
        if (value != null) return@produceState
        val loaded = withContext(Dispatchers.IO) { loadThumbnail(context, key) }
        if (loaded != null) {
            BlurredArtworkCache.put(key, loaded)
            value = loaded
        }
    }
    return state.value
}

private suspend fun loadThumbnail(context: Context, url: String): ImageBitmap? {
    val request = ImageRequest.Builder(context)
        .data(url)
        .size(REFLECTION_SIDE, REFLECTION_SIDE)
        .allowHardware(false)
        .build()
    val result = runCatching { context.imageLoader.execute(request) }.getOrNull() as? SuccessResult
        ?: return null
    val drawable = result.drawable
    val bitmap = runCatching {
        if (drawable is BitmapDrawable) drawable.bitmap else drawable.toBitmap(REFLECTION_SIDE, REFLECTION_SIDE)
    }.getOrNull() ?: return null
    if (bitmap.width <= 0 || bitmap.height <= 0) return null
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    val soft = boxBlur(pixels, bitmap.width, bitmap.height, REFLECTION_BLUR_RADIUS)
    return Bitmap.createBitmap(soft, bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888).asImageBitmap()
}

/** Two box passes are enough to dissolve the thumbnail's edges without turning it into one colour. */
internal fun boxBlur(source: IntArray, width: Int, height: Int, radius: Int): IntArray {
    var src = source
    var dst = IntArray(source.size)
    repeat(2) {
        for (y in 0 until height) {
            for (x in 0 until width) {
                var a = 0
                var r = 0
                var g = 0
                var b = 0
                var n = 0
                for (dy in -radius..radius) {
                    val ny = (y + dy).coerceIn(0, height - 1)
                    for (dx in -radius..radius) {
                        val c = src[ny * width + (x + dx).coerceIn(0, width - 1)]
                        a += c ushr 24
                        r += (c shr 16) and 0xFF
                        g += (c shr 8) and 0xFF
                        b += c and 0xFF
                        n++
                    }
                }
                dst[y * width + x] = ((a / n) shl 24) or ((r / n) shl 16) or ((g / n) shl 8) or (b / n)
            }
        }
        val swap = src
        src = dst
        dst = swap
    }
    return src
}

/**
 * What the bar sits on: the poster behind it, blurred, dimmed and clipped to the bar's own bounds -
 * never a fixed band of colour above or below the bar. Falls back to the artwork's two colours while
 * the thumbnail loads, so the bar is never bare.
 *
 * [fadeBottom] dissolves the bottom edge into the page, which is what keeps the band from ending on
 * a visible line over the feed.
 */
@Composable
fun Modifier.chromeReflection(
    artwork: ImageBitmap?,
    colors: ArtworkColors,
    shape: Shape = RectangleShape,
    fadeBottom: Boolean = true,
    tintAlpha: Float = 0.10f,
    alpha: Float = 1f,
): Modifier {
    val primary = Color(colors.primary)
    val secondary = Color(colors.secondary)
    val page = FlixColor.bg
    return this
        .clip(shape)
        .drawWithCache {
            val target = IntSize(size.width.roundToInt(), size.height.roundToInt())
            val fallback = Brush.verticalGradient(
                listOf(
                    primary.copy(alpha = 0.40f),
                    secondary.copy(alpha = 0.16f),
                    Color.Transparent,
                )
            )
            val scrim = if (fadeBottom) {
                Brush.verticalGradient(
                    listOf(
                        page.copy(alpha = 0.22f * alpha),
                        page.copy(alpha = 0.62f * alpha),
                        page.copy(alpha = 0.96f * alpha),
                    )
                )
            } else {
                // Not scaled by [alpha]: inside a bar the icons sit on the reflection, so it has to
                // stay dark enough to read them whatever the reflection's own strength is.
                Brush.verticalGradient(
                    listOf(page.copy(alpha = 0.42f), page.copy(alpha = 0.30f), page.copy(alpha = 0.46f))
                )
            }
            onDrawBehind {
                if (artwork != null) {
                    drawImage(artwork, dstSize = target, filterQuality = FilterQuality.Medium, alpha = alpha)
                } else {
                    drawRect(fallback, alpha = alpha)
                }
                if (tintAlpha > 0f) drawRect(primary.copy(alpha = tintAlpha * alpha))
                drawRect(scrim)
            }
        }
}

/** Edge fade used above and below the side glow so it never ends on a hard line. */
@Composable
fun VerticalFade(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth()
            .height(120.dp)
            .background(Brush.verticalGradient(listOf(color, Color.Transparent)))
    )
}

@Composable
fun AmbientBackdrop(colors: ArtworkColors, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().background(Color(colors.deep)))
}
