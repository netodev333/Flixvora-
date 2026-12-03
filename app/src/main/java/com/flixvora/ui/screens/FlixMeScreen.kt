package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.flixvora.data.ProfileType
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.R
import com.flixvora.core.ByteSize

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlixMeScreen(
    uiState: FlixvoraUiState,
    onSwitchProfile: (ProfileType) -> Unit,
    onSelectTheme: (FlixvoraAccentTheme) -> Unit,
    onToggleBackgroundAudio: () -> Unit,
    onToggleWifiOnly: (Boolean) -> Unit,
    onToggleAutoDelete: (Boolean) -> Unit,
    onClearTempCache: () -> Unit,
    onClearDownloads: () -> Unit,
    onCheckUpdates: () -> Unit,
    onDownloadUpdate: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenHistory: () -> Unit = {},
    onOpenRewards: () -> Unit = {},
    onOpenSearch: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenRank: () -> Unit = {},
    onOpenOffers: () -> Unit = {},
    onRefreshVip: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
) {
    val accent = LocalAccentTheme.current
    val hours = uiState.storageConfig.watchMinutesTotal / 60f
    val points = (uiState.storageConfig.watchMinutesTotal * 10).coerceAtLeast(0)
    val dailyGoalMinutes = 30
    val todayMinutes = uiState.storageConfig.watchMinutesTotal % 60
    var showPreferences by remember { mutableStateOf(false) }
    var showVipDetail by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(FlixColor.bg),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item("profile") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s4),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(FlixDimen.pill))
                        .background(
                            Brush.linearGradient(listOf(accent.primary, accent.bright)),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = uiState.activeProfile.label.take(1),
                        color = accent.onPrimary,
                        fontSize = FlixType.titleLg,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Spacer(Modifier.width(FlixDimen.s4))
                Column(Modifier.weight(1f)) {
                    Text(
                        uiState.activeProfile.label,
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleMd,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "FLIX-${uiState.activeProfile.id.uppercase()}-2481",
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                    )
                }
                IconButton(onClick = { showPreferences = !showPreferences }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Preferences", tint = FlixColor.textSecondary)
                }
            }
        }

        item("stats") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding),
            ) {
                FlixStatCell("Watch time", "%.1f h".format(hours), Modifier.weight(1f))
                FlixStatCell("Watchlist", "${uiState.watchlist.size}", Modifier.weight(1f))
                FlixStatCell("Downloads", "${uiState.safeDownloads.size}", Modifier.weight(1f))
            }
        }

        item("vip") {
            val vip = uiState.vipStatus
            val member = vip?.isMember == true
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(
                        if (member) Brush.linearGradient(listOf(accent.primary, accent.bright))
                        else androidx.compose.ui.graphics.SolidColor(FlixColor.card)
                    )
                    .clickable { showVipDetail = !showVipDetail }
                    .padding(FlixDimen.s3),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Filled.Star,
                        contentDescription = null,
                        tint = if (member) accent.onPrimary else FlixColor.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(FlixDimen.s2))
                    Text(
                        when {
                            uiState.vipLoading -> "Checking membership…"
                            member && vip?.level?.isNotBlank() == true -> "VIP · ${vip.level}"
                            member -> "VIP member"
                            else -> "VIP membership"
                        },
                        color = if (member) accent.onPrimary else FlixColor.textPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        when {
                            member && vip?.expiresAt?.isNotBlank() == true -> "until ${vip.expiresAt}"
                            member -> "active"
                            vip == null && !uiState.vipLoading -> "not available"
                            else -> "offers"
                        },
                        color = if (member) accent.onPrimary.copy(alpha = 0.85f) else FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                    )
                }
                if (showVipDetail) {
                    Spacer(Modifier.height(FlixDimen.s2))
                    val benefits = vip?.benefits.orEmpty()
                    if (benefits.isEmpty()) {
                        Text(
                            if (uiState.vipLoading) "Loading membership detail…"
                            else "Membership detail is not published for this region. Plans and prices are shown under Offers.",
                            color = if (member) accent.onPrimary.copy(alpha = 0.9f) else FlixColor.textTertiary,
                            fontSize = FlixType.bodySm,
                        )
                    } else {
                        benefits.forEach { line ->
                            Text(
                                "• $line",
                                color = if (member) accent.onPrimary.copy(alpha = 0.95f) else FlixColor.textSecondary,
                                fontSize = FlixType.bodySm,
                            )
                        }
                    }
                    if (!vip?.points.isNullOrBlank()) {
                        Spacer(Modifier.height(FlixDimen.s1))
                        Text(
                            "${vip?.points} points",
                            color = if (member) accent.onPrimary.copy(alpha = 0.85f) else FlixColor.textTertiary,
                            fontSize = FlixType.caption,
                        )
                    }
                    Spacer(Modifier.height(FlixDimen.s1))
                    Row {
                        Text(stringResource(R.string.see_offers),
                            color = if (member) accent.onPrimary else accent.primary,
                            fontSize = FlixType.bodySm,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(FlixDimen.pill))
                                .border(1.dp, if (member) accent.onPrimary else accent.primary, RoundedCornerShape(FlixDimen.pill))
                                .clickable { onOpenOffers() }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                        Spacer(Modifier.width(FlixDimen.s2))
                        Text(stringResource(R.string.refresh),
                            color = if (member) accent.onPrimary else accent.primary,
                            fontSize = FlixType.bodySm,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(FlixDimen.pill))
                                .border(1.dp, if (member) accent.onPrimary else FlixColor.border, RoundedCornerShape(FlixDimen.pill))
                                .clickable { onRefreshVip() }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }
        }

        item("rewards") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s4)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(Brush.linearGradient(listOf(accent.primary, accent.bright)))
                    .padding(FlixDimen.s4),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = accent.onPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(FlixDimen.s2))
                    Text(
                        "$points points",
                        color = accent.onPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(stringResource(R.string.daily_task),
                        color = accent.onPrimary.copy(alpha = 0.8f),
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(FlixDimen.s2))
                Text(
                    "Watch $dailyGoalMinutes min today to earn 50 pts",
                    color = accent.onPrimary.copy(alpha = 0.9f),
                    fontSize = FlixType.bodySm,
                )
                Spacer(Modifier.height(FlixDimen.s2))
                LinearProgressIndicator(
                    progress = { (todayMinutes.toFloat() / dailyGoalMinutes).coerceIn(0f, 1f) },
                    color = accent.onPrimary,
                    trackColor = accent.onPrimary.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(FlixDimen.radiusXs)),
                )
            }
        }

        item("profiles") {
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding)) {
                Text(stringResource(R.string.switch_profile),
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.bodyMd,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    ProfileType.entries.forEach { profile ->
                        val active = profile == uiState.activeProfile
                        Text(
                            text = profile.label,
                            color = if (active) accent.onPrimary else FlixColor.textSecondary,
                            fontSize = FlixType.bodySm,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(FlixDimen.pill))
                                .background(if (active) accent.primary else FlixColor.raised)
                                .border(
                                    1.dp,
                                    if (active) accent.primary else FlixColor.border,
                                    RoundedCornerShape(FlixDimen.pill),
                                )
                                .clickable { onSwitchProfile(profile) }
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        item("theme") {
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s4)) {
                Text(stringResource(R.string.accent_theme),
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.bodyMd,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(FlixDimen.s2))
                // Five swatches at 72dp do not fit a 360dp phone side by side; wrapping keeps
                // the last theme reachable without a horizontal scroll nobody knows about.
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                    verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                ) {
                    FlixvoraAccentTheme.entries.forEach { theme ->
                        val active = theme == uiState.accentTheme
                        Column(
                            Modifier
                                .width(72.dp)
                                .clip(RoundedCornerShape(FlixDimen.radiusSm))
                                .clickable { onSelectTheme(theme) }
                                .padding(FlixDimen.s1),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(FlixDimen.radiusSm))
                                    .background(Brush.linearGradient(listOf(theme.primary, theme.bright)))
                                    .border(
                                        if (active) 2.dp else 1.dp,
                                        if (active) FlixColor.textPrimary else FlixColor.border,
                                        RoundedCornerShape(FlixDimen.radiusSm),
                                    ),
                            )
                            Spacer(Modifier.height(FlixDimen.s1))
                            Text(
                                theme.label,
                                color = if (active) FlixColor.textPrimary else FlixColor.textTertiary,
                                fontSize = FlixType.micro,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        item("menu") {
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding)) {
                FlixMenuRow(
                    icon = Icons.Filled.History,
                    label = "Watch history",
                    value = "${uiState.historyRows.size}",
                    onClick = onOpenHistory,
                )
                FlixMenuRow(
                    icon = Icons.Filled.Star,
                    label = "Rewards",
                    value = "${uiState.storageConfig.watchMinutesTotal * 10} pts",
                    onClick = onOpenRewards,
                )
                FlixMenuRow(
                    icon = Icons.Filled.TrendingUp,
                    label = "Rankings",
                    value = "",
                    onClick = onOpenRank,
                )
                FlixMenuRow(
                    icon = Icons.Filled.BugReport,
                    label = "Connection check",
                    value = if (uiState.diagnostics.any { !it.ok }) "issues" else "",
                    onClick = onOpenDiagnostics,
                )
                FlixMenuRow(
                    icon = Icons.Filled.LocalOffer,
                    label = "Offers & promotions",
                    value = if (uiState.promotions.isEmpty()) "" else "${uiState.promotions.size}",
                    onClick = onOpenOffers,
                )
                FlixMenuRow(
                    icon = Icons.Filled.Settings,
                    label = "Settings",
                    value = "",
                    onClick = onOpenSettings,
                )
                FlixMenuRow(
                    icon = Icons.Filled.Search,
                    label = "Search",
                    value = "",
                    onClick = onOpenSearch,
                )
                FlixMenuRow(
                    icon = Icons.Filled.Download,
                    label = "Downloads",
                    value = "${uiState.safeDownloads.size}",
                    onClick = onOpenDownloads,
                )
                FlixMenuRow(
                    icon = Icons.Filled.Delete,
                    label = "Clear downloads",
                    value = ByteSize.fromMb(uiState.safeDownloads.sumOf { it.sizeMb }),
                    onClick = onClearDownloads,
                )
                FlixMenuRow(
                    icon = Icons.Filled.Refresh,
                    label = if (uiState.update.isUpdateAvailable) "Update available: ${uiState.update.latestVersion}" else "Check for updates",
                    value = uiState.update.currentVersion,
                    onClick = {
                        if (uiState.update.isUpdateAvailable) onDownloadUpdate() else onCheckUpdates()
                    },
                )
            }
        }

        if (showPreferences) {
            item("preferences") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2)
                        .clip(RoundedCornerShape(FlixDimen.radiusMd))
                        .background(FlixColor.card)
                        .padding(FlixDimen.s3),
                ) {
                    FlixToggleRow("Download over Wi-Fi only", uiState.storageConfig.wifiOnly, onToggleWifiOnly)
                    FlixToggleRow("Auto-delete watched episodes", uiState.storageConfig.autoDeleteWatched, onToggleAutoDelete)
                    FlixToggleRow("Background audio", uiState.backgroundAudioEnabled) { onToggleBackgroundAudio() }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(onClick = onClearTempCache),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.clear_cache),
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.bodySm,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            ByteSize.fromMb(uiState.storageConfig.totalTempCacheMb),
                            color = FlixColor.textTertiary,
                            fontSize = FlixType.caption,
                        )
                        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = FlixColor.textTertiary)
                    }
                }
            }
        }

        item("about") {
            Column(Modifier.fillMaxWidth().padding(FlixDimen.s6), horizontalAlignment = Alignment.CenterHorizontally) {
                if (uiState.update.isChecking) {
                    CircularProgressIndicator(color = accent.primary, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.height(FlixDimen.s2))
                }
                Text(
                    "Flixvora ${uiState.update.currentVersion}",
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.caption,
                )
                Text(stringResource(R.string.design_system_v12_tokens_applied),
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.micro,
                )
                if (!uiState.update.message.isNullOrBlank()) {
                    Spacer(Modifier.height(FlixDimen.s1))
                    Text(
                        uiState.update.message.orEmpty(),
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.micro,
                    )
                }
            }
        }
    }
}

@Composable
private fun FlixStatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .padding(vertical = FlixDimen.s2)
            .clip(RoundedCornerShape(FlixDimen.radiusMd))
            .background(FlixColor.card)
            .padding(vertical = FlixDimen.s3),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = FlixColor.textPrimary, fontSize = FlixType.titleSm, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = FlixColor.textTertiary, fontSize = FlixType.micro)
    }
}

@Composable
private fun FlixMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick)
            .padding(vertical = FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = FlixColor.textSecondary, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(FlixDimen.s3))
        Text(
            label,
            color = FlixColor.textPrimary,
            fontSize = FlixType.bodyMd,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(value, color = FlixColor.textTertiary, fontSize = FlixType.caption)
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = FlixColor.textTertiary)
    }
}

@Composable
private fun FlixToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val accent = LocalAccentTheme.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = FlixColor.textPrimary,
            fontSize = FlixType.bodySm,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = accent.onPrimary,
                checkedTrackColor = accent.primary,
                uncheckedThumbColor = FlixColor.textTertiary,
                uncheckedTrackColor = FlixColor.raised,
            ),
        )
    }
}
