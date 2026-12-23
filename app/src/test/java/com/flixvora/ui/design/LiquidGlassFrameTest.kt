package com.flixvora.ui.design

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The sampling half of the glass: which part of the blurred window an element reads. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class LiquidGlassFrameTest {

    private val windowWidth = 800
    private val windowHeight = 1600

    /** White top half, black bottom half, at the frame's sampling scale. */
    private fun frame(): GlassFrame {
        val frame = GlassFrame()
        val bitmap = Bitmap.createBitmap(windowWidth / GlassFrame.DOWNSCALE, windowHeight / GlassFrame.DOWNSCALE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint()
        paint.color = android.graphics.Color.WHITE
        canvas.drawRect(0f, 0f, bitmap.width.toFloat(), bitmap.height / 2f, paint)
        paint.color = android.graphics.Color.BLACK
        canvas.drawRect(0f, bitmap.height / 2f, bitmap.width.toFloat(), bitmap.height.toFloat(), paint)
        frame.seedBackdrop(bitmap, windowWidth, windowHeight)
        return frame
    }

    @Test
    fun `a bar reads the slice of the window it covers`() {
        val frame = frame()

        val top = frame.cropOf(Rect(0f, 0f, 800f, 200f))
        assertEquals(IntOffset(0, 0), top.first)
        assertEquals(windowWidth / GlassFrame.DOWNSCALE, top.second.width)
        assertEquals(200f / GlassFrame.DOWNSCALE, top.second.height.toFloat(), 1f)

        val bottom = frame.cropOf(Rect(0f, 1400f, 800f, 1600f))
        assertEquals(0, bottom.first.x)
        assertEquals(1400f / GlassFrame.DOWNSCALE, bottom.first.y.toFloat(), 1f)
        assertEquals(windowWidth / GlassFrame.DOWNSCALE, bottom.second.width)
        assertEquals(200f / GlassFrame.DOWNSCALE, bottom.second.height.toFloat(), 1f)
    }

    @Test
    fun `luminance follows the content under the bar`() {
        val frame = frame()

        assertTrue(frame.luminance(frame.cropOf(Rect(0f, 0f, 800f, 200f))) > 0.9f)
        assertTrue(frame.luminance(frame.cropOf(Rect(0f, 1400f, 800f, 1600f))) < 0.1f)
    }

    @Test
    fun `a crop never runs off the frame`() {
        val frame = frame()

        val crop = frame.cropOf(Rect(700f, 1500f, 800f, 400f))

        assertTrue(crop.first.x + crop.second.width <= windowWidth / GlassFrame.DOWNSCALE)
        assertTrue(crop.first.y + crop.second.height <= windowHeight / GlassFrame.DOWNSCALE)
        assertTrue(crop.second.width >= 1 && crop.second.height >= 1)
    }
}
