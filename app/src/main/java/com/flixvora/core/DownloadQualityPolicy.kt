package com.flixvora.core

/**
 * Maps the quality labels shown in the UI onto the tier names play-info understands.
 *
 * The settings list and the download sheet use words ("Highest", "Auto · Best available",
 * "Lowest"), but `subject-api/play-info` only answers for real tiers ("1080p", "720p", …).
 * Sending the label verbatim returned no stream at all, which made every download fail while
 * playback (which always sent `defaultStreamQuality`) worked.
 */
object DownloadQualityPolicy {

    /** Tier used when a label carries no usable height. */
    const val DEFAULT_TIER = "1080p"

    private val TIERS = listOf("2160p", "1440p", "1080p", "720p", "480p", "360p", "240p")

    /**
     * @param label a settings value ("Highest"), a sheet row ("1080p · 1.4 GB") or a plain
     *   tier ("720p").
     * @param dataSaver caps the result at 480p; it exists to cut bandwidth, so it wins over an
     *   explicit high tier exactly like [com.flixvora.ui.state.FlixvoraViewModel.resolveStreams].
     */
    fun apiQuality(label: String?, dataSaver: Boolean = false): String {
        val tier = tierOf(label)
        if (!dataSaver) return tier
        // [TIERS] is ordered best-first, so a lower index means a better tier.
        return if (indexOf(tier) < indexOf("480p")) "480p" else tier
    }

    private fun tierOf(label: String?): String {
        val raw = label?.trim()?.lowercase().orEmpty()
        if (raw.isEmpty()) return DEFAULT_TIER
        TIERS.firstOrNull { raw.contains(it) }?.let { return it }

        // "1080" / "720p60" without the leading tier word.
        val digits = Regex("(\\d{3,4})").find(raw)?.groupValues?.get(1)?.toIntOrNull()
        if (digits != null) {
            val closest = TIERS.minByOrNull { kotlin.math.abs(it.dropLast(1).toInt() - digits) }
            if (closest != null) return closest
        }

        return when {
            // Settings offers "Low" and "Medium" as well; without these two branches both
            // fell through to DEFAULT_TIER and every download was 1080p.
            raw == "low" || raw.startsWith("low ") -> "480p"
            raw == "medium" || raw.startsWith("medium ") -> "720p"
            raw.contains("lowest") || raw.contains("saver") || raw.contains("data") -> "480p"
            raw.contains("highest") || raw.contains("high") || raw.contains("best") || raw.contains("auto") -> DEFAULT_TIER
            else -> DEFAULT_TIER
        }
    }

    /** Height a tier label stands for, so callers can compare renditions numerically. */
    fun heightOf(label: String?): Int =
        tierOf(label).dropLast(1).toIntOrNull() ?: 1080

    private fun indexOf(tier: String): Int =
        TIERS.indexOf(tier).let { if (it < 0) TIERS.indexOf(DEFAULT_TIER) else it }
}
