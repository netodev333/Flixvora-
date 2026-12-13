package com.flixvora.ui.design

import android.graphics.Bitmap
import android.view.View
import android.view.ViewTreeObserver
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.flixvora.ui.theme.LocalAccentTheme
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Liquid glass, ported from the bisnor app's `GlassView`.
 *
 * Android has no backdrop-blur API, so the window is drawn into a bitmap an eighth of its size on
 * every pre-draw, box-blurred three times and saturation-boosted; each glass element then draws its
 * own crop of that bitmap with a tint, a sheen, a rim and a specular spot. One capture serves every
 * element on screen, so a header with three glass buttons still costs a single window draw per frame.
 */
@Stable
class GlassFrame internal constructor() {

    internal var image: ImageBitmap? = null
        private set
    internal var capturing = false
        private set

    /** Bumped when the sampled frame changed; every element reads it, so all redraw together. */
    var version by mutableIntStateOf(0)
        private set

    // The window is sampled into a scratch bitmap and only copied into [display] once blurred, so
    // elements can keep drawing the previous frame while a capture is in flight.
    private var display: Bitmap? = null
    private var scratchBitmap: Bitmap? = null
    private var pixels = IntArray(0)
    private var scratch = IntArray(0)
    private var windowWidth = 0
    private var windowHeight = 0
    private var root: View? = null
    private var users = 0
    private var lastChecksum = Int.MIN_VALUE
    private var captureCostNanos = 0L
    private var lastCaptureAt = 0L

    private val preDraw = ViewTreeObserver.OnPreDrawListener {
        capture()
        true
    }

    internal fun retain(window: View) {
        if (users++ > 0) return
        root = window
        window.viewTreeObserver.addOnPreDrawListener(preDraw)
    }

    internal fun release() {
        if (users == 0) return
        if (--users > 0) return
        root?.viewTreeObserver?.removeOnPreDrawListener(preDraw)
        root = null
    }

    private fun capture() {
        val window = root ?: return
        if (!window.isShown) return
        // Self-throttling: the sample may never eat more than half a frame. On a weak phone the
        // blur then simply updates every other frame instead of dropping the whole UI.
        val started = System.nanoTime()
        if (started - lastCaptureAt < captureCostNanos * 2) return
        lastCaptureAt = started
        val width = window.width
        val height = window.height
        if (width <= 0 || height <= 0) return

        val bw = max(1, width / DOWNSCALE)
        val bh = max(1, height / DOWNSCALE)
        if (display?.width != bw || display?.height != bh) {
            display?.recycle()
            scratchBitmap?.recycle()
            val fresh = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            display = fresh
            scratchBitmap = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            image = fresh.asImageBitmap()
            pixels = IntArray(bw * bh)
            scratch = IntArray(bw * bh)
            windowWidth = width
            windowHeight = height
            lastChecksum = Int.MIN_VALUE
        }
        val sampled = scratchBitmap ?: return
        val shown = display ?: return

        val canvas = android.graphics.Canvas(sampled)
        sampled.eraseColor(BACKGROUND)
        canvas.scale(bw / width.toFloat(), bh / height.toFloat())
        capturing = true
        try {
            window.draw(canvas)
        } catch (_: Throwable) {
            // Hardware-only content (a playing SurfaceView) cannot be sampled; keep the last frame.
        } finally {
            capturing = false
        }

        sampled.getPixels(pixels, 0, bw, 0, 0, bw, bh)
        repeat(BLUR_PASSES) { boxBlur(pixels, scratch, bw, bh, BLUR_RADIUS) }

        // Only a changed backdrop is worth a redraw. Bumping the counter unconditionally would
        // re-invalidate every glass element on an idle screen, and the UI would never settle.
        val sum = checksum(pixels)
        if (sum == lastChecksum) return
        lastChecksum = sum
        shown.setPixels(pixels, 0, bw, 0, 0, bw, bh)
        version++
        captureCostNanos = System.nanoTime() - started
    }

    /** Preview/test hook: pretends a capture just landed, so the glass can be rendered off-device. */
    internal fun seedBackdrop(source: Bitmap, windowWidth: Int, windowHeight: Int) {
        display?.recycle()
        scratchBitmap?.recycle()
        display = source.copy(Bitmap.Config.ARGB_8888, true)
        scratchBitmap = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        image = display?.asImageBitmap()
        pixels = IntArray(source.width * source.height)
        scratch = IntArray(source.width * source.height)
        display?.getPixels(pixels, 0, source.width, 0, 0, source.width, source.height)
        this.windowWidth = windowWidth
        this.windowHeight = windowHeight
        lastChecksum = Int.MIN_VALUE
        version++
    }

    /** The part of the blurred frame that sits under [rect], in bitmap pixels. */
    internal fun cropOf(rect: Rect): Pair<IntOffset, IntSize> {
        val source = image ?: return IntOffset.Zero to IntSize(1, 1)
        val sx = source.width / windowWidth.toFloat().coerceAtLeast(1f)
        val sy = source.height / windowHeight.toFloat().coerceAtLeast(1f)
        val left = (rect.left * sx).toInt().coerceIn(0, source.width - 1)
        val top = (rect.top * sy).toInt().coerceIn(0, source.height - 1)
        val w = (rect.width * sx).roundToInt().coerceIn(1, source.width - left)
        val h = (rect.height * sy).roundToInt().coerceIn(1, source.height - top)
        return IntOffset(left, top) to IntSize(w, h)
    }

    /** Mean luminance of the blurred crop, sampled sparsely; drives the adaptive tint. */
    internal fun luminance(crop: Pair<IntOffset, IntSize>): Float {
        val source = image ?: return 0f
        val (offset, size) = crop
        var sum = 0L
        var count = 0
        var y = offset.y
        while (y < offset.y + size.height) {
            var x = offset.x
            while (x < offset.x + size.width) {
                val c = pixels[y * source.width + x]
                sum += (((c shr 16) and 0xFF) * 299 + ((c shr 8) and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
                count++
                x += 2
            }
            y += 2
        }
        return if (count == 0) 0f else sum / (count * 255f)
    }

    private fun checksum(px: IntArray): Int {
        var hash = 1
        var i = 0
        while (i < px.size) {
            hash = hash * 31 + px[i]
            i += 8
        }
        return hash
    }

    internal companion object {
        /** Window pixels per sample. 7 keeps the bars smooth without costing a full-frame blur. */
        const val DOWNSCALE = 7
        const val BLUR_RADIUS = 4
        const val BLUR_PASSES = 3

        /** Painted under the window sample, so unpainted areas read as the app background. */
        const val BACKGROUND = 0xFF07090A.toInt()
    }
}

/** One glass element: its tint, its light position and the frame it samples. */
@Stable
class LiquidGlassState internal constructor(
    private val frame: GlassFrame,
    private val tint: Color,
    private val sheen: Color,
    private val rimTop: Color,
    private val rimBottom: Color,
    private val glow: Color,
    private val night: Boolean,
    internal val glowStart: Color = LiquidGlassDefaults.glowStart,
    internal val glowEnd: Color = LiquidGlassDefaults.glowEnd,
) {
    internal var enabled: Boolean = true
    internal var density: Float = 1f

    /** Where the specular spot sits, 0..1 across the element. */
    var lightTarget by mutableFloatStateOf(0.5f)
        private set

    internal var light by mutableFloatStateOf(0.5f)

    private var bounds: Rect? = null
    private var tintAlpha = tint.alpha
    private var rimGlow: Color = Color.White.copy(alpha = 0.45f)
    private var retained = false

    private val vibrancy = ColorFilter.colorMatrix(
        ColorMatrix().apply {
            setToSaturation(SATURATION)
            // Contrast, not brightness: a blurred backdrop goes flat and milky without it.
            this *= ColorMatrix(
                floatArrayOf(
                    CONTRAST, 0f, 0f, 0f, -8f,
                    0f, CONTRAST, 0f, 0f, -8f,
                    0f, 0f, CONTRAST, 0f, -8f,
                    0f, 0f, 0f, 1f, 0f,
                )
            )
        }
    )

    internal fun seedBackdrop(source: Bitmap, windowWidth: Int, windowHeight: Int) =
        frame.seedBackdrop(source, windowWidth, windowHeight)

    internal fun updateBounds(rect: Rect) {
        bounds = rect
    }

    internal fun retain(window: View) {
        if (retained) return
        retained = true
        frame.retain(window)
    }

    internal fun release() {
        if (!retained) return
        retained = false
        frame.release()
    }

    /** Jumps the spot under a finger that is already there. */
    fun jumpLightTo(fraction: Float) {
        lightTarget = fraction.coerceIn(0f, 1f)
        light = lightTarget
    }

    /** Glides the spot across, like light catching a lens. */
    fun glideLightTo(fraction: Float) {
        lightTarget = fraction.coerceIn(0f, 1f)
    }

    internal fun drawGlass(
        scope: DrawScope,
        cornerRadiusPx: Float,
        drawBackdrop: Boolean = true,
    ) {
        if (drawBackdrop) {
            @Suppress("UNUSED_EXPRESSION") frame.version
            // While the window is being sampled the bars must paint nothing, or the sample would
            // contain the previous frame's glass and every capture would feed the next one.
            if (frame.capturing) return
        }

        val width = scope.size.width
        val height = scope.size.height
        val rect = bounds
        val image = frame.image

        // A switched-off bar is a solid panel: the shared frame may still be live for another
        // element, and blurring here would ignore the user's preference.
        if (drawBackdrop) {
            if (!enabled || rect == null || image == null) {
                scope.drawRect(tint.copy(alpha = max(tintAlpha, SOLID_ALPHA)))
            } else {
                val crop = frame.cropOf(rect)
                adaptTint(frame.luminance(crop))
                scope.drawImage(
                    image = image,
                    srcOffset = crop.first,
                    srcSize = crop.second,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(width.roundToInt(), height.roundToInt()),
                    // Cubic sampling: the sample is a seventh of the window, and bilinear leaves the
                    // blur visibly blocky on a wide bar. Bars are small, so the cost stays tiny.
                    filterQuality = FilterQuality.High,
                    colorFilter = vibrancy,
                )
                scope.drawRect(tint.copy(alpha = tintAlpha))
            }
        } else if (!enabled) {
            scope.drawRect(tint.copy(alpha = max(tintAlpha, SOLID_ALPHA)))
        }

        // Subtle diagonal liquid-glass gradient wash so the frosted surface carries rich colour depth
        // while keeping the real blurred content clearly visible underneath.
        if (enabled) {
            scope.drawRect(
                Brush.linearGradient(
                    colors = listOf(
                        glowStart.copy(alpha = 0.13f),
                        Color.Transparent,
                        glowEnd.copy(alpha = 0.13f),
                    ),
                    start = Offset.Zero,
                    end = Offset(width, height),
                )
            )
        }

        // Crisp overhead liquid-lens specular highlight along the top bevel.
        scope.drawRect(
            Brush.verticalGradient(
                listOf(sheen, sheen.copy(alpha = sheen.alpha * 0.25f), Color.Transparent),
                startY = 0f,
                endY = height * 0.36f,
            )
        )
        // Subtle lower-edge thickness without darkening out the blurred real content.
        scope.drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = INNER_SHADE)),
                startY = height * 0.68f,
                endY = height,
            )
        )
        // Bottom caustic light bounce (light refracting out the lower rim of the glass).
        scope.drawRect(
            Brush.verticalGradient(
                listOf(Color.Transparent, glowEnd.copy(alpha = 0.14f)),
                startY = height * 0.80f,
                endY = height,
            )
        )
        // Diagonal glass sheen streak sliding with the specular spot.
        scope.drawRect(
            Brush.linearGradient(
                colors = listOf(Color.Transparent, Color.White.copy(alpha = STREAK), Color.Transparent),
                start = Offset(light * width - width * 0.30f, 0f),
                end = Offset(light * width + width * 0.30f, height),
            )
        )
        val gScale = glowScale(height)
        // Colored gradient glow tracking the active tab / finger (no milky white wash).
        scope.drawRect(
            Brush.radialGradient(
                colors = listOf(
                    glowStart.copy(alpha = 0.32f * gScale),
                    glowEnd.copy(alpha = 0.14f * gScale),
                    Color.Transparent,
                ),
                center = Offset(light * width, 0f),
                radius = max(height * 1.45f, 1f),
            )
        )
        // Counter-edge ambient gradient glow along the lower rim for depth.
        scope.drawRect(
            Brush.radialGradient(
                colors = listOf(
                    glowEnd.copy(alpha = 0.26f * gScale),
                    Color.Transparent,
                ),
                center = Offset((1f - light * 0.5f) * width, height),
                radius = max(height * 1.35f, 1f),
            )
        )

        val stroke = max(1f, 1.35f * density)
        val inset = stroke / 2f
        val corner = CornerRadius(max(0f, cornerRadiusPx - inset))
        // Iridescent specular rim: bright glass bevel blending into the liquid gradient glow.
        scope.drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    rimTop,
                    glowStart.copy(alpha = 0.72f),
                    glowEnd.copy(alpha = 0.65f),
                    rimBottom,
                ),
                start = Offset.Zero,
                end = Offset(width, height),
            ),
            topLeft = Offset(inset, inset),
            size = Size(width - stroke, height - stroke),
            cornerRadius = corner,
            style = Stroke(stroke),
        )
        // The rim catches the light: brighter right where the spot is.
        scope.drawRoundRect(
            brush = Brush.radialGradient(
                colors = listOf(rimGlow, glowStart.copy(alpha = 0.55f), Color.Transparent),
                center = Offset(light * width, 0f),
                radius = max(width * 0.42f, 1f),
            ),
            topLeft = Offset(inset, inset),
            size = Size(width - stroke, height - stroke),
            cornerRadius = corner,
            style = Stroke(stroke * 1.4f),
        )
    }

    /** Small controls get a smaller highlight; a 42dp circle should not read as a headlight. */
    private fun glowScale(heightPx: Float): Float =
        (heightPx / (GLOW_REFERENCE_DP * density)).coerceIn(0.45f, 1f)

    /**
     * Glass gets denser over bright content and lighter over dark content, so whatever sits on it
     * keeps its contrast.
     */
    private fun adaptTint(luminance: Float) {
        // Night glass is smoked: the brighter the content behind it, the denser the pane has to be,
        // or light labels lose their contrast. Over dark content it opens up and shows the blur.
        tintAlpha = if (night) {
            (tint.alpha * (0.9f + luminance * 1.15f)).coerceIn(0.34f, 0.86f)
        } else {
            (tint.alpha * (1.15f - luminance * 0.75f)).coerceIn(0.10f, 0.86f)
        }
        // A bright poster under the bar would blow the rim out; a dark one needs it brighter.
        rimGlow = Color.White.copy(alpha = (0.55f - luminance * 0.35f).coerceIn(0.18f, 0.55f))
    }

    private companion object {
        const val SATURATION = 1.85f
        const val CONTRAST = 1.06f
        const val INNER_SHADE = 0.08f
        const val STREAK = 0.05f
        const val SOLID_ALPHA = 0.55f
        const val GLOW_REFERENCE_DP = 56f
    }
}

/**
 * Creates one glass element and keeps the shared frame capture alive while [enabled]. Turning the
 * flag off releases the listener, so a disabled bar costs nothing per frame.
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
    glowStart: Color = LocalAccentTheme.current.primary.copy(alpha = 0.45f),
    glowEnd: Color = FlixColor.gradStart.copy(alpha = 0.45f),
    useHazeBackdrop: Boolean = false,
): LiquidGlassState {
    val view = LocalView.current
    val density = LocalDensity.current.density
    val frame = remember(view) { GlassFrames.of(view.rootView) }
    val state = remember(frame, tint, sheen, rimTop, rimBottom, glow, glowStart, glowEnd, night) {
        LiquidGlassState(frame, tint, sheen, rimTop, rimBottom, glow, night, glowStart, glowEnd).also {
            it.density = density
        }
    }
    state.enabled = enabled
    val retainFrame = enabled && !useHazeBackdrop
    DisposableEffect(state, retainFrame) {
        if (retainFrame) state.retain(view.rootView) else state.release()
        onDispose { state.release() }
    }
    val light by animateFloatAsState(
        targetValue = state.lightTarget,
        animationSpec = tween(420, easing = CubicBezierEasing(0.2f, 0.9f, 0.25f, 1f)),
        label = "glassLight",
    )
    state.light = light
    return state
}

private object GlassFrames {
    private val frames = java.util.WeakHashMap<View, GlassFrame>()

    fun of(window: View): GlassFrame = frames.getOrPut(window) { GlassFrame() }
}

/**
 * Whether floating chrome (screen bars, the nav bar, the mini player, the snackbar) wears real
 * backdrop glass. Settings -> Appearance drives it; everything else just reads it.
 */
val LocalLiquidGlassEnabled = staticCompositionLocalOf { true }

object LiquidGlassDefaults {
    /** The reference app's night palette, which is what a dark app wants: smoked glass, not milk. */
    val tint = Color(0x73141416)
    val sheen = Color(0x26FFFFFF)
    val rimTop = Color(0x99FFFFFF)
    val rimBottom = Color(0x1EFFFFFF)
    val glow = Color(0x40FFFFFF)
    val glowStart = Color(0x661CB7FF)
    val glowEnd = Color(0x662FF58B)
}

/**
 * Draws the glass behind whatever the element paints, clipped to [shape], with a soft outer
 * gradient glow aura when enabled.
 */
@Composable
fun Modifier.liquidGlass(
    state: LiquidGlassState,
    shape: Shape,
    cornerRadius: Dp,
    drawBackdrop: Boolean = true,
): Modifier {
    val radiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    val glowInnerPx = with(LocalDensity.current) { 2.dp.toPx() }
    val glowMidPx = with(LocalDensity.current) { 5.dp.toPx() }
    val glowOuterPx = with(LocalDensity.current) { 9.dp.toPx() }
    return this
        .drawBehind {
            if (state.enabled) {
                val midColor = Color(0xFF8B5CF6)
                val layers = listOf(
                    glowOuterPx to 0.10f,
                    glowMidPx to 0.20f,
                    glowInnerPx to 0.34f,
                )
                layers.forEach { (spread, alpha) ->
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                state.glowStart.copy(alpha = alpha),
                                midColor.copy(alpha = alpha * 0.9f),
                                state.glowEnd.copy(alpha = alpha),
                            ),
                        ),
                        topLeft = Offset(-spread, -spread),
                        size = Size(size.width + spread * 2f, size.height + spread * 2f),
                        cornerRadius = CornerRadius(radiusPx + spread),
                        style = Stroke(width = spread * 1.6f),
                    )
                }
            }
        }
        .clip(shape)
        .onGloballyPositioned { state.updateBounds(it.boundsInWindow()) }
        .drawBehind { state.drawGlass(this, radiusPx, drawBackdrop = drawBackdrop) }
}

/**
 * Moves the specular spot under the finger, the way the reference app does. The Initial pass runs
 * parent-first and consumes nothing, so taps still reach the tabs inside the bar.
 */
fun Modifier.glassLightTracking(state: LiquidGlassState): Modifier = pointerInput(state) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull() ?: continue
            val moved = event.type == PointerEventType.Press ||
                (event.type == PointerEventType.Move && change.pressed)
            if (moved && size.width > 0) state.jumpLightTo(change.position.x / size.width)
        }
    }
}

/** Where the spot rests for an element of [count] slots with [selected] active. */
fun glassLightFraction(selected: Int, count: Int): Float =
    if (count <= 0) 0.5f else ((selected.coerceIn(0, count - 1) + 0.5f) / count).coerceIn(0f, 1f)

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
