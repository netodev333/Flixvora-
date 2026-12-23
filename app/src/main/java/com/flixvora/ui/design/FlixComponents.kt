package com.flixvora.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flixvora.data.MediaTitle

enum class FlixRowLayout { POSTER, LANDSCAPE }

@Composable
fun FlixSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    icon: ImageVector = Icons.Filled.PlayArrow,
) {
    SectionHeader(
        title = title,
        icon = icon,
        modifier = modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
        actionLabel = actionLabel,
        onAction = onAction,
    )
}

@Composable
fun FlixPosterCard(
    item: MediaTitle,
    modifier: Modifier = Modifier,
    width: Dp = FlixDimen.posterWidth,
    badge: String? = null,
    onRemove: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    PosterCard(
        item = item,
        modifier = modifier,
        width = width,
        badge = badge,
        onRemove = onRemove,
        onClick = onClick,
    )
}

@Composable
fun FlixLandscapeCard(
    item: MediaTitle,
    modifier: Modifier = Modifier,
    width: Dp = FlixDimen.landscapeWidth,
    onClick: () -> Unit,
) {
    LandscapeCard(item = item, modifier = modifier, width = width, onClick = onClick)
}

@Composable
fun FlixMediaRow(
    title: String,
    items: List<MediaTitle>,
    layout: FlixRowLayout = FlixRowLayout.POSTER,
    onItem: (MediaTitle) -> Unit,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    badgeFor: (MediaTitle) -> String? = { null },
    icon: ImageVector = Icons.Filled.PlayArrow,
) {
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = FlixDimen.sectionGap)) {
        SectionHeader(
            title = title,
            icon = if (layout == FlixRowLayout.POSTER) icon else Icons.Filled.Sync,
            modifier = Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
            actionLabel = actionLabel,
            onAction = onAction,
        )
        val railState = rememberLazyListState()
        RailSwipeSound(railState)
        LazyRow(
            state = railState,
            contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
            horizontalArrangement = Arrangement.spacedBy(FlixDimen.cardGap),
        ) {
            items(items, key = { it.id }) { item ->
                if (layout == FlixRowLayout.POSTER) {
                    PosterCard(item = item, badge = badgeFor(item)) { onItem(item) }
                } else {
                    LandscapeCard(item = item) { onItem(item) }
                }
            }
        }
    }
}

/**
 * Three posters on one line. The Trending feed is a single vertical list, so its paged tail fills
 * fixed rows instead of nesting a grid inside it.
 */
@Composable
fun FlixPosterTriplet(
    items: List<MediaTitle>,
    onItem: (MediaTitle) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s1),
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.cardGap),
    ) {
        items.forEach { item ->
            PosterCard(
                item = item,
                modifier = Modifier.weight(1f),
                width = null,
                onClick = { onItem(item) },
            )
        }
        repeat(3 - items.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
fun FlixFilterChips(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    FilterPillRow(options = options, selected = selected, onSelect = onSelect, modifier = modifier)
}

@Composable
fun FlixHeroCarousel(
    items: List<MediaTitle>,
    onPlay: (MediaTitle) -> Unit,
    onDetails: (MediaTitle) -> Unit,
    modifier: Modifier = Modifier,
    onCurrentChange: (MediaTitle) -> Unit = {},
) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    HeroDeck(
        items = items,
        onPlay = onPlay,
        onDetails = onDetails,
        modifier = modifier,
        autoAdvance = heroAutoAdvanceAllowed(context),
        compact = true,
        onCurrentChange = onCurrentChange,
    )
}

@Composable
fun FlixStateMessage(
    title: String,
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier
            .fillMaxWidth()
            .padding(FlixDimen.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            title,
            color = FlixColor.textPrimary,
            fontSize = FlixType.titleSm,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(FlixDimen.s2))
        Text(
            message,
            color = FlixColor.textSecondary,
            fontSize = FlixType.bodySm,
            textAlign = TextAlign.Center,
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(FlixDimen.s4))
            AccentPill(text = actionLabel, icon = null, onClick = onAction)
        }
    }
}

@Composable
fun FlixSkeletonRow(title: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = FlixDimen.sectionGap)) {
        if (title != null) {
            FlixSectionHeader(title)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding),
            horizontalArrangement = Arrangement.spacedBy(FlixDimen.cardGap),
        ) {
            repeat(3) {
                Box(
                    Modifier
                        .width(FlixDimen.posterWidth)
                        .aspectRatio(FlixDimen.posterAspect)
                        .glassControl(shape = RoundedCornerShape(FlixDimen.radiusSm)),
                )
            }
        }
    }
}

/**
 * "Top 10 this week": the outlined numeral carries the rank, the poster carries the title.
 * Rank comes from the catalogue, so this rail and the Rank screen agree.
 */
@Composable
fun TopTenRow(
    items: List<MediaTitle>,
    onItem: (MediaTitle) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val railState = rememberLazyListState()
    RailSwipeSound(railState)
    LazyRow(
        state = railState,
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s1),
    ) {
        itemsIndexed(items.take(10), key = { _, item -> "top10-${item.id}" }) { index, item ->
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = "${index + 1}",
                    color = Color.White.copy(alpha = 0.34f),
                    style = TextStyle(
                        fontSize = 52.sp,
                        lineHeight = 52.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-4).sp,
                        drawStyle = Stroke(width = 1.6f),
                    ),
                    modifier = Modifier.padding(bottom = FlixDimen.s3),
                )
                PosterCard(
                    item = item,
                    width = 88.dp,
                    modifier = Modifier.offset(x = (-8).dp),
                    onClick = { onItem(item) },
                )
            }
        }
    }
}
