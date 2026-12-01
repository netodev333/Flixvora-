package com.flixvora.core

import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * AES-128 segment decryption for HLS.
 *
 * `EXT-X-KEY:METHOD=AES-128` segments are AES-CBC encrypted. Every segment but the last is
 * padded to a 16-byte boundary without a PKCS#7 tail, so the padding can only be stripped when
 * it actually validates; stripping unconditionally would corrupt all but the final segment.
 */
object HlsCrypto {

    fun ivFor(key: HlsKey?, sequence: Int): ByteArray {
        val hex = key?.ivHex?.trim()?.removePrefix("0x")?.removePrefix("0X")
        if (!hex.isNullOrEmpty() && hex.length >= 32) {
            val normalized = hex.takeLast(32)
            return ByteArray(16) { i -> normalized.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        }
        // Spec default: the media sequence number as a 128-bit big-endian integer.
        val iv = ByteArray(16)
        var value = sequence.toLong()
        for (i in 15 downTo 8) {
            iv[i] = (value and 0xFF).toByte()
            value = value shr 8
        }
        return iv
    }

    fun decrypt(data: ByteArray, key: ByteArray, iv: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/CBC/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return trimPadding(cipher.doFinal(data))
    }

    internal fun trimPadding(data: ByteArray): ByteArray {
        if (data.isEmpty()) return data
        val pad = data.last().toInt() and 0xFF
        if (pad !in 1..16 || pad > data.size) return data
        if (!data.takeLast(pad).all { (it.toInt() and 0xFF) == pad }) return data
        val trimmed = data.size - pad
        // A padded MPEG-TS segment stays a whole number of 188-byte packets. Losing that
        // alignment means the last bytes were real payload that happened to look like padding.
        if (data.size % TS_PACKET_SIZE == 0 && trimmed % TS_PACKET_SIZE != 0) return data
        return data.copyOf(trimmed)
    }

    private const val TS_PACKET_SIZE = 188
}
