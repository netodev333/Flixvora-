package com.flixvora.data.model

/** A catalogue tab declared by `subject-api/bottom-tab`. */
data class AppTab(
    val id: Int,
    val name: String,
    val type: String = "",
)
