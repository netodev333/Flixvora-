package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioLanguageLabelTest {

    @Test
    fun `numbered dubs get a readable label`() {
        assertEquals("Dub 1", AudioLanguageLabel.label("dub-1"))
        assertEquals("Dub 2", AudioLanguageLabel.label("DUB_2"))
        assertEquals("Dub 3", AudioLanguageLabel.label("dub 03"))
    }

    @Test
    fun `lowercase language names are title cased`() {
        assertEquals("Hindi", AudioLanguageLabel.label("hindi"))
        assertEquals("Tamil", AudioLanguageLabel.label("TAMIL"))
        assertEquals("Hindi (Dub)", AudioLanguageLabel.label("hindi (dub)"))
    }

    @Test
    fun `separators become spaces`() {
        assertEquals("Hindi Dub", AudioLanguageLabel.label("hindi_dub"))
        assertEquals("Tamil Dub", AudioLanguageLabel.label("tamil-dub"))
        assertEquals("Hindi Dub", AudioLanguageLabel.label("  hindi   dub "))
    }

    @Test
    fun `blank falls back to a generic dub label`() {
        assertEquals("Dub", AudioLanguageLabel.label(""))
        assertEquals("Dub", AudioLanguageLabel.label("   "))
    }

    @Test
    fun `code comes from the language table`() {
        assertEquals("HI", AudioLanguageLabel.code("Hindi"))
        assertEquals("TA", AudioLanguageLabel.code("Tamil (Dub)"))
        assertEquals("JA", AudioLanguageLabel.code("Japanese (Original)"))
    }

    @Test
    fun `a bare dub index has no language code`() {
        assertEquals("DUB", AudioLanguageLabel.code("Dub 1"))
        assertEquals("DUB", AudioLanguageLabel.code("dub-2"))
    }

    @Test
    fun `two numbered dubs never compare as the same language`() {
        assertFalse(LanguageCodes.same("Dub 1", "Dub 2"))
        assertFalse(LanguageCodes.same("dub-1", "Dub 3"))
        assertTrue(LanguageCodes.same("Dub 1", "dub-1"))
    }

    @Test
    fun `a named dub still matches its language`() {
        assertTrue(LanguageCodes.same("Hindi Dub", "Hindi"))
        assertTrue(LanguageCodes.same("Hindi (Dub)", "hi"))
        assertFalse(LanguageCodes.same("Hindi Dub", "Tamil Dub"))
    }
}
