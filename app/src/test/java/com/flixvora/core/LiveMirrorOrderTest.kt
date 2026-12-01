package com.flixvora.core

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveMirrorOrderTest {

    @Test
    fun `cached mirror plays first and resolved mirrors stay behind it`() {
        val ordered = LiveMirrorOrder.playFirst(
            "https://cdn/a.m3u8",
            listOf("https://cdn/b.m3u8", "https://cdn/a.m3u8")
        )
        assertEquals(listOf("https://cdn/a.m3u8", "https://cdn/b.m3u8"), ordered)
    }

    @Test
    fun `dead cache still leaves the resolved mirrors as fallbacks`() {
        val ordered = LiveMirrorOrder.playFirst("https://dead/x.m3u8", listOf("https://cdn/live.m3u8"))
        assertEquals(listOf("https://dead/x.m3u8", "https://cdn/live.m3u8"), ordered)
    }

    @Test
    fun `blank or missing cache keeps the catalogue order`() {
        assertEquals(
            listOf("https://cdn/1.m3u8", "https://cdn/2.m3u8"),
            LiveMirrorOrder.playFirst(null, listOf("https://cdn/1.m3u8", "https://cdn/2.m3u8"))
        )
        assertEquals(listOf("https://cdn/1.m3u8"), LiveMirrorOrder.playFirst("  ", listOf("https://cdn/1.m3u8")))
    }

    @Test
    fun `no sources at all yields an empty list`() {
        assertEquals(emptyList<String>(), LiveMirrorOrder.playFirst(null, emptyList()))
    }
}
