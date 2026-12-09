package com.flixvora.ui.components
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.flixvora.data.AudioTrackMetadata
import com.flixvora.data.PlayerSession
import com.flixvora.R
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.glassControl
import com.flixvora.ui.design.LocalLiquidGlassEnabled
import com.flixvora.ui.design.glassPanel
import com.flixvora.ui.design.liquidGlass
import com.flixvora.ui.design.rememberLiquidGlass
import com.flixvora.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun PersistentMiniPlayerBar(
    session: PlayerSession,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit,
    onExpand: () -> Unit,
    onClose: () -> Unit
) {
    val accent = LocalAccentTheme.current
    val shape = RoundedCornerShape(FlixDimen.pill)
    val glassOn = LocalLiquidGlassEnabled.current
    val glass = rememberLiquidGlass(enabled = glassOn)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .then(
                if (glassOn) {
                    Modifier.liquidGlass(glass, shape, FlixDimen.pill)
                } else {
                    Modifier.glassPanel(shape = shape, elevation = 8)
                }
            )
            .border(1.dp, accent.primary.copy(alpha = 0.35f), shape)
            .clickable { onExpand() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Icon(Icons.Default.Headphones, contentDescription = null, tint = accent.primary)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(session.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Background Audio · ${session.subtitle}", color = TextSecondary, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onTogglePlay) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = "Play Pause",
                    tint = accent.primary
                )
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = TextSecondary)
            }
        }
    }
}
