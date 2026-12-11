package com.flixvora.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.Sfx
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.FlixScreenBar
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.state.HistoryRow
import com.flixvora.ui.theme.LocalAccentTheme
import java.util.concurrent.TimeUnit
import com.flixvora.R
import com.flixvora.core.TextPlural

@Composable
fun FlixHistoryScreen(
    uiState: FlixvoraUiState,
    onOpenSubject: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
    onBrowse: () -> Unit,
    onBack: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    val rows = uiState.historyRows
    var confirmClear by remember { mutableStateOf(false) }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_watch_history), color = FlixColor.textPrimary) },
            text = {
                Text(stringResource(R.string.this_removes_every_resume_point_and_continue_wat),
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.bodySm
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClear = false
                    onClearAll()
                }) { Text(stringResource(R.string.clear), color = FlixColor.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel), color = FlixColor.textSecondary) }
            },
            containerColor = FlixColor.card
        )
    }

    Column(Modifier.fillMaxSize().background(FlixColor.bg)) {
        FlixScreenBar(
            title = stringResource(R.string.watch_history),
            subtitle = TextPlural.count(rows.size, "title") + " in history",
            onBack = onBack,
            actions = {
                if (rows.isNotEmpty()) {
                    TextButton(onClick = { confirmClear = true }) {
                        Text(stringResource(R.string.clear_all), color = FlixColor.error, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                }
            },
        )

        if (rows.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(FlixDimen.s8),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.nothing_watched_yet), color = FlixColor.textPrimary, fontSize = FlixType.titleSm, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(FlixDimen.s2))
                Text(stringResource(R.string.playback_progress_is_saved_here_after_10_seconds),
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.bodySm,
                )
                Spacer(Modifier.height(FlixDimen.s4))
                Button(
                    onClick = onBrowse,
                    shape = RoundedCornerShape(FlixDimen.radiusSm),
                    colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = accent.onPrimary),
                ) { Text(stringResource(R.string.browse_catalogue), fontWeight = FontWeight.Bold) }
            }
            return@Column
        }

        LazyColumn(
            contentPadding = PaddingValues(start = FlixDimen.screenPadding, end = FlixDimen.screenPadding, bottom = FlixDimen.overlayBottom(LocalBottomBarSpace.current)),
            verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
        ) {
            items(rows, key = { it.id }) { row ->
                HistoryCard(
                    row = row,
                    onOpen = { onOpenSubject(row.subjectId) },
                    onRemove = { onRemove(row.id) },
                )
            }
        }
    }
}

@Composable
private fun HistoryCard(row: HistoryRow, onOpen: () -> Unit, onRemove: () -> Unit) {
    val accent = LocalAccentTheme.current
    val feedback = LocalFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .height(88.dp)
            .glassControl(shape = RoundedCornerShape(FlixDimen.radiusMd))
            .clickable {
                feedback.play(Sfx.TAP)
                feedback.haptic(FlixHaptic.LIGHT)
                onOpen()
            }
            .padding(FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .height(72.dp)
                .width(48.dp)
                .glassControl(shape = RoundedCornerShape(FlixDimen.radiusSm)),
        ) {
            AsyncImage(
                model = row.posterUrl,
                contentDescription = row.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .height(3.dp)
                    .background(FlixColor.border),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth(row.percent / 100f)
                        .height(3.dp)
                        .background(accent.primary),
                )
            }
        }
        Spacer(Modifier.width(FlixDimen.s3))
        Column(Modifier.weight(1f)) {
            Text(
                row.title,
                color = FlixColor.textPrimary,
                fontSize = FlixType.bodyMd,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                buildString {
                    if (row.isTvShow && row.season > 0) append("S${row.season} · Ep${row.episode} · ")
                    append("${row.percent}% watched")
                },
                color = FlixColor.textTertiary,
                fontSize = FlixType.caption,
                maxLines = 1,
            )
            Spacer(Modifier.height(FlixDimen.s1))
            LinearProgressIndicator(
                progress = { row.percent / 100f },
                color = accent.primary,
                trackColor = FlixColor.border,
                modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(FlixDimen.radiusXs)),
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(2.dp))
            Text(
                relativeTime(row.updatedAt),
                color = FlixColor.textTertiary,
                fontSize = FlixType.micro,
            )
        }
        IconButton(onClick = onOpen, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Resume", tint = accent.primary, modifier = Modifier.size(20.dp))
        }
        IconButton(onClick = onRemove, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Filled.Delete, contentDescription = "Remove from history", tint = FlixColor.textTertiary, modifier = Modifier.size(18.dp))
        }
    }
}

private fun relativeTime(timestamp: Long): String {
    val diff = (System.currentTimeMillis() - timestamp).coerceAtLeast(0)
    val minutes = TimeUnit.MILLISECONDS.toMinutes(diff)
    val hours = TimeUnit.MILLISECONDS.toHours(diff)
    val days = TimeUnit.MILLISECONDS.toDays(diff)
    return when {
        minutes < 1 -> "just now"
        minutes < 60 -> "$minutes min ago"
        hours < 24 -> "$hours h ago"
        days < 7 -> "$days d ago"
        else -> "${days / 7} w ago"
    }
}
