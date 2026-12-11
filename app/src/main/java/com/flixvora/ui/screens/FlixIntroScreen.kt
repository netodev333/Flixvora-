package com.flixvora.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DownloadForOffline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Theaters
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.flixvora.R
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.Sfx
import kotlinx.coroutines.flow.drop
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.design.bounceClickable
import com.flixvora.ui.theme.LocalAccentTheme
import kotlinx.coroutines.launch

private data class IntroPage(
    val icon: ImageVector,
    val headline: String,
    val body: String,
)

private val INTRO_PAGES = listOf(
    IntroPage(
        icon = Icons.Filled.Theaters,
        headline = "Three worlds,\none app",
        body = "Movies, anime and web series — every genre, every mood, in one place.",
    ),
    IntroPage(
        icon = Icons.Filled.AutoAwesome,
        headline = "Swipe the\ntrending deck",
        body = "Flip through what everyone is watching today, then keep scrolling a catalogue that never ends.",
    ),
    IntroPage(
        icon = Icons.Filled.DownloadForOffline,
        headline = "Take it\noffline",
        body = "Download in your language and keep watching without a signal. Progress follows you.",
    ),
)

/**
 * First-launch introduction. It is shown once: leaving it writes the flag, so the next launch
 * goes straight to the catalogue.
 */
@Composable
fun FlixIntroScreen(
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentTheme.current
    val feedback = LocalFeedback.current
    val pagerState = rememberPagerState(pageCount = { INTRO_PAGES.size })
    val scope = rememberCoroutineScope()
    val lastPage = pagerState.currentPage == INTRO_PAGES.lastIndex

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(accent.surface, accent.canvas, accent.canvas)))
            .windowInsetsPadding(WindowInsets.systemBars)
            // Swallows taps so they never reach the nav bar underneath.
            .pointerInput(Unit) { detectTapGestures { } },
    ) {
        // Two static glows: cheaper than an animated background, and the page art moves over them.
        Box(
            Modifier
                .size(340.dp)
                .offset(x = (-90).dp, y = (-70).dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(accent.primary.copy(alpha = 0.26f), Color.Transparent)
                    )
                ),
        )
        Box(
            Modifier
                .size(300.dp)
                .align(Alignment.BottomEnd)
                .offset(x = 80.dp, y = 60.dp)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(accent.bright.copy(alpha = 0.18f), Color.Transparent)
                    )
                ),
        )

        Column(Modifier.fillMaxSize().padding(horizontal = FlixDimen.screenPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = FlixDimen.s5),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "FLIXVORA",
                    color = FlixColor.textPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 6.sp,
                )
                Spacer(Modifier.weight(1f))
                if (!lastPage) {
                    Text(
                        text = stringResource(R.string.intro_skip),
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .bounceClickable(pressedScale = 0.92f, onClick = onFinish)
                            .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
                    )
                }
            }

            // The only pager in the app; a settled page gets a soft tick so the swipe is felt
            // as well as seen.
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.settledPage }
                    .drop(1)
                    .collect {
                        feedback.play(Sfx.PAGE_SWIPE)
                        feedback.haptic(FlixHaptic.SELECTION)
                    }
            }
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxWidth().weight(1f),
                verticalAlignment = Alignment.CenterVertically,
            ) { page ->
                IntroPageContent(page = page, pagerState = pagerState)
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = FlixDimen.s5),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                INTRO_PAGES.indices.forEach { index ->
                    val selected = pagerState.currentPage == index
                    val width by animateDpAsState(
                        targetValue = if (selected) 26.dp else 8.dp,
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 950f),
                        label = "introDot",
                    )
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(if (selected) accent.primary else Color.White.copy(alpha = 0.22f)),
                    )
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(Brush.horizontalGradient(listOf(accent.primary, accent.bright)))
                    .bounceClickable(pressedScale = 0.97f) {
                        if (lastPage) {
                            onFinish()
                        } else {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = if (lastPage) "Start watching" else "Next",
                    color = accent.onPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = stringResource(R.string.intro_change_later),
                color = FlixColor.textTertiary,
                fontSize = FlixType.caption,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = FlixDimen.s4, bottom = FlixDimen.s4),
            )
        }
    }
}

@Composable
private fun IntroPageContent(page: Int, pagerState: PagerState) {
    val accent = LocalAccentTheme.current
    val content = INTRO_PAGES[page]
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // Safety net for short screens: the art is fixed height, the copy must never clip.
            .verticalScroll(rememberScrollState())
            .padding(top = FlixDimen.s4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(280.dp),
            contentAlignment = Alignment.Center,
        ) {
            // Parallax reads the pager offset inside graphicsLayer, so a drag never recomposes the
            // three cards — only their layer transforms change.
            val shift = {
                (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
            }
            Box(
                Modifier
                    .size(150.dp, 208.dp)
                    .graphicsLayer {
                        val p = shift()
                        rotationZ = -13f + p * 10f
                        translationX = (-84).dp.toPx() + p * 90.dp.toPx()
                        translationY = 18.dp.toPx()
                        alpha = 0.45f
                    }
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(Brush.verticalGradient(listOf(accent.bright, accent.surface)))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(FlixDimen.radiusMd)),
            )
            Box(
                Modifier
                    .size(150.dp, 208.dp)
                    .graphicsLayer {
                        val p = shift()
                        rotationZ = 13f + p * 10f
                        translationX = 84.dp.toPx() + p * 90.dp.toPx()
                        translationY = 18.dp.toPx()
                        alpha = 0.45f
                    }
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(Brush.verticalGradient(listOf(accent.primary, accent.surface)))
                    .border(1.dp, Color.White.copy(alpha = 0.06f), RoundedCornerShape(FlixDimen.radiusMd)),
            )
            Box(
                Modifier
                    .size(172.dp, 244.dp)
                    .graphicsLayer {
                        val p = shift()
                        rotationZ = p * 4f
                        translationX = p * 24.dp.toPx()
                    }
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(Brush.verticalGradient(listOf(accent.surface, accent.canvas)))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = 0.10f),
                        shape = RoundedCornerShape(FlixDimen.radiusMd),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.05f),
                    modifier = Modifier.size(150.dp),
                )
                Box(
                    Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(accent.primary.copy(alpha = 0.9f), accent.bright.copy(alpha = 0.65f))
                            )
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = content.icon,
                        contentDescription = null,
                        tint = accent.onPrimary,
                        modifier = Modifier.size(42.dp),
                    )
                }
                // Caption bars: the card reads as a poster instead of a plain panel.
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(FlixDimen.s4),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        Modifier
                            .width(72.dp)
                            .height(7.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.34f)),
                    )
                    Box(
                        Modifier
                            .width(46.dp)
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f)),
                    )
                }
            }
        }

        Spacer(Modifier.height(FlixDimen.s6))
        Text(
            text = content.headline,
            color = FlixColor.textPrimary,
            fontSize = 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(FlixDimen.s3))
        Text(
            text = content.body,
            color = FlixColor.textSecondary,
            fontSize = FlixType.bodyMd,
            lineHeight = 22.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = FlixDimen.s4),
        )
    }
}
