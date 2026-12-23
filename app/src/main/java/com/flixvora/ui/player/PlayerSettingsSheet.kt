package com.flixvora.ui.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flixvora.data.AudioTrackMetadata
import com.flixvora.data.StreamSource
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.theme.LocalAccentTheme
import kotlin.math.abs

/** Everything the sheet shows. Flat on purpose, so a test can hand it a fake player. */
data class PlayerSheetState(
    val speed: Float = 1f,
    val sources: List<StreamSource> = emptyList(),
    val activeSourceId: String = "",
    val audioLanguages: List<AudioTrackMetadata> = emptyList(),
    val activeAudioLanguageId: String = "",
    val inStreamAudio: List<PlayerTrackOption> = emptyList(),
    val activeAudio: String = "",
    val textTracks: List<PlayerTrackOption> = emptyList(),
    val activeText: String = "",
    val subtitlesOn: Boolean = false,
    val subtitleSizeSp: Int = 16,
    val ambient: Boolean = true,
    val autoplayNext: Boolean = true,
    val mode: PlayerMode = PlayerMode.STAGE,
    val resizeLabel: String = "Fit",
    val season: Int = 0,
    val episode: Int = 0,
    val hasEpisodes: Boolean = false,
    val canDownload: Boolean = false,
    /** Every season the title has, so the picker can list all of them, not a window around now. */
    val seasons: List<PlayerSeasonOption> = emptyList(),
    val locked: Boolean = false,
    val hasNextEpisode: Boolean = false,
)

/** One episode as the picker shows it. */
data class PlayerEpisodeOption(
    val number: Int,
    val title: String = "",
    val runtime: String = "",
)

data class PlayerSeasonOption(
    val number: Int,
    val label: String = "",
    val episodes: List<PlayerEpisodeOption> = emptyList(),
)

/** A track the current manifest carries, as the pickers show it. */
data class PlayerTrackOption(
    val id: String,
    val label: String,
    val language: String? = null,
)

enum class PlayerSettingsPage { MAIN, QUALITY, SPEED, AUDIO, SUBTITLES, EPISODES }

/** What tapping a row on the index does. */
enum class PlayerSettingsAction { RESIZE, AMBIENT, AUTOPLAY, SUBTITLES, MODE, PIP, DOWNLOAD, LOCK, NEXT_EPISODE }

enum class PlayerSettingsRowKind { NAV, SWITCH }

data class PlayerSettingsRow(
    val title: String,
    val value: String,
    val kind: PlayerSettingsRowKind,
    /** Sub-page a NAV row opens; null when the row acts in place. */
    val page: PlayerSettingsPage? = null,
    /** In-place action, used when [page] is null. */
    val action: PlayerSettingsAction? = null,
    val checked: Boolean = false,
)

data class PlayerSettingsSection(val label: String, val rows: List<PlayerSettingsRow>)

val PLAYER_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/**
 * The index of the sheet, as data.
 *
 * Every option the player has lives here with the value that is in force, which is what lets the
 * layout stay dumb and the contract stay testable: a missing row is a missing control, not a
 * visual detail.
 */
fun playerSettingsSections(state: PlayerSheetState): List<PlayerSettingsSection> {
    val video = mutableListOf(
        PlayerSettingsRow(
            title = "Quality",
            value = state.sources.firstOrNull { it.id == state.activeSourceId }
                ?.let { "${it.quality} · ${it.provider}" }
                ?: "Auto",
            kind = PlayerSettingsRowKind.NAV,
            page = PlayerSettingsPage.QUALITY,
        ),
        PlayerSettingsRow(
            title = "Aspect",
            value = state.resizeLabel,
            kind = PlayerSettingsRowKind.NAV,
            action = PlayerSettingsAction.RESIZE,
        ),
        PlayerSettingsRow(
            title = "Ambient light",
            value = if (state.ambient) "Follows the picture" else "Off",
            kind = PlayerSettingsRowKind.SWITCH,
            action = PlayerSettingsAction.AMBIENT,
            checked = state.ambient,
        ),
    )

    val playback = mutableListOf(
        PlayerSettingsRow(
            title = "Speed",
            value = "${formatPlayerSpeed(state.speed)}x",
            kind = PlayerSettingsRowKind.NAV,
            page = PlayerSettingsPage.SPEED,
        ),
        PlayerSettingsRow(
            title = "Autoplay next",
            value = if (state.autoplayNext) "On" else "Off",
            kind = PlayerSettingsRowKind.SWITCH,
            action = PlayerSettingsAction.AUTOPLAY,
            checked = state.autoplayNext,
        ),
    )
    if (state.hasNextEpisode) {
        playback += PlayerSettingsRow(
            title = "Next episode",
            value = "Play the next one",
            kind = PlayerSettingsRowKind.NAV,
            action = PlayerSettingsAction.NEXT_EPISODE,
        )
    }
    if (state.hasEpisodes) {
        playback += PlayerSettingsRow(
            title = "Episodes",
            value = "S${state.season} · E${state.episode}",
            kind = PlayerSettingsRowKind.NAV,
            page = PlayerSettingsPage.EPISODES,
        )
    }

    val audio = listOf(
        PlayerSettingsRow(
            title = "Audio language",
            value = state.audioLanguages.firstOrNull { it.id == state.activeAudioLanguageId }?.language
                ?: state.inStreamAudio.firstOrNull { it.id == state.activeAudio }?.label
                ?: "Default",
            kind = PlayerSettingsRowKind.NAV,
            page = PlayerSettingsPage.AUDIO,
        ),
    )

    val captions = listOf(
        PlayerSettingsRow(
            title = "Subtitles",
            value = when {
                !state.subtitlesOn -> "Off"
                else -> state.textTracks.firstOrNull { it.id == state.activeText }?.label ?: "On"
            },
            kind = PlayerSettingsRowKind.SWITCH,
            action = PlayerSettingsAction.SUBTITLES,
            checked = state.subtitlesOn,
        ),
        PlayerSettingsRow(
            title = "Language & size",
            value = "${state.subtitleSizeSp} sp",
            kind = PlayerSettingsRowKind.NAV,
            page = PlayerSettingsPage.SUBTITLES,
        ),
    )

    val display = mutableListOf(
        PlayerSettingsRow(
            title = "Lock controls",
            value = if (state.locked) "On" else "Off",
            kind = PlayerSettingsRowKind.SWITCH,
            action = PlayerSettingsAction.LOCK,
            checked = state.locked,
        ),
        PlayerSettingsRow(
            title = "Player",
            value = PlayerModePolicy.label(state.mode),
            kind = PlayerSettingsRowKind.NAV,
            action = PlayerSettingsAction.MODE,
        ),
        PlayerSettingsRow(
            title = "Picture in picture",
            value = "Keep watching outside the app",
            kind = PlayerSettingsRowKind.NAV,
            action = PlayerSettingsAction.PIP,
        ),
    )
    if (state.canDownload) {
        display += PlayerSettingsRow(
            title = "Download this video",
            value = "Saved to Downloads",
            kind = PlayerSettingsRowKind.NAV,
            action = PlayerSettingsAction.DOWNLOAD,
        )
    }

    return listOf(
        PlayerSettingsSection("Video", video),
        PlayerSettingsSection("Playback", playback),
        PlayerSettingsSection("Audio", audio),
        PlayerSettingsSection("Captions", captions),
        PlayerSettingsSection("Display", display),
    )
}

private fun iconFor(row: PlayerSettingsRow): ImageVector = when {
    row.page == PlayerSettingsPage.QUALITY -> Icons.Filled.HighQuality
    row.page == PlayerSettingsPage.SPEED -> Icons.Filled.Speed
    row.page == PlayerSettingsPage.AUDIO -> Icons.Filled.VolumeUp
    row.page == PlayerSettingsPage.SUBTITLES -> Icons.Filled.Subtitles
    row.page == PlayerSettingsPage.EPISODES -> Icons.Filled.PlaylistPlay
    else -> when (row.action) {
        PlayerSettingsAction.RESIZE -> Icons.Filled.AspectRatio
        PlayerSettingsAction.AMBIENT -> Icons.Filled.WbTwilight
        PlayerSettingsAction.AUTOPLAY -> Icons.Filled.SkipNext
        PlayerSettingsAction.SUBTITLES -> Icons.Filled.Subtitles
        PlayerSettingsAction.MODE -> Icons.Filled.Fullscreen
        PlayerSettingsAction.PIP -> Icons.Filled.PictureInPicture
        PlayerSettingsAction.DOWNLOAD -> Icons.Filled.Download
        PlayerSettingsAction.LOCK -> Icons.Filled.Lock
        PlayerSettingsAction.NEXT_EPISODE -> Icons.Filled.SkipNext
        null -> Icons.Filled.AspectRatio
    }
}

/** One line of the episode picker. */
data class PlayerEpisodeRow(
    val season: Int,
    val episode: Int,
    val title: String,
    val subtitle: String?,
    val selected: Boolean,
    /** Header to print before this row, on the first episode of each season. */
    val seasonHeader: String? = null,
)

/**
 * Every episode of every season, in order.
 *
 * The picker used to show a five-episode window around whatever was playing, so a twelve-episode
 * season was mostly unreachable. This is the whole show, and it is the only place that decides it.
 */
fun playerEpisodeRows(state: PlayerSheetState): List<PlayerEpisodeRow> = buildList {
    state.seasons.forEach { season ->
        season.episodes.forEachIndexed { index, episode ->
            val playing = season.number == state.season && episode.number == state.episode
            add(
                PlayerEpisodeRow(
                    season = season.number,
                    episode = episode.number,
                    title = if (episode.title.isBlank()) {
                        "Episode ${episode.number}"
                    } else {
                        "E${episode.number} · ${episode.title}"
                    },
                    subtitle = when {
                        playing -> "Playing now"
                        episode.runtime.isNotBlank() -> episode.runtime
                        else -> null
                    },
                    selected = playing,
                    seasonHeader = if (index == 0) {
                        season.label.ifBlank { "Season ${season.number}" }
                    } else {
                        null
                    },
                )
            )
        }
    }
}

/**
 * The player's settings, laid out the way a media app reads: a short index of what can be changed,
 * every row carrying its current value, and one level down the actual choices.
 */
@Composable
fun PlayerSettingsSheet(
    state: PlayerSheetState,
    onDismiss: () -> Unit,
    onSpeedChange: (Float) -> Unit,
    onSelectSource: (StreamSource) -> Unit,
    onSelectAudioLanguage: (AudioTrackMetadata) -> Unit,
    onSelectAudioTrack: (PlayerTrackOption) -> Unit,
    onSelectTextTrack: (PlayerTrackOption) -> Unit,
    onSubtitlesToggle: (Boolean) -> Unit,
    onSubtitleSizeChange: (Int) -> Unit,
    onAmbientChange: (Boolean) -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onModeChange: (PlayerMode) -> Unit,
    onCycleResize: () -> Unit,
    onPlayEpisode: (Int, Int) -> Unit,
    onPip: () -> Unit,
    onDownload: (() -> Unit)? = null,
    onLock: (Boolean) -> Unit = {},
    onNextEpisode: () -> Unit = {},
) {
    var page by remember { mutableStateOf(PlayerSettingsPage.MAIN) }

    fun onRow(row: PlayerSettingsRow) {
        when (row.action) {
            PlayerSettingsAction.RESIZE -> onCycleResize()
            PlayerSettingsAction.AMBIENT -> onAmbientChange(!state.ambient)
            PlayerSettingsAction.AUTOPLAY -> onAutoplayChange(!state.autoplayNext)
            PlayerSettingsAction.SUBTITLES -> onSubtitlesToggle(!state.subtitlesOn)
            PlayerSettingsAction.MODE -> onModeChange(PlayerModePolicy.next(state.mode))
            PlayerSettingsAction.PIP -> onPip()
            PlayerSettingsAction.DOWNLOAD -> onDownload?.invoke()
            PlayerSettingsAction.LOCK -> onLock(!state.locked)
            PlayerSettingsAction.NEXT_EPISODE -> onNextEpisode()
            null -> row.page?.let { page = it }
        }
    }

    Column(
        Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = FlixDimen.screenPadding)
            .navigationBarsPadding()
            .padding(bottom = FlixDimen.s5),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (page == PlayerSettingsPage.MAIN) {
                Text(
                    "Player settings",
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.titleSm,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
            } else {
                Row(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(FlixDimen.pill))
                        .clickable { page = PlayerSettingsPage.MAIN }
                        .padding(vertical = FlixDimen.s2, horizontal = FlixDimen.s1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back to settings",
                        tint = FlixColor.textPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(FlixDimen.s2))
                    Text(
                        page.title(),
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Box(
                Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(FlixDimen.pill))
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = "Close settings",
                    tint = FlixColor.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
        Spacer(Modifier.height(FlixDimen.s3))

        when (page) {
            PlayerSettingsPage.MAIN -> playerSettingsSections(state).forEach { section ->
                SectionLabel(section.label)
                SettingsGroup {
                    section.rows.forEach { row ->
                        if (row.kind == PlayerSettingsRowKind.SWITCH) {
                            SwitchRow(
                                icon = iconFor(row),
                                title = row.title,
                                value = row.value,
                                checked = row.checked,
                                onCheckedChange = { checked ->
                                    when (row.action) {
                                        PlayerSettingsAction.AMBIENT -> onAmbientChange(checked)
                                        PlayerSettingsAction.AUTOPLAY -> onAutoplayChange(checked)
                                        PlayerSettingsAction.SUBTITLES -> onSubtitlesToggle(checked)
                                        PlayerSettingsAction.LOCK -> onLock(checked)
                                        else -> Unit
                                    }
                                },
                            )
                        } else {
                            NavRow(
                                icon = iconFor(row),
                                title = row.title,
                                value = row.value,
                                onClick = { onRow(row) },
                            )
                        }
                    }
                }
            }

            PlayerSettingsPage.QUALITY -> ChoicePage {
                if (state.sources.isEmpty()) {
                    EmptyNote("The quality list is unavailable for this stream.")
                } else {
                    state.sources.forEach { source ->
                        ChoiceRow(
                            title = "${source.quality} · ${source.provider}",
                            subtitle = "${source.protocol} · ${source.pingMs} ms · ${source.bitrateMbps} Mbps",
                            selected = source.id == state.activeSourceId,
                            onClick = { onSelectSource(source) },
                        )
                    }
                }
            }

            PlayerSettingsPage.SPEED -> ChoicePage {
                PLAYER_SPEEDS.forEach { option ->
                    ChoiceRow(
                        title = "${formatPlayerSpeed(option)}x",
                        subtitle = if (option == 1f) "Normal" else null,
                        selected = abs(option - state.speed) < 0.01f,
                        onClick = { onSpeedChange(option) },
                    )
                }
            }

            PlayerSettingsPage.AUDIO -> ChoicePage {
                val hasChoices = state.audioLanguages.size > 1 || state.inStreamAudio.size > 1
                if (!hasChoices) {
                    EmptyNote("This stream carries one audio track.")
                } else {
                    state.audioLanguages.forEach { track ->
                        ChoiceRow(
                            title = track.language,
                            subtitle = "${track.codec} · ${track.channels}",
                            selected = track.id == state.activeAudioLanguageId,
                            onClick = { onSelectAudioLanguage(track) },
                        )
                    }
                    if (state.inStreamAudio.isNotEmpty()) {
                        SectionLabel("In this stream")
                        state.inStreamAudio.forEach { option ->
                            ChoiceRow(
                                title = option.label,
                                selected = option.id == state.activeAudio,
                                onClick = { onSelectAudioTrack(option) },
                            )
                        }
                    }
                }
            }

            PlayerSettingsPage.SUBTITLES -> ChoicePage {
                SwitchRow(
                    icon = Icons.Filled.Subtitles,
                    title = "Subtitles",
                    value = if (state.subtitlesOn) "On" else "Off",
                    checked = state.subtitlesOn,
                    onCheckedChange = onSubtitlesToggle,
                )
                if (state.textTracks.isEmpty()) {
                    EmptyNote("This stream has no embedded subtitle tracks.")
                } else {
                    state.textTracks.forEach { option ->
                        ChoiceRow(
                            title = option.label,
                            selected = option.id == state.activeText,
                            onClick = { onSelectTextTrack(option) },
                        )
                    }
                }
                SectionLabel("Text size")
                ChoiceRow(
                    title = "${state.subtitleSizeSp} sp",
                    subtitle = "Applies to the whole app",
                    selected = true,
                    onClick = {
                        val next = if (state.subtitleSizeSp >= 24) 12 else state.subtitleSizeSp + 2
                        onSubtitleSizeChange(next)
                    },
                )
            }

            PlayerSettingsPage.EPISODES -> ChoicePage {
                val episodes = playerEpisodeRows(state)
                if (episodes.isEmpty()) {
                    EmptyNote("This title has no episodes.")
                } else {
                    episodes.forEach { row ->
                        row.seasonHeader?.let { header ->
                            SectionLabel(if (row.season == state.season) "$header · playing" else header)
                        }
                        ChoiceRow(
                            title = row.title,
                            subtitle = row.subtitle,
                            selected = row.selected,
                            onClick = { onPlayEpisode(row.season, row.episode) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text.uppercase(),
        color = FlixColor.textTertiary,
        fontSize = FlixType.micro,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = FlixDimen.s2, top = FlixDimen.s4, bottom = FlixDimen.s2),
    )
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FlixDimen.radiusMd))
            .background(FlixColor.raised),
    ) {
        content()
    }
}

@Composable
private fun NavRow(
    icon: ImageVector,
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(title, color = FlixColor.textPrimary, fontSize = FlixType.bodyMd)
            Text(
                value,
                color = FlixColor.textTertiary,
                fontSize = FlixType.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            "\u203a",
            color = FlixColor.textTertiary,
            fontSize = FlixType.titleSm,
            modifier = Modifier.padding(start = FlixDimen.s2),
        )
    }
}

@Composable
private fun SwitchRow(
    icon: ImageVector,
    title: String,
    value: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val accent = LocalAccentTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RowIcon(icon)
        Column(Modifier.weight(1f)) {
            Text(title, color = FlixColor.textPrimary, fontSize = FlixType.bodyMd)
            Text(value, color = FlixColor.textTertiary, fontSize = FlixType.caption)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = accent.onPrimary,
                checkedTrackColor = accent.primary,
                uncheckedThumbColor = FlixColor.textTertiary,
                uncheckedTrackColor = FlixColor.card,
            ),
        )
    }
}

@Composable
private fun RowIcon(icon: ImageVector) {
    Icon(
        icon,
        contentDescription = null,
        tint = FlixColor.textSecondary,
        modifier = Modifier
            .padding(end = FlixDimen.s3)
            .size(20.dp),
    )
}

@Composable
private fun ChoicePage(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(FlixDimen.s1)) {
        content()
    }
}

@Composable
private fun ChoiceRow(
    title: String,
    subtitle: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(FlixDimen.radiusSm))
            .clickable(onClick = onClick)
            .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (selected) accent.primary else FlixColor.textPrimary,
                fontSize = FlixType.bodyMd,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            )
            if (subtitle != null) {
                Text(subtitle, color = FlixColor.textTertiary, fontSize = FlixType.micro)
            }
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                tint = accent.primary,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun EmptyNote(text: String) {
    Text(
        text,
        color = FlixColor.textSecondary,
        fontSize = FlixType.bodySm,
        modifier = Modifier.padding(vertical = FlixDimen.s3, horizontal = FlixDimen.s2),
    )
}

private fun PlayerSettingsPage.title(): String = when (this) {
    PlayerSettingsPage.MAIN -> "Player settings"
    PlayerSettingsPage.QUALITY -> "Quality"
    PlayerSettingsPage.SPEED -> "Playback speed"
    PlayerSettingsPage.AUDIO -> "Audio language"
    PlayerSettingsPage.SUBTITLES -> "Subtitles"
    PlayerSettingsPage.EPISODES -> "Episodes"
}

internal fun formatPlayerSpeed(value: Float): String =
    if (value == value.toInt().toFloat()) "${value.toInt()}.0" else value.toString()
