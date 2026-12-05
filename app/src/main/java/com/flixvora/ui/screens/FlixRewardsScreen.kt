package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixScreenBar
import com.flixvora.ui.design.InfoChip
import com.flixvora.ui.design.SectionHeader
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.state.FlixvoraUiState
import com.flixvora.ui.theme.LocalAccentTheme
import java.util.Calendar
import com.flixvora.R
import com.flixvora.core.DurationText

private const val POINTS_PER_MINUTE = 10
private const val DAILY_GOAL_MINUTES = 30

@Composable
fun FlixRewardsScreen(
    uiState: FlixvoraUiState,
    onBack: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    val rows = uiState.historyRows
    val totalMinutes = uiState.storageConfig.watchMinutesTotal
    val points = totalMinutes * POINTS_PER_MINUTE

    val now = System.currentTimeMillis()
    val todayStart = startOfToday()
    val weekStart = todayStart - 6L * 24 * 60 * 60 * 1000

    val todayMinutes = rows.filter { it.updatedAt >= todayStart }.sumOf { it.watchedMs } / 60_000L
    val weekMinutes = rows.filter { it.updatedAt >= weekStart }.sumOf { it.watchedMs } / 60_000L
    val streak = streakDays(rows.map { it.updatedAt })
    val level = when {
        totalMinutes >= 600 -> "Gold"
        totalMinutes >= 180 -> "Silver"
        totalMinutes >= 30 -> "Bronze"
        else -> "Starter"
    }
    val nextLevelMinutes = when (level) {
        "Starter" -> 30
        "Bronze" -> 180
        "Silver" -> 600
        else -> 600
    }
    val recent = rows.sortedByDescending { it.updatedAt }.take(6)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(FlixColor.bg),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item("bar") {
            FlixScreenBar(title = "Rewards", subtitle = "Earned from real watch time", onBack = onBack)
        }

        item("hero") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(Brush.linearGradient(listOf(accent.primary, accent.bright)))
                    .padding(FlixDimen.s4),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = accent.onPrimary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(FlixDimen.s2))
                    Text(
                        "$points points",
                        color = accent.onPrimary,
                        fontSize = FlixType.titleLg,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        level.uppercase(),
                        color = accent.onPrimary,
                        fontSize = FlixType.micro,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .background(accent.onPrimary.copy(alpha = 0.18f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Spacer(Modifier.height(FlixDimen.s2))
                Text(
                    text = if (totalMinutes >= nextLevelMinutes) {
                        "${DurationText.fromMinutes(totalMinutes.toLong())} watched so far"
                    } else {
                        "${nextLevelMinutes - totalMinutes} min more to the next level"
                    },
                    color = accent.onPrimary.copy(alpha = 0.9f),
                    fontSize = FlixType.bodySm,
                )
                Spacer(Modifier.height(FlixDimen.s2))
                LinearProgressIndicator(
                    progress = { (totalMinutes.toFloat() / nextLevelMinutes).coerceIn(0f, 1f) },
                    color = accent.onPrimary,
                    trackColor = accent.onPrimary.copy(alpha = 0.25f),
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(FlixDimen.radiusXs)),
                )
            }
        }

        item("stats") {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s4),
                horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
            ) {
                RewardStatCell("Today", "$todayMinutes min", Modifier.weight(1f))
                RewardStatCell("This week", "$weekMinutes min", Modifier.weight(1f))
                RewardStatCell("Streak", "$streak d", Modifier.weight(1f))
            }
        }

        item("task-title") {
            SectionHeader(
                title = "Daily goal",
                icon = Icons.Filled.Bolt,
                modifier = Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
            )
        }

        item("task") {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(FlixColor.card)
                    .padding(FlixDimen.s3),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Watch $DAILY_GOAL_MINUTES min today",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodyMd,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        if (todayMinutes >= DAILY_GOAL_MINUTES) "Complete" else "${DAILY_GOAL_MINUTES - todayMinutes} min left",
                        color = if (todayMinutes >= DAILY_GOAL_MINUTES) accent.primary else FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(FlixDimen.s2))
                LinearProgressIndicator(
                    progress = { (todayMinutes.toFloat() / DAILY_GOAL_MINUTES).coerceIn(0f, 1f) },
                    color = accent.primary,
                    trackColor = FlixColor.raised,
                    modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(FlixDimen.radiusXs)),
                )
                Spacer(Modifier.height(FlixDimen.s2))
                Text(
                    "Every watched minute earns $POINTS_PER_MINUTE points.",
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.caption,
                )
            }
        }

        item("activity-title") {
            SectionHeader(
                title = stringResource(R.string.recent_activity),
                icon = Icons.Filled.History,
                actionLabel = if (recent.isNotEmpty()) "${recent.size}" else null,
                modifier = Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
            )
        }

        if (recent.isEmpty()) {
            item("empty") {
                Text(stringResource(R.string.watch_something_and_your_points_show_up_here),
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.bodySm,
                    modifier = Modifier.padding(horizontal = FlixDimen.screenPadding),
                )
            }
        } else {
            items(recent, key = { it.id }) { row ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s1),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(32.dp)
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .background(FlixColor.raised),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = accent.primary, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.size(FlixDimen.s3))
                    Column(Modifier.weight(1f)) {
                        Text(
                            row.title,
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.bodySm,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            "${DurationText.fromMinutes(row.watchedMs / 60_000L)} watched",
                            color = FlixColor.textTertiary,
                            fontSize = FlixType.micro,
                        )
                    }
                    InfoChip("+${(row.watchedMs / 60_000L).toInt() * POINTS_PER_MINUTE}")
                }
            }
        }
    }
}

@Composable
private fun RewardStatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(FlixDimen.radiusMd))
            .background(FlixColor.card)
            .padding(vertical = FlixDimen.s3),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value, color = FlixColor.textPrimary, fontSize = FlixType.titleSm, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(2.dp))
        Text(label, color = FlixColor.textTertiary, fontSize = FlixType.micro)
    }
}

private fun startOfToday(): Long {
    val calendar = Calendar.getInstance()
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
}

private fun streakDays(timestamps: List<Long>): Int {
    if (timestamps.isEmpty()) return 0
    val dayMs = 24L * 60 * 60 * 1000
    val days = timestamps
        .map { startOfDay(it) }
        .distinct()
        .sortedDescending()
    var streak = 1
    for (index in 0 until days.lastIndex) {
        if (days[index] - days[index + 1] <= dayMs) streak++ else break
    }
    val today = startOfDay(System.currentTimeMillis())
    return if (today - days.first() <= dayMs) streak else 0
}

private fun startOfDay(timestamp: Long): Long {
    val calendar = Calendar.getInstance()
    calendar.timeInMillis = timestamp
    calendar.set(Calendar.HOUR_OF_DAY, 0)
    calendar.set(Calendar.MINUTE, 0)
    calendar.set(Calendar.SECOND, 0)
    calendar.set(Calendar.MILLISECOND, 0)
    return calendar.timeInMillis
}
