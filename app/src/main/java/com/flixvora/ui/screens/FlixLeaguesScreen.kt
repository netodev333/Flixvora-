package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.flixvora.ui.design.FlixStateMessage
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
            Text(stringResource(R.string.leagues),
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

        if (leagues.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                item("all") {
                    Text(
                        text = "All",
                        color = if (selected == null) accent.onPrimary else FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected == null) accent.primary else FlixColor.card)
                            .clickable { selected = null }
                            .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
                    )
                }
                items(leagues, key = { it }) { league ->
                    val active = league == selected
                    Text(
                        text = league,
                        color = if (active) accent.onPrimary else FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) accent.primary else FlixColor.card)
                            .clickable { selected = league }
                            .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
                    )
                }
            }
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
                            val meta = listOf(
                                match.league,
                                match.timeDesc,
                                match.status,
                            ).filter { it.isNotBlank() }.joinToString(" · ")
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
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(accent.primary),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = "Play",
                                tint = accent.onPrimary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
