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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
 * The wash behind a floating bar: the two artwork colours at the top fading to nothing, so whatever
 * scrolls underneath still shows through and the frosted pill on top picks up its tint.
 */
@Composable
fun ChromeGlow(colors: ArtworkColors, modifier: Modifier = Modifier, alpha: Float = 0.30f) {
    val primary = Color(colors.primary)
    val secondary = Color(colors.secondary)
    Box(
        modifier.background(
            Brush.linearGradient(
                listOf(
                    primary.copy(alpha = alpha),
                    secondary.copy(alpha = alpha * 0.45f),
                    Color.Transparent,
                )
            )
        )
    )
}

/** A soft radial light behind the bottom bar, in the colours of what is on screen. */
@Composable
fun BarGlow(colors: ArtworkColors, modifier: Modifier = Modifier, alpha: Float = 0.34f) {
    val primary = Color(colors.primary)
    val secondary = Color(colors.secondary)
    Box(
        modifier.background(
            Brush.radialGradient(
                listOf(
                    primary.copy(alpha = alpha),
                    secondary.copy(alpha = alpha * 0.35f),
                    Color.Transparent,
                )
            )
        )
    )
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
