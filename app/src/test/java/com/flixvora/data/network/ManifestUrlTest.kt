package com.flixvora.data.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ManifestUrlTest {

    @Test
    fun absoluteUrlsAreKept() {
        assertEquals(
            "https://example.com/a.apk",
            ManifestUrl.resolve("https://cdn.example.com/flixvora/version.json", "https://example.com/a.apk")
        )
    }

    @Test
    fun rootRelativePathFollowsManifestHost() {
        assertEquals(
            "https://new-host.example.com/flixvora/Flixvora.apk",
            ManifestUrl.resolve(
                "https://new-host.example.com/flixvora/version.json",
                "/flixvora/Flixvora.apk"
            )
        )
    }

    @Test
    fun siblingPathResolvesAgainstManifestDirectory() {
        assertEquals(
            "https://host.example.com/flixvora/Flixvora.apk",
            ManifestUrl.resolve("https://host.example.com/flixvora/version.json", "Flixvora.apk")
        )
    }

    @Test
    fun blankCandidateIsNull() {
        assertNull(ManifestUrl.resolve("https://host.example.com/version.json", ""))
        assertNull(ManifestUrl.resolve("https://host.example.com/version.json", null))
    }
}
