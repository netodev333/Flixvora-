package com.flixvora.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExternalLinkPolicyTest {

    @Test
    fun `only web links are opened`() {
        assertTrue(ExternalLinkPolicy.isSafe("https://github.com/netodev333/Flixvora-/releases"))
        assertTrue(ExternalLinkPolicy.isSafe("http://example.test/page"))
        assertFalse(ExternalLinkPolicy.isSafe("intent://scan/#Intent;scheme=zxing;end"))
        assertFalse(ExternalLinkPolicy.isSafe("market://details?id=x"))
        assertFalse(ExternalLinkPolicy.isSafe("file:///data/local/tmp/x.apk"))
        assertFalse(ExternalLinkPolicy.isSafe("https:///no-host"))
        assertFalse(ExternalLinkPolicy.isSafe(""))
        assertFalse(ExternalLinkPolicy.isSafe(null))
    }
}
