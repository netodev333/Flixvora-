package com.flixvora.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.flixvora.core.ByteSize
import com.flixvora.core.sfx.Sfx
import com.flixvora.data.AppUpdateState
import com.flixvora.ui.design.AccentPill
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.bounceClickable
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixMotion
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.design.bouncyEnter
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.theme.LocalAccentTheme

/**
 * The whole screen an update deserves, shown the moment a newer build is found while the app is
 * open. Two answers only - update now, or later - and once the download starts the same screen
 * carries the progress, so nothing is left to guess.
 *
 * "Later" is remembered for that version ([com.flixvora.data.preferences.PreferencesManager.skippedUpdateVersion]),
 * so the prompt returns for the next build rather than on every launch.
 */
@Composable
fun FlixUpdateGate(
    update: AppUpdateState,
    onUpdateNow: () -> Unit,
    onLater: () -> Unit,
    onUninstall: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentTheme.current
    val notes = update.notes?.trim().orEmpty()
    val downloading = update.isDownloading
    val ready = update.readyToInstall
    val blocked = update.signatureConflict

    BackHandler(enabled = !update.forceUpdate) { onLater() }

    Box(
        modifier
            .fillMaxSize()
            .background(FlixColor.bg)
            .bouncyEnter("update_gate"),
        contentAlignment = Alignment.Center,
    ) {
        // An aurora behind everything: the screen has to feel like an event, not a dialog. Kept
        // still on purpose - a running animation would never let the frame settle.
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.primary.copy(alpha = 0.30f),
                            accent.bright.copy(alpha = 0.10f),
                            FlixColor.bg,
                        )
                    )
                )
        )

        Column(
            // No fillMaxSize: the column has to stay as tall as its content so the box can
            // centre it, and only the scroll takes over once the content outgrows the screen.
            Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 26.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                "FLIXVORA",
                color = accent.primary,
                fontSize = FlixType.caption,
                fontWeight = FontWeight.Black,
            )
            Spacer(Modifier.height(FlixDimen.s5))

            Box(contentAlignment = Alignment.Center) {
                Box(
                    Modifier
                        .size(132.dp)
                        .background(
                            Brush.radialGradient(
                                listOf(accent.primary.copy(alpha = 0.35f), Color.Transparent)
                            ),
                            CircleShape,
                        )
                )
                Box(
                    Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(32.dp))
                        .background(Brush.linearGradient(listOf(accent.primary, accent.bright))),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.SystemUpdateAlt,
                        contentDescription = null,
                        tint = accent.onPrimary,
                        modifier = Modifier.size(46.dp),
                    )
                }
            }

            Spacer(Modifier.height(FlixDimen.s5))
            Text(
                if (update.forceUpdate) "UPDATE REQUIRED" else "UPDATE READY",
                color = accent.primary,
                fontSize = FlixType.caption,
                fontWeight = FontWeight.Black,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                if (update.forceUpdate) "This build can no longer sign in" else "A newer Flixvora is out",
                color = FlixColor.textPrimary,
                fontSize = FlixType.titleLg,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(FlixDimen.s3))

            Row(
                Modifier
                    .clip(CircleShape)
                    .background(FlixColor.raised)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "v${update.currentVersion}",
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.caption,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    "  →  ",
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.caption,
                )
                Text(
                    "v${update.latestVersion.orEmpty()}",
                    color = accent.primary,
                    fontSize = FlixType.caption,
                    fontWeight = FontWeight.Black,
                )
            }

            val meta = buildList {
                if (update.sizeBytes > 0L) add(ByteSize.fromBytes(update.sizeBytes))
                if (update.latestVersionCode > 0) add("build ${update.latestVersionCode}")
            }.joinToString(" · ")
            if (meta.isNotEmpty()) {
                Spacer(Modifier.height(FlixDimen.s2))
                Text(meta, color = FlixColor.textTertiary, fontSize = FlixType.caption)
            }

            if (notes.isNotBlank()) {
                Spacer(Modifier.height(FlixDimen.s4))
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 190.dp)
                        .glassControl(shape = RoundedCornerShape(FlixDimen.radiusLg))
                        .verticalScroll(rememberScrollState())
                        .padding(FlixDimen.s4),
                ) {
                    Text(
                        "What's new",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodyMd,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        notes,
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.bodySm,
                        lineHeight = FlixType.bodyLg,
                    )
                }
            }

            if (blocked) {
                Spacer(Modifier.height(FlixDimen.s3))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FlixDimen.radiusMd))
                        .background(FlixColor.raised)
                        .padding(FlixDimen.s3),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.WarningAmber, contentDescription = null, tint = accent.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.size(FlixDimen.s2))
                    Text(
                        "This build was signed with a different key, so Android will refuse the install. Flixvora has to be removed once.",
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        lineHeight = FlixType.bodyMd,
                    )
                }
            }

            if (downloading) {
                Spacer(Modifier.height(FlixDimen.s5))
                Row(Modifier.fillMaxWidth()) {
                    Text(
                        "Downloading",
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${update.downloadProgress}%",
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.caption,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { update.downloadProgress / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape),
                    color = accent.primary,
                    trackColor = FlixColor.raised,
                )
            }

            Spacer(Modifier.height(FlixDimen.s6))
            AccentPill(
                text = when {
                    blocked -> "Uninstall and update"
                    downloading -> "Downloading ${update.downloadProgress}%"
                    ready -> "Install now"
                    else -> "Update now"
                },
                icon = Icons.Filled.SystemUpdateAlt,
                modifier = Modifier.fillMaxWidth(),
                enabled = !downloading,
                onClick = { if (blocked) onUninstall() else onUpdateNow() },
            )
            Spacer(Modifier.height(FlixDimen.s2))
            if (!update.forceUpdate) {
                // A quiet second answer: same weight as the primary pill, so it reads as a choice
                // rather than a footnote hidden at the bottom of the screen.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(FlixDimen.pill))
                        .border(
                            1.dp,
                            accent.primary.copy(alpha = 0.35f),
                            RoundedCornerShape(FlixDimen.pill),
                        )
                        .background(FlixColor.card.copy(alpha = 0.55f))
                        .bounceClickable(pressedScale = 0.97f, sound = Sfx.TAP, onClick = onLater)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (downloading) "Continue in background" else "Later",
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            Spacer(Modifier.height(FlixDimen.s3))
            Text(
                if (downloading) {
                    "Flixvora keeps downloading if you leave this screen."
                } else {
                    "You can keep watching while it installs — nothing is lost."
                },
                color = FlixColor.textTertiary,
                fontSize = FlixType.micro,
                textAlign = TextAlign.Center,
            )
            if (update.forceUpdate) {
                Spacer(Modifier.height(FlixDimen.s2))
                Text(
                    "This update is required to keep using Flixvora.",
                    color = accent.primary,
                    fontSize = FlixType.micro,
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.height(FlixDimen.s6))
        }
    }
}

/** A thin line of the same aurora, for the places that only need a hint that an update exists. */
@Composable
fun UpdateGateAccent(modifier: Modifier = Modifier) {
    val accent = LocalAccentTheme.current
    Box(
        modifier
            .fillMaxWidth()
            .height(3.dp)
            .background(Brush.horizontalGradient(listOf(accent.primary, accent.bright, accent.primary)))
    )
}
