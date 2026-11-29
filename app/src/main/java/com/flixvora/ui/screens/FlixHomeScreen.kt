package com.flixvora.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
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

private val HOME_CATEGORIES = listOf("Trending", "Movies", "TV Shows", "Anime", "Asian")

@Composable
fun FlixHomeScreen(
    uiState: FlixvoraUiState,
    onRefresh: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSelectCategory: (String) -> Unit,
    onPlayTitle: (MediaTitle) -> Unit,
    onOpenDetail: (MediaTitle) -> Unit,
) {
    val accent = LocalAccentTheme.current
    val catalog = if (uiState.searchQuery.isNotBlank()) uiState.searchResults else uiState.safeCatalog
    val hero = remember(catalog) { catalog.take(5) }
    val continueWatching = remember(catalog) {
        catalog.filter { (it.continueProgress ?: 0) > 0 }.sortedByDescending { it.continueProgress }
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
        )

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
                    title = if (uiState.searchQuery.isBlank()) "Nothing here yet" else "No matches",
                    message = if (uiState.searchQuery.isBlank()) {
                        "The catalogue is empty. Pull to refresh or check your connection."
                    } else {
                        "Try a different title, genre or year."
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
                        item("chips") {
                            Spacer(Modifier.height(FlixDimen.s4))
                            FlixFilterChips(
                                options = HOME_CATEGORIES,
                                selected = uiState.selectedCategory,
                                onSelect = onSelectCategory,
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
                                text = "${catalog.size} titles in catalogue",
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
        TextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier.weight(1f).height(42.dp),
            placeholder = { Text("Search titles, genres", fontSize = FlixType.bodySm, color = FlixColor.textTertiary) },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = "Search", tint = FlixColor.textTertiary, modifier = Modifier.size(18.dp))
            },
            trailingIcon = {
                if (query.isNotBlank()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = FlixColor.textTertiary, modifier = Modifier.size(16.dp))
                    }
                }
            },
            singleLine = true,
            textStyle = androidx.compose.ui.text.TextStyle(color = FlixColor.textPrimary, fontSize = FlixType.bodySm),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {}),
            shape = RoundedCornerShape(FlixDimen.pill),
            colors = TextFieldDefaults.colors(
                focusedContainerColor = FlixColor.raised,
                unfocusedContainerColor = FlixColor.raised,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                cursorColor = accentColor,
            ),
        )
        Spacer(Modifier.width(FlixDimen.s2))
        CircularProgressIndicator(
            modifier = Modifier.size(0.dp),
            color = Color.Transparent,
        )
    }
}
