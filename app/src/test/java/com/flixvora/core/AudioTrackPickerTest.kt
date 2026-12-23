package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * A language the stream already carries must be re-selected in place; only a language that lives
 * in another stream may trigger a reload. Getting this wrong reloads the player on every pick,
 * which is what left the viewer on a frozen frame.
 */
class AudioTrackPickerTest {

    @Test
    fun `matches a catalogue label against the ISO code in the manifest`() {
        assertEquals(0, AudioTrackPicker.indexOf("Hindi", listOf("hi", "en")))
        assertEquals(1, AudioTrackPicker.indexOf("Tamil (Dub)", listOf("hi", "ta")))
    }

    @Test
    fun `matches a code against a display label`() {
        assertEquals(1, AudioTrackPicker.indexOf("te", listOf("Hindi", "Telugu")))
    }

    @Test
    fun `ignores null and blank candidates`() {
        assertEquals(1, AudioTrackPicker.indexOf("English", listOf(null, "en", "")))
    }

    @Test
    fun `returns null when the stream lacks the language`() {
        assertNull(AudioTrackPicker.indexOf("Kannada", listOf("hi", "en")))
    }

    @Test
    fun `returns null for an empty request`() {
        assertNull(AudioTrackPicker.indexOf("", listOf("hi")))
        assertNull(AudioTrackPicker.indexOf("Hindi", emptyList()))
    }
}
