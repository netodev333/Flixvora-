package com.flixvora.ui.design

import android.graphics.Bitmap
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Live backdrop blur behind a bar, the same trick the bisnor app uses for its floating tab bar.
 *
 * Android has no backdrop-blur API, so the window is drawn into a bitmap an eighth of the bar's
 * size on every pre-draw, box-blurred three times, saturation-boosted, then tinted with a sheen, a
 * rim and a specular spot. The bitmap is small enough (a 360x64dp bar is ~2k pixels) that the whole
 * cycle costs less than a frame.
 *
 * The capture reads the previous frame, which is invisible on a bar: the content behind it moves at
 * most a few pixels per frame.
 */
@Stable
class LiquidGlassState internal constructor(
    private val tint: Color,
    private val sheen: Color,
    private val rimTop: Color,
    private val rimBottom: Color,
    private val glow: Color,
    private val night: Boolean,
) {
    internal var enabled: Boolean = true

    /** Where the specular spot sits, 0..1 across the bar. Animated by [rememberLiquidGlass]. */
    var lightTarget by mutableFloatStateOf(0.5f)
        private set

    internal var light by mutableFloatStateOf(0.5f)

    /** Bumped by every capture so the draw that reads it is invalidated. */
    private var version by mutableIntStateOf(0)

    private var tintAlpha = tint.alpha
    private var bitmap: Bitmap? = null
    private var image: ImageBitmap? = null
    private var pixels = IntArray(0)
    private var scratch = IntArray(0)
    private var bounds: Rect? = null
    private var capturing = false
    private var lastChecksum = Int.MIN_VALUE
    private var root: View? = null

    private val saturation = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(SATURATION) })

    private val preDraw = ViewTreeObserver.OnPreDrawListener {
        if (enabled) capture()
        true
    }

    internal fun attach(view: View) {
        val window = view.rootView
        if (root === window) return
        detach()
        root = window
        window.viewTreeObserver.addOnPreDrawListener(preDraw)
    }

    internal fun detach() {
        root?.viewTreeObserver?.removeOnPreDrawListener(preDraw)
        root = null
    }

    /** Called on every layout pass; the bitmap is only rebuilt when the bar changes size. */
    internal fun updateBounds(rect: Rect) {
        bounds = rect
        val width = max(1, (rect.width / DOWNSCALE).toInt())
        val height = max(1, (rect.height / DOWNSCALE).toInt())
        if (bitmap?.width == width && bitmap?.height == height) return
        bitmap?.recycle()
        val fresh = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap = fresh
        image = fresh.asImageBitmap()
        pixels = IntArray(width * height)
        scratch = IntArray(width * height)
    }

    /** Jumps the spot to [fraction] of the bar without animating, for a finger that is already there. */
    fun jumpLightTo(fraction: Float) {
        lightTarget = fraction.coerceIn(0f, 1f)
        light = lightTarget
    }

    /** Glides the spot to [fraction] of the bar, like light catching a lens. */
    fun glideLightTo(fraction: Float) {
        lightTarget = fraction.coerceIn(0f, 1f)
    }

    private fun capture() {
        val window = root ?: return
        val target = bitmap ?: return
        val rect = bounds ?: return
        if (rect.width <= 0f || rect.height <= 0f || !window.isShown) return

        val canvas = android.graphics.Canvas(target)
        target.eraseColor(android.graphics.Color.BLACK)
        canvas.scale(target.width / rect.width, target.height / rect.height)
        canvas.translate(-rect.left, -rect.top)
        capturing = true
        try {
            window.draw(canvas)
        } catch (_: Throwable) {
            // Hardware-only content (a playing SurfaceView) cannot be sampled; keep the last frame.
        } finally {
            capturing = false
        }

        target.getPixels(pixels, 0, target.width, 0, 0, target.width, target.height)
        repeat(BLUR_PASSES) { boxBlur(pixels, scratch, target.width, target.height, BLUR_RADIUS) }
        adaptTint(averageLuminance(pixels))

        // Only a changed backdrop is worth a redraw. Bumping the counter unconditionally would
        // re-invalidate the bar every frame of an idle screen - and leave the UI never idle.
        val changed = checksum(pixels) != lastChecksum
        lastChecksum = checksum(pixels)
        if (!changed) return

        target.setPixels(pixels, 0, target.width, 0, 0, target.width, target.height)
        version++
    }

    /** Cheap fingerprint of the sampled pixels; two every-eighth-pixel sums are enough to tell frames apart. */
    private fun checksum(px: IntArray): Int {
        var hash = 1
        var i = 0
        while (i < px.size) {
            hash = hash * 31 + px[i]
            i += 8
        }
        return hash
    }

    /**
     * Dark glass gets denser over bright content and lighter over dark content, so the icons keep
     * their contrast on whatever scrolls underneath.
     */
    private fun adaptTint(luminance: Float) {
        val swing = if (night) (luminance - 0.35f) else (0.6f - luminance)
        tintAlpha = (tint.alpha * (1f + swing * 0.9f)).coerceIn(0.08f, 0.92f)
    }

    internal fun drawGlass(scope: DrawScope, cornerRadiusPx: Float) {
        @Suppress("UNUSED_EXPRESSION") version
        if (capturing) return

        val image = image
        val width = scope.size.width
        val height = scope.size.height
        if (image != null) {
            scope.drawImage(
                image = image,
                dstSize = IntSize(width.roundToInt(), height.roundToInt()),
                filterQuality = FilterQuality.Low,
                colorFilter = saturation,
            )
        } else {
            scope.drawRect(tint.copy(alpha = 0.5f))
        }

        scope.drawRect(tint.copy(alpha = tintAlpha))
        scope.drawRect(
            Brush.verticalGradient(
                listOf(sheen, Color.Transparent),
                startY = 0f,
                endY = height * 0.55f,
            )
        )
        scope.drawRect(
            Brush.radialGradient(
                colors = listOf(glow, Color.Transparent),
                center = Offset(light * width, 0f),
                radius = max(height * 1.4f, 1f),
            )
        )

        val stroke = max(1f, 1.1f * density)
        val inset = stroke / 2f
        scope.drawRoundRect(
            brush = Brush.verticalGradient(listOf(rimTop, rimBottom)),
            topLeft = Offset(inset, inset),
            size = Size(width - stroke, height - stroke),
            cornerRadius = CornerRadius(max(0f, cornerRadiusPx - inset)),
            style = Stroke(stroke),
        )
        scope.drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.5f), Color.Transparent),
                center = Offset(light * width, 0f),
                radius = max(width * 0.35f, 1f),
            ),
            topLeft = Offset(inset, inset),
            size = Size(width - stroke, height - stroke),
            cornerRadius = CornerRadius(max(0f, cornerRadiusPx - inset)),
            style = Stroke(stroke * 1.3f),
        )
    }

    internal var density: Float = 1f

    private companion object {
        const val DOWNSCALE = 8
        const val BLUR_RADIUS = 3
        const val BLUR_PASSES = 3
        const val SATURATION = 1.7f
    }
}

/** Mean perceived luminance (0..1) of ARGB pixels, sampling every fourth one. */
internal fun averageLuminance(pixels: IntArray): Float {
    if (pixels.isEmpty()) return 0f
    var sum = 0L
    var count = 0
    var i = 0
    while (i < pixels.size) {
        val c = pixels[i]
        sum += (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
        count++
        i += 4
    }
    return sum / (count * 255f)
}

/**
 * One horizontal and one vertical box-blur pass with a sliding window, in place on [pixels].
 * [tmp] must be the same length as [pixels].
 */
internal fun boxBlur(pixels: IntArray, tmp: IntArray, width: Int, height: Int, radius: Int) {
    pass(pixels, tmp, width, height, radius, horizontal = true)
    pass(tmp, pixels, width, height, radius, horizontal = false)
}

private fun pass(src: IntArray, dst: IntArray, width: Int, height: Int, radius: Int, horizontal: Boolean) {
    val lines = if (horizontal) height else width
    val length = if (horizontal) width else height
    val window = 2 * radius + 1

    fun index(line: Int, i: Int): Int {
        val clamped = i.coerceIn(0, length - 1)
        return if (horizontal) line * width + clamped else clamped * width + line
    }

    for (line in 0 until lines) {
        var a = 0
        var r = 0
        var g = 0
        var b = 0
        for (i in -radius..radius) {
            val p = src[index(line, i)]
            a += p ushr 24
            r += (p shr 16) and 0xFF
            g += (p shr 8) and 0xFF
            b += p and 0xFF
        }
        for (i in 0 until length) {
            dst[index(line, i)] = ((a / window) shl 24) or ((r / window) shl 16) or
                ((g / window) shl 8) or (b / window)
            val out = src[index(line, i - radius)]
            val into = src[index(line, i + radius + 1)]
            a += (into ushr 24) - (out ushr 24)
            r += ((into shr 16) and 0xFF) - ((out shr 16) and 0xFF)
            g += ((into shr 8) and 0xFF) - ((out shr 8) and 0xFF)
            b += (into and 0xFF) - (out and 0xFF)
        }
    }
}

/**
 * Creates the glass for one bar and keeps it attached to the window while [enabled]. Turn the flag
 * off and the listener is removed, so a bar with the effect disabled costs nothing per frame.
 */
@Composable
fun rememberLiquidGlass(
    enabled: Boolean = true,
    night: Boolean = true,
    tint: Color = LiquidGlassDefaults.tint,
    sheen: Color = LiquidGlassDefaults.sheen,
    rimTop: Color = LiquidGlassDefaults.rimTop,
    rimBottom: Color = LiquidGlassDefaults.rimBottom,
    glow: Color = LiquidGlassDefaults.glow,
): LiquidGlassState {
    val view = LocalView.current
    val density = LocalDensity.current.density
    val state = remember(tint, sheen, rimTop, rimBottom, glow, night) {
        LiquidGlassState(tint, sheen, rimTop, rimBottom, glow, night).also { it.density = density }
    }
    state.enabled = enabled
    DisposableEffect(state, view, enabled) {
        if (enabled) state.attach(view) else state.detach()
        onDispose { state.detach() }
    }
    val light by animateFloatAsState(
        targetValue = state.lightTarget,
        animationSpec = tween(420, easing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)),
        label = "glassLight",
    )
    state.light = light
    return state
}

object LiquidGlassDefaults {
    /** Warm near-black: the app is dark, so the tint darkens rather than milks the backdrop. */
    val tint = Color(0x8C0B0F0D)
    val sheen = Color(0x33FFFFFF)
    val rimTop = Color(0xE6FFFFFF)
    val rimBottom = Color(0x26FFFFFF)
    val glow = Color(0x4DFFFFFF)
}

/** Draws the glass behind whatever the bar paints, clipped to [shape]. */
@Composable
fun Modifier.liquidGlass(state: LiquidGlassState, shape: Shape, cornerRadius: Dp): Modifier {
    val radiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    return this
        .clip(shape)
        .onGloballyPositioned { state.updateBounds(it.boundsInWindow()) }
        .drawBehind { state.drawGlass(this, radiusPx) }
}

/** Moves the specular spot under the finger, the way the reference app does. */
fun Modifier.glassLightTracking(state: LiquidGlassState): Modifier = this
    .pointerInput(state) {
        detectTapGestures(onPress = { state.jumpLightTo(it.x / size.width) })
    }
    .pointerInput(state) {
        detectDragGestures(
            onDragStart = { state.jumpLightTo(it.x / size.width) },
            onDrag = { change, _ -> state.jumpLightTo(change.position.x / size.width) },
        )
    }

/** Where the spot rests for a bar of [count] slots with [selected] active. */
fun glassLightFraction(selected: Int, count: Int): Float =
    if (count <= 0) 0.5f else ((selected.coerceIn(0, count - 1) + 0.5f) / count).coerceIn(0f, 1f)
