package com.flixvora.core

import java.io.File
import java.io.RandomAccessFile

/** Container the bytes on disk actually are, read from the bytes instead of the URL. */
enum class MediaFormat(val extension: String) {
    MP4("mp4"),
    MPEG_TS("ts"),
    MATROSKA("mkv"),
    WEBM("webm"),
    UNKNOWN("");

    companion object {
        /** Maps a file suffix onto a format; used only when the bytes are inconclusive. */
        fun ofExtension(extension: String?): MediaFormat = when (extension?.lowercase()) {
            "mp4", "m4v", "mov" -> MP4
            "ts", "m2ts" -> MPEG_TS
            "mkv" -> MATROSKA
            "webm" -> WEBM
            else -> MP4
        }
    }
}

/**
 * Identifies a downloaded file by its leading bytes.
 *
 * HLS playlists lie about the container: signed CDN URLs often hide the real suffix behind a
 * query string, some hosts serve fMP4 under `.ts` names, and `EXT-X-MAP` initialisation
 * segments decide the format of the whole file. Guessing from the URL made finished downloads
 * fail their own sanity check, which threw away every byte the user had already paid for.
 */
object MediaSignature {

    private const val TS_PACKET = 188
    private const val PROBE_BYTES = 1024

    private val MP4_BOXES = setOf(
        "ftyp", "styp", "moov", "moof", "mdat", "free", "skip", "sidx", "emsg", "prft", "uuid",
    )

    /** True for an ISO-BMFF box header (`ftyp`, `moof`, …), i.e. the fMP4/MP4 family. */
    fun looksLikeIsoBmff(head: ByteArray): Boolean {
        if (head.size < 8) return false
        val type = String(head, 4, 4, Charsets.ISO_8859_1)
        return type in MP4_BOXES
    }

    /** True when MPEG-TS sync bytes land on every 188-byte boundary we can see. */
    fun looksLikeMpegTs(head: ByteArray): Boolean {
        if (head.isEmpty() || head[0] != 0x47.toByte()) return false
        var checked = 0
        var offset = TS_PACKET
        while (offset < head.size) {
            if (head[offset] != 0x47.toByte()) return false
            checked++
            offset += TS_PACKET
        }
        // A single short read is still convincing: the first packet header already matched.
        return checked > 0 || head.size < TS_PACKET
    }

    fun looksLikeMatroska(head: ByteArray): Boolean {
        if (head.size < 4) return false
        return head[0] == 0x1A.toByte() && head[1] == 0x45.toByte() &&
            head[2] == 0xDF.toByte() && head[3] == 0xA3.toByte()
    }

    /** A web page, JSON error body or XML document served with a 200 status. */
    fun looksLikeText(head: ByteArray): Boolean {
        val text = String(head, Charsets.ISO_8859_1).trimStart('\uFEFF', ' ', '\r', '\n', '\t')
        if (text.startsWith("<") || text.startsWith("{") || text.startsWith("[")) return true
        if (text.isEmpty()) return true
        val printable = head.count { it in 0x20..0x7E || it == 0x0A.toByte() || it == 0x0D.toByte() || it == 0x09.toByte() }
        return printable == head.size
    }

    fun of(head: ByteArray): MediaFormat = when {
        looksLikeIsoBmff(head) -> MediaFormat.MP4
        looksLikeMpegTs(head) -> MediaFormat.MPEG_TS
        looksLikeMatroska(head) -> {
            val probe = String(head, Charsets.ISO_8859_1)
            if (probe.contains("webm", ignoreCase = true)) MediaFormat.WEBM else MediaFormat.MATROSKA
        }
        else -> MediaFormat.UNKNOWN
    }

    fun of(file: File): MediaFormat {
        val head = headOf(file) ?: return MediaFormat.UNKNOWN
        return of(head)
    }

    fun head(file: File): ByteArray? {
        if (!file.exists() || file.length() < 8) return null
        return try {
            RandomAccessFile(file, "r").use { raf ->
                val size = minOf(PROBE_BYTES.toLong(), raf.length()).toInt()
                val buffer = ByteArray(size)
                raf.readFully(buffer)
                buffer
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun headOf(file: File): ByteArray? = head(file)
}
