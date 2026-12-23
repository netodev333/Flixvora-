package com.flixvora.core

import android.util.Base64
import com.flixvora.BuildConfig

/**
 * The MovieBox request-signing key, supplied at build time.
 *
 * The key used to live in the source and therefore in every APK. It now comes from
 * `-PmovieBoxSigningKey=...` (or `movieBoxSigningKey` in local.properties / CI secrets).
 * A build without it still runs; upstream requests are simply unsigned and fail closed.
 */
object SigningKey {
    fun bytes(): ByteArray? {
        val raw = BuildConfig.MOVIEBOX_SIGNING_KEY.trim()
        if (raw.isEmpty()) return null
        return runCatching { Base64.decode(raw, Base64.NO_WRAP) }
            .getOrElse { raw.toByteArray(Charsets.UTF_8) }
    }
}
