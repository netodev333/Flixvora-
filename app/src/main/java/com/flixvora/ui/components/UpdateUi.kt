package com.flixvora.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.SystemUpdateAlt
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.flixvora.R
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.flixvora.core.ByteSize
import com.flixvora.data.AppUpdateState
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixMotion
import com.flixvora.ui.design.FlixType
import com.flixvora.ui.theme.LocalAccentTheme

/**
 * Material 3 update surface: one card that carries the whole story — installed build, the build
 * being offered, what changed, download progress and the two actions. The plain text row it
 * replaces could not show any of that.
 */
@Composable
fun FlixUpdateCard(
    update: AppUpdateState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onUninstall: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val accent = LocalAccentTheme.current
    val context = LocalContext.current
    var notesOpen by remember(update.latestVersion) { mutableStateOf(false) }

    val downloading = update.isDownloading
    val available = update.isUpdateAvailable

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(FlixDimen.radiusLg),
        colors = CardDefaults.cardColors(containerColor = FlixColor.card),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(Modifier.padding(FlixDimen.s4)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier
                        .size(44.dp)
                        .background(
                            brush = Brush.linearGradient(listOf(accent.primary, accent.bright)),
                            shape = CircleShape,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.SystemUpdateAlt,
                        contentDescription = null,
                        tint = accent.onPrimary,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(Modifier.width(FlixDimen.s3))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = when {
                            downloading -> "Downloading update"
                            update.readyToInstall -> "Update downloaded"
                            available -> "Update available"
                            update.isChecking -> "Checking for updates"
                            else -> "App version"
                        },
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.titleSm,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = statusLine(update),
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (available && !update.latestVersion.isNullOrBlank()) {
                    Spacer(Modifier.width(FlixDimen.s2))
                    AssistChip(
                        onClick = { notesOpen = !notesOpen },
                        label = { Text("v${update.latestVersion}", fontSize = FlixType.caption, fontWeight = FontWeight.Bold) },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = accent.primary.copy(alpha = 0.14f),
                            labelColor = accent.primary,
                        ),
                    )
                }
            }

            AnimatedVisibility(
                visible = available && !update.notes.isNullOrBlank(),
                enter = expandVertically(animationSpec = spring(dampingRatio = 0.62f, stiffness = 480f)) + fadeIn(),
                exit = shrinkVertically() + fadeOut(),
            ) {
                Column(
                    Modifier
                        .padding(top = FlixDimen.s3)
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = FlixColor.border,
                            shape = RoundedCornerShape(FlixDimen.radiusMd),
                        )
                        .padding(horizontal = FlixDimen.s3, vertical = FlixDimen.s2),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.update_whats_new),
                            color = FlixColor.textPrimary,
                            fontSize = FlixType.bodySm,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (notesOpen) "Less" else "More",
                            color = accent.primary,
                            fontSize = FlixType.caption,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .padding(horizontal = FlixDimen.s1)
                                .clickable { notesOpen = !notesOpen },
                        )
                    }
                    Spacer(Modifier.height(FlixDimen.s1))
                    Text(
                        text = update.notes.orEmpty(),
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.caption,
                        maxLines = if (notesOpen) Int.MAX_VALUE else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (downloading) {
                Spacer(Modifier.height(FlixDimen.s3))
                LinearProgressIndicator(
                    progress = { (update.downloadProgress.coerceIn(0, 100)) / 100f },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp),
                    color = accent.primary,
                    trackColor = FlixColor.raised,
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                    drawStopIndicator = {},
                )
                Spacer(Modifier.height(FlixDimen.s1))
                Text(
                    text = "${update.downloadProgress.coerceIn(0, 100)}% · installing when it finishes",
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.micro,
                )
            }

            if (update.isChecking && !downloading) {
                Spacer(Modifier.height(FlixDimen.s3))
                LinearProgressIndicator(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp),
                    color = accent.primary,
                    trackColor = FlixColor.raised,
                    strokeCap = androidx.compose.ui.graphics.StrokeCap.Round,
                )
            }

            if (update.signatureConflict) {
                Spacer(Modifier.height(FlixDimen.s2))
                Text(
                    "The published build is signed with a different key than the app on this phone, " +
                        "so Android blocks the update. Uninstall once, then install the new APK.",
                    color = FlixColor.error,
                    fontSize = FlixType.caption,
                )
                Spacer(Modifier.height(FlixDimen.s2))
                BouncyButton(text = stringResource(R.string.update_uninstall_reinstall), enabled = true, onClick = onUninstall)
            }

            if (!update.message.isNullOrBlank() && !available && !update.isChecking) {
                Spacer(Modifier.height(FlixDimen.s2))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val failed = update.message.contains("failed", ignoreCase = true)
                    Icon(
                        imageVector = if (failed) Icons.Filled.ErrorOutline else Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = if (failed) FlixColor.error else accent.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = update.message,
                        color = if (failed) FlixColor.error else FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                    )
                }
            }

            Spacer(Modifier.height(FlixDimen.s3))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (available) {
                    BouncyButton(
                        text = when {
                            downloading -> "Installing…"
                            update.readyToInstall -> "Install"
                            else -> "Update now"
                        },
                        enabled = !downloading,
                        onClick = onDownload,
                    )
                    Spacer(Modifier.width(FlixDimen.s2))
                }
                if (!update.releaseUrl.isNullOrBlank()) {
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    android.content.Intent(
                                        android.content.Intent.ACTION_VIEW,
                                        android.net.Uri.parse(update.releaseUrl),
                                    )
                                )
                            }
                        },
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null, tint = accent.primary, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Release notes", color = accent.primary, fontSize = FlixType.bodySm, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (!available && !downloading) {
                    if (update.isChecking) {
                        CircularProgressIndicator(color = accent.primary, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                    } else {
                        TextButton(onClick = onCheck) {
                            Text("Check again", color = FlixColor.textSecondary, fontSize = FlixType.bodySm)
                        }
                    }
                }
            }
        }
    }
}

private fun statusLine(update: AppUpdateState): String {
    val installed = "v${update.currentVersion}"
    val offered = update.latestVersion?.takeIf { it.isNotBlank() }?.let { "v$it" }
    val size = update.sizeBytes.takeIf { it > 0L }?.let { " · ${ByteSize.fromBytes(it)}" }.orEmpty()
    return when {
        update.isDownloading -> "Finishing the download, then the installer opens"
        update.readyToInstall -> "$installed → ${offered ?: "the new build"} · downloaded, tap Install (no new download)"
        update.isUpdateAvailable && offered != null -> "$installed → $offered$size"
        update.isChecking -> "Asking GitHub for the newest build"
        offered != null && !update.isUpdateAvailable -> "$installed · newest build is $offered"
        else -> "$installed · checked on this device"
    }
}

@Composable
private fun BouncyButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val accent = LocalAccentTheme.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.95f else 1f,
        animationSpec = FlixMotion.bouncySpring,
        label = "updateButtonScale",
    )
    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interaction,
        shape = RoundedCornerShape(FlixDimen.pill),
        colors = ButtonDefaults.buttonColors(
            containerColor = accent.primary,
            contentColor = accent.onPrimary,
            disabledContainerColor = FlixColor.raised,
            disabledContentColor = FlixColor.textTertiary,
        ),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
    ) {
        Text(text, fontSize = FlixType.bodySm, fontWeight = FontWeight.Bold)
    }
}
