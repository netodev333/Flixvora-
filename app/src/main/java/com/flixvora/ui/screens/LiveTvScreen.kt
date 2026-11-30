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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flixvora.data.LiveChannel
import com.flixvora.data.model.TvCountry
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixType
import coil.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay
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
) {
    val accent = LocalAccentTheme.current
    val liveList = channels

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
                    Text("Loading channels…", color = TextSecondary, fontSize = FlixType.bodySm)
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
                        Text("Retry", fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        return
    }

    // Keyed by id, not by the list instance: a refresh used to snap the user back to channel 1.
    var selectedId by remember { mutableStateOf(liveList.first().id) }
    val selectedChannel = liveList.firstOrNull { it.id == selectedId } ?: liveList.first()
    var clock by remember { mutableStateOf(currentClock()) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            clock = currentClock()
        }
    }

    LaunchedEffect(selectedChannel.id) {
        selectedId = selectedChannel.id
        onSelectChannel(selectedChannel)
    }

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
                    Text("LIVE TV", color = LiveCrimson, fontSize = FlixType.caption, fontWeight = FontWeight.Bold)
                    Text("Broadcast & Simulcast", color = Color.White, fontSize = FlixType.titleMd, fontWeight = FontWeight.ExtraBold)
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
                    Text("${liveList.size} CHANNELS", color = Color.White, fontSize = FlixType.caption, fontWeight = FontWeight.Bold)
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
                if (selectedChannel.previewUrl.isNotBlank()) {
                    AsyncImage(
                        model = selectedChannel.previewUrl,
                        contentDescription = selectedChannel.name,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(FlixDimen.s4)
                            .size(56.dp)
                            .clip(RoundedCornerShape(FlixDimen.radiusSm))
                            .background(FlixColor.raised)
                            .padding(6.dp)
                    )
                }
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(FlixDimen.s4),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        "CH ${selectedChannel.number} · ${selectedChannel.streamFormat} · ${selectedChannel.category}",
                        color = accent.primary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(selectedChannel.name, color = Color.White, fontSize = FlixType.titleSm, fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (selectedChannel.currentProgram.isBlank()) "Live now · guide not published by provider"
                        else "Now: ${selectedChannel.currentProgram}",
                        color = TextSecondary,
                        fontSize = FlixType.bodySm,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2), modifier = Modifier.padding(top = 4.dp)) {
                        Button(
                            onClick = { onWatchChannel(selectedChannel) },
                            colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = accent.onPrimary),
                            shape = RoundedCornerShape(FlixDimen.radiusSm),
                            modifier = Modifier.weight(1f).height(40.dp)
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Watch Live", fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                        }
                        if (backgroundAudioEnabled) {
                            OutlinedButton(
                                onClick = { onPlayAudioCommentary(selectedChannel) },
                                shape = RoundedCornerShape(FlixDimen.radiusSm),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Icon(Icons.Default.Headphones, contentDescription = null, tint = accent.primary, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Audio only", color = Color.White, fontSize = FlixType.bodySm)
                            }
                        }
                    }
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
                    Text("EPG · ${selectedChannel.name}", color = Color.White, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
                    Text("Now $clock", color = FlixColor.textTertiary, fontSize = FlixType.micro)
                }
                if (selectedChannel.epgSlots.isEmpty() && selectedChannel.id in guideLoadingIds) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = accent.primary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Loading guide…", color = TextSecondary, fontSize = FlixType.caption)
                    }
                } else if (selectedChannel.epgSlots.isEmpty()) {
                    Text(
                        "No programme schedule is published for this channel, so there is no guide grid to draw. Channel metadata and the live stream are real.",
                        color = TextSecondary,
                        fontSize = FlixType.caption
                    )
                } else {
                    selectedChannel.epgSlots.forEach { slot ->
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
                                Text("ON AIR", color = LiveCrimson, fontSize = FlixType.micro, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("All channels", color = Color.White, fontSize = FlixType.titleSm, fontWeight = FontWeight.Bold)
        }

        items(liveList, key = { it.id }) { ch ->
            val active = ch.id == selectedChannel.id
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
                    if (ch.previewUrl.isNotBlank()) {
                        AsyncImage(
                            model = ch.previewUrl,
                            contentDescription = ch.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(FlixColor.raised)
                                .padding(3.dp)
                        )
                    } else {
                        Icon(Icons.Default.LiveTv, contentDescription = null, tint = if (active) accent.primary else TextSecondary)
                    }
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
