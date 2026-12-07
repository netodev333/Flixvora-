package com.flixvora.core

import com.flixvora.data.ProfileType
import com.flixvora.core.ProfileSwitchPolicy.Next
import org.junit.Assert.assertEquals
import org.junit.Test

class ProfileSwitchPolicyTest {

    @Test
    fun `entering adult mode asks for the pin`() {
        assertEquals(Next.ASK_PIN, ProfileSwitchPolicy.next(ProfileType.SAFE, ProfileType.ADULT, hasPin = true))
    }

    @Test
    fun `entering adult mode without a pin creates one first`() {
        assertEquals(Next.CREATE_PIN, ProfileSwitchPolicy.next(ProfileType.SAFE, ProfileType.ADULT, hasPin = false))
    }

    @Test
    fun `going back to safe mode never asks for a password`() {
        assertEquals(Next.SWITCH, ProfileSwitchPolicy.next(ProfileType.ADULT, ProfileType.SAFE, hasPin = true))
        assertEquals(Next.SWITCH, ProfileSwitchPolicy.next(ProfileType.ADULT, ProfileType.SAFE, hasPin = false))
    }

    @Test
    fun `tapping the profile already active does nothing`() {
        assertEquals(Next.SWITCH, ProfileSwitchPolicy.next(ProfileType.SAFE, ProfileType.SAFE, hasPin = true))
        assertEquals(Next.SWITCH, ProfileSwitchPolicy.next(ProfileType.ADULT, ProfileType.ADULT, hasPin = true))
    }
}
