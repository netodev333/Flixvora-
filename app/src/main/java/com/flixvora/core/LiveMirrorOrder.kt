package com.flixvora.core

/**
 * Orders live-TV mirrors so the cached URL plays first (instant tuning) but a dead
 * cache no longer hides the other mirrors the catalogue listed: that cache was the
 * only source offered, and it is persisted across restarts.
 */
object LiveMirrorOrder {

    fun playFirst(cached: String?, resolved: List<String>): List<String> {
        val ordered = ArrayList<String>(resolved.size + 1)
        cached?.takeIf { it.isNotBlank() }?.let { ordered += it }
        resolved.filter { it.isNotBlank() }.forEach { url -> if (url !in ordered) ordered += url }
        return ordered
    }
}
