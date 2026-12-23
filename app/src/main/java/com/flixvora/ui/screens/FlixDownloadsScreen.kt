package com.flixvora.ui.screens

import com.flixvora.core.MetaLine
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.flixvora.data.DownloadStatus
import com.flixvora.data.DownloadTask
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.glassControl
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.Sfx
import com.flixvora.ui.design.bounceClickable
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.design.PillTabs
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.LocalFlixHaze
import com.flixvora.ui.design.flixBlurSource
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.core.ByteSize
import com.flixvora.R
import com.flixvora.core.TextPlural

private const val STORAGE_BUDGET_MB = 8192

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlixDownloadsScreen(
    uiState: FlixvoraUiState,
    onToggleTaskStatus: (String) -> Unit,
    onRemoveTask: (String) -> Unit,
    onClearAll: () -> Unit,
    onPlayTask: (String) -> Unit,
    onBrowse: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    var tab by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf(setOf<String>()) }

    // A failure is not "downloading": it used to sit in that tab and be counted by its badge, so
    // the only red row on screen was filed under a heading that said everything was in progress.
    val failed = uiState.safeDownloads.filter { it.status == DownloadStatus.FAILED }
    val downloading = uiState.safeDownloads.filter {
        it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.FAILED
    }
    val completed = uiState.safeDownloads.filter { it.status == DownloadStatus.COMPLETED }
        .sortedWith(compareBy({ it.title }, { it.subtitle }))
    val buckets = buildList {
        add("Downloading" to downloading)
        if (failed.isNotEmpty()) add("Failed" to failed)
        add("Completed" to completed)
    }
    val activeTab = tab.coerceIn(0, buckets.lastIndex)
    val activeBucket = buckets[activeTab].first
    val visible = buckets[activeTab].second
    val usedMb = uiState.safeDownloads.sumOf { task ->
        if (task.status == DownloadStatus.COMPLETED) task.sizeMb else task.sizeMb * task.progress / 100
    }
    val usedFraction = (usedMb.toFloat() / STORAGE_BUDGET_MB).coerceIn(0f, 1f)
    LaunchedEffect(uiState.safeDownloads) {
        val ids = uiState.safeDownloads.map { it.id }.toSet()
        if (selected.any { it !in ids }) selected = selected.intersect(ids)
    }
    val selectionMode = selected.isNotEmpty()
    var confirmClearAll by remember { mutableStateOf(false) }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text(stringResource(R.string.delete_all_downloads), color = FlixColor.textPrimary) },
            text = {
                Text(stringResource(R.string.every_downloaded_file_is_deleted_from_this_devic),
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.bodySm
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmClearAll = false
                    onClearAll()
                }) { Text(stringResource(R.string.delete), color = FlixColor.error, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) { Text(stringResource(R.string.cancel), color = FlixColor.textSecondary) }
            },
            containerColor = FlixColor.card
        )
    }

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
        item("title") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectionMode) {
                    Text(
                        "${selected.size} selected",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleMd,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = {
                        selected.forEach { id ->
                            val task = uiState.safeDownloads.firstOrNull { it.id == id }
                            if (task?.status != DownloadStatus.PAUSED) onToggleTaskStatus(id)
                        }
                        selected = emptySet()
                    }) {
                        Text(stringResource(R.string.pause), color = FlixColor.textSecondary, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                    TextButton(onClick = {
                        selected.forEach { onRemoveTask(it) }
                        selected = emptySet()
                    }) {
                        Text(stringResource(R.string.delete), color = FlixColor.error, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = { selected = emptySet() }) {
                        Icon(Icons.Filled.Close, contentDescription = "Cancel selection", tint = FlixColor.textSecondary)
                    }
                } else {
                    Text(stringResource(R.string.downloads),
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleLg,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f),
                    )
                    if (!uiState.networkOnline) {
                        Icon(Icons.Filled.WifiOff, contentDescription = "Offline", tint = FlixColor.warning, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        if (!selectionMode) {
            item("tabs") {
                PillTabs(
                    items = buckets.map { "${it.first} (${it.second.size})" },
                    selected = activeTab.coerceIn(0, buckets.lastIndex.coerceAtLeast(0)),
                    onSelect = { tab = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding)
                        .padding(bottom = FlixDimen.s3),
                )
            }

            item("storage") {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s4),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.storage),
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.bodyMd,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "$usedMb MB of ${STORAGE_BUDGET_MB / 1024} GB",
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
                        // Material 3's default stop dot reads as a stray green dot on this dark
                        // surface, especially on a 4dp track.
                        drawStopIndicator = {},
                    )
                    if (usedFraction > 0.9f) {
                        Spacer(Modifier.height(FlixDimen.s1))
                        Text(stringResource(R.string.storage_almost_full_delete_a_few_titles),
                            color = FlixColor.warning,
                            fontSize = FlixType.caption,
                        )
                    }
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
                        when (activeBucket) {
                            "Failed" -> "No failed downloads"
                            "Completed" -> "No completed downloads"
                            else -> "Nothing downloading"
                        },
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(FlixDimen.s2))
                    Text(
                        when (activeBucket) {
                            "Failed" -> "Failed transfers land here; tap one to retry it."
                            "Completed" -> "Finished downloads land here for offline playback."
                            else -> "Pick a title and choose Download to queue it."
                        },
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
                    ) { Text(stringResource(R.string.browse_catalogue), fontWeight = FontWeight.Bold) }
                }
            }
        } else {
            itemsIndexed(visible, key = { _, task -> task.id }) { index, task ->
                val isSelected = task.id in selected
                val isCompletedTab = activeBucket == "Completed"
                val startsSeries = isCompletedTab && (index == 0 || visible[index - 1].titleId != task.titleId)
                val seriesTasks = if (isCompletedTab) visible.filter { it.titleId == task.titleId } else emptyList()
                Column {
                    // One episode-less download already prints its own title in the row, so the
                    // group header only earns its place when it really groups several episodes.
                    if (startsSeries && seriesTasks.size > 1) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = FlixDimen.screenPadding,
                                    end = FlixDimen.screenPadding,
                                    top = FlixDimen.s3,
                                    bottom = FlixDimen.s1,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                task.title,
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodySm,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                if (seriesTasks.size > 1) {
                                    TextPlural.count(seriesTasks.size, "episode") +
                                        " · " + ByteSize.fromMb(seriesTasks.sumOf { it.sizeMb })
                                } else {
                                    ByteSize.fromMb(task.sizeMb)
                                },
                                color = FlixColor.textTertiary,
                                fontSize = FlixType.caption,
                            )
                        }
                    }
                    SwipeableDownloadRow(
                        task = task,
                        selected = isSelected,
                        onClick = {
                            if (selectionMode) {
                                selected = if (isSelected) selected - task.id else selected + task.id
                            } else if (task.status == DownloadStatus.COMPLETED) {
                                onPlayTask(task.id)
                            } else {
                                onToggleTaskStatus(task.id)
                            }
                        },
                        onLongClick = {
                            selected = if (isSelected) selected - task.id else selected + task.id
                        },
                        onToggle = { onToggleTaskStatus(task.id) },
                        onRemove = { onRemoveTask(task.id) },
                    )
                }
            }
            item("batch") {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s4),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        TextPlural.count(uiState.safeDownloads.size, "task") + " · " +
                            ByteSize.fromMb(uiState.safeDownloads.sumOf { it.sizeMb }) + " reserved",
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        modifier = Modifier.weight(1f),
                    )
                    if (!selectionMode) {
                        TextButton(onClick = { confirmClearAll = true }) {
                            Text(stringResource(R.string.delete_all), color = FlixColor.error, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableDownloadRow(
    task: DownloadTask,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: () -> Unit,
    onRemove: () -> Unit,
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onRemove()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s1)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(FlixColor.error.copy(alpha = 0.18f))
                    .padding(end = FlixDimen.s4),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete download", tint = FlixColor.error)
            }
        },
    ) {
        DownloadCard(task, selected, onClick, onLongClick, onToggle)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DownloadCard(
    task: DownloadTask,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggle: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    val feedback = LocalFeedback.current
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s1)
            .height(88.dp)
            .clip(RoundedCornerShape(FlixDimen.radiusMd))
            .background(if (selected) FlixColor.raised else FlixColor.card)
            .border(
                if (selected) 1.dp else 0.dp,
                if (selected) accent.primary else FlixColor.card,
                RoundedCornerShape(FlixDimen.radiusMd),
            )
            .combinedClickable(
                onClick = {
                    feedback.play(Sfx.TAP)
                    feedback.haptic(FlixHaptic.LIGHT)
                    onClick()
                },
                // Entering multi-select is a heavier, longer press: the buzz says so.
                onLongClick = {
                    feedback.haptic(FlixHaptic.HEAVY)
                    onLongClick()
                },
            )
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
                .glassControl(shape = RoundedCornerShape(FlixDimen.radiusSm)),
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
                MetaLine.join(task.quality, ByteSize.fromMbOrNull(task.sizeMb)),
                color = FlixColor.textTertiary,
                fontSize = FlixType.caption,
                maxLines = 1,
            )
            Spacer(Modifier.height(FlixDimen.s1))
            when (task.status) {
                DownloadStatus.COMPLETED -> Text(
                    // The container was a silent surprise: a .ts file answered a 1080p MP4
                    // request, so say what the file actually is.
                    if (task.subtitle.isBlank()) "Ready to play offline" else "Ready to play offline · ${task.subtitle.removeSuffix(" file")}",
                    color = accent.primary,
                    fontSize = FlixType.caption,
                    fontWeight = FontWeight.SemiBold,
                )
                DownloadStatus.PAUSED -> Text(
                    // A task parked by the Wi-Fi-only gate is not a user pause; saying "Paused"
                    // without the reason is what made downloads look silently broken.
                    if (task.failureReason != null) {
                        "${task.failureReason} · tap to download now"
                    } else {
                        "Paused · ${task.progress}%"
                    },
                    color = FlixColor.warning,
                    fontSize = FlixType.caption,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                DownloadStatus.FAILED -> Text(
                    task.failureReason?.let { "Failed: $it · tap to retry" } ?: "Failed · tap to retry",
                    color = FlixColor.error,
                    fontSize = FlixType.caption,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                DownloadStatus.DOWNLOADING -> Row(verticalAlignment = Alignment.CenterVertically) {
                    LinearProgressIndicator(
                        progress = { task.progress / 100f },
                        color = accent.primary,
                        trackColor = FlixColor.border,
                        modifier = Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(FlixDimen.radiusXs)),
                        drawStopIndicator = {},
                    )
                    Spacer(Modifier.width(FlixDimen.s2))
                    Text("${task.progress}%", color = FlixColor.textSecondary, fontSize = FlixType.micro)
                }
            }
        }
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = "Selected",
                tint = accent.primary,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(FlixDimen.s1))
        }
        IconButton(onClick = { if (task.status == DownloadStatus.COMPLETED) onClick() else onToggle() }) {
            Icon(
                imageVector = when (task.status) {
                    DownloadStatus.DOWNLOADING -> Icons.Filled.Pause
                    DownloadStatus.PAUSED -> Icons.Filled.PlayArrow
                    DownloadStatus.COMPLETED -> Icons.Filled.PlayArrow
                    DownloadStatus.FAILED -> Icons.Filled.Refresh
                },
                contentDescription = when (task.status) {
                    DownloadStatus.DOWNLOADING -> "Pause"
                    DownloadStatus.PAUSED -> "Resume"
                    DownloadStatus.COMPLETED -> "Play"
                    DownloadStatus.FAILED -> "Retry"
                },
                tint = accent.primary,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}
