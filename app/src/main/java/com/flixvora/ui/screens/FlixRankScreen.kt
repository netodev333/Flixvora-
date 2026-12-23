package com.flixvora.ui.screens

import com.flixvora.core.MetaLine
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.flixvora.data.MediaTitle
import com.flixvora.data.model.RankingCategory
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FilterPillRow
import com.flixvora.ui.design.FlixScreenBar
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.design.InfoChip
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.ui.design.LocalBottomBarSpace

@Composable
fun FlixRankScreen(
    categories: List<RankingCategory>,
    items: List<MediaTitle>,
    selectedType: String?,
    isLoading: Boolean,
    isLoadingMore: Boolean = false,
    hasMore: Boolean = false,
    error: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
    onSelectCategory: (String?) -> Unit,
    onOpenTitle: (MediaTitle) -> Unit,
) {
    val accent = LocalAccentTheme.current
    val bottomSpace = LocalBottomBarSpace.current

    Column(Modifier.fillMaxSize().background(FlixColor.bg)) {
        FlixScreenBar(
            title = stringResource(R.string.rankings),
            subtitle = "Charts refresh when you open this screen",
            onBack = onBack,
            actions = {
                if (isLoading) CircularProgressIndicator(
                    color = accent.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            },
        )

        if (categories.isNotEmpty()) {
            val labels = categories.map { it.name }
            val selectedLabel = categories.firstOrNull { it.type == selectedType }?.name
                ?: labels.firstOrNull().orEmpty()
            FilterPillRow(
                options = labels,
                selected = selectedLabel,
                onSelect = { label ->
                    onSelectCategory(categories.firstOrNull { it.name == label }?.type)
                },
            )
        }

        when {
            isLoading && items.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(color = accent.primary) }

            error != null -> FlixStateMessage(
                title = "Could not load rankings",
                message = error,
                actionLabel = "Retry",
                onAction = onRetry,
                modifier = Modifier.padding(top = FlixDimen.s12),
            )

            items.isEmpty() -> FlixStateMessage(
                title = "Nothing ranked yet",
                message = "This chart is empty right now.",
                modifier = Modifier.padding(top = FlixDimen.s12),
            )

            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = FlixDimen.screenPadding,
                    end = FlixDimen.screenPadding,
                    top = FlixDimen.s4,
                    bottom = bottomSpace + FlixDimen.s12,
                ),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                itemsIndexed(items, key = { index, item -> "${item.id}-$index" }) { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .glassControl(shape = RoundedCornerShape(14.dp))
                            .clickable { onOpenTitle(item) }
                            .padding(FlixDimen.s3),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s3),
                    ) {
                        Box(
                            Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(FlixDimen.pill))
                                .background(accent.primary.copy(alpha = if (index < 3) 0.20f else 0.08f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${index + 1}",
                                color = if (index < 3) accent.bright else FlixColor.textSecondary,
                                fontSize = FlixType.bodySm,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        AsyncImage(
                            model = item.posterUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(width = 48.dp, height = 66.dp)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodyMd,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (item.year > 0) InfoChip(item.year.toString())
                                if (!item.rating.isNullOrBlank()) InfoChip("★ ${item.rating}")
                                if (!item.duration.isNullOrBlank()) InfoChip(item.duration)
                            }
                        }
                    }
                }
                if (hasMore) {
                    item("rank-load-more") {
                        LaunchedEffect(items.size, hasMore) { onLoadMore() }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = FlixDimen.s4),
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
