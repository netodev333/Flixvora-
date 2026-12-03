package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flixvora.data.LiveChannel
import com.flixvora.data.model.TvCountry
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.delay
import com.flixvora.R
import com.flixvora.ui.theme.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveTvScreen(
    channels: List<LiveChannel> = emptyList(),
    backgroundAudioEnabled: Boolean,
    onWatchChannel: (LiveChannel) -> Unit,
    onPlayAudioCommentary: (LiveChannel) -> Unit,
    countries: List<TvCountry> = emptyList(),
    selectedCountryCode: String = "",
    countryLoading: Boolean = false,
    onSelectCountry: (String) -> Unit = {},
    error: String? = null,
    onRetry: () -> Unit = {},
    onSelectChannel: (LiveChannel) -> Unit = {},
    guideLoadingIds: Set<String> = emptySet(),
    hasMoreChannels: Boolean = false,
    loadingMoreChannels: Boolean = false,
    onLoadMoreChannels: () -> Unit = {},
    onRefreshGuide: (LiveChannel) -> Unit = {},
) {
    val accent = LocalAccentTheme.current
    val liveList = channels
    var query by remember { mutableStateOf("") }
    val visibleChannels = remember(liveList, query) {
        val q = query.trim()
        if (q.isEmpty()) liveList
        else liveList.filter {
            it.name.contains(q, true) || it.category.contains(q, true) ||
                it.number.contains(q, true) || it.currentProgram.contains(q, true)
        }
    }

    if (liveList.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(FlixDimen.s6),
            contentAlignment = Alignment.Center
        ) {
            if (countryLoading) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = accent.primary)
                    Spacer(Modifier.height(FlixDimen.s3))
                    Text(stringResource(R.string.loading_channels), color = TextSecondary, fontSize = FlixType.bodySm)
                }
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        error ?: "No live channels available.",
                        color = TextSecondary,
                        fontSize = FlixType.bodySm
                    )
                    Spacer(Modifier.height(FlixDimen.s3))
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.primary,
                            contentColor = accent.onPrimary
                        ),
                        shape = RoundedCornerShape(FlixDimen.radiusSm)
                    ) {
                        Text(stringResource(R.string.retry), fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    // Keyed by id, not by the list instance: a refresh used to snap the user back to channel 1.
    // firstOrNull instead of first(): a country switch briefly empties liveList while the new
    // list is being mapped, and recomposing through that state used to throw.
    var selectedId by remember { mutableStateOf(liveList.firstOrNull()?.id.orEmpty()) }
    val selectedChannel = liveList.firstOrNull { it.id == selectedId } ?: liveList.firstOrNull()
    var clock by remember { mutableStateOf(currentClock()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            clock = currentClock()
        }
    }

    LaunchedEffect(selectedChannel?.id) {
        val channel = selectedChannel ?: return@LaunchedEffect
        selectedId = channel.id
        onSelectChannel(channel)
    }

    if (selectedChannel == null) {
        // The list drained to empty between the guard above and this frame; render an
        // empty shelf rather than dereferencing null.
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.no_live_channels_available), color = TextSecondary, fontSize = FlixType.bodySm)
        }
        return
    }

    // Non-null from here on. A plain `val` makes the smart cast hold inside the lambdas
    // below, where `selectedChannel` alone would be treated as nullable again.
    @Suppress("NAME_SHADOWING")
    val selected = selectedChannel

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = FlixDimen.screenPadding,
            end = FlixDimen.screenPadding,
            top = FlixDimen.s3,
            bottom = 110.dp
        ),
        verticalArrangement = Arrangement.spacedBy(FlixDimen.s4)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(stringResource(R.string.live_tv), color = LiveCrimson, fontSize = FlixType.caption, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.broadcast_simulcast), color = Color.White, fontSize = FlixType.titleMd, fontWeight = FontWeight.ExtraBold)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(FlixDimen.radiusSm))
                        .background(LiveCrimson.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(LiveCrimson))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (visibleChannels.size == liveList.size) "${liveList.size} CHANNELS"
                        else "${visibleChannels.size}/${liveList.size} CHANNELS", color = Color.White, fontSize = FlixType.caption, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (countries.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    items(countries, key = { it.countryCode }) { country ->
                        val active = country.countryCode.equals(selectedCountryCode, true)
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(FlixDimen.pill))
                                .background(if (active) accent.primary else FlixColor.card)
                                .clickable { onSelectCountry(country.countryCode) }
                                .padding(horizontal = FlixDimen.s3, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (country.countryFlag.isNotBlank()) {
                                Text(country.countryFlag, fontSize = FlixType.bodySm)
                            }
                            Text(
                                country.countryName.ifBlank { country.countryCode },
                                color = if (active) accent.onPrimary else FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_channels_categories_programmes), fontSize = FlixType.bodySm) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = FlixColor.card,
                    unfocusedContainerColor = FlixColor.card,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedIndicatorColor = accent.primary,
                    unfocusedIndicatorColor = FlixColor.border,
                    focusedPlaceholderColor = TextSecondary,
                    unfocusedPlaceholderColor = TextSecondary,
                ),
                shape = RoundedCornerShape(FlixDimen.radiusSm),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp)
                    .clip(RoundedCornerShape(FlixDimen.radiusLg))
                    .background(FlixColor.card)
                    .border(1.dp, FlixColor.border, RoundedCornerShape(FlixDimen.radiusLg))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(accent.primary.copy(alpha = 0.18f), FlixColor.card)
                            )
                        )
                )
                ChannelAvatar(
                    channel = selected,
                    size = 56.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(FlixDimen.s4),
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(FlixDimen.s4),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "CH ${selected.number} · ${selected.streamFormat} · ${selected.category}",
                        color = accent.primary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(selected.name, color = Color.White, fontSize = FlixType.titleSm, fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (selected.currentProgram.isBlank()) "Live now · guide not published by provider"
                        else "Now: ${selected.currentProgram}",
                        color = TextSecondary,
                        fontSize = FlixType.bodySm,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2), modifier = Modifier.padding(top = 4.dp)) {
                        Button(
                            onClick = { onWatchChannel(selected) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = accent.onPrimary),
                            shape = RoundedCornerShape(FlixDimen.radiusSm),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.watch_live), fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onPlayAudioCommentary(selected) },
                            shape = RoundedCornerShape(FlixDimen.radiusSm),
                            modifier = Modifier.height(40.dp)
                        ) {
                            Icon(Icons.Default.Headphones, contentDescription = null, tint = accent.primary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.audio_only), color = Color.White, fontSize = FlixType.bodySm)
                        }
                    }
                    Text(
                        if (backgroundAudioEnabled) "Audio only keeps the channel playing while you use other apps."
                        else "Audio only plays without video. Turn on Background audio in Me to keep it playing when you leave the app.",
                        color = TextSecondary,
                        fontSize = FlixType.micro,
                        maxLines = 2,
                    )
                }
            }
        }

        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FlixDimen.radiusLg))
                    .background(FlixColor.card)
                    .border(1.dp, FlixColor.border, RoundedCornerShape(FlixDimen.radiusLg))
                    .padding(FlixDimen.s3),
                verticalArrangement = Arrangement.spacedBy(FlixDimen.s2)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("EPG · ${selected.name}", color = Color.White, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Now $clock", color = FlixColor.textTertiary, fontSize = FlixType.micro)
                        Spacer(Modifier.width(FlixDimen.s2))
                        Text(stringResource(R.string.refresh),
                            color = accent.primary,
                            fontSize = FlixType.micro,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(FlixDimen.pill))
                                .clickable { onRefreshGuide(selected) }
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
                if (selected.epgSlots.isEmpty() && selected.id in guideLoadingIds) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = accent.primary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.loading_guide), color = TextSecondary, fontSize = FlixType.caption)
                    }
                } else if (selected.epgSlots.isEmpty()) {
                    val nowTitle = selected.currentProgram
                    val nextTitle = selected.nextProgram
                    if (nowTitle.isNotBlank() || nextTitle.isNotBlank()) {
                        if (nowTitle.isNotBlank()) {
                            GuideRow(
                                label = selected.timeWindow.ifBlank { "On air" },
                                title = nowTitle,
                                highlight = accent.primary,
                                onAir = true,
                            )
                        }
                        if (nextTitle.isNotBlank()) {
                            GuideRow(label = "Next", title = nextTitle, highlight = Color.White, onAir = false)
                        }
                        Text(stringResource(R.string.the_provider_publishes_only_now_next_for_this_ch),
                            color = TextSecondary,
                            fontSize = FlixType.micro,
                        )
                    } else {
                        Text(stringResource(R.string.this_channel_has_no_published_schedule_right_now),
                            color = TextSecondary,
                            fontSize = FlixType.caption
                        )
                    }
                } else {
                    selected.epgSlots.forEach { slot ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FlixDimen.radiusSm))
                                .background(if (slot.isNow) accent.primary.copy(alpha = 0.14f) else FlixColor.raised)
                                .padding(FlixDimen.s2),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(slot.timeWindow, color = if (slot.isNow) accent.primary else TextSecondary, fontSize = FlixType.micro, fontWeight = FontWeight.Bold)
                                Text(slot.title, color = Color.White, fontSize = FlixType.bodySm, fontWeight = FontWeight.SemiBold)
                            }
                            if (slot.isNow) {
                                Text(stringResource(R.string.on_air), color = LiveCrimson, fontSize = FlixType.micro, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(stringResource(R.string.all_channels), color = Color.White, fontSize = FlixType.titleSm, fontWeight = FontWeight.Bold)
        }

        if (visibleChannels.isEmpty()) {
            item {
                Text(
                    "No channel matches \"$query\".",
                    color = TextSecondary,
                    fontSize = FlixType.bodySm,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                )
            }
        }

        items(visibleChannels, key = { it.id }) { ch ->
            val active = ch.id == selected.id
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(if (active) accent.primary.copy(alpha = 0.12f) else FlixColor.card)
                    .border(1.dp, if (active) accent.primary else FlixColor.border, RoundedCornerShape(FlixDimen.radiusMd))
                    .clickable {
                        selectedId = ch.id
                        onSelectChannel(ch)
                    }
                    .padding(FlixDimen.s3),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    ChannelAvatar(channel = ch, size = 30.dp)
                    Spacer(Modifier.width(FlixDimen.s3))
                    Column {
                        Text(
                            "CH ${ch.number} · ${ch.name}",
                            color = Color.White,
                            fontSize = FlixType.bodySm,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            listOf(ch.category, ch.streamFormat).filter { it.isNotBlank() }.joinToString(" · "),
                            color = TextSecondary,
                            fontSize = FlixType.micro,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = { onWatchChannel(ch) }) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Watch", tint = accent.primary)
                }
            }
        }

        if (hasMoreChannels) {
            item {
                Button(
                    onClick = onLoadMoreChannels,
                    enabled = !loadingMoreChannels,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = FlixColor.card,
                        contentColor = Color.White,
                        disabledContainerColor = FlixColor.card,
                        disabledContentColor = TextSecondary
                    ),
                    shape = RoundedCornerShape(FlixDimen.radiusSm),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (loadingMoreChannels) {
                        CircularProgressIndicator(color = accent.primary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        if (loadingMoreChannels) "Loading more channels…" else "Load more channels",
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

private fun currentClock(): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())

@Composable
private fun GuideRow(
    label: String,
    title: String,
    highlight: Color,
    onAir: Boolean,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(FlixDimen.radiusSm))
            .background(if (onAir) highlight.copy(alpha = 0.14f) else FlixColor.raised)
            .padding(FlixDimen.s2),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = highlight, fontSize = FlixType.micro, fontWeight = FontWeight.Bold)
            Text(title, color = Color.White, fontSize = FlixType.bodySm, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        if (onAir) {
            Text(stringResource(R.string.on_air), color = LiveCrimson, fontSize = FlixType.micro, fontWeight = FontWeight.ExtraBold)
        }
    }
}

/**
 * Channel artwork. The catalogue publishes no logo, so this renders the published
 * thumbnail when there is one and a deterministic monogram otherwise - the row used
 * to fall back to a generic TV icon for every channel.
 */
@Composable
private fun ChannelAvatar(
    channel: LiveChannel,
    size: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentTheme.current
    val initials = remember(channel.name) {
        channel.name.split(' ', '-', '.', '_')
            .filter { it.isNotBlank() }
            .take(2)
            .map { it.first().uppercaseChar() }
            .joinToString("")
            .ifBlank { "TV" }
    }
    if (channel.previewUrl.isNotBlank()) {
        AsyncImage(
            model = channel.previewUrl,
            contentDescription = channel.name,
            contentScale = ContentScale.Fit,
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(6.dp))
                .background(FlixColor.raised)
                .padding(3.dp),
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(6.dp))
                .background(accent.primary.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                initials,
                color = accent.primary,
                fontSize = if (size >= 40.dp) FlixType.bodyMd else FlixType.micro,
                fontWeight = FontWeight.ExtraBold,
            )
        }
    }
}
