package com.flixvora.ui.screens

import com.flixvora.core.MetaLine
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.theme.LocalAccentTheme

@Composable
fun FlixRankScreen(
    categories: List<RankingCategory>,
    items: List<MediaTitle>,
    selectedType: String?,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onSelectCategory: (String?) -> Unit,
    onOpenTitle: (MediaTitle) -> Unit,
) {
    val accent = LocalAccentTheme.current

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
            Text(stringResource(R.string.rankings),
                color = FlixColor.textPrimary,
                fontSize = FlixType.titleMd,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            if (isLoading) CircularProgressIndicator(
                color = accent.primary,
                strokeWidth = 2.dp,
                modifier = Modifier.size(18.dp),
            )
        }

        if (categories.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                items(categories, key = { it.type.ifBlank { it.name } }) { category ->
                    val selected = category.type == selectedType
                    Text(
                        text = category.name,
                        color = if (selected) accent.onPrimary else FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) accent.primary else FlixColor.card)
                            .clickable { onSelectCategory(category.type) }
                            .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
                    )
                }
            }
        }

        when {
            isLoading && items.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(color = accent.primary) }

            items.isEmpty() -> FlixStateMessage(
                title = "Nothing ranked yet",
                message = error ?: "This chart is empty right now.",
                actionLabel = "Retry",
                onAction = onRetry,
                modifier = Modifier.padding(top = FlixDimen.s12),
            )

            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = FlixDimen.screenPadding,
                    end = FlixDimen.screenPadding,
                    top = FlixDimen.s4,
                    bottom = FlixDimen.s12,
                ),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                itemsIndexed(items, key = { index, item -> "${item.id}-$index" }) { index, item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(FlixColor.card)
                            .clickable { onOpenTitle(item) }
                            .padding(FlixDimen.s3),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s3),
                    ) {
                        Text(
                            text = "${index + 1}",
                            color = accent.bright,
                            fontSize = FlixType.titleMd,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.width(28.dp),
                        )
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
                            val meta = MetaLine.join(
                                MetaLine.year(item.year),
                                MetaLine.rating(item.rating),
                                item.duration,
                            )
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    color = FlixColor.textTertiary,
                                    fontSize = FlixType.micro,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
