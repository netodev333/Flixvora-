package com.flixvora.ui.design

import android.content.Context
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.Sfx
import com.flixvora.core.sfx.selection
import com.flixvora.data.MediaTitle
import com.flixvora.ui.theme.LocalAccentTheme
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.absoluteValue

/**
 * Shuffler-style primitives: black canvas, per-section accent, pill controls,
 * fanned hero deck and chip badges on posters.
 */

fun posterBrush(seed: String): Brush {
    val h = seed.hashCode().absoluteValue
    val hueA = (h % 360).toFloat()
    val hueB = ((h / 7) % 360).toFloat()
    return Brush.verticalGradient(
        listOf(
            Color.hsl(hueA, 0.42f, 0.22f),
            Color.hsl(hueB, 0.55f, 0.10f),
            Color.hsl(hueA, 0.30f, 0.06f),
        )
    )
}

/** The deck keeps moving for screen-reader users and when animations are off. */
fun heroAutoAdvanceAllowed(context: Context): Boolean {
    val screenReaderOn =
        (context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager)?.isEnabled == true
    val animatorScale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f
    )
    return !screenReaderOn && animatorScale > 0f
}

@Composable
fun PillTabs(
    items: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    frosted: Boolean = false,
    glass: LiquidGlassState? = null,
) {
    val accent = LocalAccentTheme.current
    val haze = LocalFlixHaze.current
    val feedback = LocalFeedback.current
    val pill = RoundedCornerShape(FlixDimen.pill)
    Row(
        modifier = modifier
            .then(if (glass != null) Modifier.glassLightTracking(glass) else Modifier)
            .then(
                when {
                    glass != null && frosted && haze != null -> Modifier
                        .flixFrosted(haze, pill, blurRadius = 14.dp, tintAlpha = 0.15f)
                        .liquidGlass(glass, pill, FlixDimen.pill, drawBackdrop = false)
                    glass != null -> Modifier.liquidGlass(glass, pill, FlixDimen.pill)
                    frosted && haze != null -> Modifier.flixFrosted(haze, pill)
                    else -> Modifier.glassControl(shape = pill)
                }
            )
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        items.forEachIndexed { index, label ->
            val active = index == selected
            val activeScale = bouncySelectedScale(active, selectedScale = 1.05f)
            val pillColor by animateColorAsState(
                targetValue = if (active) FlixColor.selected else Color.Transparent,
                animationSpec = tween(FlixMotion.fast),
                label = "pillColor",
            )
            val tabShape = RoundedCornerShape(FlixDimen.pill)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .graphicsLayer {
                        scaleX = activeScale.value
                        scaleY = activeScale.value
                    }
                    .clip(tabShape)
                    .background(pillColor)
                    .then(
                        if (active) {
                            Modifier.border(
                                width = 1.dp,
                                brush = Brush.horizontalGradient(
                                    listOf(
                                        accent.primary.copy(alpha = 0.85f),
                                        FlixColor.gradStart.copy(alpha = 0.85f),
                                        FlixColor.gradEnd.copy(alpha = 0.75f),
                                    )
                                ),
                                shape = tabShape,
                            )
                        } else {
                            Modifier
                        }
                    )
                    .bounceClickable(pressedScale = 0.94f, sound = null, haptic = null) {
                        feedback.selection()
                        onSelect(index)
                    }
                    .padding(vertical = 8.dp, horizontal = 2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    color = if (active) FlixColor.onSelected else FlixColor.textSecondary,
                    fontSize = if (items.size > 3) 10.sp else FlixType.bodySm,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val accent = LocalAccentTheme.current
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(accent.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = accent.primary, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = title,
            color = FlixColor.textPrimary,
            fontSize = FlixType.titleSm,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null) {
            Text(
                text = actionLabel,
                color = accent.primary,
                fontSize = FlixType.bodySm,
                fontWeight = FontWeight.SemiBold,
                // The bare text was a ~14dp tap target with no press cue; pad it to a real target
                // and bounce like every other control.
                modifier = Modifier
                    .clip(RoundedCornerShape(FlixDimen.pill))
                    .bounceClickable(enabled = onAction != null, pressedScale = 0.92f) {
                        onAction?.invoke()
                    }
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
fun AccentPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = Icons.Filled.PlayArrow,
    sound: Sfx? = Sfx.TAP,
    haptic: FlixHaptic? = FlixHaptic.LIGHT,
    /** False keeps the pill in place, greyed, and swallows the tap: used while work is running. */
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(FlixDimen.pill))
            .background(if (enabled) accent.primary else FlixColor.raised)
            .then(
                if (enabled) {
                    Modifier.bounceClickable(pressedScale = 0.93f, sound = sound, haptic = haptic, onClick = onClick)
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 18.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        val ink = if (enabled) accent.onPrimary else FlixColor.textTertiary
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = ink, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(text, color = ink, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
fun GhostPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    selected: Boolean = false,
    sound: Sfx? = Sfx.TAP,
    haptic: FlixHaptic? = FlixHaptic.LIGHT,
    onClick: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(FlixDimen.pill))
            .background(if (selected) accent.primary else FlixColor.card)
            .bounceClickable(pressedScale = 0.93f, sound = sound, haptic = haptic, onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) accent.onPrimary else FlixColor.textSecondary,
                modifier = Modifier.size(14.dp),
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text,
            color = if (selected) accent.onPrimary else FlixColor.textPrimary,
            fontSize = FlixType.bodySm,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentTheme.current
    Row(
        modifier = Modifier
            .then(
                if (selected) {
                    Modifier.glassAccent(accent.primary, shape = RoundedCornerShape(FlixDimen.pill))
                } else {
                    Modifier.glassControl(shape = RoundedCornerShape(FlixDimen.pill))
                }
            )
            .bounceClickable(pressedScale = 0.93f, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text,
            color = if (selected) accent.primary else FlixColor.textSecondary,
            fontSize = FlixType.caption,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
        )
    }
}

@Composable
fun RatingChip(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(FlixDimen.pill))
            .background(FlixColor.bg.copy(alpha = 0.72f))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Star,
            contentDescription = null,
            tint = com.flixvora.ui.theme.RatingGold,
            modifier = Modifier.size(10.dp),
        )
        Spacer(Modifier.width(3.dp))
        Text(text, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun InfoChip(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = FlixColor.textSecondary,
        fontSize = FlixType.caption,
        fontWeight = FontWeight.Medium,
        maxLines = 1,
        modifier = modifier
            .glassControl(shape = RoundedCornerShape(FlixDimen.pill))
            .padding(horizontal = 9.dp, vertical = 4.dp),
    )
}

@Composable
fun ProgressChip(text: String, modifier: Modifier = Modifier) {
    val accent = LocalAccentTheme.current
    Text(
        text = text,
        color = accent.onPrimary,
        fontSize = 9.sp,
        fontWeight = FontWeight.Bold,
        modifier = modifier
            .clip(RoundedCornerShape(FlixDimen.pill))
            .background(accent.primary)
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@Composable
private fun PlayOverlay(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(FlixColor.bg.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun PosterCard(
    item: MediaTitle,
    modifier: Modifier = Modifier,
    /** Null lets the caller size the card, e.g. a weighted tile in a fixed row. */
    width: Dp? = FlixDimen.posterWidth,
    badge: String? = null,
    /** Non-null draws a remove chip inside the poster, clear of the rating and progress chips. */
    onRemove: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val progress = item.continueProgress
    val placeholder = remember(item.id) { posterBrush(item.id) }
    Column(
        (if (width != null) modifier.width(width) else modifier)
            .bounceClickable(pressedScale = 0.95f, onClick = onClick)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(FlixDimen.posterAspect)
                .clip(RoundedCornerShape(FlixDimen.radiusSm))
                .background(placeholder),
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.55f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.45f),
                        )
                    ),
            )
            if (item.rating.isNotBlank()) {
                RatingChip(item.rating, Modifier.align(Alignment.TopStart).padding(6.dp))
            }
            when {
                progress != null && progress > 0 -> ProgressChip(
                    "$progress%",
                    Modifier.align(Alignment.TopEnd).padding(6.dp),
                )
                !badge.isNullOrBlank() -> ProgressChip(badge, Modifier.align(Alignment.TopEnd).padding(6.dp))
            }
            if (progress != null && progress > 0) {
                PlayOverlay(Modifier.align(Alignment.Center))
            }
            if (onRemove != null) {
                Box(
                    Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .bounceClickable(pressedScale = 0.85f, sound = null, haptic = null, onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Remove from My list",
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            color = FlixColor.textPrimary,
            fontSize = FlixType.bodySm,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun LandscapeCard(
    item: MediaTitle,
    modifier: Modifier = Modifier,
    width: Dp = FlixDimen.landscapeWidth,
    onClick: () -> Unit,
) {
    val placeholder = remember(item.id) { posterBrush(item.id) }
    Column(modifier.width(width).bounceClickable(pressedScale = 0.96f, onClick = onClick)) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(FlixDimen.landscapeAspect)
                .clip(RoundedCornerShape(FlixDimen.radiusMd))
                .background(placeholder),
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
                    .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)))),
            )
            item.continueProgress?.let { progress ->
                if (progress > 0) {
                    ProgressChip("$progress%", Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.title,
            color = FlixColor.textPrimary,
            fontSize = FlixType.bodySm,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun FilterPillRow(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(horizontal = FlixDimen.screenPadding),
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
    ) {
        items(options) { option ->
            FilterPill(text = option, selected = option == selected, onClick = { onSelect(option) })
        }
    }
}

/**
 * Fanned three-poster deck: centre card opens details, side cards step the deck.
 *
 * The card follows the finger, then hands the deck over with a spring: the outgoing card slides
 * out, the incoming one arrives from the other side and overshoots slightly before settling. Auto
 * advance and side taps run the same transition, so a swipe never looks like a jump cut.
 */
@Composable
fun HeroDeck(
    items: List<MediaTitle>,
    onPlay: (MediaTitle) -> Unit,
    onDetails: (MediaTitle) -> Unit,
    modifier: Modifier = Modifier,
    autoAdvance: Boolean = true,
    /** The card on show, so the chrome above it can wear its colours. */
    onCurrentChange: (MediaTitle) -> Unit = {},
) {
    if (items.isEmpty()) return
    val accent = LocalAccentTheme.current
    val feedback = LocalFeedback.current
    val scope = rememberCoroutineScope()
    // Keyed by the cards on show, not by list size: a grid that pages in more titles must not
    // throw the deck back to its first card.
    val deckKey = remember(items) { items.take(5).joinToString("|") { it.id } }
    val busy = remember(deckKey) { AtomicBoolean(false) }
    var index by remember(deckKey) { mutableIntStateOf(0) }
    // Bumped on every user gesture so the auto-advance timer restarts instead of sliding away the
    // card the user just chose.
    var manualTick by remember(deckKey) { mutableIntStateOf(0) }
    var dragX by remember(deckKey) { mutableFloatStateOf(0f) }
    var dragTotal by remember(deckKey) { mutableFloatStateOf(0f) }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val density = LocalDensity.current
        val cardWidth = maxWidth * 0.60f
        val deckWidthPx = with(density) { cardWidth.toPx() }
        val pullFraction = {
            if (deckWidthPx > 0f) (dragX / deckWidthPx).coerceIn(-1f, 1f) else 0f
        }

        suspend fun animateStep(delta: Int) {
            if (items.size < 2 || !busy.compareAndSet(false, true)) return
            try {
                val travel = deckWidthPx * 0.62f
                animate(dragX, -delta * travel, animationSpec = tween(150)) { value, _ -> dragX = value }
                index = (index + delta + items.size) % items.size
                dragX = delta * travel
                animate(dragX, 0f, animationSpec = FlixMotion.bouncySpring) { value, _ -> dragX = value }
            } finally {
                busy.set(false)
            }
        }

        fun step(delta: Int) {
            if (items.size < 2) return
            manualTick++
            feedback.play(Sfx.CARD_SWIPE)
            feedback.haptic(FlixHaptic.LIGHT)
            scope.launch { animateStep(delta) }
        }

        LaunchedEffect(deckKey, autoAdvance, manualTick) {
            if (items.size > 1 && autoAdvance) {
                while (true) {
                    delay(FlixMotion.heroAdvanceMs)
                    scope.launch { animateStep(1) }
                }
            }
        }

        val current = items[index % items.size]
        val left = items[(index - 1 + items.size) % items.size]
        val right = items[(index + 1) % items.size]

        LaunchedEffect(current.id) { onCurrentChange(current) }

        // Soft key light tinted by the card on show: the deck sits in the page instead of
        // floating on a flat black band.
        val glow = remember(current.id) {
            val hue = (current.id.hashCode().absoluteValue % 360).toFloat()
            Brush.radialGradient(
                colors = listOf(
                    Color.hsl(hue, 0.55f, 0.42f).copy(alpha = 0.34f),
                    Color.hsl((hue + 28f) % 360f, 0.48f, 0.30f).copy(alpha = 0.12f),
                    Color.Transparent,
                ),
            )
        }
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(360.dp)
                .background(glow),
        )

        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .pointerInput(items.size, deckWidthPx) {
                        detectHorizontalDragGestures(
                            onDragStart = { dragTotal = 0f },
                            onDragCancel = {
                                dragTotal = 0f
                                scope.launch {
                                    animate(dragX, 0f, animationSpec = FlixMotion.bouncySpring) { value, _ -> dragX = value }
                                }
                            },
                            onDragEnd = {
                                val distance = dragTotal
                                dragTotal = 0f
                                val threshold = (deckWidthPx * 0.18f).coerceAtLeast(48f)
                                when {
                                    distance <= -threshold -> step(1)
                                    distance >= threshold -> step(-1)
                                    else -> scope.launch {
                                        animate(dragX, 0f, animationSpec = FlixMotion.bouncySpring) { value, _ -> dragX = value }
                                    }
                                }
                            },
                        ) { change, dragAmount ->
                            dragTotal += dragAmount
                            dragX += dragAmount
                            change.consume()
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                val cardHeight = 340.dp
                val sideWidth = cardWidth * 0.82f
                val sideHeight = cardHeight * 0.84f

                // Side cards drift and grow with the pull, so the deck reads as one object.
                // Everything that depends on dragX is read inside graphicsLayer, which invalidates
                // the layer only: recomposing three cards (and their posters) every drag frame is
                // what made the swipe stutter.
                Box(
                    modifier = Modifier
                        .width(sideWidth)
                        .height(sideHeight)
                        .graphicsLayer {
                            val p = pullFraction()
                            translationX = -cardWidth.toPx() * 0.56f + cardWidth.toPx() * 0.14f * p
                            val grow = 0.84f + 0.06f * p.coerceAtLeast(0f)
                            scaleX = grow
                            scaleY = grow
                            rotationZ = -7f
                        }
                        .clip(RoundedCornerShape(FlixDimen.radiusSm))
                        .bounceClickable(pressedScale = 0.9f, sound = null, haptic = null) { step(-1) },
                ) {
                    DeckArt(left, Modifier.fillMaxSize(), dim = 0.34f)
                }
                Box(
                    modifier = Modifier
                        .width(sideWidth)
                        .height(sideHeight)
                        .graphicsLayer {
                            val p = pullFraction()
                            translationX = cardWidth.toPx() * 0.56f + cardWidth.toPx() * 0.14f * p
                            val grow = 0.84f - 0.06f * p.coerceAtMost(0f)
                            scaleX = grow
                            scaleY = grow
                            rotationZ = 7f
                        }
                        .clip(RoundedCornerShape(FlixDimen.radiusSm))
                        .bounceClickable(pressedScale = 0.9f, sound = null, haptic = null) { step(1) },
                ) {
                    DeckArt(right, Modifier.fillMaxSize(), dim = 0.34f)
                }
                Box(
                    modifier = Modifier
                        .width(cardWidth)
                        .height(cardHeight)
                        .graphicsLayer {
                            translationX = dragX
                            rotationZ = -pullFraction() * 6f
                        }
                        .clip(RoundedCornerShape(FlixDimen.radiusMd))
                        .bounceClickable(pressedScale = 0.97f) { onDetails(current) },
                ) {
                    DeckArt(current, Modifier.fillMaxSize(), showChips = true)
                }
            }

            Spacer(Modifier.height(FlixDimen.s4))
            AnimatedContent(
                targetState = current,
                transitionSpec = {
                    (slideInVertically { it / 5 } + fadeIn(tween(FlixMotion.fast))) togetherWith
                        (slideOutVertically { -it / 5 } + fadeOut(tween(FlixMotion.instant)))
                },
                label = "heroTitle",
            ) { title ->
                Text(
                    text = title.title,
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.titleLg,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = FlixDimen.s6),
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = listOfNotNull(
                    current.year.takeIf { it > 0 }?.toString(),
                    current.genres.firstOrNull()?.uppercase(),
                ).joinToString(" · "),
                color = FlixColor.textSecondary,
                fontSize = FlixType.caption,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccentPill(text = "View Details", onClick = { onDetails(current) })
                Spacer(Modifier.width(14.dp))
                Text(
                    text = "${(index + 1).toString().padStart(2, '0')} / ${items.size.toString().padStart(2, '0')}",
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.caption,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accent.primary.copy(alpha = 0.16f))
                        .bounceClickable(pressedScale = 0.86f) { onPlay(current) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.PlayArrow, "Play", tint = accent.primary, modifier = Modifier.size(18.dp))
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                items.indices.take(6).forEach { i ->
                    val active = i == index % 6
                    val width by animateDpAsState(
                        targetValue = if (active) 16.dp else 5.dp,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                        label = "dotWidth",
                    )
                    Box(
                        modifier = Modifier
                            .width(width)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (active) accent.primary else FlixColor.border),
                    )
                }
            }
            AnimatedVisibility(
                visible = manualTick == 0 && items.size > 1,
                enter = fadeIn(tween(FlixMotion.normal)),
                exit = fadeOut(tween(FlixMotion.instant)),
            ) {
                Text(
                    text = "Swipe the deck",
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.micro,
                    letterSpacing = 0.8.sp,
                    modifier = Modifier.padding(top = FlixDimen.s2),
                )
            }
        }
    }
}

@Composable
private fun DeckArt(
    item: MediaTitle,
    modifier: Modifier,
    showChips: Boolean = false,
    dim: Float = 0f,
) {
    val placeholder = remember(item.id) { posterBrush(item.id) }
    Box(modifier.background(placeholder)) {
        AsyncImage(
            model = item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.6f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.55f),
                    )
                ),
        )
        if (dim > 0f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim)))
        if (showChips) {
            if (item.rating.isNotBlank()) {
                RatingChip(item.rating, Modifier.align(Alignment.TopStart).padding(8.dp))
            }
            item.continueProgress?.let { progress ->
                if (progress > 0) {
                    ProgressChip("$progress%", Modifier.align(Alignment.TopEnd).padding(8.dp))
                }
            }
        }
    }
}

@Composable
fun TileCard(
    label: String,
    icon: ImageVector,
    watermark: ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    Box(
        modifier = modifier
            .glassControl(shape = RoundedCornerShape(FlixDimen.radiusLg), tint = 0.10f)
            .bounceClickable(pressedScale = 0.95f, onClick = onClick)
            .height(96.dp)
            .padding(14.dp),
    ) {
        Icon(
            watermark,
            contentDescription = null,
            tint = accent.primary.copy(alpha = 0.10f),
            modifier = Modifier.align(Alignment.BottomEnd).size(62.dp),
        )
        Column(modifier = Modifier.align(Alignment.BottomStart)) {
            Icon(icon, contentDescription = null, tint = accent.primary, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(10.dp))
            Text(
                label,
                color = FlixColor.textPrimary,
                fontSize = FlixType.bodySm,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
            )
        }
    }
}

data class NavEntry(val label: String, val icon: ImageVector)

/**
 * Five-slot bar with a raised accent button in the middle, like the reference app.
 */
@Composable
fun ShufflerNavBar(
    entries: List<NavEntry>,
    selected: Int,
    onSelect: (Int) -> Unit,
    onCentre: () -> Unit,
    modifier: Modifier = Modifier,
    /** Live backdrop blur inside the pill; null falls back to the plain glass panel. */
    glass: LiquidGlassState? = null,
) {
    val accent = LocalAccentTheme.current
    val haze = LocalFlixHaze.current
    val feedback = LocalFeedback.current
    // Odd counts (three tabs) split as 1 + 2 so the raised button stays near the middle.
    val left = entries.take((entries.size + 1) / 2)
    val right = entries.drop((entries.size + 1) / 2)
    val pill = RoundedCornerShape(FlixDimen.pill)
    // The spot of light rests over the selected tab and follows the finger from there.
    LaunchedEffect(glass, selected, entries.size) {
        glass?.glideLightTo(glassLightFraction(selected, entries.size))
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .then(if (glass != null) Modifier.glassLightTracking(glass) else Modifier)
            .then(
                when {
                    glass != null && haze != null -> Modifier
                        .shadow(12.dp, pill, clip = false)
                        .flixFrosted(haze, pill, blurRadius = 14.dp, tintAlpha = 0.15f)
                        .liquidGlass(glass, pill, FlixDimen.pill, drawBackdrop = false)
                    glass != null -> Modifier
                        .shadow(12.dp, pill, clip = false)
                        .liquidGlass(glass, pill, FlixDimen.pill)
                    haze != null -> Modifier.flixFrosted(haze, pill)
                    else -> Modifier.glassPanel(shape = pill, elevation = 10)
                }
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        left.forEach { entry ->
            val i = entries.indexOf(entry)
            NavIcon(entry, i == selected) {
                // Tabs get their own tick and detent, not the card click.
                feedback.selection()
                onSelect(i)
            }
        }
        // Round, so the primary action never reads as the selected tab (both are accent-filled).
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(accent.primary, FlixColor.gradStart)
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                .bounceClickable(pressedScale = 0.88f, onClick = onCentre),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Menu", tint = accent.onPrimary, modifier = Modifier.size(26.dp))
        }
        right.forEach { entry ->
            val i = entries.indexOf(entry)
            NavIcon(entry, i == selected) {
                feedback.selection()
                onSelect(i)
            }
        }
    }
}

@Composable
private fun NavIcon(entry: NavEntry, active: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentTheme.current
    val scale = bouncySelectedScale(active, selectedScale = 1.12f)
    val shape = RoundedCornerShape(FlixDimen.radiusSm)
    Box(
        modifier = Modifier
            .size(40.dp)
            .then(
                if (active) {
                    Modifier
                        .clip(shape)
                        .background(FlixColor.selected)
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                listOf(
                                    accent.primary.copy(alpha = 0.90f),
                                    FlixColor.gradStart.copy(alpha = 0.85f),
                                )
                            ),
                            shape = shape,
                        )
                } else {
                    Modifier
                }
            )
            // The caller plays the tab tick and its detent; the generic click would double both.
            .bounceClickable(pressedScale = 0.86f, sound = null, haptic = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            entry.icon,
            contentDescription = entry.label,
            tint = if (active) FlixColor.onSelected else FlixColor.textSecondary,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}

data class CentreEntry(val key: String, val label: String, val icon: ImageVector)

@Composable
fun CentreSheet(
    visible: Boolean,
    entries: List<CentreEntry>,
    onDismiss: () -> Unit,
    onPick: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentTheme.current
    Box(modifier.fillMaxSize()) {
        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(FlixColor.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss,
                    ),
            )
        }
        AnimatedVisibility(
            visible = visible,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(animationSpec = spring(dampingRatio = 0.62f, stiffness = 420f)) { it } + fadeIn(),
            exit = slideOutVertically(animationSpec = tween(FlixMotion.fast)) { it } + fadeOut(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .glassPanel(
                        shape = RoundedCornerShape(topStart = FlixDimen.radiusXl, topEnd = FlixDimen.radiusXl),
                        elevation = 18,
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 18.dp),
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(FlixDimen.pill))
                        .background(FlixColor.border),
                )
                Spacer(Modifier.height(16.dp))
                entries.chunked(3).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        row.forEach { entry ->
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                                    .clickable { onPick(entry.key) }
                                    .padding(vertical = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(entry.icon, contentDescription = null, tint = accent.primary, modifier = Modifier.size(22.dp))
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    entry.label,
                                    color = FlixColor.textPrimary,
                                    fontSize = FlixType.caption,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

/** Drag distance, in pixels, that counts as a deliberate hero swipe. */
private const val HERO_SWIPE_THRESHOLD = 60f
