package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MusicNote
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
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
import com.flixvora.ui.design.glassAccent
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.glassPanel
import com.flixvora.ui.design.FlixFilterChips
import com.flixvora.ui.design.FlixHeroCarousel
import com.flixvora.ui.design.glassLightFraction
import com.flixvora.ui.design.glassLightTracking
import com.flixvora.ui.design.LiquidGlassState
import com.flixvora.ui.design.liquidGlass
import com.flixvora.ui.design.rememberLiquidGlass
import com.flixvora.ui.design.FlixMediaRow
import com.flixvora.ui.design.FlixPosterTriplet
import com.flixvora.ui.design.FlixRowLayout
import com.flixvora.ui.design.FlixSkeletonRow
import com.flixvora.ui.design.FeedScrollSound
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.GridScrollSound
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.design.HeroDeck
import com.flixvora.ui.design.LandscapeCard
import com.flixvora.ui.design.PillTabs
import com.flixvora.ui.design.PosterCard
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.LocalFlixHaze
import com.flixvora.ui.design.flixBlurSource
import com.flixvora.ui.design.SectionHeader
import com.flixvora.ui.design.TopTenRow
import androidx.compose.material.icons.filled.PlayArrow
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.R
import com.flixvora.core.CurrentYear
import com.flixvora.core.CategoryFilter
import com.flixvora.core.CategoryGridFilter
import com.flixvora.core.BrowseTabs
import com.flixvora.core.ContinueWatchingOrder

private val HOME_CATEGORIES = listOf("Trending", "Movies", "Anime", "Web Series")

/** Height the feed reserves at the top so its first item clears the bar that floats over it. */
private val HomeTopBarSpace = 64.dp

@Composable
private fun FlixOfflineBanner(modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .glassControl(shape = RoundedCornerShape(FlixDimen.radiusSm))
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
    onOpenBrowse: (Int, String) -> Unit = { _, _ -> },
    onRetryCategory: () -> Unit = {},
    onLoadMoreCategory: () -> Unit = {},
    onLoadMoreHome: () -> Unit = {},
) {
    val accent = LocalAccentTheme.current
    val catalog = if (uiState.searchQuery.isNotBlank()) uiState.safeSearchResults else uiState.safeCatalog
    val hero = remember(catalog) { catalog.take(5) }
    var heroCard by remember(hero) { mutableStateOf(hero.firstOrNull()) }
    // Live backdrop blur: the profile button, the category pill and search each wear their own glass.
    val profileGlass = rememberLiquidGlass(enabled = uiState.barGradient)
    val tabsGlass = rememberLiquidGlass(enabled = uiState.barGradient)
    val searchGlass = rememberLiquidGlass(enabled = uiState.barGradient)
    // The strip behind the bar is empty by design; sample the hero just below it so the glass
    // refracts artwork instead of black. Only the home chrome uses this offset.
    val heroSample = with(LocalDensity.current) { 56.dp.toPx() }
    profileGlass.sampleOffsetY = heroSample
    tabsGlass.sampleOffsetY = heroSample
    searchGlass.sampleOffsetY = heroSample
    LaunchedEffect(tabsGlass, uiState.selectedCategory) {
        val index = HOME_CATEGORIES.indexOf(uiState.selectedCategory)
        tabsGlass.glideLightTo(glassLightFraction(index, HOME_CATEGORIES.size))
    }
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
    // Rank 1 first; titles the catalogue never ranked stay out of the table.
    val topTen = remember(catalog) {
        catalog.filter { it.rank != null }.sortedBy { it.rank }.take(10)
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

    val haze = LocalFlixHaze.current
    val bottomSpace = LocalBottomBarSpace.current
    // The feed starts at the top of the window, so the bar height and the status bar are both
    // padding the list has to clear before its first row.
    val topSpace = HomeTopBarSpace + WindowInsets.statusBars
        .asPaddingValues()
        .calculateTopPadding()

    Box(Modifier.fillMaxSize().background(FlixColor.bg)) {
        Column(
            Modifier
                .fillMaxSize()
                .background(FlixColor.bg)
                .then(if (haze != null) Modifier.flixBlurSource(haze) else Modifier),
        ) {
        // Cached rails keep rendering offline, so without a marker the feed looks live.
        if (!uiState.networkOnline) FlixOfflineBanner(Modifier.padding(top = topSpace))

        when {
            uiState.isLoading && catalog.isEmpty() -> {
                Column(Modifier.fillMaxSize()) {
                    FlixSkeletonRow()
                    FlixSkeletonRow("Trending now")
                    FlixSkeletonRow(stringResource(R.string.home_new_releases))
                }
            }

            uiState.loadError != null && catalog.isEmpty() -> {
                FlixStateMessage(
                    title = stringResource(R.string.home_catalogue_failed),
                    message = uiState.loadError,
                    actionLabel = stringResource(R.string.retry),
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

            // A content chip is the whole catalogue for that family, so it gets a paged grid
            // instead of a single horizontal row of the first page.
            uiState.searchQuery.isBlank() && uiState.selectedCategory != "Trending" -> {
                CategoryGrid(
                    topPadding = topSpace,
                    bottomPadding = bottomSpace,
                    category = uiState.selectedCategory,
                    items = uiState.safeCategoryItems,
                    fallbackItems = remember(catalog, uiState.selectedCategory) {
                        CategoryFilter.apply(catalog, uiState.selectedCategory)
                    },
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
                val feedState = rememberLazyListState()
                FeedScrollSound(feedState)
                LazyColumn(
                    state = feedState,
                    contentPadding = PaddingValues(
                        top = topSpace,
                        bottom = bottomSpace + 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(0.dp),
                ) {
                    item("hero") {
                        if (uiState.searchQuery.isBlank()) {
                            FlixHeroCarousel(
                                items = hero,
                                onPlay = onPlayTitle,
                                onDetails = onOpenDetail,
                                onCurrentChange = { heroCard = it },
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
                                title = stringResource(R.string.home_continue_watching),
                                items = continueWatching,
                                layout = FlixRowLayout.LANDSCAPE,
                                onItem = onOpenDetail,
                            )
                        }
                    }

                    if (uiState.searchQuery.isBlank()) {
                        item("for_you") {
                            ForYouMosaic(
                                items = forYou,
                                onItem = onOpenDetail,
                                // "See all" opens the same list the chip shows; it used to open
                                // the first card's detail page.
                                onSeeAll = {
                                    val category = uiState.selectedCategory
                                    onOpenBrowse(
                                        BrowseTabs.tabIdFor(category),
                                        if (category == "Trending") "For you" else category,
                                    )
                                },
                            )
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
                                title = stringResource(R.string.home_new_releases),
                                items = newReleases,
                                badgeFor = { item ->
                                    if (CurrentYear.isRecent(item.year)) "NEW" else null
                                },
                                onItem = onOpenDetail,
                            )
                        }
                        item("top_ten") {
                            SectionHeader(
                                title = stringResource(R.string.home_top_10),
                                icon = Icons.Filled.Leaderboard,
                                modifier = Modifier.padding(
                                    horizontal = FlixDimen.screenPadding,
                                    vertical = FlixDimen.s2,
                                ),
                            )
                            TopTenRow(items = topTen, onItem = onOpenDetail)
                        }
                        items(genreRows, key = { "genre-${it.first}" }) { row ->
                            FlixMediaRow(
                                title = row.first,
                                items = row.second,
                                onItem = onOpenDetail,
                            )
                        }
                    }

                    if (uiState.searchQuery.isBlank()) {
                        item("more_title") {
                            SectionHeader(
                                title = stringResource(R.string.home_more_to_explore),
                                icon = Icons.Filled.AutoAwesome,
                                modifier = Modifier.padding(
                                    horizontal = FlixDimen.screenPadding,
                                    vertical = FlixDimen.s2,
                                ),
                            )
                        }
                        items(uiState.homeMoreItems.chunked(3), key = { "more-${it.first().id}" }) { chunk ->
                            FlixPosterTriplet(items = chunk, onItem = onOpenDetail)
                        }
                        // Composed only once the feed reaches its end, which is the moment to page.
                        item("more_sentinel") {
                            LaunchedEffect(uiState.homeMoreItems.size, uiState.homeMoreHasMore) {
                                if (uiState.homeMoreHasMore) onLoadMoreHome()
                            }
                            if (uiState.homeMoreHasMore || uiState.homeMoreLoading) {
                                Box(
                                    Modifier.fillMaxWidth().padding(FlixDimen.s5),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(
                                        color = accent.primary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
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
            profileGlass = profileGlass.takeIf { uiState.barGradient },
            tabsGlass = tabsGlass.takeIf { uiState.barGradient },
            searchGlass = searchGlass.takeIf { uiState.barGradient },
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
    topPadding: Dp,
    bottomPadding: Dp,
    category: String,
    items: List<MediaTitle>,
    /** Catalogue slice for this chip: keeps the deck on screen while the first page loads. */
    fallbackItems: List<MediaTitle> = emptyList(),
    isLoading: Boolean,
    isLoadingMore: Boolean,
    hasMore: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetail: (MediaTitle) -> Unit,
    onPlay: (MediaTitle) -> Unit,
) {
    // Keyed by chip: a new category starts at the top instead of inheriting the previous scroll,
    // which also stopped the next page loading the moment the chip was tapped. Saveable, so
    // opening a title and coming back lands on the row the user left instead of the top.
    val gridState = rememberSaveable(category, saver = LazyGridState.Saver) { LazyGridState() }
    GridScrollSound(gridState)
    // Last line of defence: whatever the feed handed back, a chip only ever renders its own kind.
    val visibleItems = remember(items, category) { CategoryFilter.apply(items, category) }
    // Every chip opens with its own deck, even before the first page lands.
    val heroItems = remember(visibleItems, fallbackItems, category) {
        visibleItems.ifEmpty { CategoryFilter.apply(fallbackItems, category) }.take(5)
    }
    var filter by remember(category) { mutableStateOf(CategoryGridFilter.ALL) }
    val filterOptions = remember(visibleItems) { CategoryGridFilter.options(visibleItems) }
    val shownItems = remember(visibleItems, filter) { CategoryGridFilter.apply(visibleItems, filter) }

    // The rails the Trending feed carries, built from this chip's own titles. A short category
    // would only repeat the same handful of posters, so the rails stay off until there is enough.
    val showsRails = visibleItems.size >= 6
    val ranked = remember(visibleItems) {
        visibleItems.filter { it.rank != null }.sortedBy { it.rank }.take(10)
    }
    val newReleases = remember(visibleItems) { visibleItems.sortedByDescending { it.year }.take(10) }
    val genreRows = remember(visibleItems) {
        filterOptions.drop(1).take(3).map { genre ->
            genre to visibleItems.filter { genre in it.genres }.take(10)
        }.filter { it.second.size >= 3 }
    }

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
        heroItems.isEmpty() && isLoading -> Column(Modifier.fillMaxSize()) {
            FlixSkeletonRow(category)
            FlixSkeletonRow()
        }

        heroItems.isEmpty() && error != null -> FlixStateMessage(
            title = "Could not load $category",
            message = error,
            actionLabel = stringResource(R.string.retry),
            onAction = onRetry,
            modifier = Modifier.padding(top = FlixDimen.s12),
        )

        heroItems.isEmpty() -> FlixStateMessage(
            title = "No $category titles",
            message = stringResource(R.string.home_section_empty),
            actionLabel = stringResource(R.string.retry),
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
                bottom = bottomPadding + 96.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
        ) {
            item(span = { GridItemSpan(3) }, key = "category_hero") {
                // Every chip gets the same deck the Trending feed has, built from its own titles,
                // and it answers the same swipe the Trending deck does.
                HeroDeck(
                    items = heroItems,
                    onPlay = onPlay,
                    onDetails = onOpenDetail,
                )
            }

            if (showsRails && ranked.size >= 3) {
                item(span = { GridItemSpan(3) }, key = "category_top_ten") {
                    SectionHeader(
                        title = stringResource(R.string.home_top_10),
                        icon = Icons.Filled.Leaderboard,
                        modifier = Modifier.padding(vertical = FlixDimen.s2),
                    )
                    TopTenRow(items = ranked, onItem = onOpenDetail)
                }
            }

            if (showsRails) {
                item(span = { GridItemSpan(3) }, key = "category_new") {
                    FlixMediaRow(
                        title = stringResource(R.string.home_new_releases),
                        items = newReleases,
                        badgeFor = { item ->
                            if (CurrentYear.isRecent(item.year)) "NEW" else null
                        },
                        onItem = onOpenDetail,
                    )
                }
                gridItems(genreRows, key = { "category-genre-${it.first}" }, span = { GridItemSpan(3) }) { row ->
                    FlixMediaRow(title = row.first, items = row.second, onItem = onOpenDetail)
                }
            }

            if (filterOptions.size > 1) {
                item(span = { GridItemSpan(3) }, key = "category_filters") {
                    FlixFilterChips(
                        options = filterOptions,
                        selected = filter,
                        onSelect = { filter = it },
                        modifier = Modifier.padding(top = FlixDimen.s3, bottom = FlixDimen.s1),
                    )
                }
            }

            if (shownItems.isEmpty()) {
                item(span = { GridItemSpan(3) }, key = "category_filter_empty") {
                    Text(
                        text = "Nothing in $category matches \"$filter\" yet",
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.bodySm,
                        modifier = Modifier.padding(vertical = FlixDimen.s4),
                    )
                }
            }

            gridItems(shownItems, key = { it.id }) { item ->
                PosterCard(
                    item = item,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenDetail(item) },
                )
            }

            item(span = { GridItemSpan(3) }, key = "category_footer") {
                // The grid never announces itself: it just keeps adding posters while scrolling.
                if (isLoadingMore) {
                    Box(
                        Modifier.fillMaxWidth().padding(FlixDimen.s5),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = LocalAccentTheme.current.primary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(22.dp),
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
    profileGlass: LiquidGlassState? = null,
    tabsGlass: LiquidGlassState? = null,
    searchGlass: LiquidGlassState? = null,
) {
    val accent = LocalAccentTheme.current
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Each control wears its own glass, the way the reference app's header does.
        Box(
            Modifier
                .size(42.dp)
                .then(if (profileGlass != null) Modifier.glassLightTracking(profileGlass) else Modifier)
                .then(
                    if (profileGlass != null) {
                        Modifier.liquidGlass(profileGlass, CircleShape, 21.dp)
                    } else {
                        Modifier.glassAccent(accent.primary, shape = CircleShape)
                    }
                )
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
            frosted = true,
            glass = tabsGlass,
        )
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(42.dp)
                .then(if (searchGlass != null) Modifier.glassLightTracking(searchGlass) else Modifier)
                .then(
                    if (searchGlass != null) {
                        Modifier.liquidGlass(searchGlass, CircleShape, 21.dp)
                    } else {
                        Modifier.glassControl(shape = CircleShape)
                    }
                )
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

/**
 * Shuffler-style mosaic: one wide still above a 2x2 block of stills.
 */
@Composable
private fun ForYouMosaic(
    items: List<MediaTitle>,
    onItem: (MediaTitle) -> Unit,
    onSeeAll: () -> Unit,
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
                title = stringResource(R.string.home_for_you),
                icon = Icons.Filled.AutoAwesome,
                actionLabel = stringResource(R.string.home_see_all),
                onAction = onSeeAll,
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
