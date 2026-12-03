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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import com.flixvora.data.MediaTitle
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixFilterChips
import com.flixvora.ui.design.FlixHeroCarousel
import com.flixvora.ui.design.FlixMediaRow
import com.flixvora.ui.design.FlixRowLayout
import com.flixvora.ui.design.FlixSkeletonRow
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.core.TextPlural
import com.flixvora.R
import com.flixvora.core.ContinueWatchingOrder

private val HOME_CATEGORIES = listOf("Trending", "Movies", "TV Shows", "Anime", "Asian")

@Composable
private fun FlixOfflineBanner() {
    Row(
        Modifier
            .fillMaxWidth()
            .background(FlixColor.raised)
            .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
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
    onOpenShorts: () -> Unit = {},
    onOpenSports: () -> Unit = {},
    onOpenBrowse: (Int, String) -> Unit = { _, _ -> },
    onRetryCategory: () -> Unit = {},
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
    val genreRows = remember(catalog) {
        catalog.flatMap { it.genres }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(4)
            .map { entry -> entry.key to catalog.filter { entry.key in it.genres }.take(20) }
    }

    Column(Modifier.fillMaxSize().background(FlixColor.bg)) {
        FlixTopBar(
            query = uiState.searchQuery,
            onQueryChange = onSearchChange,
            accentColor = accent.primary,
            onOpenSearch = onOpenSearch,
            onOpenProfile = onOpenProfile,
            profileInitial = uiState.activeProfile.label.take(1),
            unreadCount = unreadCount,
            onOpenInbox = onOpenInbox,
        )

        // Cached rails keep rendering offline, so without a marker the feed looks live.
        if (!uiState.networkOnline) FlixOfflineBanner()

        when {
            uiState.isLoading && catalog.isEmpty() -> {
                Column(Modifier.fillMaxSize()) {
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
                    modifier = Modifier.padding(top = FlixDimen.s12),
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
                )
            }

            else -> {
                LazyColumn(
                    contentPadding = PaddingValues(bottom = 96.dp),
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

                    if (uiState.searchQuery.isBlank()) {
                        item("hubs") {
                            Spacer(Modifier.height(FlixDimen.s3))
                            FlixHubRow(
                                onOpenShorts = onOpenShorts,
                                onOpenSports = onOpenSports,
                                onOpenBrowse = onOpenBrowse,
                            )
                        }
                    }

                    if (uiState.searchQuery.isBlank()) {
                        item("chips") {
                            Spacer(Modifier.height(FlixDimen.s4))
                            FlixFilterChips(
                                options = HOME_CATEGORIES,
                                selected = uiState.selectedCategory,
                                onSelect = onSelectCategory,
                            )
                        }
                    }

                    val exploreTabs = uiState.appTabs.filter { tab -> tab.name !in HOME_CATEGORIES }
                    if (uiState.searchQuery.isBlank() && exploreTabs.isNotEmpty()) {
                        item("explore_tabs") {
                            Spacer(Modifier.height(FlixDimen.s2))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
                                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                            ) {
                                items(exploreTabs, key = { it.id }) { tab ->
                                    Text(
                                        text = tab.name,
                                        color = FlixColor.textSecondary,
                                        fontSize = FlixType.bodySm,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(FlixDimen.pill))
                                            .background(FlixColor.raised)
                                            .clickable { onOpenBrowse(tab.id, tab.name) }
                                            .padding(horizontal = 14.dp, vertical = 7.dp),
                                    )
                                }
                            }
                        }
                    }

                    val showCategoryFeed = uiState.searchQuery.isBlank() &&
                        uiState.selectedCategory != "Trending"
                    if (showCategoryFeed) {
                        item("category_header") {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = uiState.selectedCategory,
                                    color = FlixColor.textPrimary,
                                    fontSize = FlixType.titleMd,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f),
                                )
                                if (uiState.safeCategoryItems.isNotEmpty()) {
                                    Text(
                                        text = "See all",
                                        color = accent.primary,
                                        fontSize = FlixType.caption,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(FlixDimen.pill))
                                            .clickable {
                                                onOpenBrowse(
                                                    when (uiState.selectedCategory) {
                                                        "Movies" -> 1
                                                        "TV Shows" -> 5
                                                        "Anime" -> 8
                                                        "Asian" -> 18
                                                        else -> 2
                                                    },
                                                    uiState.selectedCategory,
                                                )
                                            }
                                            .padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        when {
                            uiState.categoryLoading && uiState.safeCategoryItems.isEmpty() -> item("category_loading") {
                                FlixSkeletonRow(uiState.selectedCategory)
                            }

                            uiState.safeCategoryItems.isEmpty() -> item("category_empty") {
                                FlixStateMessage(
                                    title = "No ${uiState.selectedCategory} titles",
                                    message = uiState.categoryError
                                        ?: "The catalogue did not return anything for this section.",
                                    actionLabel = "Retry",
                                    onAction = onRetryCategory,
                                    modifier = Modifier.padding(top = FlixDimen.s6),
                                )
                            }

                            else -> item("category_row") {
                                FlixMediaRow(
                                    title = "${uiState.selectedCategory} · ${uiState.safeCategoryItems.size}",
                                    items = uiState.safeCategoryItems,
                                    onItem = onOpenDetail,
                                )
                            }
                        }
                    }

                    if (!showCategoryFeed && continueWatching.isNotEmpty() && uiState.searchQuery.isBlank()) {
                        item("continue") {
                            FlixMediaRow(
                                title = "Continue watching",
                                items = continueWatching,
                                layout = FlixRowLayout.LANDSCAPE,
                                onItem = onOpenDetail,
                            )
                        }
                    }

                    if (!showCategoryFeed) item("trending") {
                        FlixMediaRow(
                            title = if (uiState.searchQuery.isBlank()) "Trending now" else "Matches",
                            items = trending,
                            onItem = onOpenDetail,
                        )
                    }

                    if (!showCategoryFeed && uiState.searchQuery.isBlank()) {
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
}

@Composable
private fun FlixTopBar(
    query: String,
    onQueryChange: (String) -> Unit,
    accentColor: Color,
    onOpenSearch: () -> Unit,
    onOpenProfile: () -> Unit,
    profileInitial: String,
    unreadCount: Int = 0,
    onOpenInbox: () -> Unit = {},
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(FlixDimen.topBar)
            .background(FlixColor.bg)
            .padding(horizontal = FlixDimen.screenPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "FLIXVORA",
            color = FlixColor.textPrimary,
            fontSize = FlixType.bodyLg,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(end = FlixDimen.s3),
        )
        IconButton(onClick = onOpenSearch, modifier = Modifier.size(FlixDimen.minTouch)) {
            Icon(Icons.Filled.Search, contentDescription = "Search", tint = FlixColor.textSecondary, modifier = Modifier.size(20.dp))
        }
        com.flixvora.ui.components.CastRouteButton(Modifier.size(36.dp))
        Spacer(Modifier.weight(1f))
        Box(contentAlignment = Alignment.TopEnd) {
            IconButton(onClick = onOpenInbox, modifier = Modifier.size(FlixDimen.minTouch)) {
                Icon(
                    Icons.Filled.Notifications,
                    contentDescription = "Notifications",
                    tint = FlixColor.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
            if (unreadCount > 0) {
                Box(
                    Modifier
                        .padding(top = 9.dp, end = 9.dp)
                        .size(16.dp)
                        .clip(RoundedCornerShape(FlixDimen.pill))
                        .background(accentColor),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (unreadCount > 9) "9+" else unreadCount.toString(),
                        color = FlixColor.onBrand,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(FlixDimen.pill))
                .background(Brush.linearGradient(listOf(accentColor, accentColor.copy(alpha = 0.65f))))
                .clickable(onClick = onOpenProfile),
            contentAlignment = Alignment.Center,
        ) {
            Text(profileInitial, color = Color.White, fontSize = FlixType.caption, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@Composable
private fun FlixHubRow(
    onOpenShorts: () -> Unit,
    onOpenSports: () -> Unit,
    onOpenBrowse: (Int, String) -> Unit,
) {
    val accent = LocalAccentTheme.current
    val hubs = listOf(
        Triple("Shorts", Icons.Filled.PlayCircle, onOpenShorts),
        Triple("Sports", Icons.Filled.SportsSoccer, onOpenSports),
        Triple("Music", Icons.Filled.MusicNote, { onOpenBrowse(4, "Music") }),
        Triple("Education", Icons.Filled.School, { onOpenBrowse(3, "Education") }),
        Triple("Short dramas", Icons.Filled.Bolt, { onOpenBrowse(13, "Short dramas") }),
        Triple("Kids", Icons.Filled.ChildCare, { onOpenBrowse(23, "Kids") }),
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FlixDimen.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
    ) {
        hubs.take(4).forEach { (label, icon, action) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(FlixColor.card)
                    .clickable(onClick = action)
                    .padding(vertical = FlixDimen.s3),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s1),
            ) {
                Icon(icon, contentDescription = label, tint = accent.primary, modifier = Modifier.size(20.dp))
                Text(label, color = FlixColor.textPrimary, fontSize = FlixType.micro, fontWeight = FontWeight.SemiBold)
            }
        }
    }
    Spacer(Modifier.height(FlixDimen.s2))
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FlixDimen.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
    ) {
        hubs.drop(4).forEach { (label, icon, action) ->
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(FlixColor.card)
                    .clickable(onClick = action)
                    .padding(vertical = FlixDimen.s3),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s1),
            ) {
                Icon(icon, contentDescription = label, tint = accent.primary, modifier = Modifier.size(20.dp))
                Text(label, color = FlixColor.textPrimary, fontSize = FlixType.micro, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
