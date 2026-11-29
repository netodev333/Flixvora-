package com.flixvora.data.model

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The community feed and the message inbox are parsed straight into the models
 * so a key the backend renames shows up here instead of as an empty screen.
 */
class FeedParsingTest {

    private val moshi: Moshi = Moshi.Builder()
        .add(MovieSubjectAdapter())
        .add(CommentItemAdapter())
        .build()

    private fun post(json: String): PostItem =
        moshi.adapter(PostListResponse::class.java).fromJson(json)!!.data!!.items.first()

    @Test
    fun clipUrlIsTakenFromWhicheverMediaKeyTheApiSends() {
        val playUrl = post(
            """{"code":0,"data":{"items":[{"postId":"1","title":"Clip","media":{"mediaType":"video","playUrl":"https://cdn.example.com/a.mp4"}}]}}"""
        )
        assertEquals("https://cdn.example.com/a.mp4", playUrl.streamUrl)
        assertTrue(playUrl.isPlayable())

        val hls = post(
            """{"code":0,"data":{"items":[{"postId":"2","title":"Clip","media":{"hlsUrl":"https://cdn.example.com/a.m3u8?token=1"}}]}}"""
        )
        assertEquals("https://cdn.example.com/a.m3u8?token=1", hls.streamUrl)

        val topLevel = post(
            """{"code":0,"data":{"items":[{"postId":"3","videoUrl":"https://cdn.example.com/b.mp4"}]}}"""
        )
        assertEquals("https://cdn.example.com/b.mp4", topLevel.streamUrl)
    }

    @Test
    fun coverImageIsNeverHandedToThePlayer() {
        val clip = post(
            """{"code":0,"data":{"items":[{"postId":"4","title":"Still","media":{"cover":{"url":"https://img.example.com/still.jpg"}}}]}}"""
        )
        assertEquals("", clip.streamUrl)
        assertFalse(clip.isPlayable())
    }

    @Test
    fun messageInboxReadsItemsAndFallsBackToList() {
        val items = moshi.adapter(MessageListResponse::class.java).fromJson(
            """{"code":0,"data":{"items":[{"id":"m1","title":"New season","content":"Episode 2 is up","isRead":false}]}}"""
        )!!.data!!
        assertEquals(1, items.all.size)
        assertEquals("New season", items.all.first().title)

        val list = moshi.adapter(MessageListResponse::class.java).fromJson(
            """{"code":0,"data":{"list":[{"messageId":"m2","title":"Payment","body":"Done"}]}}"""
        )!!.data!!
        assertEquals(1, list.all.size)
        assertEquals("m2", list.all.first().messageId)
    }
}
