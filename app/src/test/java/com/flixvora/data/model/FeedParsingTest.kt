package com.flixvora.data.model

import com.squareup.moshi.Moshi
import org.junit.Assert.assertEquals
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
