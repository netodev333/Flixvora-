package com.flixvora.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.flixvora.data.DiagnosticRow
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.LocalBottomBarSpace
import com.flixvora.ui.design.FlixScreenBar
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.theme.LocalAccentTheme

/**
 * Shows what each layer of the app actually answered.
 *
 * When a screen is empty there are two very different causes — the device
 * cannot reach the catalogue, or the app mishandles a response. This screen
 * separates them with real row counts and real exception text instead of a
 * generic "something went wrong".
 */
@Composable
fun FlixDiagnosticsScreen(
    rows: List<DiagnosticRow>,
    running: Boolean,
    onBack: () -> Unit,
    onRun: () -> Unit,
) {
    val accent = LocalAccentTheme.current

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(FlixColor.bg),
        contentPadding = PaddingValues(bottom = FlixDimen.overlayBottom(LocalBottomBarSpace.current)),
    ) {
        item("bar") {
            FlixScreenBar(
                title = stringResource(R.string.diagnostics_connection_check),
                subtitle = stringResource(R.string.diagnostics_each_part),
                onBack = onBack,
            )
        }

        item("run") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (running) "Running checks…" else "Run the checks after any empty screen",
                    color = FlixColor.textSecondary,
                    fontSize = FlixType.bodySm,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(FlixDimen.s2))
                if (running) {
                    CircularProgressIndicator(color = accent.primary, modifier = Modifier.size(18.dp))
                } else {
                    Text(stringResource(R.string.run),
                        color = accent.onPrimary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .background(accent.primary)
                            .clickable(onClick = onRun)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }
        }

        items(rows, key = { it.label }) { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s1)
                    .glassControl(shape = RoundedCornerShape(FlixDimen.radiusMd))
                    .border(1.dp, FlixColor.border, RoundedCornerShape(FlixDimen.radiusMd))
                    .padding(FlixDimen.s3),
                verticalAlignment = Alignment.Top,
            ) {
                Spacer(
                    Modifier
                        .padding(top = 6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(if (row.ok) accent.primary else Color(0xFFE5484D))
                )
                Spacer(Modifier.width(FlixDimen.s2))
                Column(Modifier.weight(1f)) {
                    Text(
                        row.label,
                        color = FlixColor.textPrimary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        row.detail,
                        color = FlixColor.textTertiary,
                        fontSize = FlixType.caption,
                    )
                }
            }
        }

        if (rows.isEmpty() && !running) {
            item("hint") {
                Text(stringResource(R.string.tap_run_to_probe_the_proxy_catalogue_category_ta),
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.caption,
                    modifier = Modifier.padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s3),
                )
            }
        }
    }
}
