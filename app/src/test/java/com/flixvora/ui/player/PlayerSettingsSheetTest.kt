package com.flixvora.ui.player

import com.flixvora.data.AudioTrackMetadata
import com.flixvora.data.StreamSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The sheet's index is the only place a viewer can reach the picture, so the contract under test is
 * coverage: every option the player has must appear, with the value that is actually in force.
 */
class PlayerSettingsSheetTest {

    private val sources = listOf(
        StreamSource(
            id = "s1",
            name = "Primary",
            provider = "Flixvora",
            protocol = "DASH",
            quality = "1080p",
            pingMs = 40,
            bitrateMbps = 6.5f,
            isPrimary = true,
        ),
        StreamSource(
            id = "s2",
            name = "Backup",
            provider = "Mirror",
            protocol = "HLS",
            quality = "720p",
            pingMs = 90,
            bitrateMbps = 3f,
        ),
    )

    private val state = PlayerSheetState(
        speed = 1.25f,
        sources = sources,
        activeSourceId = "s1",
        audioLanguages = listOf(
            AudioTrackMetadata(
                id = "a1",
                language = "Hindi",
                code = "hi",
                codec = "AAC",
                channels = "2.0",
                bitrate = "128 kbps",
                isDefault = true,
            ),
        ),
        activeAudioLanguageId = "a1",
        textTracks = listOf(PlayerTrackOption("t1", "English")),
        activeText = "t1",
        subtitlesOn = true,
        subtitleSizeSp = 18,
        ambient = true,
        autoplayNext = true,
        mode = PlayerMode.STAGE,
        resizeLabel = "Fit",
        season = 1,
        episode = 3,
        hasEpisodes = true,
        canDownload = true,
    )

    private fun rows() = playerSettingsSections(state).flatMap { it.rows }

    private fun row(title: String) = rows().firstOrNull { it.title == title }

    @Test
    fun `every option the player has is on the index`() {
        val titles = rows().map { it.title }
        listOf(
            "Quality", "Aspect", "Ambient light",
            "Speed", "Autoplay next", "Episodes",
            "Audio language",
            "Subtitles", "Language & size",
            "Player", "Picture in picture", "Download this video",
        ).forEach { expected ->
            assertTrue("missing row: $expected", titles.contains(expected))
        }
    }

    @Test
    fun `each row shows the value in force`() {
        assertEquals("1080p · Flixvora", row("Quality")?.value)
        assertEquals("Fit", row("Aspect")?.value)
        assertEquals("Follows the picture", row("Ambient light")?.value)
        assertEquals("1.25x", row("Speed")?.value)
        assertEquals("On", row("Autoplay next")?.value)
        assertEquals("S1 · E3", row("Episodes")?.value)
        assertEquals("Hindi", row("Audio language")?.value)
        assertEquals("English", row("Subtitles")?.value)
        assertEquals("18 sp", row("Language & size")?.value)
        assertEquals("Stage", row("Player")?.value)
    }

    @Test
    fun `switches carry their state and everything else navigates`() {
        assertTrue(row("Ambient light")!!.checked)
        assertEquals(PlayerSettingsRowKind.SWITCH, row("Ambient light")?.kind)
        assertEquals(PlayerSettingsAction.AMBIENT, row("Ambient light")?.action)

        assertEquals(PlayerSettingsRowKind.SWITCH, row("Subtitles")?.kind)
        assertEquals(PlayerSettingsAction.SUBTITLES, row("Subtitles")?.action)

        assertEquals(PlayerSettingsPage.QUALITY, row("Quality")?.page)
        assertEquals(PlayerSettingsPage.SPEED, row("Speed")?.page)
        assertEquals(PlayerSettingsPage.AUDIO, row("Audio language")?.page)
        assertEquals(PlayerSettingsPage.SUBTITLES, row("Language & size")?.page)
        assertEquals(PlayerSettingsPage.EPISODES, row("Episodes")?.page)
    }

    @Test
    fun `ambient and subtitles report the state they are in`() {
        val off = state.copy(ambient = false, subtitlesOn = false)
        val offRows = playerSettingsSections(off).flatMap { it.rows }
        assertEquals("Off", offRows.first { it.title == "Ambient light" }.value)
        assertFalse(offRows.first { it.title == "Ambient light" }.checked)
        assertEquals("Off", offRows.first { it.title == "Subtitles" }.value)
    }

    @Test
    fun `rows that cannot apply are hidden`() {
        val lean = state.copy(hasEpisodes = false, canDownload = false)
        val titles = playerSettingsSections(lean).flatMap { it.rows }.map { it.title }
        assertFalse(titles.contains("Episodes"))
        assertFalse(titles.contains("Download this video"))
        assertNotNull(playerSettingsSections(lean).firstOrNull { it.label == "Display" })
    }

    @Test
    fun `fullscreen is named on the player row`() {
        val full = state.copy(mode = PlayerMode.FULLSCREEN)
        assertEquals("Fullscreen", playerSettingsSections(full).flatMap { it.rows }.first { it.title == "Player" }.value)
    }
}
