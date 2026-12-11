package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.flixvora.data.MediaTitle
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.FlixLandscapeCard
import com.flixvora.ui.design.FlixPosterCard
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.R
import com.flixvora.core.TextPlural

@Composable
fun FlixWatchlistScreen(
    uiState: FlixvoraUiState,
    onOpenDetail: (MediaTitle) -> Unit,
    onRemoveWatchlist: (String) -> Unit,
    onClearAll: () -> Unit,
    onBrowse: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    val saved = uiState.safeWatchlistItems.ifEmpty {
        uiState.safeCatalog.filter { uiState.watchlist.contains(it.id) }
    }
    var gridView by remember { mutableStateOf(true) }

    Column(Modifier.fillMaxSize().background(FlixColor.bg)) {
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.my_list),
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.titleLg,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text(
                    TextPlural.count(saved.size, "title") + " saved",
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.caption,
                )
            }
            if (saved.isNotEmpty()) {
                TextButton(onClick = onClearAll) {
                    Text(stringResource(R.string.clear), color = FlixColor.error, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                }
            }
            IconButton(onClick = { gridView = !gridView }) {
                Icon(
                    imageVector = if (gridView) Icons.Filled.ViewList else Icons.Filled.GridView,
                    contentDescription = if (gridView) "Switch to list" else "Switch to grid",
                    tint = FlixColor.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        if (saved.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(FlixDimen.s8),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(R.string.your_list_is_empty),
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.titleSm,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(FlixDimen.s2))
                Text(stringResource(R.string.save_titles_with_the_my_list_button_on_any_detai),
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
            return@Column
        }

        if (gridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(
                    start = FlixDimen.screenPadding,
                    end = FlixDimen.screenPadding,
                    bottom = FlixDimen.overlayBottom(LocalBottomBarSpace.current),
                ),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.cardGap),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
            ) {
                items(saved, key = { it.id }) { item ->
                    Column {
                        Text(
                            text = if ((item.continueProgress ?: 0) > 0) "WATCHING" else "PLAN TO WATCH",
                            color = accent.primary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        FlixPosterCard(
                            item = item,
                            modifier = Modifier.fillMaxWidth(),
                            // Grid view used to offer no way out of the list at all.
                            onRemove = { onRemoveWatchlist(item.id) },
                            onClick = { onOpenDetail(item) },
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = FlixDimen.screenPadding,
                    end = FlixDimen.screenPadding,
                    bottom = FlixDimen.overlayBottom(LocalBottomBarSpace.current),
                ),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
            ) {
                items(saved, key = { it.id }) { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FlixLandscapeCard(
                            item = item,
                            modifier = Modifier.weight(1f),
                            onClick = { onOpenDetail(item) },
                        )
                        TextButton(onClick = { onRemoveWatchlist(item.id) }) {
                            Text(stringResource(R.string.remove), color = FlixColor.textTertiary, fontSize = FlixType.caption)
                        }
                    }
                }
            }
        }
    }
}
