package com.flixvora.core

/**
 * When the full-screen update prompt may take over the app.
 *
 * Kept out of the composable so the rules can be tested without a screen: an update nobody has
 * waved away appears at once, "Later" silences that one version only, and a forced update waits
 * for the player to close instead of cutting a film in half.
 */
object UpdatePromptPolicy {

    fun shouldShow(
        isUpdateAvailable: Boolean,
        latestVersion: String?,
        forceUpdate: Boolean,
        skippedVersion: String?,
        playerOpen: Boolean,
        latestVersionCode: Int = 0,
        skippedVersionCode: Int = 0,
    ): Boolean {
        if (!isUpdateAvailable || latestVersion.isNullOrBlank()) return false
        val skipped = !forceUpdate && latestVersion == skippedVersion &&
            (latestVersionCode <= 0 || skippedVersionCode <= 0 || latestVersionCode <= skippedVersionCode)
        if (skipped) return false
        if (playerOpen && !forceUpdate) return false
        return true
    }
}
