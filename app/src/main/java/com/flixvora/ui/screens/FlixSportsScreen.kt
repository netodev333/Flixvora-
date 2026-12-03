package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.flixvora.data.model.SportMatch
import com.flixvora.data.model.SportNewsItem
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.theme.LocalAccentTheme

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FlixSportsScreen(
    matches: List<SportMatch>,
    news: List<SportNewsItem>,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayMatch: (SportMatch) -> Unit,
    onOpenNews: (SportNewsItem) -> Unit,
    onOpenLeagues: () -> Unit = {},
    matchDetails: Map<String, Map<String, String>> = emptyMap(),
    onOpenMatchDetail: (String) -> Unit = {},
) {
    val accent = LocalAccentTheme.current
    var showNews by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<SportMatch?>(null) }
    LaunchedEffect(detail?.id) {
        detail?.id?.takeIf { it.isNotBlank() }?.let(onOpenMatchDetail)
    }

    Column(Modifier.fillMaxSize().background(FlixColor.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = FlixDimen.s1, vertical = FlixDimen.s2),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = FlixColor.textPrimary)
            }
            Text(stringResource(R.string.sports),
                color = FlixColor.textPrimary,
                fontSize = FlixType.titleMd,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            if (isLoading) CircularProgressIndicator(
                color = accent.primary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
        }

        Row(
            modifier = Modifier.padding(horizontal = FlixDimen.screenPadding),
            horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
        ) {
            SegmentChip("Matches", !showNews, accent.primary) { showNews = false }
            SegmentChip("News", showNews, accent.primary) { showNews = true }
            SegmentChip("Leagues", false, accent.primary) { onOpenLeagues() }
        }

        when {
            isLoading && matches.isEmpty() && news.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(color = accent.primary) }

            showNews -> {
                if (news.isEmpty()) {
                    FlixStateMessage(
                        title = "No sports news",
                        message = error ?: "Nothing has been published right now.",
                        actionLabel = "Retry",
                        onAction = onRetry,
                        modifier = Modifier.padding(top = FlixDimen.s12),
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = FlixDimen.screenPadding,
                            end = FlixDimen.screenPadding,
                            top = FlixDimen.s4,
                            bottom = FlixDimen.s12,
                        ),
                        verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
                    ) {
                        items(news, key = { it.id.ifBlank { it.title } }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(FlixColor.card)
                                    .clickable { onOpenNews(item) }
                                    .padding(FlixDimen.s3),
                                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s3),
                            ) {
                                AsyncImage(
                                    model = item.cover?.url,
                                    contentDescription = item.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 104.dp, height = 68.dp)
                                        .clip(RoundedCornerShape(10.dp)),
                                )
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        item.title,
                                        color = FlixColor.textPrimary,
                                        fontSize = FlixType.bodySm,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (item.summary.isNotBlank()) {
                                        Text(
                                            item.summary,
                                            color = FlixColor.textSecondary,
                                            fontSize = FlixType.caption,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                if (matches.isEmpty()) {
                    FlixStateMessage(
                        title = "No matches scheduled",
                        message = error ?: "Check back closer to kick-off.",
                        actionLabel = "Retry",
                        onAction = onRetry,
                        modifier = Modifier.padding(top = FlixDimen.s12),
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(
                            start = FlixDimen.screenPadding,
                            end = FlixDimen.screenPadding,
                            top = FlixDimen.s4,
                            bottom = FlixDimen.s12,
                        ),
                        verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
                    ) {
                        items(matches, key = { it.id }) { match ->
                            val isLive = match.status.equals("live", true) ||
                                match.status.equals("playing", true)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(FlixColor.card)
                                    .border(
                                        1.dp,
                                        if (isLive) accent.primary.copy(alpha = 0.5f) else FlixColor.border,
                                        RoundedCornerShape(14.dp),
                                    )
                                    .clickable { detail = match }
                                    .padding(FlixDimen.s3),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s3),
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        match.league.ifBlank { "Live sport" },
                                        color = FlixColor.textSecondary,
                                        fontSize = FlixType.caption,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    TeamRow(match)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        if (isLive) {
                                            Box(
                                                Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(FlixColor.error)
                                            )
                                            Text(stringResource(R.string.live),
                                                color = FlixColor.error,
                                                fontSize = FlixType.micro,
                                                fontWeight = FontWeight.ExtraBold,
                                            )
                                        }
                                        Text(
                                            match.timeDesc.ifBlank { match.startTime },
                                            color = FlixColor.textSecondary,
                                            fontSize = FlixType.caption,
                                        )
                                    }
                                }
                                Icon(
                                    Icons.Filled.PlayArrow,
                                    contentDescription = "Watch",
                                    tint = accent.primary,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    detail?.let { match ->
        ModalBottomSheet(
            onDismissRequest = { detail = null },
            sheetState = rememberModalBottomSheetState(),
            containerColor = FlixColor.card,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding)
                    .padding(bottom = FlixDimen.s8),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
            ) {
                Text(
                    match.league.ifBlank { "Live sport" },
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.caption,
                )
                TeamRow(match)
                listOfNotNull(
                    match.timeDesc.takeIf { it.isNotBlank() }?.let { "Kick-off: $it" },
                    match.status.takeIf { it.isNotBlank() }?.let { "Status: $it" },
                    match.startTime.takeIf { it.isNotBlank() }?.let { "Starts: $it" },
                ).forEach { line ->
                    Text(line, color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
                }
                val live = matchDetails[match.id].orEmpty()
                    .filterKeys { it !in setOf("timeDesc", "status", "startTime") }
                if (live.isNotEmpty()) {
                    Text(stringResource(R.string.from_the_match_feed),
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.Bold,
                    )
                    live.entries.take(8).forEach { (key, value) ->
                        Text(
                            "${key.replaceFirstChar { it.uppercase() }}: $value",
                            color = FlixColor.textSecondary,
                            fontSize = FlixType.bodySm,
                        )
                    }
                } else if (match.status.isNotBlank() && !match.status.equals("live", true)) {
                    Text(stringResource(R.string.scores_and_line_ups_are_not_published_by_this_fe),
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                    )
                }
                Button(
                    onClick = {
                        detail = null
                        onPlayMatch(match)
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = accent.onPrimary)
                    Spacer(Modifier.width(FlixDimen.s2))
                    Text(stringResource(R.string.watch_stream), color = accent.onPrimary, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun TeamRow(match: SportMatch) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
    ) {
        listOfNotNull(match.team1, match.team2).forEachIndexed { index, team ->
            AsyncImage(
                model = team.avatar,
                contentDescription = team.name,
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(FlixColor.raised),
            )
            Text(
                team.name,
                color = FlixColor.textPrimary,
                fontSize = FlixType.bodySm,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false),
            )
            if (index == 0 && match.team2 != null) {
                Text("vs", color = FlixColor.textSecondary, fontSize = FlixType.caption)
            }
        }
    }
}

@Composable
private fun SegmentChip(label: String, selected: Boolean, accent: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (selected) accent else FlixColor.card)
            .clickable(onClick = onClick)
            .padding(horizontal = FlixDimen.s4, vertical = 7.dp),
    ) {
        Text(
            label,
            color = if (selected) FlixColor.bg else FlixColor.textSecondary,
            fontSize = FlixType.caption,
            fontWeight = FontWeight.Bold,
        )
    }
}
