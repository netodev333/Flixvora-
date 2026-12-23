package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.flixvora.data.AppNotification
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.theme.LocalAccentTheme
import com.flixvora.ui.design.LocalBottomBarSpace

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun FlixNotificationsScreen(
    items: List<AppNotification>,
    isLoading: Boolean,
    isLoadingMore: Boolean = false,
    hasMore: Boolean = false,
    error: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLoadMore: () -> Unit = {},
    onOpen: (AppNotification) -> Unit,
    onRead: (AppNotification) -> Unit = {},
) {
    val accent = LocalAccentTheme.current
    val bottomSpace = LocalBottomBarSpace.current
    var detail by remember { mutableStateOf<AppNotification?>(null) }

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
            Text(stringResource(R.string.notifications),
                color = FlixColor.textPrimary,
                fontSize = FlixType.titleMd,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.weight(1f),
            )
            if (isLoading) {
                CircularProgressIndicator(
                    color = accent.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        when {
            items.isEmpty() && isLoading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = accent.primary)
            }

            error != null -> FlixStateMessage(
                title = "Could not load notifications",
                message = error,
                actionLabel = "Retry",
                onAction = onRetry,
                modifier = Modifier.padding(top = FlixDimen.s12),
            )

            items.isEmpty() -> FlixStateMessage(
                title = "Nothing new",
                message = "Messages from MovieBox will appear here.",
                modifier = Modifier.padding(top = FlixDimen.s12),
            )

            else -> LazyColumn(
                contentPadding = PaddingValues(
                    start = FlixDimen.screenPadding,
                    end = FlixDimen.screenPadding,
                    top = FlixDimen.s2,
                    bottom = bottomSpace + FlixDimen.s12,
                ),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                items(items, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FlixDimen.radiusMd))
                            .background(if (item.unread) accent.primary.copy(alpha = 0.10f) else FlixColor.card)
                            .clickable { detail = item }
                            .padding(FlixDimen.s3),
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s3),
                        verticalAlignment = Alignment.Top,
                    ) {
                        if (item.imageUrl.isNotBlank()) {
                            AsyncImage(
                                model = item.imageUrl,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(FlixDimen.radiusSm)),
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .glassControl(shape = RoundedCornerShape(FlixDimen.radiusSm)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.NotificationsNone,
                                    contentDescription = null,
                                    tint = accent.primary,
                                )
                            }
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                item.title,
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodySm,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                item.body,
                                color = FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                                maxLines = 4,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (item.timeLabel.isNotBlank()) {
                                Text(item.timeLabel, color = FlixColor.textTertiary, fontSize = FlixType.micro)
                            }
                        }
                        if (item.unread) {
                            Box(
                                Modifier
                                    .padding(top = 4.dp)
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(accent.primary)
                            )
                        }
                    }
                }
                if (hasMore) {
                    item("inbox-load-more") {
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

    detail?.let { message ->
        ModalBottomSheet(
            onDismissRequest = { detail = null },
            sheetState = rememberModalBottomSheetState(),
            containerColor = FlixColor.card,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding)
                    .padding(bottom = FlixDimen.s8),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                Text(
                    message.title,
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.titleSm,
                    fontWeight = FontWeight.Bold,
                )
                Text(message.timeLabel, color = FlixColor.textTertiary, fontSize = FlixType.caption)
                if (message.body.isNotBlank()) {
                    Text(message.body, color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
                }
                val link = message.linkUrl
                if (!link.isNullOrBlank()) {
                    Button(
                        onClick = {
                            detail = null
                            onOpen(message)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.open_link), fontWeight = FontWeight.Bold) }
                }
            }
        }
    }
}

