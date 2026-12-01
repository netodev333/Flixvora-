package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ByteSizeTest {

    @Test
    fun `below a gigabyte stays in megabytes`() {
        assertEquals("0 MB", ByteSize.fromMb(0))
        assertEquals("512 MB", ByteSize.fromMb(512))
        assertEquals("1023 MB", ByteSize.fromMb(1023))
    }

    @Test
    fun `a whole gigabyte drops the decimal`() {
        assertEquals("1 GB", ByteSize.fromMb(1024))
        assertEquals("4 GB", ByteSize.fromMb(4096))
        assertEquals("20 GB", ByteSize.fromMb(20480))
    }

    @Test
    fun `a partial gigabyte keeps one decimal`() {
        assertEquals("1.5 GB", ByteSize.fromMb(1536))
        assertEquals("1.4 GB", ByteSize.fromMb(1434))
    }

    @Test
    fun `an unknown size has no text`() {
        assertNull(ByteSize.fromMbOrNull(0))
        assertNull(ByteSize.fromMbOrNull(-1))
        assertEquals("24 MB", ByteSize.fromMbOrNull(24))
        assertEquals("1 GB", ByteSize.fromMbOrNull(1024))
    }

    @Test
    fun `bytes convert through megabytes`() {
        assertEquals("1 GB", ByteSize.fromBytes(1024L * 1024L * 1024L))
        assertEquals("0 MB", ByteSize.fromBytes(1024L))
    }
}
