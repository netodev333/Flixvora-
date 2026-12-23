package com.flixvora.ui.design

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** What a glass element actually paints: the blurred backdrop when on, a solid panel when off. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class LiquidGlassRenderTest {

    private val width = 160
    private val height = 60

    private fun frameOf(colour: Int): GlassFrame {
        val frame = GlassFrame()
        val bitmap = Bitmap.createBitmap(
            width / GlassFrame.DOWNSCALE,
            height / GlassFrame.DOWNSCALE,
            Bitmap.Config.ARGB_8888,
        )
        AndroidCanvas(bitmap).drawRect(
            0f,
            0f,
            bitmap.width.toFloat(),
            bitmap.height.toFloat(),
            Paint().apply { color = colour },
        )
        frame.seedBackdrop(bitmap, width, height)
        return frame
    }

    private fun stateOf(colour: Int, enabled: Boolean): LiquidGlassState {
        val state = LiquidGlassState(
            frame = frameOf(colour),
            tint = LiquidGlassDefaults.tint,
            sheen = LiquidGlassDefaults.sheen,
            rimTop = LiquidGlassDefaults.rimTop,
            rimBottom = LiquidGlassDefaults.rimBottom,
            glow = LiquidGlassDefaults.glow,
            night = true,
        )
        state.enabled = enabled
        state.updateBounds(Rect(0f, 0f, width.toFloat(), height.toFloat()))
        return state
    }

    /** The element's middle, away from the rim, so only the fill is measured. */
    private fun centre(state: LiquidGlassState): IntArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        CanvasDrawScope().draw(
            Density(1f),
            LayoutDirection.Ltr,
            Canvas(bitmap.asImageBitmap()),
            Size(width.toFloat(), height.toFloat()),
        ) {
            state.drawGlass(this, 20f)
        }
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        val sums = IntArray(3)
        var count = 0
        for (y in height / 3 until height * 2 / 3) {
            for (x in width / 5 until width * 4 / 5) {
                val p = pixels[y * width + x]
                sums[0] += (p shr 16) and 0xFF
                sums[1] += (p shr 8) and 0xFF
                sums[2] += p and 0xFF
                count++
            }
        }
        return IntArray(3) { sums[it] / count }
    }

    @Test
    fun `glass shows the blurred backdrop underneath`() {
        val onRed = centre(stateOf(android.graphics.Color.RED, enabled = true))
        val onBlue = centre(stateOf(android.graphics.Color.BLUE, enabled = true))

        assertTrue("red should come through", onRed[0] > onBlue[0] + 40)
        assertTrue("blue should come through", onBlue[2] > onRed[2] + 40)
    }

    @Test
    fun `a switched-off bar paints solid, never the backdrop`() {
        val onRed = centre(stateOf(android.graphics.Color.RED, enabled = false))
        val onBlue = centre(stateOf(android.graphics.Color.BLUE, enabled = false))

        assertEquals("red frame", onBlue[0], onRed[0])
        assertEquals("blue frame", onBlue[2], onRed[2])
    }
}
