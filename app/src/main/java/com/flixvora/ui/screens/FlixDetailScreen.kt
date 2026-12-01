package com.flixvora.ui.screens

import com.flixvora.core.MetaLine
import android.content.Intent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.flixvora.data.CommentItem
import com.flixvora.data.EpisodeItem
import com.flixvora.data.MediaTitle
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixMediaRow
import com.flixvora.ui.design.FlixSectionHeader
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.theme.LocalAccentTheme
import androidx.compose.ui.platform.LocalContext
import com.flixvora.core.ByteSize

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlixDetailScreen(
    title: MediaTitle,
    inWatchlist: Boolean,
    comments: List<CommentItem>,
    staff: List<com.flixvora.data.model.CastMember> = emptyList(),
    onOpenStaff: (String) -> Unit = {},
    seasonInfo: List<Pair<String, String>> = emptyList(),
    onOpenSeasonInfo: (String) -> Unit = {},
    shareUrl: String,
    recommendations: List<MediaTitle> = emptyList(),
    downloadQualities: List<String> = emptyList(),
    onRequestDownloadQualities: () -> Unit = {},
    onOpenRecommendation: (MediaTitle) -> Unit = {},
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onPlayEpisode: (Int, EpisodeItem) -> Unit,
    onDownloadQuality: (String, Int) -> Unit,
    onDownloadEpisode: (Int, EpisodeItem) -> Unit,
    onToggleWatchlist: () -> Unit,
    onOpenWatchParty: () -> Unit,
    onOpenSources: () -> Unit,
    onPostComment: (String, Boolean) -> Unit,
    onNotify: (String) -> Unit,
) {
    val accent = LocalAccentTheme.current
    val context = LocalContext.current
    var synopsisExpanded by remember(title.id) { mutableStateOf(false) }
    var showQualitySheet by remember(title.id) { mutableStateOf(false) }
    var commentDraft by remember(title.id) { mutableStateOf("") }
    var markSpoiler by remember(title.id) { mutableStateOf(false) }
    var revealedSpoilers by remember(title.id) { mutableStateOf(setOf<String>()) }
    var selectedSeasonIndex by remember(title.id) { mutableStateOf(0) }
    var showCastSheet by remember { mutableStateOf(false) }

    LaunchedEffect(title.id) { onOpenSeasonInfo(title.id) }

    val resumePercent = title.continueProgress

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(FlixColor.bg),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item("header") {
            Box(Modifier.fillMaxWidth().height(248.dp)) {
                AsyncImage(
                    model = title.backdropUrl.ifBlank { title.posterUrl },
                    contentDescription = title.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f),
                            0.6f to FlixColor.bg.copy(alpha = 0.65f),
                            1f to FlixColor.bg,
                        ),
                    ),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = FlixDimen.s2, vertical = FlixDimen.s2),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FlixScrimIcon(
                        icon = { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = FlixColor.textPrimary) },
                        onClick = onBack,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                        FlixScrimIcon(
                            icon = { Icon(Icons.Filled.Share, contentDescription = "Share", tint = FlixColor.textPrimary) },
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, title.title)
                                    putExtra(Intent.EXTRA_TEXT, "Watch ${title.title} on Flixvora: $shareUrl")
                                }
                                context.startActivity(Intent.createChooser(send, "Share ${title.title}"))
                                onNotify("Shared deep link: $shareUrl")
                            },
                        )
                        FlixScrimIcon(
                            icon = { Icon(Icons.Filled.Dns, contentDescription = "Sources", tint = FlixColor.textPrimary) },
                            onClick = onOpenSources,
                        )
                    }
                }
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = FlixDimen.screenPadding)
                        .padding(bottom = FlixDimen.s3),
                ) {
                    Text(
                        text = title.title,
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleLg,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(FlixDimen.s1))
                    Text(
                        text = listOf(
                            title.year.takeIf { it > 0 }?.toString(),
                            title.duration.takeIf { it.isNotBlank() },
                            MetaLine.rating(title.rating)?.let { "★ $it" },
                            title.quality.takeIf { it.isNotBlank() },
                            title.ageRating.takeIf { it.isNotBlank() },
                        ).filterNotNull().joinToString(" · "),
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.bodySm,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        item("actions") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = onPlay,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent.primary,
                        contentColor = accent.onPrimary,
                    ),
                    shape = RoundedCornerShape(FlixDimen.radiusSm),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(FlixDimen.s2))
                    Text(
                        text = if (resumePercent != null && resumePercent > 0) "Resume $resumePercent%" else "Play",
                        fontWeight = FontWeight.Bold,
                        fontSize = FlixType.bodyMd,
                    )
                }
                Spacer(Modifier.width(FlixDimen.s2))
                FlixActionIcon(
                    icon = if (inWatchlist) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    label = "My list",
                    active = inWatchlist,
                    onClick = onToggleWatchlist,
                )
                FlixActionIcon(
                    icon = Icons.Filled.Download,
                    label = "Download",
                    onClick = {
                        showQualitySheet = true
                        // Qualities are resolved when the sheet opens instead of on
                        // every detail open.
                        onRequestDownloadQualities()
                    },
                )
                FlixActionIcon(
                    icon = Icons.Filled.Cast,
                    label = "Party",
                    onClick = onOpenWatchParty,
                )
            }
        }

        item("synopsis") {
            Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding)) {
                Text(
                    text = title.synopsis.ifBlank { title.editorialTagline },
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.bodyMd,
                    maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (title.synopsis.length > 140) {
                    Text(
                        text = if (synopsisExpanded) "Less" else "More",
                        color = accent.primary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(top = FlixDimen.s1)
                            .clickable { synopsisExpanded = !synopsisExpanded },
                    )
                }
                if (title.genres.isNotEmpty()) {
                    Spacer(Modifier.height(FlixDimen.s3))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                        items(title.genres) { genre ->
                            Text(
                                text = genre,
                                color = FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FlixDimen.pill))
                                    .background(FlixColor.raised)
                                    .border(1.dp, FlixColor.border, RoundedCornerShape(FlixDimen.pill))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                if (title.cast.isNotEmpty()) {
                    Spacer(Modifier.height(FlixDimen.s3))
                    Text(
                        text = "Cast: " + title.cast.take(4).joinToString(", ") { it.name } +
                            if (title.cast.size > 4) "  ·  View all (${title.cast.size})" else "",
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            showCastSheet = true
                            onOpenStaff(title.id)
                        },
                    )
                }
            }
        }

        if (title.seasons.isNotEmpty()) {
            val season = title.seasons.getOrNull(selectedSeasonIndex.coerceIn(0, title.seasons.lastIndex))
            item("season-chips") {
                Spacer(Modifier.height(FlixDimen.sectionGap))
                if (title.seasons.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                    ) {
                        items(title.seasons.size) { index ->
                            val item = title.seasons[index]
                            val active = index == selectedSeasonIndex
                            Text(
                                text = item.label.ifBlank { "Season ${item.seasonNumber}" },
                                color = if (active) accent.onPrimary else FlixColor.textSecondary,
                                fontSize = FlixType.bodySm,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FlixDimen.pill))
                                    .background(if (active) accent.primary else FlixColor.raised)
                                    .clickable { selectedSeasonIndex = index }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
            item("episodes") {
                Spacer(Modifier.height(FlixDimen.sectionGap))
                val seasonTitle = season?.label?.ifBlank { "Episodes" } ?: "Episodes"
                FlixSectionHeader(
                    title = seasonTitle,
                    // The label already carries the count ("Season 1 · 9 Episodes");
                    // only fall back to one when it does not.
                    actionLabel = seasonInfo.getOrNull(selectedSeasonIndex)?.second
                        ?.takeIf { it.isNotBlank() }
                        ?: "${season?.episodes?.size ?: 0} episodes"
                            .takeIf { !seasonTitle.contains("episode", ignoreCase = true) },
                )
                season?.episodes?.forEach { episode ->
                    FlixEpisodeRow(
                        seasonNumber = season.seasonNumber,
                        episode = episode,
                        onPlay = onPlayEpisode,
                        onDownload = onDownloadEpisode,
                    )
                }
            }
        }

        item("comments") {
            Spacer(Modifier.height(FlixDimen.sectionGap))
            FlixSectionHeader(title = "Comments", actionLabel = "${comments.size}")
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding)) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { commentDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text("Add a comment", color = FlixColor.textTertiary, fontSize = FlixType.bodySm)
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodySm,
                    ),
                    shape = RoundedCornerShape(FlixDimen.radiusSm),
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = FlixDimen.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (markSpoiler) "Spoiler marked" else "Mark as spoiler",
                        color = if (markSpoiler) accent.primary else FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .clickable { markSpoiler = !markSpoiler }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (commentDraft.isNotBlank()) {
                                onPostComment(commentDraft.trim(), markSpoiler)
                                commentDraft = ""
                                markSpoiler = false
                            }
                        },
                        enabled = commentDraft.isNotBlank(),
                        shape = RoundedCornerShape(FlixDimen.radiusSm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.primary,
                            contentColor = accent.onPrimary,
                        ),
                    ) {
                        Text("Post", fontWeight = FontWeight.Bold, fontSize = FlixType.bodySm)
                    }
                }
                Spacer(Modifier.height(FlixDimen.s3))
                comments.forEach { comment ->
                    val hidden = comment.hasSpoiler && comment.id !in revealedSpoilers
                    Column(Modifier.fillMaxWidth().padding(bottom = FlixDimen.s3)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                comment.author,
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodySm,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.width(FlixDimen.s2))
                            Text(comment.timestamp, color = FlixColor.textTertiary, fontSize = FlixType.micro)
                            Spacer(Modifier.weight(1f))
                            Text("♥ ${comment.likes}", color = FlixColor.textTertiary, fontSize = FlixType.micro)
                        }
                        Spacer(Modifier.height(2.dp))
                        if (hidden) {
                            Text(
                                text = "Spoiler hidden — tap to reveal",
                                color = accent.primary,
                                fontSize = FlixType.bodySm,
                                modifier = Modifier.clickable { revealedSpoilers = revealedSpoilers + comment.id },
                            )
                        } else {
                            Text(comment.body, color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
                        }
                        Spacer(Modifier.height(FlixDimen.s2))
                        HorizontalDivider(color = FlixColor.border)
                    }
                }
            }
        }

        item("recommendations") {
            FlixMediaRow(
                title = "More like this",
                items = recommendations,
                onItem = onOpenRecommendation,
            )
        }
    }

    if (showQualitySheet) {
        val sheetState = rememberModalBottomSheetState()
        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            sheetState = sheetState,
            containerColor = FlixColor.card,
        ) {
            Column(Modifier.fillMaxWidth().padding(FlixDimen.s4)) {
                Text(
                    "Download ${title.title}",
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.titleSm,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(FlixDimen.s3))
                (downloadQualities.ifEmpty { listOf("Auto · Best available") }).forEach { quality ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FlixDimen.radiusSm))
                            .clickable {
                                onDownloadQuality(quality, 0)
                                showQualitySheet = false
                                onNotify("Queued download: $quality")
                            }
                            .padding(vertical = FlixDimen.s3, horizontal = FlixDimen.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, tint = FlixColor.textSecondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(FlixDimen.s3))
                        Text(quality, color = FlixColor.textPrimary, fontSize = FlixType.bodyMd, modifier = Modifier.weight(1f))
                        Icon(Icons.Filled.Check, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(FlixDimen.s6))
            }
        }

        if (showCastSheet) {
            ModalBottomSheet(
                onDismissRequest = { showCastSheet = false },
                sheetState = rememberModalBottomSheetState(),
                containerColor = FlixColor.card,
            ) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding)
                        .padding(bottom = FlixDimen.s8),
                    verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                ) {
                    Text(
                        "Cast and crew",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.Bold,
                    )
                    LazyColumn(Modifier.heightIn(max = 420.dp)) {
                        val castRows: List<Pair<String, String>> = if (staff.isNotEmpty()) {
                            staff.map { it.name to it.role }
                        } else {
                            title.cast.map { it.name to it.role }
                        }
                        items(castRows, key = { it.first + it.second }) { (memberName, memberRole) ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = FlixDimen.s1),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    memberName,
                                    color = FlixColor.textPrimary,
                                    fontSize = FlixType.bodySm,
                                    modifier = Modifier.weight(1f),
                                )
                                if (memberRole.isNotBlank()) {
                                    Text(
                                        memberRole,
                                        color = FlixColor.textTertiary,
                                        fontSize = FlixType.caption,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlixScrimIcon(
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(FlixDimen.minTouch)
            .clip(RoundedCornerShape(FlixDimen.radiusMd))
            .background(FlixColor.scrim),
    ) { icon() }
}

@Composable
private fun FlixActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    Column(
        Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(FlixDimen.radiusSm))
            .clickable(onClick = onClick)
            .padding(vertical = FlixDimen.s1),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent.primary else FlixColor.textSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = if (active) accent.primary else FlixColor.textTertiary,
            fontSize = FlixType.micro,
            maxLines = 1,
        )
    }
}

@Composable
private fun FlixEpisodeRow(
    seasonNumber: Int,
    episode: EpisodeItem,
    onPlay: (Int, EpisodeItem) -> Unit,
    onDownload: (Int, EpisodeItem) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable { onPlay(seasonNumber, episode) }
            .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(FlixDimen.radiusSm))
                .background(FlixColor.raised),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = episode.number.toString(),
                color = FlixColor.textSecondary,
                fontSize = FlixType.bodySm,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(FlixDimen.s3))
        Column(Modifier.weight(1f)) {
            Text(
                text = episode.title,
                color = FlixColor.textPrimary,
                fontSize = FlixType.bodyMd,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = MetaLine.join(episode.duration, ByteSize.fromMbOrNull(episode.sizeMb)),
                color = FlixColor.textTertiary,
                fontSize = FlixType.caption,
                maxLines = 1,
            )
        }
        IconButton(onClick = { onDownload(seasonNumber, episode) }) {
            Icon(Icons.Filled.Download, contentDescription = "Download episode", tint = FlixColor.textSecondary)
        }
        IconButton(onClick = { onPlay(seasonNumber, episode) }) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Play episode", tint = LocalAccentTheme.current.primary)
        }
    }
}
