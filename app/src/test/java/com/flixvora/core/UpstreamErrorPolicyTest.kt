package com.flixvora.core

import java.io.IOException
import java.net.SocketTimeoutException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class UpstreamErrorPolicyTest {

    private fun httpError(code: Int, body: String = "{}"): HttpException =
        HttpException(Response.error<Any>(code, body.toResponseBody("application/json".toMediaType())))

    @Test
    fun `403 is reported as a region block, not a connection problem`() {
        val verdict = UpstreamErrorPolicy.classify(listOf(httpError(403)))
        assertEquals(UpstreamErrorPolicy.Kind.REGION_BLOCKED, verdict.kind)
        assertTrue(verdict.message.contains("region"))
        assertFalse("a region block must not invite a pointless retry", verdict.retryUseful)
    }

    @Test
    fun `403 wrapped in another exception is still a region block`() {
        val wrapped = IllegalStateException("load failed", httpError(403))
        assertEquals(403, UpstreamErrorPolicy.statusCode(wrapped))
        assertEquals(UpstreamErrorPolicy.Kind.REGION_BLOCKED, UpstreamErrorPolicy.classify(listOf(wrapped)).kind)
    }

    @Test
    fun `region wording without a status code is also recognised`() {
        val verdict = UpstreamErrorPolicy.classify(
            listOf(IOException("Service not available in current region"))
        )
        assertEquals(UpstreamErrorPolicy.Kind.REGION_BLOCKED, verdict.kind)
    }

    @Test
    fun `server errors stay retryable`() {
        val verdict = UpstreamErrorPolicy.classify(listOf(httpError(503)))
        assertEquals(UpstreamErrorPolicy.Kind.SERVER, verdict.kind)
        assertTrue(verdict.retryUseful)
        assertTrue(verdict.message.contains("503"))
    }

    @Test
    fun `io failures read as a network problem`() {
        val verdict = UpstreamErrorPolicy.classify(listOf(SocketTimeoutException("timeout")))
        assertEquals(UpstreamErrorPolicy.Kind.NETWORK, verdict.kind)
        assertTrue(verdict.retryUseful)
    }

    @Test
    fun `no failures and no titles means the catalogue is empty`() {
        val verdict = UpstreamErrorPolicy.classify(emptyList())
        assertEquals(UpstreamErrorPolicy.Kind.EMPTY, verdict.kind)
    }

    @Test
    fun `everything filtered out is its own message`() {
        val verdict = UpstreamErrorPolicy.classify(emptyList(), filteredEverythingOut = true)
        assertEquals(UpstreamErrorPolicy.Kind.FILTERED, verdict.kind)
        assertFalse(verdict.retryUseful)
    }

    @Test
    fun `unknown exceptions keep their message`() {
        val verdict = UpstreamErrorPolicy.classify(listOf(IllegalArgumentException("bad payload")))
        assertEquals(UpstreamErrorPolicy.Kind.UNKNOWN, verdict.kind)
        assertTrue(verdict.message.contains("bad payload"))
    }
}
