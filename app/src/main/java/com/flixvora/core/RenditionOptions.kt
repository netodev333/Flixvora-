package com.flixvora.core

/**
 * Decides which renditions of an HLS master are worth offering to the user.
 *
 * The catalogue echoes every requested tier with the same manifest, so the only honest source of
 * quality options is the master playlist itself. A master with one rendition has no choice to
 * offer; a master whose variants rely on an external audio group must stay whole, because the
 * player needs it to attach that audio.
 */
object RenditionOptions {

    fun labels(variants: List<HlsVariant>): List<String> = selectable(variants).map { "${it.height}p" }

    /** Variants that can be played on their own, best first; empty when there is no real choice. */
    fun selectable(variants: List<HlsVariant>): List<HlsVariant> {
        val playable = variants
            .filter { it.hasMuxedAudio && it.height > 0 && it.url.isNotBlank() }
            .sortedWith(compareByDescending<HlsVariant> { it.height }.thenByDescending { it.bandwidth })
            .distinctBy { it.height }
        return if (playable.size < 2) emptyList() else playable
    }
}
