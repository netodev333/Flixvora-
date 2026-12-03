package com.flixvora.data.model

/** VIP membership as reported by `vip/member/detail`; untyped payload, parsed by JsonDigger. */
data class VipStatus(
    val isMember: Boolean = false,
    val level: String = "",
    val expiresAt: String = "",
    val points: String = "",
    val benefits: List<String> = emptyList(),
) {
    val isEmpty: Boolean get() = level.isBlank() && expiresAt.isBlank() && benefits.isEmpty()
}

/** One SKU row from `activity/marketing/sku-promotion`. Prices are display strings, never computed. */
data class Promotion(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val price: String = "",
    val badge: String = "",
    val image: String = "",
    val endsAt: String = "",
)

/** A catalogue tab declared by `subject-api/bottom-tab`. */
data class AppTab(
    val id: Int,
    val name: String,
    val type: String = "",
)
