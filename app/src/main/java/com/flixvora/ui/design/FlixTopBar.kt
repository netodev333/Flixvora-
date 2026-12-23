package com.flixvora.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight

@Composable
fun FlixScreenBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
) {
    val shape = RoundedCornerShape(FlixDimen.pill)
    val glass = rememberLiquidGlass(enabled = LocalLiquidGlassEnabled.current)
    Row(
        Modifier
            .fillMaxWidth()
            // The window runs under the status bar, so the bar itself carries the inset: it sits
            // below the clock at rest and the list scrolls behind it.
            .statusBarsPadding()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .then(
                if (LocalLiquidGlassEnabled.current) {
                    Modifier.liquidGlass(glass, shape, FlixDimen.pill)
                } else {
                    Modifier.glassPanel(shape = shape)
                }
            )
            .padding(start = 5.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2),
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.06f))
                .clickable(onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.ArrowBack,
                contentDescription = "Back",
                tint = FlixColor.textPrimary,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = FlixColor.textPrimary,
                fontSize = FlixType.titleLg,
                fontWeight = FontWeight.ExtraBold,
            )
            if (subtitle != null) {
                Text(subtitle, color = FlixColor.textTertiary, fontSize = FlixType.caption)
            }
        }
        actions()
    }
}
