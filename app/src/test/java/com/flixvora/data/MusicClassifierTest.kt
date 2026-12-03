package com.flixvora.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicClassifierTest {

    @Test
    fun musicGenresAreDetected() {
        assertTrue(MusicClassifier.isMusicGenre(listOf("Music")))
        assertTrue(MusicClassifier.isMusicGenre(listOf("Soundtrack", "Drama")))
        assertTrue(MusicClassifier.isMusicGenre(listOf("live concert")))
    }

    @Test
    fun otherGenresAreNotMusic() {
        assertFalse(MusicClassifier.isMusicGenre(listOf("Action", "Thriller")))
        assertFalse(MusicClassifier.isMusicGenre(emptyList()))
    }

    @Test
    fun musicTabRailsAreDetected() {
        assertTrue(MusicClassifier.isMusicRail("tab_4"))
        assertTrue(MusicClassifier.isMusicRail("tab_4_2"))
        assertFalse(MusicClassifier.isMusicRail("tab_5"))
        assertFalse(MusicClassifier.isMusicRail("tab_40"))
    }
}
