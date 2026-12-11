package com.flixvora.core

import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryErrorCopyTest {

    @Test
    fun `an empty answer is not blamed on the network`() {
        val message = CategoryErrorCopy.message("Movies", null)
        assertTrue(message.contains("No Movies titles are available right now"))
        assertFalse(message.contains("connection", ignoreCase = true))
    }

    @Test
    fun `a failed request tells the user to check the connection`() {
        val message = CategoryErrorCopy.message("Anime", IOException("timeout"))
        assertTrue(message.contains("Could not load Anime"))
        assertTrue(message.contains("Check your connection"))
    }

    @Test
    fun `network failures are recognised through the cause chain`() {
        assertEquals(
            CategoryErrorCopy.Reason.NETWORK,
            CategoryErrorCopy.classify(RuntimeException(SocketTimeoutException("read timed out"))),
        )
        assertEquals(
            CategoryErrorCopy.Reason.NETWORK,
            CategoryErrorCopy.classify(UnknownHostException("api.inmoviebox.com")),
        )
    }

    @Test
    fun `a parsing failure is not reported as a network problem`() {
        assertEquals(
            CategoryErrorCopy.Reason.EMPTY,
            CategoryErrorCopy.classify(IllegalStateException("unexpected json")),
        )
        assertEquals(CategoryErrorCopy.Reason.EMPTY, CategoryErrorCopy.classify(null))
    }
}
