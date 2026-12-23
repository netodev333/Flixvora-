package com.flixvora.core

import com.flixvora.data.AudioTrackMetadata
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchRelevanceTest {

    private fun title(
        id: String,
        name: String,
        category: MediaCategory = MediaCategory.MOVIE,
        genres: List<String> = emptyList(),
        synopsis: String = "",
        rating: String = "7.0",
        dub: Boolean = false,
    ) = MediaTitle(
        id = id,
        tmdbId = 0,
        title = name,
        editorialTagline = "",
        category = category,
        year = 2024,
        duration = "2h",
        rating = rating,
        ageRating = "U/A 13+",
        quality = "HD",
        genres = genres,
        ottProvider = "MovieBox",
        synopsis = synopsis,
        posterUrl = "",
        backdropUrl = "",
        audioTracks = listOf(
            AudioTrackMetadata(
                id = "${id}_a",
                language = if (dub) "Dub" else "Original",
                code = "EN",
                codec = "AAC",
                channels = "2.0",
                bitrate = "-",
                isDefault = true,
            )
        )
    )

    private val catalogue = listOf(
        title("1", "Naruto", MediaCategory.ANIME, dub = true),
        title("2", "Naruto Shippuden", MediaCategory.ANIME, dub = true),
        title("3", "Transformers", MediaCategory.MOVIE, listOf("Action")),
        title("4", "Cricket World Cup 2024", MediaCategory.SERIES, listOf("Sports")),
        title("5", "The Office", MediaCategory.SERIES, listOf("Comedy")),
        title("6", "Bleach", MediaCategory.ANIME, dub = false),
    )

    @Test
    fun `unrelated titles are dropped`() {
        assertEquals(listOf("1", "2"), SearchRelevance.rank(catalogue, "naruto").map { it.id })
        assertTrue(SearchRelevance.rank(catalogue, "quantum physics lecture").isEmpty())
    }

    @Test
    fun `exact title outranks a longer title`() {
        val ranked = SearchRelevance.rank(catalogue, "naruto")
        assertEquals("1", ranked.first().id)
    }

    @Test
    fun `type facet filters to that category`() {
        assertTrue(SearchRelevance.rank(catalogue, "anime").all { it.category == MediaCategory.ANIME })
        assertTrue(SearchRelevance.rank(catalogue, "movies").all { it.category == MediaCategory.MOVIE })
        assertTrue(SearchRelevance.rank(catalogue, "web series").all { it.category == MediaCategory.SERIES })
    }

    @Test
    fun `dub words keep only titles with a dub track`() {
        assertEquals(listOf("1", "2"), SearchRelevance.rank(catalogue, "hindi dubbed anime").map { it.id })
    }

    @Test
    fun `genre and synopsis matches survive, plain noise does not`() {
        val ranked = SearchRelevance.rank(catalogue, "sports")
        assertEquals(listOf("4"), ranked.map { it.id })
        assertTrue(SearchRelevance.matches(catalogue[3], "cricket"))
        assertFalse(SearchRelevance.matches(catalogue[2], "cricket"))
    }

    @Test
    fun `blank and stop-word queries return nothing`() {
        assertTrue(SearchRelevance.rank(catalogue, "   ").isEmpty())
        assertTrue(SearchRelevance.rank(catalogue, "watch online free").isEmpty())
    }
}
