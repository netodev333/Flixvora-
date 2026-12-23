package com.flixvora.core

/**
 * Two colours taken from a poster, plus a deep shade for scrims. All values are ARGB ints so this
 * stays a pure Kotlin object: the UI turns them into Compose colours, and tests can feed it plain
 * pixel arrays without an emulator.
 */
data class ArtworkColors(val primary: Int, val secondary: Int, val deep: Int) {

    fun toArgb(): List<Int> = listOf(primary, secondary, deep)
}

/**
 * Picks the colours a show should glow with.
 *
 * Averages whole posters to grey, so the pixels are bucketed by hue and the buckets are weighted by
 * how saturated and bright they are: a red title card wins over its white title text and black
 * letterboxing. The second colour is the strongest bucket far enough away on the wheel to read as a
 * different light, which is what makes the two sides of the player look like the poster instead of
 * like one flat tint.
 */
object ArtworkPalette {

    private const val BUCKETS = 12
    /** Buckets this far apart (of 12) read as two lights rather than one. */
    private const val MIN_SEPARATION = 3

    /** Null when the artwork has no colour worth showing: black frames, grey stills, white posters. */
    fun from(pixels: IntArray): ArtworkColors? {
        if (pixels.isEmpty()) return null
        val sumR = IntArray(BUCKETS)
        val sumG = IntArray(BUCKETS)
        val sumB = IntArray(BUCKETS)
        val weight = FloatArray(BUCKETS)

        for (pixel in pixels) {
            val alpha = (pixel ushr 24) and 0xFF
            if (alpha < 128) continue
            val r = (pixel shr 16) and 0xFF
            val g = (pixel shr 8) and 0xFF
            val b = pixel and 0xFF
            val max = maxOf(r, g, b)
            val min = minOf(r, g, b)
            if (max < 28) continue
            if (min > 235) continue
            val value = max / 255f
            val saturation = (max - min) / max.toFloat()
            if (saturation < 0.14f) continue
            val bucket = (hue(r, g, b, max, min) / 360f * BUCKETS).toInt().coerceIn(0, BUCKETS - 1)
            val w = saturation * value
            sumR[bucket] += r
            sumG[bucket] += g
            sumB[bucket] += b
            weight[bucket] += w
        }

        val total = weight.sum()
        if (total <= 0f) return null

        val primaryBucket = weight.indices.maxByOrNull { weight[it] } ?: return null
        val primary = vivid(
            average(sumR, sumG, sumB, weight, primaryBucket),
            minSaturation = 0.58f,
            minValue = 0.48f,
            maxValue = 0.95f,
        )

        val secondaryBucket = weight.indices
            .filter { circularDistance(it, primaryBucket) >= MIN_SEPARATION }
            .maxByOrNull { weight[it] }
        val secondary = if (secondaryBucket != null && weight[secondaryBucket] > 0f) {
            vivid(
                average(sumR, sumG, sumB, weight, secondaryBucket),
                minSaturation = 0.55f,
                minValue = 0.40f,
                maxValue = 0.90f,
            )
        } else {
            rotateHue(primary, 40f, minSaturation = 0.5f, value = 0.62f)
        }

        return ArtworkColors(primary, secondary, deep = rotateHue(primary, 0f, 0.55f, 0.30f))
    }

    /**
     * Every show gets a colour even before its poster is decoded, and a poster that fails to load
     * still glows with something of its own instead of the app accent.
     */
    fun fallback(seed: String): ArtworkColors {
        val hue = ((seed.hashCode().toLong() and 0xFFFFFFFFL) % 360L).toFloat()
        val primary = hsvToArgb(hue, 0.62f, 0.78f)
        return ArtworkColors(
            primary = primary,
            secondary = hsvToArgb((hue + 46f) % 360f, 0.58f, 0.66f),
            deep = hsvToArgb(hue, 0.55f, 0.30f),
        )
    }

    private fun average(sumR: IntArray, sumG: IntArray, sumB: IntArray, weight: FloatArray, bucket: Int): Int {
        val count = weight[bucket]
        if (count <= 0f) return 0xFF808080.toInt()
        val r = (sumR[bucket] / count).toInt().coerceIn(0, 255)
        val g = (sumG[bucket] / count).toInt().coerceIn(0, 255)
        val b = (sumB[bucket] / count).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }

    private fun circularDistance(a: Int, b: Int): Int {
        val diff = kotlin.math.abs(a - b)
        return minOf(diff, BUCKETS - diff)
    }

    private fun vivid(argb: Int, minSaturation: Float, minValue: Float, maxValue: Float): Int {
        val (h, s, v) = toHsv(argb)
        return hsvToArgb(h, s.coerceAtLeast(minSaturation), v.coerceIn(minValue, maxValue))
    }

    private fun rotateHue(argb: Int, degrees: Float, minSaturation: Float, value: Float): Int {
        val (h, s, _) = toHsv(argb)
        return hsvToArgb((h + degrees) % 360f, s.coerceAtLeast(minSaturation), value)
    }

    private fun hue(r: Int, g: Int, b: Int, max: Int, min: Int): Float {
        val delta = (max - min).toFloat()
        if (delta == 0f) return 0f
        val raw = when (max) {
            r -> 60f * (((g - b) / delta) % 6f)
            g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        return if (raw < 0f) raw + 360f else raw
    }

    /** Hue in degrees, saturation and value in 0..1. */
    fun toHsv(argb: Int): Triple<Float, Float, Float> {
        val r = ((argb shr 16) and 0xFF) / 255f
        val g = ((argb shr 8) and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val max = maxOf(r, g, b)
        val min = minOf(r, g, b)
        val delta = max - min
        val h = if (delta == 0f) 0f else {
            val raw = when (max) {
                r -> 60f * (((g - b) / delta) % 6f)
                g -> 60f * (((b - r) / delta) + 2f)
                else -> 60f * (((r - g) / delta) + 4f)
            }
            if (raw < 0f) raw + 360f else raw
        }
        val s = if (max == 0f) 0f else delta / max
        return Triple(h, s, max)
    }

    fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val c = v * s
        val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
        val m = v - c
        val (r1, g1, b1) = when {
            h < 60f -> Triple(c, x, 0f)
            h < 120f -> Triple(x, c, 0f)
            h < 180f -> Triple(0f, c, x)
            h < 240f -> Triple(0f, x, c)
            h < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }
        val r = ((r1 + m) * 255f).toInt().coerceIn(0, 255)
        val g = ((g1 + m) * 255f).toInt().coerceIn(0, 255)
        val b = ((b1 + m) * 255f).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
