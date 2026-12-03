package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items as lazyRowItems
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.flixvora.core.MetaLine
import com.flixvora.data.MediaTitle
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.theme.LocalAccentTheme

/**
 * Paged grid for one server tab (Movies, Short dramas, Music videos, Education …).
 * Rows come straight from `category/{tabId}` so the same screen powers every
 * content family MovieBox publishes.
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FlixBrowseScreen(
    title: String,
    items: List<MediaTitle>,
    isLoading: Boolean,
    hasMore: Boolean,
    error: String? = null,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetail: (MediaTitle) -> Unit,
) {
    val accent = LocalAccentTheme.current
    val gridState = rememberLazyGridState()

    var showFilters by remember { mutableStateOf(false) }
    var genreFilter by remember { mutableStateOf<String?>(null) }
    var yearFilter by remember { mutableStateOf<Int?>(null) }
    var sortMode by remember { mutableStateOf(BrowseSort.RECOMMENDED) }

    val genres = remember(items) { items.flatMap { it.genres }.filter { it.isNotBlank() }.distinct().take(14) }
    val years = remember(items) { items.map { it.year }.filter { it > 0 }.distinct().sortedDescending().take(12) }
    val visibleItems = remember(items, genreFilter, yearFilter, sortMode) {
        val filtered = items.filter { item ->
            (genreFilter == null || item.genres.any { it.equals(genreFilter, true) }) &&
                (yearFilter == null || item.year == yearFilter)
        }
        when (sortMode) {
            BrowseSort.RECOMMENDED -> filtered
            BrowseSort.RATING -> filtered.sortedByDescending { it.rating.toFloatOrNull() ?: 0f }
            BrowseSort.NEWEST -> filtered.sortedByDescending { it.year }
        }
    }
    val activeFilters = listOfNotNull(genreFilter, yearFilter?.toString()).size

    val nearEnd by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= visibleItems.size - 6
        }
    }
    LaunchedEffect(nearEnd, hasMore, isLoading) {
        if (nearEnd && hasMore && !isLoading) onLoadMore()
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
            Text(
                title,
                color = FlixColor.textPrimary,
                fontSize = FlixType.titleMd,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = { showFilters = true }) {
                Icon(Icons.Filled.Tune, contentDescription = "Filters", tint = FlixColor.textPrimary)
            }
            if (activeFilters > 0) {
                Text(
                    text = "$activeFilters",
                    color = accent.onPrimary,
                    fontSize = FlixType.micro,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(accent.primary)
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                )
            }
        }

        when {
            items.isEmpty() && isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent.primary)
            }

            items.isEmpty() && error != null -> FlixStateMessage(
                title = "Could not load this section",
                message = error,
                actionLabel = "Retry",
                onAction = onRetry,
                modifier = Modifier.padding(top = FlixDimen.s12),
            )

            items.isEmpty() -> FlixStateMessage(
                title = "Nothing here yet",
                message = "This section has no titles right now.",
                actionLabel = "Retry",
                onAction = onRetry,
                modifier = Modifier.padding(top = FlixDimen.s12),
            )

            visibleItems.isEmpty() -> FlixStateMessage(
                title = "No match",
                message = "No title in this section matches the selected filters.",
                actionLabel = "Clear filters",
                onAction = {
                    genreFilter = null
                    yearFilter = null
                },
                modifier = Modifier.padding(top = FlixDimen.s12),
            )

            else -> LazyVerticalGrid(
                state = gridState,
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(
                    start = FlixDimen.screenPadding,
                    end = FlixDimen.screenPadding,
                    bottom = FlixDimen.s12,
                    top = FlixDimen.s2,
                ),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
            ) {
                items(visibleItems, key = { it.id }) { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDetail(item) },
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.68f)
                                .clip(RoundedCornerShape(FlixDimen.radiusSm))
                                .background(FlixColor.raised),
                        ) {
                            AsyncImage(
                                model = item.posterUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                            val progress = item.continueProgress
                            if (progress != null && progress > 0) {
                                LinearProgressIndicator(
                                    progress = { progress / 100f },
                                    color = accent.primary,
                                    trackColor = FlixColor.border,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        .height(3.dp),
                                )
                            }
                        }
                        Spacer(Modifier.height(FlixDimen.s1))
                        Text(
                            item.title,
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.bodySm,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            MetaLine.join(
                                item.year.takeIf { it > 0 }?.toString(),
                                item.quality,
                            ),
                            color = FlixColor.textTertiary,
                            fontSize = FlixType.caption,
                            maxLines = 1,
                        )
                    }
                }
                if (isLoading) {
                    item(span = { GridItemSpan(3) }) {
                        Box(Modifier.fillMaxWidth().padding(FlixDimen.s4), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = accent.primary, strokeWidth = 2.dp)
                        }
                    }
                }
            }
        }
    }

    if (showFilters) {
        ModalBottomSheet(
            onDismissRequest = { showFilters = false },
            sheetState = rememberModalBottomSheetState(),
            containerColor = FlixColor.card,
        ) {
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding).padding(bottom = FlixDimen.s8)) {
                Text(stringResource(R.string.sort),
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.bodyMd,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    BrowseSort.entries.forEach { mode ->
                        FilterChipRow(
                            label = mode.label,
                            selected = sortMode == mode,
                            accent = accent.primary,
                            onPrimary = accent.onPrimary,
                        ) { sortMode = mode }
                    }
                }

                if (genres.isNotEmpty()) {
                    Spacer(Modifier.height(FlixDimen.s4))
                    Text(stringResource(R.string.genre),
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodyMd,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(FlixDimen.s2))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                        item {
                            FilterChipRow(
                                label = "All",
                                selected = genreFilter == null,
                                accent = accent.primary,
                                onPrimary = accent.onPrimary,
                            ) { genreFilter = null }
                        }
                        lazyRowItems(genres) { genre ->
                            FilterChipRow(
                                label = genre,
                                selected = genre == genreFilter,
                                accent = accent.primary,
                                onPrimary = accent.onPrimary,
                            ) { genreFilter = if (genreFilter == genre) null else genre }
                        }
                    }
                }

                if (years.isNotEmpty()) {
                    Spacer(Modifier.height(FlixDimen.s4))
                    Text(stringResource(R.string.year),
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodyMd,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(FlixDimen.s2))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                        item {
                            FilterChipRow(
                                label = "All",
                                selected = yearFilter == null,
                                accent = accent.primary,
                                onPrimary = accent.onPrimary,
                            ) { yearFilter = null }
                        }
                        lazyRowItems(years) { year ->
                            FilterChipRow(
                                label = year.toString(),
                                selected = year == yearFilter,
                                accent = accent.primary,
                                onPrimary = accent.onPrimary,
                            ) { yearFilter = if (yearFilter == year) null else year }
                        }
                    }
                }
            }
        }
    }
}

private enum class BrowseSort(val label: String) {
    RECOMMENDED("Recommended"),
    RATING("Top rated"),
    NEWEST("Newest"),
}

@Composable
private fun FilterChipRow(
    label: String,
    selected: Boolean,
    accent: androidx.compose.ui.graphics.Color,
    onPrimary: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
) {
    Text(
        text = label,
        color = if (selected) onPrimary else FlixColor.textSecondary,
        fontSize = FlixType.caption,
        fontWeight = FontWeight.Bold,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) accent else FlixColor.raised)
            .clickable(onClick = onClick)
            .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
    )
}
