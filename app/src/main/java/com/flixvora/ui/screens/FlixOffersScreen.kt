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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.flixvora.data.model.Promotion
import com.flixvora.data.model.VipStatus
import com.flixvora.ui.design.FlixColor
import com.flixvora.ui.design.FlixDimen
import com.flixvora.ui.design.FlixScreenBar
import com.flixvora.ui.design.FlixType
import com.flixvora.R
import com.flixvora.ui.theme.LocalAccentTheme

/**
 * Offers list built from `activity/marketing/sku-promotion`.
 *
 * Prices and terms come from the catalogue verbatim, and checkout is not
 * offered here: the app has no payment integration, so tapping a plan expands
 * its published detail instead of pretending to sell it.
 */
@Composable
fun FlixOffersScreen(
    promotions: List<Promotion>,
    isLoading: Boolean,
    error: String?,
    vipStatus: VipStatus?,
    onBack: () -> Unit,
    onRetry: () -> Unit,
) {
    val accent = LocalAccentTheme.current
    var expandedId by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(FlixColor.bg),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        item("bar") {
            FlixScreenBar(
                title = "Offers & promotions",
                subtitle = "Plans as published by the catalogue",
                onBack = onBack,
            )
        }

        item("vip") {
            val member = vipStatus?.isMember == true
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s2)
                    .clip(RoundedCornerShape(FlixDimen.radiusMd))
                    .background(
                        if (member) Brush.linearGradient(listOf(accent.primary, accent.bright))
                        else androidx.compose.ui.graphics.SolidColor(FlixColor.card)
                    )
                    .padding(FlixDimen.s3),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Filled.Star,
                    contentDescription = null,
                    tint = if (member) accent.onPrimary else FlixColor.textSecondary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(FlixDimen.s2))
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            member && !vipStatus?.level.isNullOrBlank() -> "Your plan: ${vipStatus?.level}"
                            member -> "Your plan: VIP"
                            else -> "No active plan"
                        },
                        color = if (member) accent.onPrimary else FlixColor.textPrimary,
                        fontSize = FlixType.bodyMd,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!vipStatus?.expiresAt.isNullOrBlank()) {
                        Text(
                            "Valid until ${vipStatus?.expiresAt}",
                            color = if (member) accent.onPrimary.copy(alpha = 0.85f) else FlixColor.textTertiary,
                            fontSize = FlixType.caption,
                        )
                    }
                }
            }
        }

        when {
            isLoading && promotions.isEmpty() -> item("loading") {
                Column(
                    Modifier.fillMaxWidth().padding(FlixDimen.s6),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CircularProgressIndicator(color = accent.primary, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(FlixDimen.s2))
                    Text(stringResource(R.string.loading_offers), color = FlixColor.textTertiary, fontSize = FlixType.caption)
                }
            }

            promotions.isEmpty() -> item("empty") {
                Column(
                    Modifier.fillMaxWidth().padding(FlixDimen.s6),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        Icons.Filled.LocalOffer,
                        contentDescription = null,
                        tint = FlixColor.textTertiary,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(FlixDimen.s2))
                    Text(
                        error ?: "No offers right now",
                        color = FlixColor.textSecondary,
                        fontSize = FlixType.bodySm,
                    )
                    Spacer(Modifier.height(FlixDimen.s3))
                    Text(stringResource(R.string.retry),
                        color = accent.onPrimary,
                        fontSize = FlixType.bodySm,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(FlixDimen.pill))
                            .background(accent.primary)
                            .clickable(onClick = onRetry)
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
            }

            else -> items(promotions, key = { "promo_${it.id}" }) { promo ->
                val open = expandedId == promo.id
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = FlixDimen.screenPadding, vertical = FlixDimen.s1)
                        .clip(RoundedCornerShape(FlixDimen.radiusMd))
                        .background(FlixColor.card)
                        .border(1.dp, FlixColor.border, RoundedCornerShape(FlixDimen.radiusMd))
                        .clickable { expandedId = if (open) null else promo.id }
                        .padding(FlixDimen.s3),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                promo.title,
                                color = FlixColor.textPrimary,
                                fontSize = FlixType.bodyMd,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (promo.subtitle.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    promo.subtitle,
                                    color = FlixColor.textTertiary,
                                    fontSize = FlixType.caption,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (promo.price.isNotBlank()) {
                            Spacer(Modifier.width(FlixDimen.s2))
                            Text(
                                promo.price,
                                color = accent.primary,
                                fontSize = FlixType.titleSm,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                    if (promo.badge.isNotBlank() || promo.endsAt.isNotBlank()) {
                        Spacer(Modifier.height(FlixDimen.s2))
                        Row(horizontalArrangement = Arrangement.spacedBy(FlixDimen.s2)) {
                            if (promo.badge.isNotBlank()) {
                                Text(
                                    promo.badge,
                                    color = accent.onPrimary,
                                    fontSize = FlixType.micro,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(FlixDimen.pill))
                                        .background(accent.primary)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            if (promo.endsAt.isNotBlank()) {
                                Text(
                                    "ends ${promo.endsAt}",
                                    color = FlixColor.textTertiary,
                                    fontSize = FlixType.micro,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(FlixDimen.pill))
                                        .background(FlixColor.raised)
                                        .padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                    }
                    if (open) {
                        Spacer(Modifier.height(FlixDimen.s2))
                        Text(stringResource(R.string.published_plan_detail_checkout_is_not_part_of_th),
                            color = FlixColor.textSecondary,
                            fontSize = FlixType.bodySm,
                        )
                        if (promo.id.isNotBlank()) {
                            Spacer(Modifier.height(FlixDimen.s1))
                            Text(
                                "SKU ${promo.id}",
                                color = FlixColor.textTertiary,
                                fontSize = FlixType.micro,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (promotions.isNotEmpty() && isLoading) {
            item("refreshing") {
                Text(stringResource(R.string.refreshing_offers),
                    color = FlixColor.textTertiary,
                    fontSize = FlixType.micro,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp).padding(FlixDimen.s2),
                )
            }
        }
    }
}
