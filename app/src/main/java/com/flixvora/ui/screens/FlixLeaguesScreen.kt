package com.flixvora.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.flixvora.data.model.SportMatch
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.AccentPill
import com.flixvora.ui.design.FilterPillRow
import com.flixvora.ui.design.FlixScreenBar
import com.flixvora.ui.design.FlixStateMessage
import com.flixvora.ui.design.InfoChip
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.theme.LocalAccentTheme

/** League/season browser over the live match feed (stands in for a standings table
 *  because the match payload carries no scores or goal data to compute one from). */
@Composable
fun FlixLeaguesScreen(
    matches: List<SportMatch>,
    isLoading: Boolean,
    error: String?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onPlayMatch: (SportMatch) -> Unit,
) {
    val accent = LocalAccentTheme.current
    val leagues = remember(matches) {
        matches.map { it.league.trim().ifBlank { "Other" } }.distinct().sorted()
    }
    var selected by remember(leagues) { mutableStateOf<String?>(null) }
    val visible = remember(matches, selected) {
        if (selected == null) matches else matches.filter { it.league.trim().ifBlank { "Other" } == selected }
    }

    Column(Modifier.fillMaxSize().background(FlixColor.bg)) {
        FlixScreenBar(
            title = stringResource(R.string.leagues),
            subtitle = "Live fixtures by competition",
            onBack = onBack,
            actions = {
                if (isLoading) CircularProgressIndicator(
                    color = accent.primary,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(18.dp),
                )
            },
        )

        if (leagues.isNotEmpty()) {
            FilterPillRow(
                options = listOf("All") + leagues,
                selected = selected ?: "All",
                onSelect = { picked -> selected = picked.takeUnless { it == "All" } },
            )
        }

        when {
            isLoading && matches.isEmpty() -> Box(
                Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) { CircularProgressIndicator(color = accent.primary) }

            visible.isEmpty() -> FlixStateMessage(
                title = "No fixtures listed",
                message = error ?: "Nothing is scheduled for this league right now.",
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
                items(visible, key = { it.id.ifBlank { "${it.team1?.name}-${it.team2?.name}" } }) { match ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(FlixColor.card)
                            .clickable { onPlayMatch(match) }
                            .padding(FlixDimen.s3),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s3),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = "${match.team1?.name.orEmpty()} vs ${match.team2?.name.orEmpty()}",
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodyMd,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(match.league, match.timeDesc, match.status)
                                    .filter { it.isNotBlank() }
                                    .take(3)
                                    .forEach { InfoChip(it) }
                            }
                        }
                        AccentPill(
                            text = "Watch",
                            icon = Icons.Filled.PlayArrow,
                            onClick = { onPlayMatch(match) },
                        )
                    }
                }
            }
        }
    }
}
