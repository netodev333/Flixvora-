package com.flixvora.core

/**
 * Turns whatever the catalogue calls threw into one honest sentence.
 *
 * Every rail request used to swallow its own exception, so a region block
 * (HTTP 403 "Service not available in current region") surfaced as "check your
 * connection" and the retry button re-sent a request that could never work.
 */
object UpstreamErrorPolicy {

    enum class Kind { REGION_BLOCKED, NETWORK, SERVER, EMPTY, FILTERED, UNKNOWN }

    data class Verdict(val kind: Kind, val message: String, val retryUseful: Boolean)

    private val regionMarkers = listOf(
        "not available in current region",
        "not available in your region",
        "region",
        "geo-blocked",
        "geoblocked",
        "country not supported"
    )

    /** HTTP status of the first throwable that carries one, walking the cause chain. */
    fun statusCode(throwable: Throwable?): Int? {
        var current: Throwable? = throwable
        var depth = 0
        while (current != null && depth < 8) {
            if (current is retrofit2.HttpException) return current.code()
            current = current.cause
            depth++
        }
        return null
    }

    fun isRegionBlock(status: Int?, message: String?): Boolean {
        if (status == 403 || status == 451) return true
        val text = message?.lowercase() ?: return false
        return regionMarkers.any { text.contains(it) }
    }

    fun classify(failures: List<Throwable>, filteredEverythingOut: Boolean = false): Verdict {
        if (filteredEverythingOut) {
            return Verdict(
                Kind.FILTERED,
                "Every title in this catalogue is hidden for the current profile. " +
                    "Switch profile or unlock adult content in Settings.",
                retryUseful = false
            )
        }
        val first = failures.firstOrNull()
        if (first == null) {
            return Verdict(
                Kind.EMPTY,
                "The catalogue returned no titles. Pull to refresh; if it stays empty, " +
                    "change the playback region in Settings.",
                retryUseful = true
            )
        }
        val status = failures.firstNotNullOfOrNull { statusCode(it) }
        if (isRegionBlock(status, first.message)) {
            return Verdict(
                Kind.REGION_BLOCKED,
                "The catalogue is blocked for your region (HTTP ${status ?: 403}). " +
                    "Change Settings → Playback region, or use a different network.",
                retryUseful = false
            )
        }
        if (status != null && status in 500..599) {
            return Verdict(
                Kind.SERVER,
                "The catalogue server returned an error (HTTP $status). Try again in a moment.",
                retryUseful = true
            )
        }
        val network = failures.any { it is java.io.IOException }
        if (network) {
            return Verdict(
                Kind.NETWORK,
                "Could not reach the catalogue. Check your connection and retry.",
                retryUseful = true
            )
        }
        return Verdict(
            Kind.UNKNOWN,
            "Live catalogue failed: ${first.message ?: first::class.java.simpleName}",
            retryUseful = true
        )
    }
}
