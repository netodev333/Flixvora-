package com.flixvora.data.model

import com.squareup.moshi.Moshi
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CommentSpoilerTest {

    private val adapter = Moshi.Builder().add(CommentItemAdapter()).build()
        .adapter(CommentItem::class.java)

    @Test
    fun `explicit spoiler flag is parsed`() {
        val item = adapter.fromJson("""{"commentId":"1","content":"twist","isSpoiler":true}""")!!
        assertTrue(item.hasSpoiler)
    }

    @Test
    fun `spoiler markers are recognised`() {
        assertTrue(adapter.fromJson("""{"commentId":"1","content":"[spoiler]he dies[/spoiler]"}""")!!.hasSpoiler)
        assertTrue(adapter.fromJson("""{"commentId":"1","content":"Spoiler: he dies"}""")!!.hasSpoiler)
        assertFalse(adapter.fromJson("""{"commentId":"1","content":"great film"}""")!!.hasSpoiler)
    }
}
