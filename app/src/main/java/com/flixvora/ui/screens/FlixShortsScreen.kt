package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.rememberModalBottomSheetState
import com.flixvora.data.CommentItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.flixvora.data.ShortClip
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.theme.LocalAccentTheme

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FlixShortsScreen(
    clips: List<ShortClip>,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
    onClose: () -> Unit,
    onOpenTitle: (String) -> Unit,
    commentsByTitle: Map<String, List<CommentItem>> = emptyMap(),
    onLoadComments: (String) -> Unit = {},
    onSendComment: (String, String) -> Unit = { _, _ -> },
) {
    val accent = LocalAccentTheme.current
    val context = LocalContext.current
    val liked = remember { mutableStateMapOf<String, Boolean>() }
    var ranked by remember { mutableStateOf(false) }
    var commentsFor by remember { mutableStateOf<String?>(null) }
    var commentDraft by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    val feed = remember(clips, ranked) { if (ranked) clips.sortedByDescending { it.likeCount } else clips }
    val shown = remember(feed, query) {
        if (query.isBlank()) feed
        else feed.filter { it.title.contains(query, true) || it.author.contains(query, true) }
    }
    val pagerState = rememberPagerState(pageCount = { shown.size })

    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            repeatMode = Player.REPEAT_MODE_ONE
            playWhenReady = true
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) player.pause()
            if (event == Lifecycle.Event.ON_RESUME && shown.getOrNull(pagerState.currentPage)?.hasVideo == true) {
                player.play()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            player.release()
        }
    }

    LaunchedEffect(shown.size) {
        if (pagerState.currentPage >= shown.size) pagerState.scrollToPage(0)
    }

    LaunchedEffect(pagerState.currentPage, shown) {
        val clip = shown.getOrNull(pagerState.currentPage) ?: return@LaunchedEffect
        if (clip.hasVideo) {
            val current = player.currentMediaItem?.mediaId
            if (current != clip.id) {
                player.setMediaItem(MediaItem.Builder().setUri(clip.streamUrl).setMediaId(clip.id).build())
                player.prepare()
            }
            player.play()
        } else {
            player.pause()
            player.clearMediaItems()
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        when {
            isLoading && shown.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent.primary)
            }

            shown.isEmpty() -> FlixStateMessage(
                title = "No shorts to play",
                message = error ?: "The community feed is empty right now.",
                actionLabel = "Retry",
                onAction = onRetry,
                modifier = Modifier.align(Alignment.Center).padding(FlixDimen.s6),
            )

            else -> VerticalPager(state = pagerState, modifier = Modifier.fillMaxSize()) { page ->
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .statusBarsPadding()
                            .padding(end = FlixDimen.s4, top = FlixDimen.s2)
                            .clip(RoundedCornerShape(50))
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable { ranked = !ranked }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = if (ranked) "Top clips" else "For you",
                            color = Color.White,
                            fontSize = FlixType.micro,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                val clip = shown[page]
                val isCurrent = page == pagerState.currentPage
                Box(Modifier.fillMaxSize()) {
                    AsyncImage(
                        model = clip.coverUrl,
                        contentDescription = clip.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                    if (isCurrent && clip.hasVideo) {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    this.player = player
                                    useController = false
                                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                    setShutterBackgroundColor(android.graphics.Color.TRANSPARENT)
                                }
                            },
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(
                            Modifier.fillMaxSize().clickable {
                                if (clip.hasVideo) player.play() else player.pause()
                            }
                        )
                        if (clip.hasVideo) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "Play",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.align(Alignment.Center).size(56.dp),
                            )
                        }
                    }

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = FlixDimen.s5, end = 84.dp, bottom = FlixDimen.s8),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "@${clip.author}",
                            color = Color.White,
                            fontSize = FlixType.caption,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = clip.title.ifBlank { "Untitled clip" },
                            color = Color.White,
                            fontSize = FlixType.titleSm,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val linkedTitleId = clip.linkedTitleId
                        if (linkedTitleId != null) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(accent.primary)
                                    .clickable { onOpenTitle(linkedTitleId) }
                                    .padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    Icons.Outlined.Movie,
                                    contentDescription = null,
                                    tint = accent.onPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                                Text(stringResource(R.string.watch_the_title),
                                    color = accent.onPrimary,
                                    fontSize = FlixType.micro,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = FlixDimen.s4, bottom = FlixDimen.s8),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(FlixDimen.s4),
                    ) {
                        val isLiked = liked[clip.id] == true
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                liked[clip.id] = !isLiked
                            },
                        ) {
                            Icon(
                                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) FlixColor.error else Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                            Text(
                                text = formatCount(clip.likeCount + if (isLiked) 1 else 0),
                                color = Color.White,
                                fontSize = FlixType.micro,
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                Icons.Outlined.Movie,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                            Text(formatCount(clip.shareCount), color = Color.White, fontSize = FlixType.micro)
                        }
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.clickable {
                                val topic = clip.linkedTitleId
                                if (topic == null) {
                                    android.widget.Toast.makeText(
                                        context,
                                        "This clip is not linked to a title, so comments are unavailable",
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                } else {
                                    commentsFor = topic
                                    onLoadComments(topic)
                                }
                            },
                        ) {
                            Icon(
                                Icons.Outlined.ChatBubbleOutline,
                                contentDescription = "Comments",
                                tint = Color.White,
                                modifier = Modifier.size(26.dp),
                            )
                            Text(formatCount(clip.commentCount), color = Color.White, fontSize = FlixType.micro)
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = FlixDimen.s2, vertical = FlixDimen.s1),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(R.string.shorts),
                color = Color.White,
                fontSize = FlixType.titleSm,
                fontWeight = FontWeight.ExtraBold,
            )
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text(stringResource(R.string.search_clips), color = Color.White.copy(alpha = 0.6f), fontSize = FlixType.caption) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = FlixDimen.s2)
                    .heightIn(max = 48.dp),
                textStyle = androidx.compose.ui.text.TextStyle(color = Color.White, fontSize = FlixType.caption),
            )
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
            }
        }

        commentsFor?.let { topic ->
            ModalBottomSheet(
                onDismissRequest = { commentsFor = null },
                sheetState = rememberModalBottomSheetState(),
                containerColor = FlixColor.card,
            ) {
                val list = commentsByTitle[topic].orEmpty()
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding)
                        .padding(bottom = FlixDimen.s8),
                    verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                ) {
                    Text(
                        "Comments (${list.size})",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.Bold,
                    )
                    if (list.isEmpty()) {
                        Text(stringResource(R.string.no_comments_on_this_clip_s_title_yet),
                            color = FlixColor.textSecondary,
                            fontSize = FlixType.bodySm,
                        )
                    } else {
                        LazyColumn(Modifier.heightIn(max = 360.dp)) {
                            items(list, key = { it.id }) { comment ->
                                Column(Modifier.fillMaxWidth().padding(vertical = FlixDimen.s1)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                                        Text(
                                            comment.author,
                                            color = FlixColor.textPrimary,
                                            fontSize = FlixType.bodySm,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            comment.timestamp,
                                            color = FlixColor.textTertiary,
                                            fontSize = FlixType.micro,
                                        )
                                    }
                                    Text(comment.body, color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
                                }
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                    ) {
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            placeholder = { Text(stringResource(R.string.add_a_comment), color = FlixColor.textTertiary) },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = {
                                val text = commentDraft.trim()
                                if (text.isNotEmpty()) {
                                    onSendComment(topic, text)
                                    commentDraft = ""
                                }
                            },
                            enabled = commentDraft.isNotBlank(),
                        ) { Text(stringResource(R.string.send)) }
                    }
                }
            }
        }
    }
}

private fun formatCount(value: Int): String = when {
    value >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", value / 1_000_000f)
    value >= 1_000 -> String.format(java.util.Locale.US, "%.1fK", value / 1_000f)
    else -> value.toString()
}
