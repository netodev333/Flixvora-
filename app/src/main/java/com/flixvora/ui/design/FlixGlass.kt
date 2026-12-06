package com.flixvora.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/**
 * The app's frosted surface: a translucent dark base, a white tint, a diagonal sheen and a hairline
 * border that is brighter along the top edge.
 *
 * There is no backdrop blur here on purpose. A real blur means reading the layer behind every frame,
 * which is exactly the per-frame work that makes a scrolling app feel slow; the tint and the
 * hairline carry the glass read at no cost.
 */

/** A raised bar, sheet or card: heavier scrim, so text on it always stays legible. */
fun Modifier.glassPanel(
    shape: Shape = RoundedCornerShape(FlixDimen.radiusMd),
    scrim: Float = 0.58f,
    tint: Float = 0.09f,
    sheen: Boolean = true,
    elevation: Int = 0,
): Modifier {
    var modifier = this
    if (elevation > 0) {
        modifier = modifier.shadow(
            elevation = elevation.dp,
            shape = shape,
            ambientColor = Color.Black,
            spotColor = Color.Black,
            clip = false,
        )
    }
    modifier = modifier
        .clip(shape)
        .background(FlixColor.bg.copy(alpha = scrim))
        .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = tint), Color.White.copy(alpha = tint * 0.35f))))
    if (sheen) {
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.06f),
                    Color.Transparent,
                    Color.White.copy(alpha = 0.03f),
                ),
                start = Offset.Zero,
                end = Offset.Infinite,
            )
        )
    }
    return modifier.border(
        width = 1.dp,
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.05f)),
        ),
        shape = shape,
    )
}

/** A small control (icon button, chip, field): lighter tint so it reads as a pane of glass. */
fun Modifier.glassControl(
    shape: Shape = RoundedCornerShape(FlixDimen.radiusSm),
    scrim: Float = 0.32f,
    tint: Float = 0.10f,
): Modifier = glassPanel(shape = shape, scrim = scrim, tint = tint, sheen = false)

/** A glass fill for a control that is also tinted by the accent. */
fun Modifier.glassAccent(
    color: Color,
    shape: Shape = RoundedCornerShape(FlixDimen.pill),
    scrim: Float = 0.20f,
): Modifier = this
    .clip(shape)
    .background(color.copy(alpha = scrim))
    .border(
        width = 1.dp,
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.06f)),
        ),
        shape = shape,
    )

/**
 * Opaque bar for the screens that do not scroll under it (Settings and friends): same shape and
 * hairline as the glass, but nothing shows through.
 */
fun Modifier.solidPanel(
    shape: Shape = RoundedCornerShape(FlixDimen.radiusMd),
    elevation: Int = 0,
): Modifier {
    var modifier = this
    if (elevation > 0) {
        modifier = modifier.shadow(
            elevation = elevation.dp,
            shape = shape,
            ambientColor = Color.Black,
            spotColor = Color.Black,
            clip = false,
        )
    }
    return modifier
        .clip(shape)
        .background(FlixColor.bg)
        .border(1.dp, Color.White.copy(alpha = 0.10f), shape)
}

/**
 * Soft fade painted behind a floating bar, so titles sliding under it dim instead of colliding with
 * the bar's text. Top bars fade downwards, bottom bars fade upwards.
 */
fun Modifier.barFade(fromTop: Boolean): Modifier = background(
    Brush.verticalGradient(
        if (fromTop) {
            listOf(FlixColor.bg.copy(alpha = 0.90f), FlixColor.bg.copy(alpha = 0f))
        } else {
            listOf(FlixColor.bg.copy(alpha = 0f), FlixColor.bg.copy(alpha = 0.90f))
        }
    )
)
