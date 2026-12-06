package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.flixvora.data.MediaTitle
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.LocalTransparentBars
import com.flixvora.ui.design.barFade
import com.flixvora.ui.design.solidPanel
import com.flixvora.ui.design.glassAccent
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.glassPanel
import com.flixvora.ui.design.FlixFilterChips
import com.flixvora.ui.design.FlixHeroCarousel
import com.flixvora.ui.design.FlixMediaRow
import com.flixvora.ui.design.FlixRowLayout
import com.flixvora.ui.design.FlixSkeletonRow
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.design.HeroDeck
import com.flixvora.ui.design.LandscapeCard
import com.flixvora.ui.design.PillTabs
import com.flixvora.ui.design.PosterCard
import com.flixvora.ui.design.SectionHeader
import androidx.compose.material.icons.filled.PlayArrow
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.core.TextPlural
import com.flixvora.R
import com.flixvora.core.CategoryFilter
import com.flixvora.core.ContinueWatchingOrder

private val HOME_CATEGORIES = listOf("Trending", "Movies", "Anime", "Web Series")

/** Height of [FlixTopBar]: 38dp of control plus its own padding, margins excluded. */
private val HomeTopBarSpace = 64.dp

@Composable
private fun FlixOfflineBanner(modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .glassControl(shape = RoundedCornerShape(FlixDimen.radiusSm), scrim = 0.34f)
            .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.WifiOff,
            contentDescription = null,
            tint = FlixColor.warning,
            modifier = Modifier.size(16.dp),
        )
        Spacer(Modifier.width(FlixDimen.s2))
        Text(stringResource(R.string.you_re_offline_showing_saved_results),
            color = FlixColor.textSecondary,
            fontSize = FlixType.caption,
        )
    }
}

@Composable
fun FlixHomeScreen(
    uiState: FlixvoraUiState,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onPlayTitle: (MediaTitle) -> Unit,
    onOpenDetail: (MediaTitle) -> Unit,
    onOpenSearch: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    unreadCount: Int = 0,
    onOpenInbox: () -> Unit = {},
    onOpenBrowse: (Int, String) -> Unit = { _, _ -> },
    onRetryCategory: () -> Unit = {},
    onLoadMoreCategory: () -> Unit = {},
) {
    val accent = LocalAccentTheme.current
    val catalog = if (uiState.searchQuery.isNotBlank()) uiState.safeSearchResults else uiState.safeCatalog
    val hero = remember(catalog) { catalog.take(5) }
    val continueWatching = remember(catalog, uiState.historyRows) {
        // Recency, not percent: the title watched an hour ago belongs first.
        ContinueWatchingOrder.byRecency(
            items = catalog.filter { (it.continueProgress ?: 0) > 0 },
            recencyIds = uiState.historyRows.sortedByDescending { it.updatedAt }.map { it.subjectId },
            idOf = { it.id },
            progressOf = { it.continueProgress }
        )
    }
    val trending = remember(catalog) {
        catalog.sortedByDescending { it.rank ?: Int.MAX_VALUE }.take(20)
    }
    val newReleases = remember(catalog) {
        catalog.sortedByDescending { it.year }.take(20)
    }
    val forYou = remember(catalog, continueWatching) {
        val watched = continueWatching.map { it.id }.toSet()
        catalog.filterNot { it.id in watched }.take(5)
    }
    val genreRows = remember(catalog) {
        catalog.flatMap { it.genres }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(4)
            .map { entry -> entry.key to catalog.filter { entry.key in it.genres }.take(20) }
    }

    val bottomSpace = LocalBottomBarSpace.current
    // The bar floats over the feed on purpose: posters sliding under the glass are what makes it
    // read as glass instead of a dark panel.
    val listTop = if (uiState.networkOnline) HomeTopBarSpace else 0.dp
    Box(Modifier.fillMaxSize().background(FlixColor.bg)) {
    Column(Modifier.fillMaxSize()) {
        // Cached rails keep rendering offline, so without a marker the feed looks live.
        if (!uiState.networkOnline) FlixOfflineBanner(Modifier.padding(top = HomeTopBarSpace))

        when {
            uiState.isLoading && catalog.isEmpty() -> {
                Column(Modifier.fillMaxSize().padding(top = listTop)) {
                    FlixSkeletonRow()
                    FlixSkeletonRow("Trending now")
                    FlixSkeletonRow("New releases")
                }
            }

            uiState.loadError != null && catalog.isEmpty() -> {
                FlixStateMessage(
                    title = "Could not load the catalogue",
                    message = uiState.loadError,
                    actionLabel = "Retry",
                    onAction = onRefresh,
                    modifier = Modifier.padding(top = listTop + FlixDimen.s12),
                )
            }

            catalog.isEmpty() -> {
                FlixStateMessage(
                    title = if (uiState.searchQuery.isBlank()) "Nothing here yet"
                    else "No matches for \"${uiState.searchQuery.trim()}\"",
                    message = if (uiState.searchQuery.isBlank()) {
                        "The catalogue is empty. Pull to refresh or check your connection."
                    } else {
                        "Nothing in the catalogue matches that. Try a title, a genre like Action, or a year."
                    },
                    actionLabel = if (uiState.searchQuery.isBlank()) "Refresh" else "Clear search",
                    onAction = {
                        if (uiState.searchQuery.isBlank()) onRefresh() else onSearchChange("")
                    },
                    modifier = Modifier.padding(top = listTop),
                )
            }

            // A content chip is the whole catalogue for that family, so it gets a paged grid
            // instead of a single horizontal row of the first page.
            uiState.searchQuery.isBlank() && uiState.selectedCategory != "Trending" -> {
                CategoryGrid(
                    category = uiState.selectedCategory,
                    topPadding = listTop,
                    bottomPadding = bottomSpace,
                    items = uiState.safeCategoryItems,
                    isLoading = uiState.categoryLoading,
                    isLoadingMore = uiState.categoryLoadingMore,
                    hasMore = uiState.categoryHasMore,
                    error = uiState.categoryError,
                    onRetry = onRetryCategory,
                    onLoadMore = onLoadMoreCategory,
                    onOpenDetail = onOpenDetail,
                    onPlay = onPlayTitle,
                )
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(top = listTop, bottom = bottomSpace + FlixDimen.s6),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    item("hero") {
                        if (uiState.searchQuery.isBlank()) {
                            FlixHeroCarousel(
                                items = hero,
                                onPlay = onPlayTitle,
                                onDetails = onOpenDetail,
                            )
                        } else {
                            Text(
                                text = "Results for \u201C${uiState.searchQuery}\u201D",
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.titleMd,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(
                                    horizontal = FlixDimen.screenPadding,
                                    vertical = FlixDimen.s4,
                                ),
                            )
                        }
                    }


                    if (continueWatching.isNotEmpty() && uiState.searchQuery.isBlank()) {
                        item("continue") {
                            FlixMediaRow(
                                title = "Continue watching",
                                items = continueWatching,
                                layout = FlixRowLayout.LANDSCAPE,
                                onItem = onOpenDetail,
                            )
                        }
                    }

                    if (uiState.searchQuery.isBlank()) {
                        item("for_you") {
                            ForYouMosaic(items = forYou, onItem = onOpenDetail)
                        }
                    }

                    item("trending") {
                        FlixMediaRow(
                            title = if (uiState.searchQuery.isBlank()) "Trending now" else "Matches",
                            items = trending,
                            onItem = onOpenDetail,
                        )
                    }

                    if (uiState.searchQuery.isBlank()) {
                        item("new") {
                            FlixMediaRow(
                                title = "New releases",
                                items = newReleases,
                                badgeFor = { item ->
                                    if (item.year >= java.time.LocalDate.now().year - 1) "NEW" else null
                                },
                                onItem = onOpenDetail,
                            )
                        }
                        items(genreRows, key = { "genre-${it.first}" }) { row ->
                            FlixMediaRow(
                                title = row.first,
                                items = row.second,
                                onItem = onOpenDetail,
                            )
                        }
                    }

                    item("footer") {
                        Box(
                            Modifier.fillMaxWidth().padding(FlixDimen.s6),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = TextPlural.count(catalog.size, "title") + " in catalogue",
                                color = FlixColor.textTertiary,
                                fontSize = FlixType.caption,
                            )
                        }
                    }
                }
            }
        }
    }
    FlixTopBar(
        categories = HOME_CATEGORIES,
        selectedCategory = uiState.selectedCategory,
        onSelectCategory = onSelectCategory,
        onOpenSearch = onOpenSearch,
        onOpenProfile = onOpenProfile,
        profileInitial = uiState.activeProfile.label.take(1),
        unreadCount = unreadCount,
        onOpenInbox = onOpenInbox,
    )
    }
}

/**
 * The complete list for one content chip (Movies, Anime, Web Series).
 *
 * It used to be a single horizontal row fed by the first catalogue page, so a chip could never
 * show more than those titles. The grid pages through the rest as the user scrolls and stops only
 * when a page adds nothing new.
 */
@Composable
private fun CategoryGrid(
    category: String,
    topPadding: Dp,
    bottomPadding: Dp,
    items: List<MediaTitle>,
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetail: (MediaTitle) -> Unit,
    onPlay: (MediaTitle) -> Unit,
) {
    val accent = LocalAccentTheme.current
    // Keyed by chip: a new category starts at the top instead of inheriting the previous scroll,
    // which also stopped the next page loading the moment the chip was tapped.
    val gridState = remember(category) { LazyGridState() }
    // Last line of defence: whatever the feed handed back, a chip only ever renders its own kind.
    val visibleItems = remember(items, category) { CategoryFilter.apply(items, category) }
    val nearEnd by remember(visibleItems.size, hasMore) {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            last >= visibleItems.size - 4
        }
    }
    LaunchedEffect(nearEnd, hasMore, isLoadingMore, isLoading) {
        if (nearEnd && hasMore && !isLoadingMore && !isLoading) onLoadMore()
    }

    when {
        visibleItems.isEmpty() && isLoading -> Column(Modifier.fillMaxSize()) {
            FlixSkeletonRow(category)
            FlixSkeletonRow()
        }

        visibleItems.isEmpty() && error != null -> FlixStateMessage(
            title = "Could not load $category",
            message = error,
            actionLabel = "Retry",
            onAction = onRetry,
            modifier = Modifier.padding(top = FlixDimen.s12),
        )

        visibleItems.isEmpty() -> FlixStateMessage(
            title = "No $category titles",
            message = "The catalogue did not return anything for this section.",
            actionLabel = "Retry",
            onAction = onRetry,
            modifier = Modifier.padding(top = FlixDimen.s12),
        )

        else -> LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            contentPadding = PaddingValues(
                start = FlixDimen.screenPadding,
                end = FlixDimen.screenPadding,
                top = topPadding + FlixDimen.s2,
                bottom = bottomPadding + FlixDimen.s6,
            ),
            horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
        ) {
            item(span = { GridItemSpan(3) }, key = "category_hero") {
                // Every chip gets the same deck the Trending feed has, built from its own titles.
                HeroDeck(
                    items = visibleItems.take(5),
                    onPlay = onPlay,
                    onDetails = onOpenDetail,
                )
            }

            item(span = { GridItemSpan(3) }, key = "category_header") {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = FlixDimen.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = category,
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleMd,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (hasMore) "Loading more…" else "${visibleItems.size} titles",
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            gridItems(visibleItems, key = { it.id }) { item ->
                PosterCard(
                    item = item,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenDetail(item) },
                )
            }

            item(span = { GridItemSpan(3) }, key = "category_footer") {
                Box(
                    Modifier.fillMaxWidth().padding(FlixDimen.s5),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        isLoadingMore -> CircularProgressIndicator(
                            color = accent.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp),
                        )

                        !hasMore -> Text(
                            text = TextPlural.count(visibleItems.size, "title") + " in $category",
                            color = FlixColor.textTertiary,
                            fontSize = FlixType.caption,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FlixTopBar(
    categories: List<String>,
    selectedCategory: String,
    onSelectCategory: (String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenProfile: () -> Unit,
    profileInitial: String,
    unreadCount: Int = 0,
    onOpenInbox: () -> Unit = {},
) {
    val accent = LocalAccentTheme.current
    val transparent = LocalTransparentBars.current
    Box(
        Modifier
            .fillMaxWidth()
            .barFade(fromTop = true)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (transparent) {
                    Modifier.glassPanel(shape = RoundedCornerShape(FlixDimen.pill), scrim = 0.34f, tint = 0.07f)
                } else {
                    Modifier.solidPanel(shape = RoundedCornerShape(FlixDimen.pill))
                }
            )
            .padding(start = 5.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(38.dp)
                .glassAccent(accent.primary, shape = CircleShape, scrim = 0.34f)
                .clickable(onClick = onOpenProfile),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Profile", tint = accent.primary, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(8.dp))
        PillTabs(
            items = categories,
            selected = categories.indexOf(selectedCategory).coerceAtLeast(0),
            onSelect = { onSelectCategory(categories[it]) },
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(6.dp))
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                Modifier
                    .size(38.dp)
                    .glassControl(shape = CircleShape)
                    .clickable(onClick = onOpenInbox),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Notifications,
                    contentDescription = "Notifications",
                    tint = FlixColor.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
            }
            if (unreadCount > 0) {
                Box(
                    Modifier
                        .padding(top = 1.dp, end = 1.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accent.primary),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Box(
            Modifier
                .size(38.dp)
                .glassControl(shape = CircleShape)
                .clickable(onClick = onOpenSearch),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = "Search",
                tint = FlixColor.textSecondary,
                modifier = Modifier.size(19.dp),
            )
        }
    }
    }
}

/**
 * Shuffler-style mosaic: one wide still above a 2x2 block of stills.
 */
@Composable
private fun ForYouMosaic(
    items: List<MediaTitle>,
    onItem: (MediaTitle) -> Unit,
) {
    if (items.size < 5) return
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .padding(top = FlixDimen.s5),
    ) {
        val cell = (maxWidth - FlixDimen.screenPadding * 2 - FlixDimen.s2) / 2
        Column {
            SectionHeader(
                title = "For you",
                icon = Icons.Filled.AutoAwesome,
                actionLabel = "See all",
                onAction = { onItem(items.first()) },
                modifier = Modifier.padding(horizontal = FlixDimen.screenPadding),
            )
            Spacer(Modifier.height(FlixDimen.s3))
            Row(
                Modifier.padding(horizontal = FlixDimen.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                LandscapeCard(
                    item = items[0],
                    width = cell * 2 + FlixDimen.s2,
                    onClick = { onItem(items[0]) },
                )
            }
            Spacer(Modifier.height(FlixDimen.s2))
            Row(
                Modifier.padding(horizontal = FlixDimen.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                LandscapeCard(items[1], width = cell) { onItem(items[1]) }
                LandscapeCard(items[2], width = cell) { onItem(items[2]) }
            }
            Spacer(Modifier.height(FlixDimen.s2))
            Row(
                Modifier.padding(horizontal = FlixDimen.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                LandscapeCard(items[3], width = cell) { onItem(items[3]) }
                LandscapeCard(items[4], width = cell) { onItem(items[4]) }
            }
        }
    }
}
