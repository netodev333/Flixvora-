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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.WifiOff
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
import coil.compose.AsyncImage
import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.LocalAccentTheme

private const val STORAGE_BUDGET_MB = 8192

@Composable
fun FlixDownloadsScreen(
    uiState: FlixvoraUiState,
    onToggleTaskStatus: (String) -> Unit,
    onRemoveTask: (String) -> Unit,
    onClearAll: () -> Unit,
    onBrowse: () -> Unit,
    onToggleNetwork: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    var tab by remember { mutableStateOf(0) }

    val downloading = uiState.downloads.filter { it.status != DownloadStatus.COMPLETED }
    val completed = uiState.downloads.filter { it.status == DownloadStatus.COMPLETED }
    val visible = if (tab == 0) downloading else completed
    val usedMb = uiState.downloads.sumOf { task ->
        if (task.status == DownloadStatus.COMPLETED) task.sizeMb else task.sizeMb * task.progress / 100
    }
    val usedFraction = (usedMb.toFloat() / STORAGE_BUDGET_MB).coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(FlixColor.bg),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item("title") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Downloads",
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.titleLg,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                )
                if (!uiState.networkOnline) {
                    IconButton(onClick = onToggleNetwork) {
                        Icon(Icons.Filled.WifiOff, contentDescription = "Offline", tint = FlixColor.warning)
                    }
                }
            }
        }

        item("tabs") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                FlixSegment(
                    label = "Downloading (${downloading.size})",
                    selected = tab == 0,
                    onClick = { tab = 0 },
                )
                FlixSegment(
                    label = "Completed (${completed.size})",
                    selected = tab == 1,
                    onClick = { tab = 1 },
                )
            }
        }

        item("storage") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s4),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Storage",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodyMd,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${usedMb} MB of ${STORAGE_BUDGET_MB / 1024} GB",
                        color = if (usedFraction > 0.9f) FlixColor.warning else FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                    )
                }
                Spacer(Modifier.height(FlixDimen.s2))
                LinearProgressIndicator(
                    progress = { usedFraction },
                    color = if (usedFraction > 0.9f) FlixColor.warning else accent.primary,
                    trackColor = FlixColor.raised,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(FlixDimen.radiusXs)),
                )
                if (usedFraction > 0.9f) {
                    Spacer(Modifier.height(FlixDimen.s1))
                    Text(
                        "Storage almost full — delete a few titles",
                        color = FlixColor.warning,
                        fontSize = FlixType.caption,
                    )
                }
            }
        }

        if (visible.isEmpty()) {
            item("empty") {
                Column(
                    Modifier.fillMaxWidth().padding(FlixDimen.s8),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        if (tab == 0) "Nothing downloading" else "No completed downloads",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(FlixDimen.s2))
                    Text(
                        if (tab == 0) "Pick a title and choose Download to queue it." else "Finished downloads land here for offline playback.",
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.bodySm,
                    )
                    Spacer(Modifier.height(FlixDimen.s4))
                    Button(
                        onClick = onBrowse,
                        shape = RoundedCornerShape(FlixDimen.radiusSm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.primary,
                            contentColor = accent.onPrimary,
                        ),
                    ) { Text("Browse catalogue", fontWeight = FontWeight.Bold) }
                }
            }
        } else {
            items(visible, key = { it.id }) { task ->
                FlixDownloadCard(
                    task = task,
                    onToggle = { onToggleTaskStatus(task.id) },
                    onRemove = { onRemoveTask(task.id) },
                )
            }
            item("batch") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${uiState.downloads.size} tasks · ${uiState.downloads.sumOf { it.sizeMb }} MB reserved",
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = onClearAll) {
                        Text("Delete all", color = FlixColor.error, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun FlixSegment(label: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentTheme.current
    Text(
        text = label,
        color = if (selected) accent.onPrimary else FlixColor.textSecondary,
        fontSize = FlixType.bodySm,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(FlixDimen.pill))
            .background(if (selected) accent.primary else FlixColor.raised)
            .border(
                1.dp,
                if (selected) accent.primary else FlixColor.border,
                RoundedCornerShape(FlixDimen.pill),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun FlixDownloadCard(
    task: DownloadTask,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s1)
            .height(88.dp)
            .clip(RoundedCornerShape(FlixDimen.radiusMd))
            .background(FlixColor.card)
            .padding(FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = task.posterUrl,
            contentDescription = task.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .height(72.dp)
                .width(48.dp)
                .clip(RoundedCornerShape(FlixDimen.radiusSm))
                .background(FlixColor.raised),
        )
        Spacer(Modifier.width(FlixDimen.s3))
        Column(Modifier.weight(1f)) {
            Text(
                task.title,
                color = FlixColor.textPrimary,
                fontSize = FlixType.bodyMd,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(task.quality, "${task.sizeMb} MB").filter { it.isNotBlank() }.joinToString(" · "),
                color = FlixColor.textTertiary,
                fontSize = FlixType.caption,
                maxLines = 1,
            )
            Spacer(Modifier.height(FlixDimen.s1))
            when (task.status) {
                DownloadStatus.COMPLETED -> Text(
                    "Ready to play offline",
                    color = accent.primary,
                    fontSize = FlixType.caption,
                    fontWeight = FontWeight.SemiBold,
                )
                DownloadStatus.PAUSED -> Text(
                    "Paused · ${task.progress}%",
                    color = FlixColor.warning,
                    fontSize = FlixType.caption,
                )
                DownloadStatus.DOWNLOADING -> Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { task.progress / 100f },
                        color = accent.primary,
                        trackColor = FlixColor.border,
                        modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(FlixDimen.radiusXs)),
                    )
                    Spacer(Modifier.width(FlixDimen.s2))
                    Text("${task.progress}%", color = FlixColor.textSecondary, fontSize = FlixType.micro)
                }
            }
        }
        Spacer(Modifier.width(FlixDimen.s1))
        IconButton(onClick = onToggle) {
            Icon(
                imageVector = when (task.status) {
                    DownloadStatus.DOWNLOADING -> Icons.Filled.Pause
                    DownloadStatus.PAUSED -> Icons.Filled.PlayArrow
                    DownloadStatus.COMPLETED -> Icons.Filled.CheckCircle
                },
                contentDescription = when (task.status) {
                    DownloadStatus.DOWNLOADING -> "Pause"
                    DownloadStatus.PAUSED -> "Resume"
                    DownloadStatus.COMPLETED -> "Completed"
                },
                tint = accent.primary,
                modifier = Modifier.size(22.dp),
            )
        }
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Filled.Delete,
                contentDescription = "Remove download",
                tint = FlixColor.textTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
