package com.flixvora.core

import com.flixvora.data.ProfileType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfileVisibilityTest {

    @Test
    fun `safe mode hides every restricted title whatever the rating says`() {
        assertFalse(ProfileVisibility.isVisible(ProfileType.SAFE, isRestricted = true, ageRating = "U/A 13+"))
        assertFalse(ProfileVisibility.isVisible(ProfileType.SAFE, isRestricted = false, ageRating = "TV-MA"))
        assertFalse(ProfileVisibility.isVisible(ProfileType.SAFE, isRestricted = false, ageRating = "18+"))
        assertFalse(ProfileVisibility.isVisible(ProfileType.SAFE, isRestricted = false, ageRating = "R"))
        assertTrue(ProfileVisibility.isVisible(ProfileType.SAFE, isRestricted = false, ageRating = "U/A 13+"))
    }

    @Test
    fun `adult profile always sees everything`() {
        assertTrue(ProfileVisibility.isVisible(ProfileType.ADULT, isRestricted = true, ageRating = "18+"))
        assertTrue(ProfileVisibility.isVisible(ProfileType.ADULT, isRestricted = false, ageRating = "U/A 13+"))
    }

    @Test
    fun `id based filter blocks restricted ids in safe mode only`() {
        val restricted = setOf("adult-1", "adult-2")
        assertFalse(ProfileVisibility.isVisibleById("adult-1", restricted, ProfileType.SAFE))
        assertTrue(ProfileVisibility.isVisibleById("adult-1", restricted, ProfileType.ADULT))
        assertTrue(ProfileVisibility.isVisibleById("kids-1", restricted, ProfileType.SAFE))
    }

    @Test
    fun `row rule treats a remembered id as restricted even when the feed stopped flagging it`() {
        val remembered = setOf("adult-9")
        assertFalse(
            ProfileVisibility.isVisible(
                profile = ProfileType.SAFE,
                rowId = "adult-9",
                rowRestricted = false,
                rowAgeRating = "U/A 13+",
                restrictedIds = remembered
            )
        )
        assertTrue(
            ProfileVisibility.isVisible(
                profile = ProfileType.ADULT,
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
            profile = ProfileType.SAFE,
            restrictedIds = emptySet(),
            idOf = { it.first },
            restrictedOf = { it.second },
            ageRatingOf = { "U/A 13+" }
        )
        assertEquals(listOf("kids-1", "kids-2"), visible.map { it.first })
    }

    @Test
    fun `unknown ids stay visible so history of removed titles does not vanish`() {
        assertTrue(ProfileVisibility.isVisibleById("not-in-catalogue", emptySet(), ProfileType.SAFE))
    }

    @Test
    fun `legacy profile ids both mean safe mode`() {
        assertEquals(ProfileType.SAFE, ProfileType.fromId("main"))
        assertEquals(ProfileType.SAFE, ProfileType.fromId("kids"))
        assertEquals(ProfileType.SAFE, ProfileType.fromId(null))
        assertEquals(ProfileType.ADULT, ProfileType.fromId("adult"))
    }

    @Test
    fun `there are exactly two profiles`() {
        assertEquals(listOf(ProfileType.SAFE, ProfileType.ADULT), ProfileType.entries.toList())
    }
}
