package com.flixvora.core

import com.flixvora.data.ProfileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileVisibilityTest {

    @Test
    fun `kids profile hides restricted and mature titles`() {
        assertFalse(ProfileVisibility.isVisible(ProfileType.KIDS, false, true, "U/A 13+"))
        assertFalse(ProfileVisibility.isVisible(ProfileType.KIDS, true, false, "TV-MA"))
        assertFalse(ProfileVisibility.isVisible(ProfileType.KIDS, true, false, "18+"))
        assertTrue(ProfileVisibility.isVisible(ProfileType.KIDS, false, false, "U/A 13+"))
    }

    @Test
    fun `main profile sees adult titles only after unlock`() {
        assertFalse(ProfileVisibility.isVisible(ProfileType.MAIN, false, true, "18+"))
        assertTrue(ProfileVisibility.isVisible(ProfileType.MAIN, true, true, "18+"))
        assertTrue(ProfileVisibility.isVisible(ProfileType.MAIN, false, false, "U/A 16+"))
    }

    @Test
    fun `adult profile always sees everything`() {
        assertTrue(ProfileVisibility.isVisible(ProfileType.ADULT, false, true, "18+"))
    }

    @Test
    fun `id based filter blocks restricted ids for kids and locked main`() {
        val restricted = setOf("adult-1", "adult-2")
        assertFalse(ProfileVisibility.isVisibleById("adult-1", restricted, ProfileType.KIDS, false))
        assertFalse(ProfileVisibility.isVisibleById("adult-1", restricted, ProfileType.MAIN, false))
        assertTrue(ProfileVisibility.isVisibleById("adult-1", restricted, ProfileType.MAIN, true))
        assertTrue(ProfileVisibility.isVisibleById("adult-1", restricted, ProfileType.ADULT, false))
        assertTrue(ProfileVisibility.isVisibleById("kids-1", restricted, ProfileType.KIDS, false))
    }

    @Test
    fun `row rule treats a remembered id as restricted even when the feed stopped flagging it`() {
        val remembered = setOf("adult-9")
        assertFalse(
            ProfileVisibility.isVisible(
                profile = ProfileType.KIDS,
                adultUnlocked = false,
                rowId = "adult-9",
                rowRestricted = false,
                rowAgeRating = "U/A 13+",
                restrictedIds = remembered
            )
        )
        assertTrue(
            ProfileVisibility.isVisible(
                profile = ProfileType.ADULT,
                adultUnlocked = false,
                rowId = "adult-9",
                rowRestricted = false,
                rowAgeRating = "18+",
                restrictedIds = remembered
            )
        )
    }

    @Test
    fun `list filter keeps order and drops only hidden rows`() {
        val rows = listOf("kids-1" to false, "adult-1" to true, "kids-2" to false)
        val visible = ProfileVisibility.visible(
            rows = rows,
            profile = ProfileType.KIDS,
            adultUnlocked = false,
            restrictedIds = emptySet(),
            idOf = { it.first },
            restrictedOf = { it.second },
            ageRatingOf = { "U/A 13+" }
        )
        assertEquals(listOf("kids-1", "kids-2"), visible.map { it.first })
    }

    @Test
    fun `unknown ids stay visible so history of removed titles does not vanish`() {
        assertTrue(ProfileVisibility.isVisibleById("not-in-catalogue", emptySet(), ProfileType.KIDS, false))
    }
}
