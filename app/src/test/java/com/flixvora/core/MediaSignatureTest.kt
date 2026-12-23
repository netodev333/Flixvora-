package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class MediaSignatureTest {

    private fun fileWith(vararg parts: ByteArray): File {
        val file = Files.createTempFile("sig", ".bin").toFile()
        file.outputStream().use { out -> parts.forEach { out.write(it) } }
        return file
    }

    private fun tsPacket(): ByteArray = ByteArray(188).also { it[0] = 0x47 }

    private fun ftypHeader(): ByteArray =
        byteArrayOf(0, 0, 0, 0x20) + "ftypisom".toByteArray(Charsets.ISO_8859_1)

    @Test
    fun detectsMpegTsAcrossPacketBoundaries() {
        val file = fileWith(tsPacket(), tsPacket(), tsPacket())
        assertEquals(MediaFormat.MPEG_TS, MediaSignature.of(file))
    }

    @Test
    fun rejectsMpegTsWhoseSyncBytesDoNotLandOn188() {
        val broken = ByteArray(400).also { it[0] = 0x47 }
        assertFalse(MediaSignature.looksLikeMpegTs(broken))
    }

    @Test
    fun detectsFragmentedMp4() {
        val file = fileWith(ftypHeader(), ByteArray(200))
        assertEquals(MediaFormat.MP4, MediaSignature.of(file))
    }

    @Test
    fun fmp4ContentWinsOverTsNamedFile() {
        val file = fileWith(ftypHeader().copyOf(12) + ByteArray(300))
        assertEquals(MediaFormat.MP4, MediaSignature.of(file))
    }

    @Test
    fun detectsMatroskaAndWebm() {
        val ebml = byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte())
        assertEquals(MediaFormat.MATROSKA, MediaSignature.of(fileWith(ebml, ByteArray(64))))
        val webm = ebml + "webm".toByteArray(Charsets.ISO_8859_1) + ByteArray(64)
        assertEquals(MediaFormat.WEBM, MediaSignature.of(fileWith(webm)))
    }

    @Test
    fun recognisesErrorPagesAsText() {
        assertTrue(MediaSignature.looksLikeText("<!DOCTYPE html><html>403</html>".toByteArray()))
        assertTrue(MediaSignature.looksLikeText("{\"error\":\"expired\"}".toByteArray()))
        assertFalse(MediaSignature.looksLikeText(ftypHeader() + ByteArray(64)))
        assertFalse(MediaSignature.looksLikeText(ByteArray(200).also { it[0] = 0x47 }))
    }

    @Test
    fun unknownBytesAreNotGuessedFromTheUrl() {
        assertEquals(MediaFormat.UNKNOWN, MediaSignature.of(fileWith(ByteArray(400) { 0x13 })))
    }

    @Test
    fun extensionFallbackOnlyWhenBytesAreInconclusive() {
        assertEquals(MediaFormat.MP4, MediaFormat.ofExtension("mp4"))
        assertEquals(MediaFormat.MPEG_TS, MediaFormat.ofExtension("ts"))
        assertEquals(MediaFormat.MATROSKA, MediaFormat.ofExtension("mkv"))
        assertEquals(MediaFormat.MP4, MediaFormat.ofExtension(null))
    }

    @Test
    fun tinyFileHasNoHead() {
        val file = fileWith(byteArrayOf(0x47, 0x40))
        assertEquals(null, MediaSignature.head(file))
        assertEquals(MediaFormat.UNKNOWN, MediaSignature.of(file))
    }
}
