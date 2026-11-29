package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import coil.compose.AsyncImage
import com.flixvora.data.MediaTitle
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.theme.LocalAccentTheme

/**
 * Paged grid for one server tab (Movies, Short dramas, Music videos, Education …).
 * Rows come straight from `category/{tabId}` so the same screen powers every
 * content family MovieBox publishes.
 */
@Composable
fun FlixBrowseScreen(
    title: String,
    items: List<MediaTitle>,
    isLoading: Boolean,
    hasMore: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenDetail: (MediaTitle) -> Unit,
) {
    val accent = LocalAccentTheme.current
    val gridState = rememberLazyGridState()

    val nearEnd by remember {
        derivedStateOf {
            val last = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= items.size - 6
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
        }

        when {
            items.isEmpty() && isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent.primary)
            }

            items.isEmpty() -> FlixStateMessage(
                title = "Nothing here yet",
                message = "This section has no titles right now.",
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
                    bottom = FlixDimen.s12,
                    top = FlixDimen.s2,
                ),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s3),
            ) {
                items(items, key = { it.id }) { item ->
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
                            listOf(item.year.toString(), item.quality)
                                .filter { it.isNotBlank() && it != "0" }
                                .joinToString(" · "),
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
}
