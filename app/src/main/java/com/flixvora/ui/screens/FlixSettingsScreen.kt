package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.filled.Check
import com.flixvora.data.Countries
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp
import com.flixvora.BuildConfig
import com.flixvora.R
import com.flixvora.data.ProfileType
import com.flixvora.ui.design.AccentPill
import com.flixvora.ui.components.FlixUpdateCard
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.GhostPill
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.glassAccent
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixScreenBar
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.design.InfoChip
import com.flixvora.ui.design.SectionHeader
import com.flixvora.ui.design.TileCard
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.palette
import com.flixvora.ui.theme.LocalAccentTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.flixvora.core.ByteSize
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.tap
import com.flixvora.core.sfx.HapticStrength
import com.flixvora.core.sfx.Sfx
import com.flixvora.core.sfx.toggle
import com.flixvora.core.sfx.SfxGroup
import androidx.annotation.StringRes
import com.flixvora.core.TextPlural

private val QUALITY_OPTIONS = listOf("Auto", "480p", "720p", "1080p")
private val DOWNLOAD_QUALITY_OPTIONS = listOf("Low", "Medium", "Highest")
private val SUBTITLE_LANGUAGES = listOf("English", "Hindi", "Arabic", "Spanish", "French", "Portuguese")

/** Display name to BCP-47 tag; an empty tag follows the device language. */
// Only locales that actually ship a values-* folder belong here: the picker used
// to offer Arabic, Spanish, French and Portuguese, which silently rendered
// English because no translations existed.
private val SUPPORTED_LANGUAGES = listOf(
    SYSTEM_DEFAULT_LANGUAGE to "",
    "English" to "en",
    "हिन्दी (Hindi)" to "hi",
)

/** Sentinel label for "follow the device"; shown through [settings_language_label]. */
private const val SYSTEM_DEFAULT_LANGUAGE = "System default"

/** Stored preference values are English; only what the row shows is translated. */
@Composable
private fun choiceLabel(value: String): String = when (value) {
    SYSTEM_DEFAULT_LANGUAGE -> stringResource(R.string.settings_system_default)
    "Auto" -> stringResource(R.string.settings_quality_auto)
    "Low" -> stringResource(R.string.settings_quality_low)
    "Medium" -> stringResource(R.string.settings_quality_medium)
    "Highest" -> stringResource(R.string.settings_quality_highest)
    else -> value
}

/** The boxes on the settings home. Each one opens its own page; nothing is listed inline. */
private enum class SettingsSectionId(
    @StringRes val labelRes: Int,
    @StringRes val summaryRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
) {
    PLAYBACK(R.string.settings_playback_title, R.string.settings_playback_summary, Icons.Filled.PlayArrow),
    SOUND(R.string.settings_sound_title, R.string.settings_sound_summary, Icons.Filled.GraphicEq),
    DOWNLOADS(R.string.settings_downloads_title, R.string.settings_downloads_summary, Icons.Filled.Download),
    STORAGE(R.string.settings_storage_title, R.string.settings_storage_summary, Icons.Filled.Storage),
    PROFILES(R.string.settings_profiles_title, R.string.settings_profiles_summary, Icons.Filled.Lock),
    APPEARANCE(R.string.settings_appearance_title, R.string.settings_appearance_summary, Icons.Filled.Palette),
    LANGUAGE(R.string.settings_language_title, R.string.settings_language_summary, Icons.Filled.Language),
    PRIVACY(R.string.settings_privacy_title, R.string.settings_privacy_summary, Icons.Filled.PrivacyTip),
    ABOUT(R.string.settings_about_title, R.string.settings_about_summary, Icons.Filled.Info),
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FlixSettingsScreen(
    uiState: FlixvoraUiState,
    onBack: () -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onPlayerGradientChange: (Boolean) -> Unit = {},
    onBarGradientChange: (Boolean) -> Unit = {},
    onDataSaverChange: (Boolean) -> Unit,
    onSubtitleSizeChange: (Int) -> Unit,
    onSubtitleLanguageChange: (String) -> Unit,
    onStreamQualityChange: (String) -> Unit,
    onDownloadQualityChange: (String) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onAutoDeleteChange: (Boolean) -> Unit,
    onBackgroundAudioChange: () -> Unit,
    onAccentTheme: (FlixvoraAccentTheme) -> Unit,
    onOledBlackChange: (Boolean) -> Unit = {},
    onProfileSwitch: (ProfileType) -> Unit,
    onSetPin: (String?, String) -> Unit,
    onRemovePin: (String) -> Unit,
    onClearCache: () -> Unit,
    onRefreshCache: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit = {},
    onNotificationsChange: (Boolean) -> Unit = {},
    onLanguageChange: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onClearDownloads: () -> Unit = {},
    onClearSearchHistory: () -> Unit = {},
    onCountryChange: (String) -> Unit = {},
    onSoundEnabledChange: (Boolean) -> Unit = {},
    onSfxVolumeChange: (Float) -> Unit = {},
    onRespectSilentChange: (Boolean) -> Unit = {},
    onHapticsEnabledChange: (Boolean) -> Unit = {},
    onHapticStrengthChange: (HapticStrength) -> Unit = {},
    onSfxGroupChange: (SfxGroup, Boolean) -> Unit = { _, _ -> },
    onPreviewSfx: (Sfx) -> Unit = {},
) {
    val accent = LocalAccentTheme.current
    val context = LocalContext.current
    var pinDialog by remember { mutableStateOf(PinDialogMode.HIDDEN) }
    var countrySheet by remember { mutableStateOf(false) }
    // Tapping a box opens that box: the page holds one section, and back returns to the grid.
    var openSection by rememberSaveable { mutableStateOf<SettingsSectionId?>(null) }

    LaunchedEffect(Unit) { onRefreshCache() }

    val listState = rememberLazyListState()

    // The screen's own back handler wins over the app one while a section is open.
    BackHandler(enabled = openSection != null) { openSection = null }

    Box(Modifier.fillMaxSize().background(FlixColor.bg)) {
        if (openSection != null) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(240.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(accent.primary.copy(alpha = 0.14f), Color.Transparent)
                        )
                    )
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // The last row of boxes sat under the floating nav bar; the scaffold publishes its
            // height, and a docked bar reports 0.dp so nothing moves there.
            contentPadding = PaddingValues(bottom = FlixDimen.overlayBottom(LocalBottomBarSpace.current)),
        ) {
            item("bar") {
                val section = openSection
                FlixScreenBar(
                    title = section?.let { stringResource(it.labelRes) } ?: stringResource(R.string.settings_title),
                    subtitle = section?.let { stringResource(it.summaryRes) }
                        ?: stringResource(R.string.settings_bar_subtitle),
                    onBack = { if (section != null) openSection = null else onBack() },
                )
            }

            // Only the grid on the home page: once a box is open, its page holds nothing else.
            if (openSection == null) {
            item("header") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .background(Brush.linearGradient(listOf(accent.primary, accent.bright))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = uiState.activeProfile.label.take(1),
                            color = accent.onPrimary,
                            fontSize = FlixType.titleMd,
                            fontWeight = FontWeight.ExtraBold,
                        )
                    }
                    Spacer(Modifier.width(FlixDimen.s3))
                    Column(Modifier.weight(1f)) {
                        Text(
                            uiState.activeProfile.label,
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.titleSm,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            InfoChip(uiState.activeProfile.label.uppercase())
                            InfoChip(stringResource(R.string.settings_version, BuildConfig.VERSION_NAME))
                        }
                    }
                    AccentPill(
                        text = stringResource(R.string.settings_manage),
                        icon = null,
                        onClick = { openSection = SettingsSectionId.PROFILES },
                    )
                }
            }

            item("tiles") {
                Column(Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2)) {
                    SectionHeader(title = stringResource(R.string.settings_title), icon = Icons.Filled.Tune)
                    Spacer(Modifier.height(FlixDimen.s2))
                    SettingsSectionId.entries.chunked(2).forEach { row ->
                        // Equal heights per row: a two-line summary must not leave its neighbour short.
                        Row(
                            Modifier.height(IntrinsicSize.Min),
                            horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                        ) {
                            row.forEach { section ->
                                SettingsBox(
                                    section = section,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight(),
                                    onClick = { openSection = section },
                                )
                            }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(FlixDimen.s2))
                    }
                }
            }
            }


            when (openSection) {
                SettingsSectionId.PLAYBACK -> {
                    item("playback") {
                        SettingsSection {
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_autoplay_next),
                                subtitle = stringResource(R.string.settings_autoplay_hint),
                                checked = uiState.autoplayNext,
                                onCheckedChange = onAutoplayChange,
                            )
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_background_audio),
                                subtitle = stringResource(R.string.settings_background_audio_hint),
                                checked = uiState.backgroundAudioEnabled,
                                onCheckedChange = { onBackgroundAudioChange() },
                            )
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_data_saver),
                                subtitle = stringResource(R.string.settings_data_saver_hint),
                                checked = uiState.dataSaver,
                                onCheckedChange = onDataSaverChange,
                            )
                            SettingsChoiceRow(
                                title = stringResource(R.string.settings_stream_quality),
                                value = uiState.defaultStreamQuality,
                                options = QUALITY_OPTIONS,
                                onSelect = onStreamQualityChange,
                                label = { choiceLabel(it) },
                            )
                            SettingsChoiceRow(
                                title = stringResource(R.string.settings_subtitle_language),
                                value = uiState.subtitleLanguage,
                                options = SUBTITLE_LANGUAGES,
                                onSelect = onSubtitleLanguageChange,
                            )
                            Column(Modifier.fillMaxWidth().padding(vertical = FlixDimen.s2)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(stringResource(R.string.subtitle_size),
                                        color = FlixColor.textPrimary,
                                        fontSize = FlixType.bodyMd,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text("${uiState.subtitleSizeSp} sp", color = accent.primary, fontSize = FlixType.caption, fontWeight = FontWeight.Bold)
                                }
                                Slider(
                                    value = uiState.subtitleSizeSp.toFloat(),
                                    onValueChange = { onSubtitleSizeChange(it.roundToInt()) },
                                    valueRange = 12f..28f,
                                    steps = 15,
                                    colors = SliderDefaults.colors(
                                        thumbColor = accent.primary,
                                        activeTrackColor = accent.primary,
                                        inactiveTrackColor = FlixColor.border,
                                    ),
                                )
                            }
                        }
                    }
                }

                SettingsSectionId.SOUND -> {
                    item("sound") {
                        SettingsSection {
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_sound_effects),
                                subtitle = stringResource(R.string.settings_sound_hint),
                                checked = uiState.sfx.soundEnabled,
                                onCheckedChange = onSoundEnabledChange,
                            )
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_haptics),
                                subtitle = stringResource(R.string.settings_haptic_hint),
                                checked = uiState.sfx.hapticsEnabled,
                                onCheckedChange = onHapticsEnabledChange,
                            )
                            // Three steps, each buzzing when picked: a strength you cannot feel before leaving
                            // Settings is a number, not a setting. Hidden while haptics are off, because
                            // there is nothing to feel and the buzz would not fire.
                            if (uiState.sfx.hapticsEnabled) {
                                Row(
                                    Modifier.fillMaxWidth().padding(vertical = FlixDimen.s1),
                                    horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                                ) {
                                    HapticStrength.entries.forEach { strength ->
                                        GhostPill(
                                            text = strength.label,
                                            modifier = Modifier.weight(1f),
                                            selected = uiState.sfx.hapticStrength == strength,
                                            onClick = { onHapticStrengthChange(strength) },
                                        )
                                    }
                                }
                            }
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_respect_silent),
                                subtitle = stringResource(R.string.settings_respect_silent_hint),
                                checked = uiState.sfx.respectSilent,
                                onCheckedChange = onRespectSilentChange,
                            )
                            Column(Modifier.fillMaxWidth().padding(vertical = FlixDimen.s2)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        stringResource(R.string.settings_volume),
                                        color = FlixColor.textPrimary,
                                        fontSize = FlixType.bodyMd,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Text(
                                        "${(uiState.sfx.volume * 100).roundToInt()}%",
                                        color = accent.primary,
                                        fontSize = FlixType.caption,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Slider(
                                    value = uiState.sfx.volume,
                                    onValueChange = onSfxVolumeChange,
                                    // Released, not dragged: previewing on every pixel would machine-gun the clip.
                                    onValueChangeFinished = { onPreviewSfx(Sfx.TAP) },
                                    valueRange = 0f..1f,
                                    steps = 19,
                                    colors = SliderDefaults.colors(
                                        thumbColor = accent.primary,
                                        activeTrackColor = accent.primary,
                                        inactiveTrackColor = FlixColor.border,
                                    ),
                                )
                            }
                            Text(
                                stringResource(R.string.settings_section_what_plays),
                                color = FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = FlixDimen.s2, bottom = FlixDimen.s1),
                            )
                            SfxGroup.entries.forEach { group ->
                                SettingsSwitchRow(
                                    title = group.label,
                                    subtitle = group.description,
                                    checked = uiState.sfx.isGroupEnabled(group),
                                    onCheckedChange = { enabled -> onSfxGroupChange(group, enabled) },
                                )
                            }
                            Row(
                                Modifier.fillMaxWidth().padding(top = FlixDimen.s2),
                                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                            ) {
                                AccentPill(text = stringResource(R.string.settings_preview_tap), icon = null, onClick = { onPreviewSfx(Sfx.TAP) })
                                AccentPill(text = stringResource(R.string.settings_preview_save), icon = null, onClick = { onPreviewSfx(Sfx.WISHLIST_ADD) })
                                AccentPill(text = stringResource(R.string.settings_preview_done), icon = null, onClick = { onPreviewSfx(Sfx.DOWNLOAD_DONE) })
                            }
                        }
                    }
                }

                SettingsSectionId.DOWNLOADS -> {
                    item("downloads") {
                        SettingsSection {
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_wifi_only),
                                subtitle = stringResource(R.string.settings_wifi_only_hint),
                                checked = uiState.storageConfig.wifiOnly,
                                onCheckedChange = onWifiOnlyChange,
                            )
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_delete_after_watching),
                                subtitle = stringResource(R.string.settings_delete_after_hint),
                                checked = uiState.storageConfig.autoDeleteWatched,
                                onCheckedChange = onAutoDeleteChange,
                            )
                            SettingsChoiceRow(
                                title = stringResource(R.string.settings_download_quality),
                                value = uiState.defaultDownloadQuality,
                                options = DOWNLOAD_QUALITY_OPTIONS,
                                onSelect = onDownloadQualityChange,
                                label = { choiceLabel(it) },
                            )
                        }
                    }
                }

                SettingsSectionId.STORAGE -> {
                    item("storage") {
                        SettingsSection {
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = FlixDimen.s2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.cache), color = FlixColor.textPrimary, fontSize = FlixType.bodyMd)
                                    Text(
                                        ByteSize.fromMb(uiState.cacheSizeMb) + " used · " +
                                            ByteSize.fromMb(uiState.safeDownloads.sumOf { it.sizeMb }) + " downloads",
                                        color = FlixColor.textTertiary,
                                        fontSize = FlixType.caption,
                                    )
                                }
                                TextButton(onClick = onClearCache) {
                                    Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = FlixColor.error, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(FlixDimen.s1))
                                    Text(stringResource(R.string.clear), color = FlixColor.error, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                SettingsSectionId.PROFILES -> {
                    item("profile") {
                        SettingsSection {
                            ProfileType.entries.forEach { type ->
                                val active = uiState.activeProfile == type
                                val locked = type == ProfileType.ADULT && uiState.hasParentalPin && !active
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 56.dp)
                                        .clickable(enabled = !active) { onProfileSwitch(type) }
                                        .padding(vertical = FlixDimen.s1),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            type.label,
                                            color = if (active) accent.primary else FlixColor.textPrimary,
                                            fontSize = FlixType.bodyMd,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                                        )
                                        Text(
                                            when {
                                                active && type == ProfileType.ADULT -> stringResource(R.string.settings_profile_adult_active)
                                                active -> stringResource(R.string.settings_profile_safe_active)
                                                type == ProfileType.ADULT && locked -> stringResource(R.string.settings_adult_mode_hint)
                                                type == ProfileType.ADULT -> stringResource(R.string.settings_adult_mode)
                                                else -> stringResource(R.string.settings_safe_mode_hint)
                                            },
                                            color = FlixColor.textTertiary,
                                            fontSize = FlixType.caption,
                                        )
                                    }
                                    Icon(
                                        imageVector = if (locked) Icons.Filled.Lock else Icons.Filled.LockOpen,
                                        contentDescription = null,
                                        tint = if (locked) FlixColor.warning else FlixColor.textTertiary,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            // The PIN belongs to Adult mode: Safe mode has nothing to unlock, so there is
                            // no way to create a password while it is active.
                            if (uiState.activeProfile == ProfileType.ADULT) {
                                Spacer(Modifier.height(FlixDimen.s2))
                                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                                    Button(
                                        onClick = { pinDialog = PinDialogMode.SET },
                                        shape = RoundedCornerShape(FlixDimen.radiusSm),
                                        colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = accent.onPrimary),
                                    ) {
                                        Text(
                                            if (uiState.hasParentalPin) stringResource(R.string.settings_change_pin)
                                            else stringResource(R.string.settings_set_pin),
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    if (uiState.hasParentalPin) {
                                        TextButton(onClick = { pinDialog = PinDialogMode.REMOVE }) {
                                            Text(stringResource(R.string.remove_pin), color = FlixColor.error, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                                Text(
                                    stringResource(R.string.settings_pin_hint),
                                    color = FlixColor.textTertiary,
                                    fontSize = FlixType.caption,
                                    modifier = Modifier.padding(top = FlixDimen.s1),
                                )
                            } else {
                                Spacer(Modifier.height(FlixDimen.s1))
                                Text(
                                    stringResource(R.string.settings_profiles_hint),
                                    color = FlixColor.textTertiary,
                                    fontSize = FlixType.caption,
                                )
                            }
                        }
                    }
                }

                SettingsSectionId.APPEARANCE -> {
                    item("appearance") {
                        SettingsSection {
                            ThemePicker(
                                selectedTheme = uiState.accentTheme,
                                oled = uiState.oledBlack,
                                onSelect = onAccentTheme,
                            )
                            Spacer(Modifier.height(FlixDimen.s2))
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_oled),
                                subtitle = stringResource(R.string.settings_oled_hint),
                                checked = uiState.oledBlack,
                                onCheckedChange = onOledBlackChange,
                            )
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_ambient_light),
                                subtitle = stringResource(R.string.settings_ambient_hint),
                                checked = uiState.playerGradient,
                                onCheckedChange = onPlayerGradientChange,
                            )
                            SettingsSwitchRow(
                                title = stringResource(R.string.settings_liquid_glass),
                                subtitle = stringResource(R.string.settings_liquid_glass_hint),
                                checked = uiState.barGradient,
                                onCheckedChange = onBarGradientChange,
                            )
                        }
                    }
                }

                SettingsSectionId.LANGUAGE -> {
                    item("language") {
                        SettingsSection {
                            SettingsSwitchRow(
                                title = stringResource(R.string.notifications),
                                subtitle = stringResource(R.string.notifications_permission_hint),
                                checked = uiState.notificationsEnabled,
                                onCheckedChange = onNotificationsChange,
                            )
                            SettingsChoiceRow(
                                title = stringResource(R.string.settings_app_language),
                                // The picker lists only locales with a values-* folder, and says so:
                                // offering Arabic or Portuguese used to render plain English.
                                subtitle = stringResource(R.string.settings_language_hint),
                                value = SUPPORTED_LANGUAGES.firstOrNull { it.second == uiState.appLanguage }?.first
                                    ?: SYSTEM_DEFAULT_LANGUAGE,
                                options = SUPPORTED_LANGUAGES.map { it.first },
                                onSelect = { label ->
                                    val tag = SUPPORTED_LANGUAGES.firstOrNull { it.first == label }?.second.orEmpty()
                                    onLanguageChange(tag)
                                },
                                label = { choiceLabel(it) },
                            )
                        }
                    }
                }

                SettingsSectionId.PRIVACY -> {
                    item("privacy") {
                        SettingsSection {
                            SettingsActionRow(
                                title = stringResource(R.string.watch_history),
                                subtitle = stringResource(R.string.settings_history_hint),
                                value = TextPlural.count(uiState.historyRows.size, "entry", "entries"),
                                actionLabel = stringResource(R.string.clear),
                                onAction = onClearHistory,
                            )
                            SettingsActionRow(
                                title = stringResource(R.string.settings_downloads_title),
                                subtitle = stringResource(R.string.settings_storage_detail),
                                value = TextPlural.count(uiState.safeDownloads.size, "task"),
                                actionLabel = stringResource(R.string.clear),
                                onAction = onClearDownloads,
                            )
                            SettingsActionRow(
                                title = stringResource(R.string.settings_search_history),
                                subtitle = stringResource(R.string.settings_search_history_hint),
                                value = "",
                                actionLabel = stringResource(R.string.clear),
                                onAction = onClearSearchHistory,
                            )
                            SettingsActionRow(
                                title = stringResource(R.string.settings_country_dial),
                                subtitle = stringResource(R.string.settings_country_hint),
                                value = Countries.byIso(uiState.countryIso).let { "${it.name} (+${it.dial})" },
                                actionLabel = stringResource(R.string.settings_change),
                                onAction = { countrySheet = true },
                            )
                            Text(stringResource(R.string.flixvora_stores_these_lists_only_on_this_device_),
                                color = FlixColor.textTertiary,
                                fontSize = FlixType.caption,
                                modifier = Modifier.padding(top = FlixDimen.s2),
                            )
                        }
                    }
                }

                SettingsSectionId.ABOUT -> {
                    item("about") {
                        SettingsSection {
                            FlixUpdateCard(
                                update = uiState.update,
                                onCheck = onCheckUpdates,
                                onDownload = onDownloadUpdate,
                            )
                            Text(
                                stringResource(
                                    R.string.settings_build,
                                    BuildConfig.VERSION_CODE.toString(),
                                    BuildConfig.VERSION_NAME,
                                ),
                                color = FlixColor.textTertiary,
                                fontSize = FlixType.caption,
                                modifier = Modifier.padding(top = FlixDimen.s1),
                            )
                            TextButton(
                                onClick = {
                                    runCatching {
                                        context.startActivity(
                                            android.content.Intent(
                                                android.content.Intent.ACTION_VIEW,
                                                android.net.Uri.parse("https://github.com/netodev333/Flixvora-"),
                                            ),
                                        )
                                    }
                                },
                            ) {
                                Text(stringResource(R.string.source_and_releases), color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
                            }
                        }
                    }
                    }
                    null -> Unit
                }
        }
    }

        when (pinDialog) {
            PinDialogMode.HIDDEN -> Unit
            PinDialogMode.SET -> PinEntryDialog(
                title = if (uiState.hasParentalPin) "Change PIN" else stringResource(R.string.settings_set_parental_pin),
                requiresCurrent = uiState.hasParentalPin,
                confirmLabel = stringResource(R.string.settings_save),
                onDismiss = { pinDialog = PinDialogMode.HIDDEN },
                onConfirm = { current, next ->
                    onSetPin(current, next)
                    pinDialog = PinDialogMode.HIDDEN
                },
            )
            PinDialogMode.REMOVE -> PinEntryDialog(
                title = stringResource(R.string.settings_remove_pin),
                requiresCurrent = true,
                confirmLabel = "Remove",
                onDismiss = { pinDialog = PinDialogMode.HIDDEN },
                onConfirm = { current, _ ->
                    onRemovePin(current ?: "")
                    pinDialog = PinDialogMode.HIDDEN
                },
            )
        }

        if (countrySheet) {
            ModalBottomSheet(
                onDismissRequest = { countrySheet = false },
                sheetState = rememberModalBottomSheetState(),
                containerColor = FlixColor.card,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding)
                        .padding(bottom = FlixDimen.s8),
                ) {
                    Text(stringResource(R.string.country_and_dial_code),
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(FlixDimen.s2))
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        items(Countries.all, key = { it.iso }) { option ->
                            val selected = option.iso == uiState.countryIso
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(FlixDimen.radiusSm))
                                    .clickable {
                                        onCountryChange(option.iso)
                                        countrySheet = false
                                    }
                                    .padding(vertical = FlixDimen.s3, horizontal = FlixDimen.s2),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    option.name,
                                    color = FlixColor.textPrimary,
                                    fontSize = FlixType.bodyMd,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "+${option.dial} \u00b7 ${option.iso}",
                                    color = FlixColor.textTertiary,
                                    fontSize = FlixType.caption,
                                )
                                if (selected) {
                                    Icon(
                                        Icons.Filled.Check,
                                        contentDescription = stringResource(R.string.settings_selected),
                                        tint = accent.primary,
                                        modifier = Modifier.padding(start = FlixDimen.s2).size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private enum class PinDialogMode { HIDDEN, SET, REMOVE }

    /**
     * One section's controls, as a single card. The page bar already names the section, so the card
     * does not repeat the title.
     */
    @Composable
    private fun SettingsSection(content: @Composable () -> Unit) {
        Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .glassControl(shape = RoundedCornerShape(FlixDimen.radiusLg))
                    .padding(FlixDimen.s3),
            ) { content() }
        }
    }

    /** One box on the settings home: icon, name, what is inside, and a chevron saying it opens. */
    @Composable
    private fun SettingsBox(
        section: SettingsSectionId,
        onClick: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
        val accent = LocalAccentTheme.current
        val feedback = LocalFeedback.current
        Column(
            modifier
                .clip(RoundedCornerShape(FlixDimen.radiusLg))
                .glassControl(shape = RoundedCornerShape(FlixDimen.radiusLg))
                .clickable {
                    feedback.tap()
                    onClick()
                }
                .padding(FlixDimen.s3),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(36.dp)
                        .glassAccent(accent.primary, shape = CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(section.icon, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Filled.ChevronRight,
                    contentDescription = null,
                    tint = FlixColor.textTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.height(FlixDimen.s2))
            Text(
                stringResource(section.labelRes),
                color = FlixColor.textPrimary,
                fontSize = FlixType.bodyMd,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
            Text(
                stringResource(section.summaryRes),
                color = FlixColor.textTertiary,
                fontSize = FlixType.caption,
                maxLines = 2,
                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }

    @Composable
    private fun SettingsSwitchRow(
        title: String,
        subtitle: String,
        checked: Boolean,
        onCheckedChange: (Boolean) -> Unit,
    ) {
        val accent = LocalAccentTheme.current
        val feedback = LocalFeedback.current
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                // The switch is a 30dp target; the row is the thing people actually tap, and tapping
                // the label used to do nothing at all.
                .toggleable(
                    value = checked,
                    role = Role.Switch,
                    onValueChange = { next ->
                        feedback.toggle()
                        onCheckedChange(next)
                    },
                )
                .padding(vertical = FlixDimen.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = FlixColor.textPrimary, fontSize = FlixType.bodyMd)
                Text(subtitle, color = FlixColor.textTertiary, fontSize = FlixType.caption)
            }
            Switch(
                checked = checked,
                // The row owns the gesture; a second handler would toggle twice.
                onCheckedChange = null,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = accent.onPrimary,
                    checkedTrackColor = accent.primary,
                    uncheckedThumbColor = FlixColor.textTertiary,
                    uncheckedTrackColor = FlixColor.raised,
                ),
            )
        }
    }


    @Composable
    private fun SettingsActionRow(
        title: String,
        subtitle: String,
        value: String,
        actionLabel: String,
        onAction: () -> Unit,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = FlixDimen.s1),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, color = FlixColor.textPrimary, fontSize = FlixType.bodyMd)
                Text(
                    if (value.isBlank()) subtitle else "$subtitle \u00b7 $value",
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.caption,
                )
            }
            TextButton(onClick = onAction) {
                Text(actionLabel, color = FlixColor.textSecondary, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
            }
        }
    }

    @Composable
    private fun SettingsChoiceRow(
        title: String,
        value: String,
        options: List<String>,
        onSelect: (String) -> Unit,
        subtitle: String? = null,
        label: @Composable (String) -> String = { it },
    ) {
        val accent = LocalAccentTheme.current
        Column(Modifier.fillMaxWidth().padding(vertical = FlixDimen.s2)) {
            Text(title, color = FlixColor.textPrimary, fontSize = FlixType.bodyMd)
            if (subtitle != null) {
                Text(subtitle, color = FlixColor.textSecondary, fontSize = FlixType.caption)
            }
            Spacer(Modifier.height(FlixDimen.s2))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                options.forEach { option ->
                    val selected = option == value
                    Text(
                        label(option),
                        color = if (selected) accent.onPrimary else FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .background(if (selected) accent.primary else FlixColor.raised)
                            .clickable { onSelect(option) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }

    @Composable
    private fun PinEntryDialog(
        title: String,
        requiresCurrent: Boolean,
        confirmLabel: String,
        onDismiss: () -> Unit,
        onConfirm: (String?, String) -> Unit,
    ) {
        val accent = LocalAccentTheme.current
        var current by remember { mutableStateOf("") }
        var next by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        val mismatch = next.isNotEmpty() && confirm.isNotEmpty() && next != confirm
        val canConfirm = (!requiresCurrent || current.length >= 4) &&
            next.length in 4..6 &&
            next == confirm

        AlertDialog(
            onDismissRequest = onDismiss,
            containerColor = FlixColor.card,
            title = { Text(title, color = FlixColor.textPrimary, fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    if (requiresCurrent) {
                        PinField(stringResource(R.string.settings_current_pin), current) { current = it }
                        Spacer(Modifier.height(FlixDimen.s2))
                    }
                    PinField(stringResource(R.string.settings_new_pin), next) { next = it }
                    Spacer(Modifier.height(FlixDimen.s2))
                    PinField(stringResource(R.string.settings_confirm_new_pin), confirm) { confirm = it }
                    if (mismatch) {
                        Spacer(Modifier.height(FlixDimen.s1))
                        Text(stringResource(R.string.pins_do_not_match), color = FlixColor.error, fontSize = FlixType.caption)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { onConfirm(current.takeIf { it.isNotEmpty() }, next) },
                    enabled = canConfirm,
                ) {
                    Text(confirmLabel, color = if (canConfirm) accent.primary else FlixColor.textTertiary, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel), color = FlixColor.textSecondary) }
            },
        )
    }

    @Composable
    private fun PinField(label: String, value: String, onValueChange: (String) -> Unit) {
        val accent = LocalAccentTheme.current
        OutlinedTextField(
            value = value,
            onValueChange = { input -> if (input.length <= 6 && input.all { it.isDigit() }) onValueChange(input) },
            label = { Text(label, color = FlixColor.textTertiary, fontSize = FlixType.caption) },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
            textStyle = TextStyle(color = FlixColor.textPrimary, fontSize = FlixType.bodyMd),
            shape = RoundedCornerShape(FlixDimen.radiusSm),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.primary,
                unfocusedBorderColor = FlixColor.border,
                cursorColor = accent.primary,
            ),
        )
    }

/**
 * The theme gallery. Each card previews the theme's own canvas, the inverted selection pill and the
 * accent, so the choice is made by looking rather than by reading a name.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemePicker(
    selectedTheme: FlixvoraAccentTheme,
    oled: Boolean,
    onSelect: (FlixvoraAccentTheme) -> Unit,
) {
    val groups = listOf(
        stringResource(R.string.settings_monochrome) to FlixvoraAccentTheme.entries.filter { it.mono },
        stringResource(R.string.settings_colour) to FlixvoraAccentTheme.entries.filterNot { it.mono },
    )
    Column(verticalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
        groups.forEach { (title, themes) ->
            if (themes.isEmpty()) return@forEach
            Text(
                title.uppercase(),
                color = FlixColor.textTertiary,
                fontSize = FlixType.micro,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                themes.forEach { theme ->
                    ThemeCard(
                        theme = theme,
                        selected = theme == selectedTheme,
                        oled = oled,
                        onClick = { onSelect(theme) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeCard(
    theme: FlixvoraAccentTheme,
    selected: Boolean,
    oled: Boolean,
    onClick: () -> Unit,
) {
    val palette = theme.palette(oled)
    val previewShape = RoundedCornerShape(FlixDimen.radiusSm)
    Column(
        modifier = Modifier
            .width(84.dp)
            .clip(RoundedCornerShape(FlixDimen.radiusMd))
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .clip(previewShape)
                .background(palette.bg)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) FlixColor.textPrimary else palette.border,
                    shape = previewShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .width(30.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(FlixDimen.pill))
                        .background(palette.selectedFill),
                )
                Box(
                    Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(theme.primary),
                )
            }
        }
        Spacer(Modifier.height(5.dp))
        Text(
            theme.label,
            color = if (selected) FlixColor.textPrimary else FlixColor.textTertiary,
            fontSize = FlixType.micro,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
