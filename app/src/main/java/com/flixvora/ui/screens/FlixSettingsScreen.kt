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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.unit.sp
import com.flixvora.BuildConfig
import com.flixvora.R
import com.flixvora.data.ProfileType
import com.flixvora.ui.design.AccentPill
import com.flixvora.ui.components.FlixUpdateCard
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.GhostPill
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixScreenBar
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.design.InfoChip
import com.flixvora.ui.design.SectionHeader
import com.flixvora.ui.design.TileCard
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.LocalAccentTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.flixvora.core.ByteSize
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.HapticStrength
import com.flixvora.core.sfx.Sfx
import com.flixvora.core.sfx.toggle
import com.flixvora.core.sfx.SfxGroup
import com.flixvora.core.TextPlural

private val QUALITY_OPTIONS = listOf("Auto", "480p", "720p", "1080p")
private val DOWNLOAD_QUALITY_OPTIONS = listOf("Low", "Medium", "Highest")
private val SUBTITLE_LANGUAGES = listOf("English", "Hindi", "Arabic", "Spanish", "French", "Portuguese")

/** Display name to BCP-47 tag; an empty tag follows the device language. */
// Only locales that actually ship a values-* folder belong here: the picker used
// to offer Arabic, Spanish, French and Portuguese, which silently rendered
// English because no translations existed.
private val SUPPORTED_LANGUAGES = listOf(
    "System default" to "",
    "English" to "en",
    "हिन्दी (Hindi)" to "hi",
)

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FlixSettingsScreen(
    uiState: FlixvoraUiState,
    onBack: () -> Unit,
    onAutoplayChange: (Boolean) -> Unit,
    onDataSaverChange: (Boolean) -> Unit,
    onSubtitleSizeChange: (Int) -> Unit,
    onSubtitleLanguageChange: (String) -> Unit,
    onStreamQualityChange: (String) -> Unit,
    onDownloadQualityChange: (String) -> Unit,
    onWifiOnlyChange: (Boolean) -> Unit,
    onAutoDeleteChange: (Boolean) -> Unit,
    onBackgroundAudioChange: () -> Unit,
    onAccentTheme: (FlixvoraAccentTheme) -> Unit,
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

    LaunchedEffect(Unit) { onRefreshCache() }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val sectionIndex = remember {
        mapOf(
            "playback" to 3,
            "sound" to 4,
            "downloads" to 5,
            "storage" to 6,
            "profile" to 7,
            "appearance" to 8,
            "language" to 9,
            "privacy" to 10,
            "about" to 11,
        )
    }
    fun jumpTo(section: String) {
        scope.launch { listState.animateScrollToItem(sectionIndex[section] ?: 0) }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().background(FlixColor.bg),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item("bar") {
            FlixScreenBar(title = "Settings", subtitle = "Playback, storage and profiles", onBack = onBack)
        }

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
                        InfoChip("v${BuildConfig.VERSION_NAME}")
                    }
                }
                AccentPill(
                    text = "Manage",
                    icon = null,
                    onClick = { jumpTo("profile") },
                )
            }
        }

        item("tiles") {
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2)) {
                SectionHeader(title = "Quick settings", icon = Icons.Filled.Tune)
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    TileCard(
                        label = "Playback",
                        icon = Icons.Filled.PlayArrow,
                        watermark = Icons.Filled.PlayArrow,
                        modifier = Modifier.weight(1f),
                        onClick = { jumpTo("playback") },
                    )
                    TileCard(
                        label = "Downloads",
                        icon = Icons.Filled.Download,
                        watermark = Icons.Filled.Download,
                        modifier = Modifier.weight(1f),
                        onClick = { jumpTo("downloads") },
                    )
                }
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    TileCard(
                        label = "Storage",
                        icon = Icons.Filled.Storage,
                        watermark = Icons.Filled.Storage,
                        modifier = Modifier.weight(1f),
                        onClick = { jumpTo("storage") },
                    )
                    TileCard(
                        label = "Parental lock",
                        icon = Icons.Filled.Lock,
                        watermark = Icons.Filled.Lock,
                        modifier = Modifier.weight(1f),
                        onClick = { jumpTo("profile") },
                    )
                }
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    TileCard(
                        label = "Appearance",
                        icon = Icons.Filled.Palette,
                        watermark = Icons.Filled.Palette,
                        modifier = Modifier.weight(1f),
                        onClick = { jumpTo("appearance") },
                    )
                    TileCard(
                        label = "Language",
                        icon = Icons.Filled.Language,
                        watermark = Icons.Filled.Language,
                        modifier = Modifier.weight(1f),
                        onClick = { jumpTo("language") },
                    )
                }
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    TileCard(
                        label = "Privacy",
                        icon = Icons.Filled.PrivacyTip,
                        watermark = Icons.Filled.PrivacyTip,
                        modifier = Modifier.weight(1f),
                        onClick = { jumpTo("privacy") },
                    )
                    TileCard(
                        label = "About",
                        icon = Icons.Filled.Info,
                        watermark = Icons.Filled.Info,
                        modifier = Modifier.weight(1f),
                        onClick = { jumpTo("about") },
                    )
                }
            }
        }

        item("playback") {
            SettingsSection("Playback", Icons.Filled.PlayArrow) {
                SettingsSwitchRow(
                    title = "Autoplay next episode",
                    subtitle = "Start the next episode automatically",
                    checked = uiState.autoplayNext,
                    onCheckedChange = onAutoplayChange,
                )
                SettingsSwitchRow(
                    title = "Background audio",
                    subtitle = "Keep audio playing when you leave the app",
                    checked = uiState.backgroundAudioEnabled,
                    onCheckedChange = { onBackgroundAudioChange() },
                )
                SettingsSwitchRow(
                    title = "Data saver",
                    subtitle = "Prefer lower bitrate streams on mobile data",
                    checked = uiState.dataSaver,
                    onCheckedChange = onDataSaverChange,
                )
                SettingsChoiceRow(
                    title = "Stream quality",
                    value = uiState.defaultStreamQuality,
                    options = QUALITY_OPTIONS,
                    onSelect = onStreamQualityChange,
                )
                SettingsChoiceRow(
                    title = "Subtitle language",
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

        item("sound") {
            SettingsSection("Sound and haptics", Icons.Filled.GraphicEq) {
                SettingsSwitchRow(
                    title = "Sound effects",
                    subtitle = "Taps, swipes, downloads and alerts",
                    checked = uiState.sfx.soundEnabled,
                    onCheckedChange = onSoundEnabledChange,
                )
                SettingsSwitchRow(
                    title = "Haptics",
                    subtitle = "A short vibration on taps, saves and switches",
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
                    title = "Respect silent mode",
                    subtitle = "Stay quiet while the phone is on silent or Do Not Disturb",
                    checked = uiState.sfx.respectSilent,
                    onCheckedChange = onRespectSilentChange,
                )
                Column(Modifier.fillMaxWidth().padding(vertical = FlixDimen.s2)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Volume",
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
                    "What plays",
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
                    AccentPill(text = "Preview tap", icon = null, onClick = { onPreviewSfx(Sfx.TAP) })
                    AccentPill(text = "Preview save", icon = null, onClick = { onPreviewSfx(Sfx.WISHLIST_ADD) })
                    AccentPill(text = "Preview done", icon = null, onClick = { onPreviewSfx(Sfx.DOWNLOAD_DONE) })
                }
            }
        }

        item("downloads") {
            SettingsSection("Downloads", Icons.Filled.Download) {
                SettingsSwitchRow(
                    title = "Download on Wi-Fi only",
                    subtitle = "Mobile data is never used for downloads",
                    checked = uiState.storageConfig.wifiOnly,
                    onCheckedChange = onWifiOnlyChange,
                )
                SettingsSwitchRow(
                    title = "Delete after watching",
                    subtitle = "Removes a downloaded episode once finished",
                    checked = uiState.storageConfig.autoDeleteWatched,
                    onCheckedChange = onAutoDeleteChange,
                )
                SettingsChoiceRow(
                    title = "Download quality",
                    value = uiState.defaultDownloadQuality,
                    options = DOWNLOAD_QUALITY_OPTIONS,
                    onSelect = onDownloadQualityChange,
                )
            }
        }

        item("storage") {
            SettingsSection("Storage", Icons.Filled.Storage) {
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

        item("profile") {
            SettingsSection("Profiles and parental lock", Icons.Filled.Lock) {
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
                                    active && type == ProfileType.ADULT -> "Active · 18+ catalogue"
                                    active -> "Active · family friendly titles only"
                                    type == ProfileType.ADULT && locked -> "PIN required · unlocks 18+ catalogue"
                                    type == ProfileType.ADULT -> "Unlocks 18+ catalogue · you will set a PIN"
                                    else -> "Family friendly titles only · no PIN"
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
                            Text(if (uiState.hasParentalPin) "Change PIN" else "Set PIN", fontWeight = FontWeight.Bold)
                        }
                        if (uiState.hasParentalPin) {
                            TextButton(onClick = { pinDialog = PinDialogMode.REMOVE }) {
                                Text(stringResource(R.string.remove_pin), color = FlixColor.error, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Text(
                        "Switching to Safe mode never asks for the PIN. Removing it drops back to Safe mode.",
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        modifier = Modifier.padding(top = FlixDimen.s1),
                    )
                } else {
                    Spacer(Modifier.height(FlixDimen.s1))
                    Text(
                        "Safe mode needs no password. Open Adult (18+) to set a 4-6 digit PIN.",
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                    )
                }
            }
        }

        item("appearance") {
            SettingsSection("Appearance", Icons.Filled.Palette) {
                // A plain Row clipped the last accents on narrow screens; chips wrap.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                    verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                ) {
                    FlixvoraAccentTheme.entries.forEach { theme ->
                        val selected = uiState.accentTheme == theme
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(FlixDimen.pill))
                                .background(if (selected) theme.primary else FlixColor.raised)
                                .border(
                                    1.dp,
                                    if (selected) theme.primary else FlixColor.border,
                                    RoundedCornerShape(FlixDimen.pill),
                                )
                                .clickable { onAccentTheme(theme) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .size(10.dp)
                                    .clip(RoundedCornerShape(FlixDimen.pill))
                                    .background(if (selected) theme.onPrimary else theme.primary),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                theme.label,
                                color = if (selected) theme.onPrimary else FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }

        item("language") {
            SettingsSection("Language and notifications", Icons.Filled.Language) {
                SettingsSwitchRow(
                    title = "Notifications",
                    subtitle = stringResource(R.string.notifications_permission_hint),
                    checked = uiState.notificationsEnabled,
                    onCheckedChange = onNotificationsChange,
                )
                SettingsChoiceRow(
                    title = "App language",
                    // The picker lists only locales with a values-* folder, and says so:
                    // offering Arabic or Portuguese used to render plain English.
                    subtitle = "Hindi translates the app's own labels. Titles keep their original language.",
                    value = SUPPORTED_LANGUAGES.firstOrNull { it.second == uiState.appLanguage }?.first
                        ?: "System default",
                    options = SUPPORTED_LANGUAGES.map { it.first },
                    onSelect = { label ->
                        val tag = SUPPORTED_LANGUAGES.firstOrNull { it.first == label }?.second.orEmpty()
                        onLanguageChange(tag)
                    },
                )
            }
        }

        item("privacy") {
            SettingsSection("Privacy and data", Icons.Filled.PrivacyTip) {
                SettingsActionRow(
                    title = "Watch history",
                    subtitle = "Stored in this device's Room database",
                    value = "${uiState.historyRows.size} entries",
                    actionLabel = "Clear",
                    onAction = onClearHistory,
                )
                SettingsActionRow(
                    title = "Downloads",
                    subtitle = "Offline files and queue metadata",
                    value = TextPlural.count(uiState.safeDownloads.size, "task"),
                    actionLabel = "Clear",
                    onAction = onClearDownloads,
                )
                SettingsActionRow(
                    title = "Search history",
                    subtitle = "Recent queries kept for quick access",
                    value = "",
                    actionLabel = "Clear",
                    onAction = onClearSearchHistory,
                )
                SettingsActionRow(
                    title = "Country and dial code",
                    subtitle = "Used for login and the default Live TV region",
                    value = Countries.byIso(uiState.countryIso).let { "${it.name} (+${it.dial})" },
                    actionLabel = "Change",
                    onAction = { countrySheet = true },
                )
                Text(stringResource(R.string.flixvora_stores_these_lists_only_on_this_device_),
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.caption,
                    modifier = Modifier.padding(top = FlixDimen.s2),
                )
            }
        }

        item("about") {
            SettingsSection("About", Icons.Filled.Info) {
                FlixUpdateCard(
                    update = uiState.update,
                    onCheck = onCheckUpdates,
                    onDownload = onDownloadUpdate,
                )
                Text(
                    "Build ${BuildConfig.VERSION_CODE} · ${BuildConfig.VERSION_NAME}",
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

    when (pinDialog) {
        PinDialogMode.HIDDEN -> Unit
        PinDialogMode.SET -> PinEntryDialog(
            title = if (uiState.hasParentalPin) "Change PIN" else "Set parental PIN",
            requiresCurrent = uiState.hasParentalPin,
            confirmLabel = "Save",
            onDismiss = { pinDialog = PinDialogMode.HIDDEN },
            onConfirm = { current, next ->
                onSetPin(current, next)
                pinDialog = PinDialogMode.HIDDEN
            },
        )
        PinDialogMode.REMOVE -> PinEntryDialog(
            title = "Remove parental PIN",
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
                                    contentDescription = "Selected",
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

@Composable
private fun SettingsSection(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2)) {
        SectionHeader(title = title, icon = icon)
        Spacer(Modifier.height(FlixDimen.s2))
        Column(
            Modifier
                .fillMaxWidth()
                .glassControl(shape = RoundedCornerShape(FlixDimen.radiusLg))
                .padding(FlixDimen.s3),
        ) { content() }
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
                    option,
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
                    PinField("Current PIN", current) { current = it }
                    Spacer(Modifier.height(FlixDimen.s2))
                }
                PinField("New PIN (4-6 digits)", next) { next = it }
                Spacer(Modifier.height(FlixDimen.s2))
                PinField("Confirm new PIN", confirm) { confirm = it }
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
