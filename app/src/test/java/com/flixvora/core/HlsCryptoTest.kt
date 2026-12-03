package com.flixvora.core

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class HlsCryptoTest {

    private val key = ByteArray(16) { it.toByte() }

    /** Pads with PKCS#7 and encrypts exactly like a packager does. */
    private fun encryptPadded(plain: ByteArray, iv: ByteArray): ByteArray {
        val pad = 16 - (plain.size % 16)
        val padded = plain + ByteArray(pad) { pad.toByte() }
        val cipher = Cipher.getInstance("AES/CBC/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
        return cipher.doFinal(padded)
    }

    @Test
    fun `padded segment decrypts back to the exact payload`() {
        val iv = HlsCrypto.ivFor(null, 7)
        val plain = ByteArray(188 * 3) { (it % 251).toByte() }
        val encrypted = encryptPadded(plain, iv)

        val decrypted = HlsCrypto.decrypt(encrypted, key, iv)
        assertArrayEquals(plain, decrypted)
    }

    @Test
    fun `explicit IV from the playlist wins over the sequence number`() {
        val playlistKey = HlsKey(method = "AES-128", uri = "key.bin", ivHex = "0x0102030405060708090A0B0C0D0E0F10")
        val iv = HlsCrypto.ivFor(playlistKey, sequence = 3)
        assertArrayEquals(ByteArray(16) { (it + 1).toByte() }, iv)
    }

    @Test
    fun `default IV is the media sequence number`() {
        val iv = HlsCrypto.ivFor(null, sequence = 258)
        assertEquals(0x01.toByte(), iv[14])
        assertEquals(0x02.toByte(), iv[15])
        assertEquals(0, iv[0].toInt())
    }

    @Test
    fun `valid padding tail is stripped exactly`() {
        val payload = ByteArray(176) { 1 } + ByteArray(16) { 16 }
        val trimmed = HlsCrypto.trimPadding(payload)
        assertEquals(payload.size - 16, trimmed.size)
    }

    @Test
    fun `TS payload that only looks like padding is kept`() {
        val payload = ByteArray(360) { 0x47 } + ByteArray(16) { 16 }
        // 376 is two whole 188-byte packets; stripping 16 bytes would break that alignment, so
        // the guard keeps the payload intact.
        assertEquals(payload.size, HlsCrypto.trimPadding(payload).size)
    }
}
