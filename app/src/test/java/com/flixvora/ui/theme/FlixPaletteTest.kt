package com.flixvora.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlixPaletteTest {

    @Test
    fun `monochrome themes are pure black with an inverted selection`() {
        FlixvoraAccentTheme.entries.filter { it.mono }.forEach { theme ->
            val palette = theme.palette()
            assertEquals("${theme.id} canvas", Color(0xFF000000), palette.bg)
            assertEquals("${theme.id} selection", Color.White, palette.selectedFill)
            assertTrue("${theme.id} oled", palette.oled)
        }
    }

    @Test
    fun `forcing OLED keeps the monochrome black canvas`() {
        val theme = FlixvoraAccentTheme.MONO_SILVER

        assertEquals(Color(0xFF000000), theme.palette().bg)
        assertTrue(theme.palette().oled)
        assertEquals(Color(0xFF000000), theme.palette(forceOled = true).bg)
        assertTrue(theme.palette(forceOled = true).oled)
    }

    @Test
    fun `surfaces lift in order so cards read on black`() {
        val palette = FlixvoraAccentTheme.MONO_VOID.palette()

        assertTrue(palette.card.red > palette.bg.red)
        assertTrue(palette.raised.red > palette.card.red)
        assertTrue(palette.border.red > palette.raised.red)
    }

    @Test
    fun `every theme inverts its selection against a dark canvas`() {
        FlixvoraAccentTheme.entries.forEach { theme ->
            val palette = theme.palette()
            assertEquals(theme.id, Color.White, palette.selectedFill)
            assertTrue(theme.id, palette.onSelected.red < 0.1f)
        }
    }
}
