package com.flixvora.core

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Parental PIN storage.
 *
 * The PIN used to be one unsalted SHA-256 of four digits: the whole keyspace is
 * 10 000 candidates, so a backup or root shell recovered it instantly, and the
 * keypad accepted attempts forever. New hashes are salted PBKDF2 and the
 * keypad is rate limited (see [PinAttemptLimiter]). Legacy hashes still verify
 * once and are upgraded in place.
 */
object PinPolicy {

    private const val SCHEME = "pbkdf2sha1"
    private const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256

    fun newSalt(): String {
        val bytes = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(pin: String, salt: String = newSalt(), iterations: Int = ITERATIONS): String {
        val spec = PBEKeySpec(pin.toCharArray(), salt.toByteArray(Charsets.UTF_8), iterations, KEY_BITS)
        val derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded
        return "$SCHEME\$$iterations\$$salt\$${derived.toHex()}"
    }

    fun verify(pin: String, stored: String?): Boolean {
        if (stored.isNullOrBlank()) return false
        val parts = stored.split('$')
        if (parts.size == 4 && parts[0] == SCHEME) {
            val iterations = parts[1].toIntOrNull() ?: return false
            val expected = hash(pin, parts[2], iterations)
            return constantTimeEquals(expected, stored)
        }
        return constantTimeEquals(legacySha256(pin), stored)
    }

    /** True when [stored] predates salting and should be rewritten after a successful verify. */
    fun needsUpgrade(stored: String?): Boolean = stored != null && !stored.startsWith("$SCHEME$")

    private fun legacySha256(pin: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest("flixvora::$pin".toByteArray(Charsets.UTF_8))
            .toHex()

    private fun constantTimeEquals(a: String, b: String): Boolean {
        val left = a.toByteArray(Charsets.UTF_8)
        val right = b.toByteArray(Charsets.UTF_8)
        if (left.size != right.size) return false
        var diff = 0
        for (i in left.indices) diff = diff or (left[i].toInt() xor right[i].toInt())
        return diff == 0
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

/**
 * Backoff for wrong PINs: five wrong taps cost 30 s, ten cost five minutes.
 * A child cannot tap through the keypad any more, and the counter resets after
 * a correct PIN or a successful unlock.
 */
class PinAttemptLimiter(
    private val maxAttempts: Int = 10,
    private val firstLockMs: Long = 30_000L,
    private val secondLockMs: Long = 300_000L,
    private val clock: () -> Long = { System.currentTimeMillis() },
    initialFailures: Int = 0,
    initialLockedUntil: Long = 0L,
) {

    private var failures = initialFailures.coerceAtLeast(0)
    private var lockedUntil = initialLockedUntil.coerceAtLeast(0L)

    fun lockedForMs(): Long = (lockedUntil - clock()).coerceAtLeast(0L)

    fun isLocked(): Boolean = lockedForMs() > 0L

    /** Records a wrong PIN and returns how long the keypad stays locked. */
    fun registerFailure(): Long {
        failures++
        val lock = when {
            failures >= maxAttempts -> secondLockMs
            failures >= maxAttempts / 2 -> firstLockMs
            else -> 0L
        }
        if (lock > 0L) lockedUntil = clock() + lock
        return lockedForMs()
    }

    fun reset() {
        failures = 0
        lockedUntil = 0L
    }

    fun failureCount(): Int = failures

    fun lockedUntilMs(): Long = lockedUntil
}
