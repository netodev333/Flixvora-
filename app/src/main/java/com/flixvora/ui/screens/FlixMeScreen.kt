package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.sp
import com.flixvora.core.ByteSize
import com.flixvora.data.ProfileType
import com.flixvora.ui.components.FlixUpdateCard
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.bounceClickable
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.design.GhostPill
import com.flixvora.ui.design.TileCard
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.LocalFlixHaze
import com.flixvora.ui.design.flixBlurSource
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.FlixvoraAccentTheme
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.R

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
    val vip = uiState.vipStatus
    val member = vip?.isMember == true
    var showVipDetail by remember { mutableStateOf(false) }

    // The nav bar floats over this tab, so the list is the layer it blurs and pads past it.
    val haze = LocalFlixHaze.current
    val bottomSpace = LocalBottomBarSpace.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(FlixColor.bg)
            .then(if (haze != null) Modifier.flixBlurSource(haze) else Modifier),
        contentPadding = PaddingValues(bottom = bottomSpace + 96.dp),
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
                        .size(62.dp)
                        .clip(RoundedCornerShape(FlixDimen.pill))
                        .background(Brush.linearGradient(listOf(accent.primary, accent.bright))),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = uiState.activeProfile.label.take(1),
                        color = accent.onPrimary,
                        fontSize = FlixType.titleLg,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Spacer(Modifier.width(FlixDimen.s3))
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
                        "${uiState.watchlist.size} in watchlist · %.1f h watched".format(hours),
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    Icons.Filled.Search,
                    contentDescription = "Search",
                    tint = FlixColor.textSecondary,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(FlixDimen.radiusSm))
                        .bounceClickable(pressedScale = 0.92f, onClick = onOpenSearch)
                        .padding(9.dp),
                )
                Spacer(Modifier.width(2.dp))
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = FlixColor.textSecondary,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(FlixDimen.radiusSm))
                        .bounceClickable(pressedScale = 0.92f, onClick = onOpenSettings)
                        .padding(9.dp),
                )
            }
        }

        item("membership") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding)
                    .glassControl(shape = RoundedCornerShape(FlixDimen.radiusLg))
                    .clickable { showVipDetail = !showVipDetail }
                    .padding(FlixDimen.s4),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .background(accent.primary.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = accent.primary, modifier = Modifier.size(15.dp))
                    }
                    Spacer(Modifier.width(FlixDimen.s2))
                    Column(Modifier.weight(1f)) {
                        Text(
                            when {
                                uiState.vipLoading -> "Checking membership…"
                                member && vip?.level?.isNotBlank() == true -> "VIP · ${vip.level}"
                                member -> "VIP member"
                                else -> "VIP membership"
                            },
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.titleSm,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            when {
                                member && vip?.expiresAt?.isNotBlank() == true -> "Active until ${vip.expiresAt}"
                                member -> "Active"
                                vip == null && !uiState.vipLoading -> "Not available in this region"
                                else -> "See what is included"
                            },
                            color = FlixColor.textSecondary,
                            fontSize = FlixType.caption,
                        )
                    }
                    Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = FlixColor.textTertiary)
                }
                if (showVipDetail) {
                    Spacer(Modifier.height(FlixDimen.s3))
                    val benefits = vip?.benefits.orEmpty()
                    if (benefits.isEmpty()) {
                        Text(
                            if (uiState.vipLoading) "Loading membership detail…"
                            else "Membership detail is not published for this region. Plans and prices are shown under Offers.",
                            color = FlixColor.textSecondary,
                            fontSize = FlixType.bodySm,
                        )
                    } else {
                        benefits.forEach { line ->
                            Text(
                                "• $line",
                                color = FlixColor.textSecondary,
                                fontSize = FlixType.bodySm,
                            )
                        }
                    }
                    if (!vip?.points.isNullOrBlank()) {
                        Spacer(Modifier.height(FlixDimen.s1))
                        Text("${vip?.points} points", color = FlixColor.textTertiary, fontSize = FlixType.caption)
                    }
                    Spacer(Modifier.height(FlixDimen.s3))
                    Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                        GhostPill(stringResource(R.string.see_offers), onClick = onOpenOffers)
                        GhostPill(stringResource(R.string.refresh), onClick = onRefreshVip)
                    }
                }
            }
        }

        item("rewards") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3)
                    .clip(RoundedCornerShape(FlixDimen.radiusLg))
                    .background(Brush.linearGradient(listOf(accent.primary, accent.bright)))
                    .bounceClickable(pressedScale = 0.96f, onClick = onOpenRewards)
                    .padding(FlixDimen.s4),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = accent.onPrimary, modifier = Modifier.size(16.dp))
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
                Spacer(Modifier.height(FlixDimen.s3))
                LinearProgressIndicator(
                    progress = { (todayMinutes.toFloat() / dailyGoalMinutes).coerceIn(0f, 1f) },
                    color = accent.onPrimary,
                    trackColor = accent.onPrimary.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(FlixDimen.radiusXs)),
                )
            }
        }

        item("shortcuts") {
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3)) {
                SectionLabel("SHORTCUTS")
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    TileCard(
                        label = "Watch history",
                        icon = Icons.Filled.History,
                        watermark = Icons.Filled.History,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenHistory,
                    )
                    TileCard(
                        label = "Downloads",
                        icon = Icons.Filled.Download,
                        watermark = Icons.Filled.Download,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenDownloads,
                    )
                }
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    TileCard(
                        label = "Rewards",
                        icon = Icons.Filled.Star,
                        watermark = Icons.Filled.Star,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenRewards,
                    )
                    TileCard(
                        label = "Rankings",
                        icon = Icons.Filled.TrendingUp,
                        watermark = Icons.Filled.TrendingUp,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenRank,
                    )
                }
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    TileCard(
                        label = "Offers",
                        icon = Icons.Filled.LocalOffer,
                        watermark = Icons.Filled.LocalOffer,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenOffers,
                    )
                    TileCard(
                        label = "Connection check",
                        icon = Icons.Filled.BugReport,
                        watermark = Icons.Filled.BugReport,
                        modifier = Modifier.weight(1f),
                        onClick = onOpenDiagnostics,
                    )
                }
            }
        }

        item("profiles") {
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2)) {
                SectionLabel(stringResource(R.string.switch_profile).uppercase())
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    ProfileType.entries.forEach { profile ->
                        val active = profile == uiState.activeProfile
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(FlixDimen.pill))
                                .background(if (active) accent.primary else FlixColor.card)
                                .clickable { onSwitchProfile(profile) }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                tint = if (active) accent.onPrimary else FlixColor.textSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                profile.label,
                                color = if (active) accent.onPrimary else FlixColor.textPrimary,
                                fontSize = FlixType.caption,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        item("theme") {
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3)) {
                SectionLabel(stringResource(R.string.accent_theme).uppercase())
                Spacer(Modifier.height(FlixDimen.s2))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    items(FlixvoraAccentTheme.entries.toList()) { theme ->
                        val active = theme == uiState.accentTheme
                        Column(
                            Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(FlixDimen.radiusMd))
                                .clickable { onSelectTheme(theme) }
                                .padding(3.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(38.dp)
                                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                                    .background(Brush.linearGradient(listOf(theme.primary, theme.bright)))
                                    .border(
                                        if (active) 2.dp else 0.dp,
                                        if (active) FlixColor.textPrimary else FlixColor.card,
                                        RoundedCornerShape(FlixDimen.radiusMd),
                                    ),
                            )
                            Spacer(Modifier.height(5.dp))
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

        item("update") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
            ) {
                SectionLabel("APP UPDATE")
                Spacer(Modifier.height(FlixDimen.s2))
                FlixUpdateCard(
                    update = uiState.update,
                    onCheck = onCheckUpdates,
                    onDownload = onDownloadUpdate,
                )
            }
        }

        item("preferences") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
            ) {
                SectionLabel("PREFERENCES")
                Spacer(Modifier.height(FlixDimen.s2))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .glassControl(shape = RoundedCornerShape(FlixDimen.radiusLg))
                        .padding(horizontal = FlixDimen.s4, vertical = FlixDimen.s1),
                ) {
                    ToggleRow("Download over Wi-Fi only", uiState.storageConfig.wifiOnly, onToggleWifiOnly)
                    ToggleRow("Auto-delete watched episodes", uiState.storageConfig.autoDeleteWatched, onToggleAutoDelete)
                    ToggleRow("Background audio", uiState.backgroundAudioEnabled) { onToggleBackgroundAudio() }
                    ActionRow(
                        label = stringResource(R.string.clear_cache),
                        value = ByteSize.fromMb(uiState.storageConfig.totalTempCacheMb),
                        onClick = onClearTempCache,
                    )
                    ActionRow(
                        label = "Clear downloads",
                        value = ByteSize.fromMb(uiState.safeDownloads.sumOf { it.sizeMb }),
                        onClick = onClearDownloads,
                    )
                    ActionRow(label = "All settings", value = "", onClick = onOpenSettings)
                }
            }
        }

        item("about") {
            Column(
                Modifier.fillMaxWidth().padding(FlixDimen.s6),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (uiState.update.isChecking) {
                    CircularProgressIndicator(color = accent.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.height(FlixDimen.s2))
                }
                Text(
                    "Flixvora ${uiState.update.currentVersion} · Shuffler UI",
                    color = accent.primary.copy(alpha = 0.85f),
                    fontSize = FlixType.micro,
                    fontWeight = FontWeight.SemiBold,
                )
                if (!uiState.update.message.isNullOrBlank()) {
                    Spacer(Modifier.height(FlixDimen.s1))
                    Text(uiState.update.message.orEmpty(), color = FlixColor.textTertiary, fontSize = FlixType.micro)
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = FlixColor.textTertiary,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.sp,
    )
}

@Composable
private fun ActionRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .bounceClickable(pressedScale = 0.97f, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = FlixColor.textPrimary,
            fontSize = FlixType.bodySm,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Text(value, color = FlixColor.textTertiary, fontSize = FlixType.caption)
        Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = FlixColor.textTertiary, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun ToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val accent = LocalAccentTheme.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = FlixColor.textPrimary, fontSize = FlixType.bodySm, modifier = Modifier.weight(1f))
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
