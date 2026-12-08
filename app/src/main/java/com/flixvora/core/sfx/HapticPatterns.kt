package com.flixvora.core.sfx

/**
 * The vibration patterns behind [FlixHaptic]. Kept as plain data so the shapes can be tested
 * without a device: the engine only turns them into a [android.os.VibrationEffect].
 *
 * Every pattern is a shaped pulse, not a square one. A single 50 ms block at one amplitude reads
 * as a buzz; a 12 ms attack with a short decaying tail reads as a click, which is what a tap on
 * glass should feel like. The three multi-pulse patterns (success, warning, error) are the same
 * idea at a larger scale, and their spacing is what makes them countable.
 */
object HapticPatterns {

    /** Amplitude ceiling the platform accepts. */
    const val MAX_AMPLITUDE = 255

    /**
     * Timings and amplitudes for one level at one strength. Both arrays are the same length, the
     * first amplitude is 0 (it is the delay before the first pulse), and every gap is non-negative.
     */
    fun of(level: FlixHaptic, strength: HapticStrength): Pair<LongArray, IntArray> {
        val base = BASE.getValue(level)
        val scale = strength.scale
        val amplitudes = IntArray(base.second.size) { index ->
            (base.second[index] * scale).toInt().coerceIn(0, MAX_AMPLITUDE)
        }
        return base.first.copyOf() to amplitudes
    }

    /** Total wall time of a pattern, used to reject patterns that would outlast a gesture. */
    fun totalMs(level: FlixHaptic, strength: HapticStrength): Long =
        of(level, strength).first.sum()

    /**
     * One pulse is (delay before it, duration, amplitude). Written this way because a decay has to
     * be split into steps: Android vibrates at a constant amplitude per step.
     */
    private val BASE: Map<FlixHaptic, Pair<LongArray, IntArray>> = mapOf(
        // Detent under the thumb: 8 ms, gone before the finger lifts.
        FlixHaptic.SELECTION to (longArrayOf(0, 8) to intArrayOf(0, 118)),
        // A tap: a firm 12 ms body with a 6 ms tail, so it lands instead of buzzing.
        FlixHaptic.LIGHT to (longArrayOf(0, 12, 4, 6) to intArrayOf(0, 150, 0, 55)),
        // Something with weight started: longer body, longer tail.
        FlixHaptic.MEDIUM to (longArrayOf(0, 16, 5, 9) to intArrayOf(0, 205, 0, 90)),
        // A destructive confirm: heaviest single hit in the set.
        FlixHaptic.HEAVY to (longArrayOf(0, 20, 6, 12) to intArrayOf(0, 255, 0, 130)),
        // Saved: three rising pulses. The gap is long enough to count them, short enough to read
        // as one gesture rather than three.
        FlixHaptic.SUCCESS to (
            longArrayOf(0, 13, 30, 15, 30, 22) to intArrayOf(0, 120, 0, 185, 0, 255)
            ),
        // Warning: two equal pulses, like a double knock.
        FlixHaptic.WARNING to (longArrayOf(0, 14, 42, 14) to intArrayOf(0, 205, 0, 205)),
        // Refused: firm then falling, so it ends on a weaker note than a warning.
        FlixHaptic.ERROR to (longArrayOf(0, 18, 46, 14) to intArrayOf(0, 255, 0, 140)),
    )
}
