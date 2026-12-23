package com.flixvora.ui.screens

import com.flixvora.core.MetaLine
import android.content.Intent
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.flixvora.data.CommentItem
import com.flixvora.data.EpisodeItem
import com.flixvora.data.MediaTitle
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.bounceClickable
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixMediaRow
import com.flixvora.ui.design.FlixSectionHeader
import com.flixvora.ui.design.AccentPill
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.design.GhostPill
import com.flixvora.ui.design.InfoChip
import com.flixvora.ui.design.PillTabs
import com.flixvora.ui.design.RatingChip
import com.flixvora.ui.design.posterBrush
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.unit.sp
import com.flixvora.ui.theme.LocalAccentTheme
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import com.flixvora.R
import com.flixvora.core.ByteSize
import com.flixvora.core.sfx.FlixHaptic
import com.flixvora.core.sfx.Sfx

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlixDetailScreen(
    title: MediaTitle,
    /**
     * True while the stage frame is playing above this page. The frame is the picture, so the page
     * drops the parts it duplicates (header art, Play, Add to My list, Sources, source chips) and
     * starts exactly under the frame instead of being cut by it.
     */
    minimalPlayer: Boolean = false,
    /** Height of the stage frame, reserved at the top of the list when [minimalPlayer]. */
    topSpace: Dp = 0.dp,
    inWatchlist: Boolean,
    comments: List<CommentItem>,
    staff: List<com.flixvora.data.model.CastMember> = emptyList(),
    onOpenStaff: (String) -> Unit = {},
    seasonInfo: List<Pair<String, String>> = emptyList(),
    onOpenSeasonInfo: (String) -> Unit = {},
    shareUrl: String,
    recommendations: List<MediaTitle> = emptyList(),
    downloadQualities: List<String> = emptyList(),
    /** Tiers the sheet lists for this title, each with the size it really costs. */
    downloadTiers: List<com.flixvora.data.model.DownloadTier> = emptyList(),
    /** Per-episode tiers and sizes for the open season. */
    episodeDownloadRows: List<com.flixvora.data.model.EpisodeDownloadRow> = emptyList(),
    onRequestDownloadQualities: () -> Unit = {},
    /**
     * Re-asks for tiers when the sheet's audio language changes: a dub is its own catalogue
     * subject and can publish a different ladder than the original.
     */
    onRequestDownloadQualitiesFor: (String) -> Unit = {},
    /** Asks for the per-episode tiers of [season]; the sheet re-calls this when the picker moves. */
    onRequestEpisodeOptions: (Int) -> Unit = {},
    /** Audio languages this title publishes; the download sheet pins one before queuing. */
    downloadAudioLanguages: List<String> = emptyList(),
    /** Subtitle languages available for download, or empty when the source ships none. */
    downloadSubtitleLanguages: List<String> = emptyList(),
    /** Subtitle language currently chosen for playback, pre-selected in the download sheet. */
    playbackSubtitleLanguage: String = "English",
    onOpenRecommendation: (MediaTitle) -> Unit = {},
    onBack: () -> Unit,
    onPlay: () -> Unit,
    onPlayEpisode: (Int, EpisodeItem) -> Unit,
    onDownloadQuality: (String, Int) -> Unit,
    onDownloadEpisode: (Int, EpisodeItem) -> Unit,
    /**
     * Queues a download with the choices made in the sheet. Kept separate from
     * [onDownloadQuality]/[onDownloadEpisode] so the sheet can pass a language, a subtitle
     * choice and a whole season without every existing call site growing four parameters.
     */
    onDownloadRequest: (DownloadRequest) -> Unit = {},
    onToggleWatchlist: () -> Unit,
    onOpenWatchParty: () -> Unit,
    onOpenSources: () -> Unit,
    onPostComment: (String, Boolean) -> Unit,
    onNotify: (String) -> Unit,
) {
    val accent = LocalAccentTheme.current
    val context = LocalContext.current
    var synopsisExpanded by remember(title.id) { mutableStateOf(false) }
    var showQualitySheet by remember(title.id) { mutableStateOf(false) }
    var selectedAudioLanguage by remember(title.id) { mutableStateOf("") }
    // Pre-selects the first tier the sheet offers, so the button below is never a no-op.
    var selectedDownloadQuality by remember(title.id, downloadQualities) {
        mutableStateOf(downloadQualities.firstOrNull() ?: "Auto · Best available")
    }
    // "" means "no subtitles": the toggle in the sheet defaults to on only when tracks exist.
    var selectedSubtitleLanguage by remember(title.id) { mutableStateOf("") }
    var downloadWholeSeason by remember(title.id) { mutableStateOf(false) }
    var downloadSeasonIndex by remember(title.id) { mutableIntStateOf(0) }
    var commentDraft by remember(title.id) { mutableStateOf("") }
    var markSpoiler by remember(title.id) { mutableStateOf(false) }
    var revealedSpoilers by remember(title.id) { mutableStateOf(setOf<String>()) }
    var selectedSeasonIndex by remember(title.id) { mutableStateOf(0) }
    var showCastSheet by remember(title.id) { mutableStateOf(false) }
    var detailTab by remember(title.id) { mutableStateOf(0) }

    LaunchedEffect(title.id) { onOpenSeasonInfo(title.id) }
    LaunchedEffect(downloadSubtitleLanguages) {
        if (selectedSubtitleLanguage.isNotBlank() &&
            selectedSubtitleLanguage !in downloadSubtitleLanguages
        ) {
            selectedSubtitleLanguage = ""
        }
    }
    LaunchedEffect(downloadAudioLanguages) {
        if (selectedAudioLanguage.isNotBlank() && selectedAudioLanguage !in downloadAudioLanguages) {
            selectedAudioLanguage = ""
        }
    }

    val resumePercent = title.continueProgress

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(FlixColor.bg),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        if (minimalPlayer && topSpace > 0.dp) {
            item("stage-space") {
                Spacer(Modifier.fillMaxWidth().height(topSpace))
            }
        }

        if (!minimalPlayer) item("header") {
            Box(Modifier.fillMaxWidth().height(248.dp)) {
                AsyncImage(
                    model = title.backdropUrl.ifBlank { title.posterUrl },
                    contentDescription = title.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.45f),
                            0.6f to FlixColor.bg.copy(alpha = 0.65f),
                            1f to FlixColor.bg,
                        ),
                    ),
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = FlixDimen.s2, vertical = FlixDimen.s2),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FlixScrimIcon(
                        icon = { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = FlixColor.textPrimary) },
                        onClick = onBack,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                        FlixScrimIcon(
                            icon = { Icon(Icons.Filled.Share, contentDescription = "Share", tint = FlixColor.textPrimary) },
                            onClick = {
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, title.title)
                                    putExtra(Intent.EXTRA_TEXT, "Watch ${title.title} on Flixvora: $shareUrl")
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(send, "Share ${title.title}"))
                                    onNotify("Shared deep link: $shareUrl")
                                }.onFailure { onNotify("No app can share this link") }
                            },
                        )
                        FlixScrimIcon(
                            icon = { Icon(Icons.Filled.Dns, contentDescription = "Sources", tint = FlixColor.textPrimary) },
                            onClick = onOpenSources,
                        )
                    }
                }
                Row(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding)
                        .padding(bottom = FlixDimen.s3),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Box(
                        Modifier
                            .width(96.dp)
                            .aspectRatio(FlixDimen.posterAspect)
                            .clip(RoundedCornerShape(FlixDimen.radiusSm))
                            .background(posterBrush(title.id)),
                    ) {
                        AsyncImage(
                            model = title.posterUrl,
                            contentDescription = title.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (title.rating.isNotBlank()) {
                            RatingChip(title.rating, Modifier.align(Alignment.TopStart).padding(6.dp))
                        }
                    }
                    Spacer(Modifier.width(FlixDimen.s3))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = title.title,
                            color = FlixColor.textPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.ExtraBold,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Serif,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = title.genres.take(2).joinToString(" · ").uppercase(),
                            color = accent.primary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (title.year > 0) InfoChip(title.year.toString())
                            if (title.duration.isNotBlank()) InfoChip(title.duration)
                            if (title.rating.isNotBlank()) InfoChip("★ ${title.rating}")
                            if (title.quality.isNotBlank()) InfoChip(title.quality)
                        }
                    }
                }
            }
        }

        item("actions") {
            val actionIcons: @Composable () -> Unit = {
                FlixActionIcon(
                    icon = if (inWatchlist) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    label = "My list",
                    active = inWatchlist,
                    sound = null,
                    haptic = null,
                    onClick = onToggleWatchlist,
                )
                FlixActionIcon(
                    icon = Icons.Filled.Download,
                    label = "Download",
                    onClick = {
                        showQualitySheet = true
                        // Qualities are resolved when the sheet opens instead of on
                        // every detail open.
                        onRequestDownloadQualities()
                    },
                )
                FlixActionIcon(
                    icon = Icons.Filled.Cast,
                    label = "Party",
                    onClick = onOpenWatchParty,
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (minimalPlayer) Arrangement.SpaceEvenly else Arrangement.Start,
            ) {
                if (!minimalPlayer) {
                    AccentPill(
                        text = if (resumePercent != null && resumePercent > 0) "Resume $resumePercent%" else "Play",
                        modifier = Modifier.weight(1f),
                        sound = Sfx.PLAY_START,
                        haptic = FlixHaptic.MEDIUM,
                        onClick = onPlay,
                    )
                    Spacer(Modifier.width(FlixDimen.s2))
                }
                actionIcons()
            }
        }

        if (!minimalPlayer) item("tastes") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding)
                    .padding(bottom = FlixDimen.s3),
            ) {
                GhostPill(
                    text = if (inWatchlist) "In My list" else "Add to My list",
                    icon = if (inWatchlist) Icons.Filled.Check else Icons.Filled.Add,
                    selected = inWatchlist,
                    sound = null,
                    haptic = null,
                    onClick = onToggleWatchlist,
                )
                Spacer(Modifier.width(FlixDimen.s2))
                GhostPill(text = "Sources", icon = Icons.Filled.Dns, onClick = onOpenSources)
            }
        }

        item("tabs") {
            PillTabs(
                items = listOf("Watch", "About", "More like this", "Community"),
                selected = detailTab,
                onSelect = { detailTab = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding)
                    .padding(bottom = FlixDimen.s3),
            )
        }

        if (detailTab == 0 && !minimalPlayer) item("sources") {
            Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding)) {
                Text(
                    "SOURCE",
                    color = FlixColor.textTertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(FlixDimen.s2))
                Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                    GhostPill("Direct", icon = Icons.Filled.PlayArrow, selected = true, onClick = onOpenSources)
                }
                Spacer(Modifier.height(FlixDimen.s4))
            }
        }

        if (detailTab == 1) item("synopsis") {
            Column(Modifier.fillMaxWidth().padding(horizontal = FlixDimen.screenPadding)) {
                Text(
                    "SYNOPSIS",
                    color = FlixColor.textTertiary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                )
                Spacer(Modifier.height(FlixDimen.s2))
                Text(
                    text = title.synopsis.ifBlank { title.editorialTagline },
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.bodyMd,
                    maxLines = if (synopsisExpanded) Int.MAX_VALUE else 3,
                    overflow = TextOverflow.Ellipsis,
                )
                if (title.synopsis.length > 140) {
                    Text(
                        text = if (synopsisExpanded) "Less" else "More",
                        color = accent.primary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .padding(top = FlixDimen.s1)
                            .clickable { synopsisExpanded = !synopsisExpanded },
                    )
                }
                if (title.genres.isNotEmpty()) {
                    Spacer(Modifier.height(FlixDimen.s3))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                        items(title.genres) { genre ->
                            Text(
                                text = genre,
                                color = FlixColor.textSecondary,
                                fontSize = FlixType.caption,
                                modifier = Modifier
                                    .glassControl(shape = RoundedCornerShape(FlixDimen.pill))
                                    .border(1.dp, FlixColor.border, RoundedCornerShape(FlixDimen.pill))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
                if (title.cast.isNotEmpty()) {
                    Spacer(Modifier.height(FlixDimen.s3))
                    Text(
                        text = "Cast: " + title.cast.take(4).joinToString(", ") { it.name } +
                            if (title.cast.size > 4) "  ·  View all (${title.cast.size})" else "",
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable {
                            showCastSheet = true
                            onOpenStaff(title.id)
                        },
                    )
                    // Faces for this title only: whoever the payload lists for this film, anime or
                    // series, and nobody else.
                    Spacer(Modifier.height(FlixDimen.s3))
                    FlixCastRail(
                        members = title.cast,
                        onMemberClick = {
                            showCastSheet = true
                            onOpenStaff(title.id)
                        },
                    )
                }
            }
        }

        if (detailTab == 0 && title.seasons.isNotEmpty()) {
            val season = title.seasons.getOrNull(selectedSeasonIndex.coerceIn(0, title.seasons.lastIndex))
            item("season-chips") {
                Spacer(Modifier.height(FlixDimen.sectionGap))
                if (title.seasons.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
                        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                    ) {
                        items(title.seasons.size) { index ->
                            val item = title.seasons[index]
                            val active = index == selectedSeasonIndex
                            Text(
                                text = item.label.ifBlank { "Season ${item.seasonNumber}" },
                                color = if (active) accent.onPrimary else FlixColor.textSecondary,
                                fontSize = FlixType.bodySm,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(FlixDimen.pill))
                                    .background(if (active) accent.primary else FlixColor.raised)
                                    .clickable { selectedSeasonIndex = index }
                                    .padding(horizontal = 14.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            }
            item("episodes") {
                Spacer(Modifier.height(FlixDimen.sectionGap))
                val seasonTitle = season?.label?.ifBlank { "Episodes" } ?: "Episodes"
                FlixSectionHeader(
                    title = seasonTitle,
                    // The label already carries the count ("Season 1 · 9 Episodes");
                    // only fall back to one when it does not.
                    actionLabel = seasonInfo.getOrNull(selectedSeasonIndex)?.second
                        ?.takeIf { it.isNotBlank() }
                        ?: "${season?.episodes?.size ?: 0} episodes"
                            .takeIf { !seasonTitle.contains("episode", ignoreCase = true) },
                )
                season?.episodes?.forEach { episode ->
                    FlixEpisodeRow(
                        seasonNumber = season.seasonNumber,
                        episode = episode,
                        onPlay = onPlayEpisode,
                        onDownload = { seasonNum, ep ->
                            onDownloadRequest(
                                DownloadRequest(
                                    quality = selectedDownloadQuality,
                                    audioLanguage = selectedAudioLanguage,
                                    subtitleLanguage = selectedSubtitleLanguage,
                                    season = seasonNum,
                                    episode = ep,
                                )
                            )
                        },
                    )
                }
            }
        }

        if (detailTab == 3) item("comments") {
            Spacer(Modifier.height(FlixDimen.sectionGap))
            FlixSectionHeader(title = "Comments", actionLabel = "${comments.size}")
            Column(Modifier.padding(horizontal = FlixDimen.screenPadding)) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { commentDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(stringResource(R.string.add_a_comment), color = FlixColor.textTertiary, fontSize = FlixType.bodySm)
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodySm,
                    ),
                    shape = RoundedCornerShape(FlixDimen.radiusSm),
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = FlixDimen.s2),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (markSpoiler) "Spoiler marked" else "Mark as spoiler",
                        color = if (markSpoiler) accent.primary else FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .clickable { markSpoiler = !markSpoiler }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (commentDraft.isNotBlank()) {
                                onPostComment(commentDraft.trim(), markSpoiler)
                                commentDraft = ""
                                markSpoiler = false
                            }
                        },
                        enabled = commentDraft.isNotBlank(),
                        shape = RoundedCornerShape(FlixDimen.radiusSm),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.primary,
                            contentColor = accent.onPrimary,
                        ),
                    ) {
                        Text(stringResource(R.string.post), fontWeight = FontWeight.Bold, fontSize = FlixType.bodySm)
                    }
                }
                Spacer(Modifier.height(FlixDimen.s3))
                comments.forEach { comment ->
                    val hidden = comment.hasSpoiler && comment.id !in revealedSpoilers
                    Column(Modifier.fillMaxWidth().padding(bottom = FlixDimen.s3)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                comment.author,
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodySm,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.width(FlixDimen.s2))
                            Text(comment.timestamp, color = FlixColor.textTertiary, fontSize = FlixType.micro)
                            Spacer(Modifier.weight(1f))
                            Text("♥ ${comment.likes}", color = FlixColor.textTertiary, fontSize = FlixType.micro)
                        }
                        Spacer(Modifier.height(2.dp))
                        if (hidden) {
                            Text(
                                text = "Spoiler hidden — tap to reveal",
                                color = accent.primary,
                                fontSize = FlixType.bodySm,
                                modifier = Modifier.clickable { revealedSpoilers = revealedSpoilers + comment.id },
                            )
                        } else {
                            Text(comment.body, color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
                        }
                        Spacer(Modifier.height(FlixDimen.s2))
                        HorizontalDivider(color = FlixColor.border)
                    }
                }
            }
        }

        if (detailTab == 2) item("recommendations") {
            FlixMediaRow(
                title = "More like this",
                items = recommendations,
                onItem = onOpenRecommendation,
            )
        }
    }

    if (showQualitySheet) {
        val sheetState = rememberModalBottomSheetState()
        val seasons = title.seasons
        val isSeries = title.category != com.flixvora.data.MediaCategory.MOVIE && seasons.isNotEmpty()
        val currentSeason = seasons.getOrNull(downloadSeasonIndex)
        val episodeCount = currentSeason?.episodes?.size ?: 0

        // The sheet lists real tiers with the size each one costs. When the caller has not handed
        // tiers over yet (the probe is still running) it falls back to the labels it was given, so
        // the sheet is never empty and never shows an invented size.
        val tiers: List<com.flixvora.data.model.DownloadTier> = downloadTiers.ifEmpty {
            (downloadQualities.ifEmpty { listOf("Auto · Best available") }).map {
                com.flixvora.data.model.DownloadTier(label = it, height = 0)
            }
        }
        val selectedTier = tiers.firstOrNull { it.label == selectedDownloadQuality } ?: tiers.first()
        // Sizes follow the chosen tier: each episode row is re-costed at the same height, so the
        // number next to an episode always matches the format that will be downloaded.
        fun sizeForEpisode(row: com.flixvora.data.model.EpisodeDownloadRow?): Long {
            val match = row?.tiers?.firstOrNull { it.height == selectedTier.height }
                ?: row?.tiers?.firstOrNull { it.label == selectedTier.label }
            return match?.sizeBytes ?: 0L
        }

        // Audio is a real choice now: when the title only ships one track the row still appears,
        // because a single language shown is information; a hidden row read as a missing feature.
        val audioOptions = remember(downloadAudioLanguages) {
            downloadAudioLanguages.ifEmpty { listOf("Original") }
        }
        // Default written from a side effect, not during composition: assigning a `remember`ed
        // state while composing is a recomposition trigger the compiler cannot reason about.
        LaunchedEffect(audioOptions) {
            if (selectedAudioLanguage.isBlank() || selectedAudioLanguage !in audioOptions) {
                selectedAudioLanguage = audioOptions.first()
            }
        }

        // Ticks survive a format change (only the per-episode cost follows the new tier) but reset
        // on a season switch: an episode number does not identify an episode across seasons.
        val ticked = remember(title.id, downloadSeasonIndex) {
            androidx.compose.runtime.mutableStateListOf<String>()
        }

        ModalBottomSheet(
            onDismissRequest = { showQualitySheet = false },
            sheetState = sheetState,
            containerColor = FlixColor.card,
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = FlixDimen.s4)
                    .padding(bottom = FlixDimen.s8),
            ) {
                Text(
                    stringResource(R.string.download_title, title.title),
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.titleSm,
                    fontWeight = FontWeight.Bold,
                )

                // ---- Quality (with the size each format costs) ---------------------------
                Spacer(Modifier.height(FlixDimen.s4))
                Text(stringResource(R.string.quality), color = FlixColor.textTertiary, fontSize = FlixType.micro)
                Spacer(Modifier.height(FlixDimen.s1))
                tiers.forEach { tier ->
                    val selected = tier.label == selectedTier.label
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FlixDimen.radiusSm))
                            .clickable { selectedDownloadQuality = tier.label }
                            .padding(vertical = FlixDimen.s2, horizontal = FlixDimen.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = { selectedDownloadQuality = tier.label },
                            colors = RadioButtonDefaults.colors(selectedColor = accent.primary),
                        )
                        Spacer(Modifier.width(FlixDimen.s1))
                        Text(
                            tier.label,
                            color = if (selected) accent.primary else FlixColor.textPrimary,
                            fontSize = FlixType.bodyMd,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        if (tier.sizeBytes > 0L) {
                            Text(
                                formatDownloadSize(tier.sizeBytes),
                                color = FlixColor.textTertiary,
                                fontSize = FlixType.caption,
                            )
                        }
                    }
                }

                // ---- Audio language ------------------------------------------------------
                Spacer(Modifier.height(FlixDimen.s3))
                Text(stringResource(R.string.audio_language), color = FlixColor.textTertiary, fontSize = FlixType.micro)
                Spacer(Modifier.height(FlixDimen.s1))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                ) {
                    audioOptions.forEach { language ->
                        FilterChip(
                            selected = language == selectedAudioLanguage,
                            onClick = {
                                if (language != selectedAudioLanguage) {
                                    selectedAudioLanguage = language
                                    onRequestDownloadQualitiesFor(language)
                                }
                            },
                            label = { Text(language, fontSize = FlixType.caption) },
                        )
                    }
                }

                // ---- Subtitles -----------------------------------------------------------
                if (downloadSubtitleLanguages.isNotEmpty()) {
                    Spacer(Modifier.height(FlixDimen.s4))
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(R.string.download_subtitles), color = FlixColor.textPrimary, fontSize = FlixType.bodyMd)
                            Text(
                                if (selectedSubtitleLanguage.isBlank()) stringResource(R.string.no_subtitles)
                                else selectedSubtitleLanguage,
                                color = FlixColor.textTertiary,
                                fontSize = FlixType.caption,
                            )
                        }
                        Switch(
                            checked = selectedSubtitleLanguage.isNotBlank(),
                            onCheckedChange = { on ->
                                selectedSubtitleLanguage = if (on) {
                                    // Prefer the language already chosen for playback, else the first.
                                    downloadSubtitleLanguages.firstOrNull {
                                        com.flixvora.core.LanguageCodes.same(it, playbackSubtitleLanguage)
                                    } ?: downloadSubtitleLanguages.first()
                                } else {
                                    ""
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = accent.onPrimary,
                                checkedTrackColor = accent.primary,
                            ),
                        )
                    }
                    if (selectedSubtitleLanguage.isNotBlank()) {
                        Spacer(Modifier.height(FlixDimen.s1))
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                        ) {
                            downloadSubtitleLanguages.forEach { language ->
                                FilterChip(
                                    selected = com.flixvora.core.LanguageCodes.same(language, selectedSubtitleLanguage),
                                    onClick = { selectedSubtitleLanguage = language },
                                    label = { Text(language, fontSize = FlixType.caption) },
                                )
                            }
                        }
                    }
                }

                // ---- Episodes (series only): tick the ones you want ----------------------
                if (isSeries) {
                    Spacer(Modifier.height(FlixDimen.s4))
                    Text(stringResource(R.string.episodes), color = FlixColor.textTertiary, fontSize = FlixType.micro)
                    Spacer(Modifier.height(FlixDimen.s1))
                    if (seasons.size > 1) {
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
                        ) {
                            seasons.forEachIndexed { index, seasonItem ->
                                FilterChip(
                                    selected = index == downloadSeasonIndex,
                                    onClick = {
                                        downloadSeasonIndex = index
                                        onRequestEpisodeOptions(seasonItem.seasonNumber)
                                    },
                                    label = { Text(seasonItem.label, fontSize = FlixType.caption) },
                                )
                            }
                        }
                        Spacer(Modifier.height(FlixDimen.s2))
                    }

                    val rowsForSeason = episodeDownloadRows
                        .filter { it.season == (currentSeason?.seasonNumber ?: 1) }
                        .associateBy { it.episodeNumber }
                    val seasonNumber = currentSeason?.seasonNumber ?: 1

                    // "Select all" reads the season's ticks, so it always agrees with the list.
                    val allTicked = episodeCount > 0 && ticked.size == episodeCount
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(FlixDimen.radiusSm))
                            .clickable {
                                ticked.clear()
                                if (!allTicked) currentSeason?.episodes?.forEach { ticked.add(it.key()) }
                            }
                            .padding(vertical = FlixDimen.s2, horizontal = FlixDimen.s2),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = allTicked,
                            onCheckedChange = { on ->
                                ticked.clear()
                                if (on) currentSeason?.episodes?.forEach { ticked.add(it.key()) }
                            },
                            colors = CheckboxDefaults.colors(checkedColor = accent.primary),
                        )
                        Spacer(Modifier.width(FlixDimen.s1))
                        Text(
                            if (allTicked) stringResource(R.string.clear_selection)
                            else stringResource(R.string.select_all_episodes, episodeCount),
                            color = accent.primary,
                            fontSize = FlixType.bodyMd,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    currentSeason?.episodes?.forEach { episode ->
                        val key = episode.key()
                        val checked = ticked.contains(key)
                        val row = rowsForSeason[episode.number]
                        val epSize = sizeForEpisode(row)
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(FlixDimen.radiusSm))
                                .clickable {
                                    if (checked) ticked.remove(key) else ticked.add(key)
                                }
                                .padding(vertical = FlixDimen.s1, horizontal = FlixDimen.s2),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on -> if (on) ticked.add(key) else ticked.remove(key) },
                                colors = CheckboxDefaults.colors(checkedColor = accent.primary),
                            )
                            Text(
                                episode.number.toString().padStart(2, '0'),
                                color = FlixColor.textTertiary,
                                fontSize = FlixType.caption,
                                modifier = Modifier.width(28.dp),
                            )
                            Text(
                                episode.title,
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodySm,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (epSize > 0L) {
                                Text(
                                    formatDownloadSize(epSize),
                                    color = FlixColor.textTertiary,
                                    fontSize = FlixType.caption,
                                )
                            }
                        }
                    }

                    // Requests are built from the ticks only: an empty selection means the sheet's
                    // main button below downloads the first episode, so nothing silently queues a
                    // whole season.
                    val picked = currentSeason?.episodes.orEmpty()
                        .filter { ticked.contains(it.key()) }
                    if (picked.isNotEmpty()) {
                        Spacer(Modifier.height(FlixDimen.s3))
                        Button(
                            onClick = {
                                onDownloadRequest(
                                    DownloadRequest(
                                        quality = selectedTier.label,
                                        audioLanguage = selectedAudioLanguage,
                                        subtitleLanguage = selectedSubtitleLanguage,
                                        season = seasonNumber,
                                        selectedEpisodes = picked.map { episode ->
                                            DownloadRequest.EpisodeSelection(
                                                season = seasonNumber,
                                                episodeNumber = episode.number,
                                                title = episode.title,
                                                quality = selectedTier.label,
                                            )
                                        },
                                    )
                                )
                                showQualitySheet = false
                                onNotify("Queued ${picked.size} episode(s) · ${currentSeason?.label.orEmpty()}")
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = accent.onPrimary),
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(FlixDimen.s2))
                            Text(
                                stringResource(R.string.download_selected_episodes, picked.size),
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                val tickedHere = currentSeason?.episodes.orEmpty()
                    .any { ticked.contains(it.key()) }
                if (!tickedHere) {
                    Spacer(Modifier.height(FlixDimen.s4))
                    Button(
                        onClick = {
                            onDownloadRequest(
                                DownloadRequest(
                                    quality = selectedTier.label,
                                    audioLanguage = selectedAudioLanguage,
                                    subtitleLanguage = selectedSubtitleLanguage,
                                    season = if (isSeries) (currentSeason?.seasonNumber ?: 1) else 0,
                                    episode = if (isSeries) currentSeason?.episodes?.firstOrNull() else null,
                                )
                            )
                            showQualitySheet = false
                            onNotify(
                                if (isSeries) "Queued first episode · ${selectedTier.label}"
                                else "Queued download · ${selectedTier.label}"
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = accent.primary, contentColor = accent.onPrimary),
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(FlixDimen.s2))
                        Text(
                            if (isSeries) stringResource(R.string.download_first_episode) else stringResource(R.string.download),
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }

    if (showCastSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCastSheet = false },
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
                Text(stringResource(R.string.cast_and_crew),
                    color = FlixColor.textPrimary,
                    fontSize = FlixType.titleSm,
                    fontWeight = FontWeight.Bold,
                )
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    val castRows: List<Pair<String, String>> = if (staff.isNotEmpty()) {
                        staff.map { it.name to it.role }
                    } else {
                        title.cast.map { it.name to it.role }
                    }
                    items(castRows, key = { it.first + it.second }) { (memberName, memberRole) ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = FlixDimen.s1),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                memberName,
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodySm,
                                modifier = Modifier.weight(1f),
                            )
                            if (memberRole.isNotBlank()) {
                                Text(
                                    memberRole,
                                    color = FlixColor.textTertiary,
                                    fontSize = FlixType.caption,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FlixScrimIcon(
    icon: @Composable () -> Unit,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(FlixDimen.minTouch)
            .clip(RoundedCornerShape(FlixDimen.radiusMd))
            .background(FlixColor.scrim),
    ) { icon() }
}

@Composable
private fun FlixActionIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean = false,
    sound: Sfx? = Sfx.TAP,
    haptic: FlixHaptic? = FlixHaptic.LIGHT,
    onClick: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    Column(
        Modifier
            .width(64.dp)
            .clip(RoundedCornerShape(FlixDimen.radiusSm))
            .bounceClickable(pressedScale = 0.9f, sound = sound, haptic = haptic, onClick = onClick)
            .padding(vertical = FlixDimen.s1),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) accent.primary else FlixColor.textSecondary,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = if (active) accent.primary else FlixColor.textTertiary,
            fontSize = FlixType.micro,
            maxLines = 1,
        )
    }
}

@Composable
private fun FlixEpisodeRow(
    seasonNumber: Int,
    episode: EpisodeItem,
    onPlay: (Int, EpisodeItem) -> Unit,
    onDownload: (Int, EpisodeItem) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .bounceClickable(pressedScale = 0.97f) { onPlay(seasonNumber, episode) }
            .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .glassControl(shape = RoundedCornerShape(FlixDimen.radiusSm)),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = episode.number.toString(),
                color = FlixColor.textSecondary,
                fontSize = FlixType.bodySm,
                fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.width(FlixDimen.s3))
        Column(Modifier.weight(1f)) {
            Text(
                text = episode.title,
                color = FlixColor.textPrimary,
                fontSize = FlixType.bodyMd,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = MetaLine.join(episode.duration, ByteSize.fromMbOrNull(episode.sizeMb)),
                color = FlixColor.textTertiary,
                fontSize = FlixType.caption,
                maxLines = 1,
            )
        }
        IconButton(onClick = { onDownload(seasonNumber, episode) }) {
            Icon(Icons.Filled.Download, contentDescription = "Download episode", tint = FlixColor.textSecondary)
        }
        IconButton(onClick = { onPlay(seasonNumber, episode) }) {
            Icon(Icons.Filled.PlayArrow, contentDescription = "Play episode", tint = LocalAccentTheme.current.primary)
        }
    }
}

/** "1.4 GB", "824 MB", "640 KB" — the size a tier costs on disk. */
internal fun formatDownloadSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = 1024.0
    val mb = kb * 1024
    val gb = mb * 1024
    return when {
        bytes >= gb -> String.format(java.util.Locale.US, "%.1f GB", bytes / gb)
        bytes >= mb -> String.format(java.util.Locale.US, "%.0f MB", bytes / mb)
        bytes >= kb -> String.format(java.util.Locale.US, "%.0f KB", bytes / kb)
        else -> "$bytes B"
    }
}

/**
 * Stable identity for an episode across recompositions and season switches.
 *
 * The sheet keys its tick list by this so a season change cannot carry a tick over to an episode
 * that happens to share a number in another season.
 */
private fun EpisodeItem.key(): String = "$number|$title"

/** Portrait rail under the synopsis: one small round photo per cast member of this title. */
@Composable
private fun FlixCastRail(
    members: List<com.flixvora.data.CastMember>,
    onMemberClick: () -> Unit,
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = FlixDimen.screenPadding),
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s3),
    ) {
        items(members, key = { it.name + it.role }) { member ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .clickable(onClick = onMemberClick),
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(FlixColor.card),
                    contentAlignment = Alignment.Center,
                ) {
                    if (member.avatar.isNotBlank()) {
                        AsyncImage(
                            model = member.avatar,
                            contentDescription = member.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Text(
                            text = member.name.trim().take(1).uppercase(),
                            color = FlixColor.textSecondary,
                            fontSize = FlixType.titleSm,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(FlixDimen.s1))
                Text(
                    text = member.name,
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.caption,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
