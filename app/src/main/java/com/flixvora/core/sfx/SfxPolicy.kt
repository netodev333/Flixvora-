package com.flixvora.core.sfx

/**
 * How hard the haptics hit. A phone with a weak linear motor needs [STRONG] to feel anything at
 * all; a big one reads [MEDIUM] as already firm, which is why this is a user choice and not a
 * constant.
 */
enum class HapticStrength(val label: String, val scale: Float) {
    LIGHT("Light", 0.55f),
    MEDIUM("Medium", 1.0f),
    STRONG("Strong", 1.35f);

    companion object {
        val DEFAULT = MEDIUM

        fun parse(name: String?): HapticStrength =
            entries.firstOrNull { it.name.equals(name?.trim(), ignoreCase = true) } ?: DEFAULT
    }
}

/**
 * User-facing sound/haptics configuration. [mutedGroups] holds the groups the user switched off,
 * so the default (an empty set) is everything on.
 */
data class SfxSettings(
    val soundEnabled: Boolean = true,
    val volume: Float = 0.7f,
    val respectSilent: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val hapticStrength: HapticStrength = HapticStrength.DEFAULT,
    val mutedGroups: Set<SfxGroup> = emptySet()
) {
    /** A silent-but-enabled app still returns false: there is nothing to hear at zero volume. */
    fun allows(event: Sfx): Boolean =
        soundEnabled && volume > 0.01f && event.group !in mutedGroups

    fun isGroupEnabled(group: SfxGroup): Boolean = group !in mutedGroups

    fun withGroup(group: SfxGroup, enabled: Boolean): SfxSettings =
        copy(mutedGroups = if (enabled) mutedGroups - group else mutedGroups + group)

    companion object {
        val DEFAULT = SfxSettings()

        /** Volume is a fraction; anything else in storage is clamped rather than trusted. */
        fun sanitizeVolume(value: Float): Float = if (value.isNaN()) 0.7f else value.coerceIn(0f, 1f)

        fun parseGroups(csv: String?): Set<SfxGroup> =
            csv.orEmpty().split(',').mapNotNull { name ->
                SfxGroup.entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
            }.toSet()

        fun encodeGroups(groups: Set<SfxGroup>): String =
            SfxGroup.entries.filter { it in groups }.joinToString(",") { it.name }
    }
}

/**
 * Decides whether an event may actually fire, and records what did. Split out from the player so the
 * debounce and suppression rules are testable without a device: [nowMs] is always passed in.
 */
class SfxPolicy {
    private val lastPlayedAt = LongArray(Sfx.entries.size) { UNSET }
    private var quietUntilMs = 0L
    private var lastHapticAtMs = UNSET

    fun canPlay(event: Sfx, nowMs: Long, settings: SfxSettings, phoneQuiet: Boolean): Boolean {
        if (!settings.allows(event)) return false
        if (settings.respectSilent && phoneQuiet) return false
        // A longer sound already owns this gesture; the tap that opened it is the same touch.
        if (event.isTapLike && nowMs < quietUntilMs) return false
        val last = lastPlayedAt[event.ordinal]
        return last == UNSET || nowMs - last >= event.minGapMs
    }

    fun recordPlay(event: Sfx, nowMs: Long) {
        lastPlayedAt[event.ordinal] = nowMs
        if (!event.isTapLike) quietUntilMs = nowMs + TAP_SUPPRESS_MS
    }

    fun canVibrate(level: FlixHaptic, nowMs: Long, settings: SfxSettings): Boolean {
        if (!settings.hapticsEnabled) return false
        // Short pulses on consecutive taps read as one long buzz; the gap makes them countable.
        if (level == FlixHaptic.LIGHT || level == FlixHaptic.SELECTION) {
            return lastHapticAtMs == UNSET || nowMs - lastHapticAtMs >= LIGHT_GAP_MS
        }
        return true
    }

    fun recordVibrate(nowMs: Long) {
        lastHapticAtMs = nowMs
    }

    private companion object {
        const val UNSET = -1_000_000L
        const val TAP_SUPPRESS_MS = 150L
        const val LIGHT_GAP_MS = 40L
    }
}
