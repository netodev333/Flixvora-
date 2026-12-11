package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.FlixPosterCard
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.Sfx
import com.flixvora.ui.design.FlixScreenBar
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.R
import com.flixvora.core.TextPlural

@Composable
fun FlixSearchScreen(
    uiState: FlixvoraUiState,
    onQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit = {},
    onClearRecent: () -> Unit = {},
    onOpenTitle: (String) -> Unit,
    onBack: () -> Unit,
    onLoadMore: () -> Unit = {},
    onRefresh: () -> Unit = {},
) {
    val accent = LocalAccentTheme.current
    val keyboard = LocalSoftwareKeyboardController.current
    val feedback = LocalFeedback.current
    val query = uiState.searchQuery
    val results = uiState.safeSearchResults
    val trending = uiState.safeCatalog
        .sortedByDescending { it.rating.toDoubleOrNull() ?: 0.0 }
        .take(12)

    Column(Modifier.fillMaxSize().background(FlixColor.bg)) {
        FlixScreenBar(title = stringResource(R.string.search_title), subtitle = TextPlural.count(uiState.safeCatalog.size, "title") + " in catalogue", onBack = onBack)

        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FlixDimen.screenPadding)
                .glassControl(shape = RoundedCornerShape(FlixDimen.radiusSm))
                .onFocusChanged { focus ->
                    // Once per entry into the field: the ping marks "searching starts here".
                    if (focus.isFocused) {
                        feedback.play(Sfx.SEARCH_OPEN)
                        feedback.haptic(FlixHaptic.SELECTION)
                    }
                },
            placeholder = { Text(stringResource(R.string.titles_genres_years), color = FlixColor.textTertiary, fontSize = FlixType.bodySm) },
            leadingIcon = {
                Icon(Icons.Filled.Search, contentDescription = null, tint = FlixColor.textTertiary, modifier = Modifier.size(20.dp))
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = FlixColor.textTertiary)
                    }
                }
            },
            singleLine = true,
            textStyle = TextStyle(color = FlixColor.textPrimary, fontSize = FlixType.bodyMd),
            shape = RoundedCornerShape(FlixDimen.radiusSm),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = {
                keyboard?.hide()
                feedback.play(Sfx.SEARCH_OPEN)
                onSearchSubmit(query)
            }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = accent.primary,
                unfocusedBorderColor = Color.White.copy(alpha = 0.10f),
                cursorColor = accent.primary,
            ),
        )

        Spacer(Modifier.height(FlixDimen.s3))

        when {
            uiState.searchInProgress -> Box(Modifier.fillMaxWidth().padding(FlixDimen.s6), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent.primary, modifier = Modifier.size(24.dp))
            }

            query.isBlank() -> {
                if (uiState.recentSearches.isNotEmpty()) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(stringResource(R.string.recent_searches),
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.bodyMd,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(stringResource(R.string.clear),
                            color = FlixColor.textTertiary,
                            fontSize = FlixType.caption,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.clickable(onClick = onClearRecent),
                        )
                    }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = FlixDimen.screenPadding),
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                    ) {
                        uiState.recentSearches.forEach { term ->
                            Text(
                                term,
                                color = FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                                modifier = Modifier
                                    .glassControl(shape = RoundedCornerShape(FlixDimen.pill))
                                    .clickable { onQueryChange(term) }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(FlixDimen.s3))
                }
                Text(stringResource(R.string.popular_right_now),
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.bodyMd,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
                )
                if (trending.isEmpty()) {
                    // Search used to print "still loading" forever; the same empty catalogue
                    // is reported by Home with its real reason and a retry.
                    FlixStateMessage(
                        title = when {
                            uiState.loadError != null -> "Could not load the catalogue"
                            uiState.isLoading -> "Loading the catalogue"
                            else -> "Nothing here yet"
                        },
                        message = uiState.loadError
                            ?: if (uiState.isLoading) "Popular titles appear as soon as the catalogue answers."
                            else "The catalogue is empty. Pull to refresh or check your connection.",
                        actionLabel = if (uiState.isLoading) null else "Retry",
                        onAction = onRefresh,
                        modifier = Modifier.padding(horizontal = FlixDimen.screenPadding),
                    )
                } else {
                    ResultsGrid(trending, onOpenTitle)
                }
            }

            results.isEmpty() -> Column(
                Modifier.fillMaxWidth().padding(FlixDimen.s8),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("No matches for \"$query\"", color = FlixColor.textPrimary, fontSize = FlixType.titleSm, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(FlixDimen.s2))
                Text(stringResource(R.string.try_a_shorter_title_a_genre_like_action_or_a_yea),
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.bodySm,
                )
            }

            else -> {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${results.size} result${if (results.size == 1) "" else "s"}",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                ResultsGrid(results, onOpenTitle)
                if (uiState.searchHasMore) {
                    Button(
                        onClick = onLoadMore,
                        enabled = !uiState.searchLoadingMore,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
                        shape = RoundedCornerShape(FlixDimen.radiusSm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FlixColor.card,
                            contentColor = FlixColor.textPrimary
                        )
                    ) {
                        if (uiState.searchLoadingMore) {
                            CircularProgressIndicator(color = accent.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(
                            if (uiState.searchLoadingMore) "Loading more…" else "Load more results",
                            fontSize = FlixType.bodySm,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultsGrid(items: List<com.flixvora.data.MediaTitle>, onOpenTitle: (String) -> Unit) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = FlixDimen.screenPadding, end = FlixDimen.screenPadding, bottom = FlixDimen.overlayBottom(LocalBottomBarSpace.current)),
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.cardGap),
        verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
    ) {
        items(items, key = { it.id }) { item ->
            FlixPosterCard(
                item = item,
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOpenTitle(item.id) },
            )
        }
    }
}
