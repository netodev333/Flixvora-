package com.flixvora.ui.design

import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.flixvora.core.MetaLine
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.flixvora.data.MediaTitle
import com.flixvora.ui.theme.LocalAccentTheme
import kotlinx.coroutines.delay

enum class FlixRowLayout { POSTER, LANDSCAPE }

@Composable
fun FlixSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            color = FlixColor.textPrimary,
            fontSize = FlixType.titleSm,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            Text(
                text = actionLabel,
                color = LocalAccentTheme.current.primary,
                fontSize = FlixType.bodySm,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(enabled = onAction != null) { onAction?.invoke() },
            )
        }
    }
}

@Composable
fun FlixPosterCard(
    item: MediaTitle,
    modifier: Modifier = Modifier,
    width: Dp = FlixDimen.posterWidth,
    badge: String? = null,
    onClick: () -> Unit,
) {
    Column(modifier.width(width).clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(FlixDimen.posterAspect)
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
                    color = LocalAccentTheme.current.primary,
                    trackColor = FlixColor.border,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp),
                )
            }
            if (badge != null) {
                Text(
                    text = badge,
                    color = LocalAccentTheme.current.onPrimary,
                    fontSize = FlixType.micro,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(FlixDimen.s1)
                        .background(LocalAccentTheme.current.primary, RoundedCornerShape(FlixDimen.radiusXs))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
            if (item.quality.isNotBlank()) {
                Text(
                    text = item.quality,
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.micro,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(FlixDimen.s1)
                        .background(FlixColor.scrim, RoundedCornerShape(FlixDimen.radiusXs))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                )
            }
        }
        Spacer(Modifier.height(FlixDimen.s1))
        Text(
            text = item.title,
            color = FlixColor.textPrimary,
            fontSize = FlixType.bodySm,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = MetaLine.join(MetaLine.year(item.year), item.rating),
            color = FlixColor.textTertiary,
            fontSize = FlixType.caption,
            maxLines = 1,
        )
    }
}

@Composable
fun FlixLandscapeCard(
    item: MediaTitle,
    modifier: Modifier = Modifier,
    width: Dp = FlixDimen.landscapeWidth,
    onClick: () -> Unit,
) {
    Column(modifier.width(width).clickable(onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(FlixDimen.landscapeAspect)
                .clip(RoundedCornerShape(FlixDimen.radiusSm))
                .background(FlixColor.raised),
        ) {
            AsyncImage(
                model = item.backdropUrl.ifBlank { item.posterUrl },
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(listOf(Color.Transparent, FlixColor.scrim)),
                    ),
            )
            val progress = item.continueProgress
            if (progress != null) {
                Text(
                    text = item.continueEpisode ?: "$progress% watched",
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.micro,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(FlixDimen.s2),
                )
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    color = LocalAccentTheme.current.primary,
                    trackColor = FlixColor.scrim,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(3.dp),
                )
            }
        }
        Spacer(Modifier.height(FlixDimen.s1))
        Text(
            text = item.title,
            color = FlixColor.textPrimary,
            fontSize = FlixType.bodySm,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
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
) {
    if (items.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(top = FlixDimen.sectionGap)) {
        FlixSectionHeader(title = title, actionLabel = actionLabel, onAction = onAction)
        LazyRow(
            contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
            horizontalArrangement = Arrangement.spacedBy(FlixDimen.cardGap),
        ) {
            items(items, key = { it.id }) { item ->
                if (layout == FlixRowLayout.POSTER) {
                    FlixPosterCard(item = item, badge = badgeFor(item)) { onItem(item) }
                } else {
                    FlixLandscapeCard(item = item) { onItem(item) }
                }
            }
        }
    }
}

@Composable
fun FlixFilterChips(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentTheme.current
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
    ) {
        items(options) { option ->
            val active = option == selected
            Box(
                Modifier
                    .clip(RoundedCornerShape(FlixDimen.pill))
                    .background(if (active) accent.primary else FlixColor.raised)
                    .border(
                        width = 1.dp,
                        color = if (active) accent.primary else FlixColor.border,
                        shape = RoundedCornerShape(FlixDimen.pill),
                    )
                    .clickable { onSelect(option) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = option,
                    color = if (active) accent.onPrimary else FlixColor.textSecondary,
                    fontSize = FlixType.bodySm,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                )
            }
        }
    }
}

@Composable
fun FlixHeroCarousel(
    items: List<MediaTitle>,
    onPlay: (MediaTitle) -> Unit,
    onDetails: (MediaTitle) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val pagerState = rememberPagerState(pageCount = { items.size })
    val context = LocalContext.current
    val autoAdvance = remember(context) { heroAutoAdvanceAllowed(context) }
    LaunchedEffect(items.size, autoAdvance) {
        if (items.size > 1 && autoAdvance) {
            while (true) {
                delay(FlixMotion.heroAdvanceMs)
                val next = (pagerState.currentPage + 1) % items.size
                pagerState.animateScrollToPage(next)
            }
        }
    }
    Column(modifier.fillMaxWidth()) {
        HorizontalPager(state = pagerState, modifier = Modifier.fillMaxWidth().height(232.dp)) { page ->
            val item = items[page]
            Box(Modifier.fillMaxSize().clickable { onDetails(item) }) {
                AsyncImage(
                    model = item.backdropUrl.ifBlank { item.posterUrl },
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.55f to FlixColor.bg.copy(alpha = 0.55f),
                                1f to FlixColor.bg,
                            ),
                        ),
                )
                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s4),
                ) {
                    Text(
                        text = item.title,
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleLg,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.height(FlixDimen.s1))
                    Text(
                        text = MetaLine.join(
                            MetaLine.year(item.year),
                            item.rating,
                            item.genres.firstOrNull(),
                        ),
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.bodySm,
                        maxLines = 1,
                    )
                    Spacer(Modifier.height(FlixDimen.s3))
                    Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                        Button(
                            onClick = { onPlay(item) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = LocalAccentTheme.current.primary,
                                contentColor = LocalAccentTheme.current.onPrimary,
                            ),
                            shape = RoundedCornerShape(FlixDimen.radiusSm),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Play", fontWeight = FontWeight.Bold, fontSize = FlixType.bodySm)
                        }
                        OutlinedButton(
                            onClick = { onDetails(item) },
                            shape = RoundedCornerShape(FlixDimen.radiusSm),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            border = BorderStroke(1.dp, FlixColor.border),
                        ) {
                            Icon(
                                Icons.Filled.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = FlixColor.textPrimary,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("My list", color = FlixColor.textPrimary, fontSize = FlixType.bodySm)
                        }
                    }
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = FlixDimen.s2),
            horizontalArrangement = Arrangement.Center,
        ) {
            repeat(items.size) { index ->
                Box(
                    Modifier
                        .padding(horizontal = 3.dp)
                        .size(if (index == pagerState.currentPage) 7.dp else 5.dp)
                        .clip(RoundedCornerShape(FlixDimen.pill))
                        .background(
                            if (index == pagerState.currentPage) LocalAccentTheme.current.primary else FlixColor.border,
                        ),
                )
            }
        }
    }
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
        modifier.fillMaxWidth().padding(FlixDimen.s6),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(title, color = FlixColor.textPrimary, fontSize = FlixType.titleSm, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(FlixDimen.s2))
        Text(message, color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(FlixDimen.s3))
            Button(onClick = onAction, shape = RoundedCornerShape(FlixDimen.radiusSm)) { Text(actionLabel) }
        }
    }
}

@Composable
fun FlixSkeletonRow(title: String? = null) {
    Column(Modifier.fillMaxWidth().padding(top = FlixDimen.sectionGap)) {
        if (title != null) FlixSectionHeader(title)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding),
            horizontalArrangement = Arrangement.spacedBy(FlixDimen.cardGap),
        ) {
            repeat(3) {
                Box(
                    Modifier
                        .width(FlixDimen.posterWidth)
                        .aspectRatio(FlixDimen.posterAspect)
                        .clip(RoundedCornerShape(FlixDimen.radiusSm))
                        .background(FlixColor.raised),
                )
            }
        }
    }
}

/**
 * The carousel never reaches an idle frame while it rotates, and it keeps moving for
 * users who asked the system to remove animations or who are running a screen reader.
 */
private fun heroAutoAdvanceAllowed(context: Context): Boolean {
    val screenReaderOn =
        (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isEnabled == true
    val animatorScale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    )
    return !screenReaderOn && animatorScale > 0f
}
