package com.flixvora.core

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Every string the app asks for has to exist in every locale it ships.
 *
 * The language picker used to offer locales with no translations, and a missing key silently
 * fell back to English, so switching to Hindi left most of the UI unchanged. This test fails as
 * soon as the two files drift apart again.
 */
class StringResourceParityTest {

    /** Values that are the same in every language: a brand, a sign, a version prefix. */
    private val languageNeutral = setOf(
        "app_name",
        "lbl_10",
        "lbl_10_2",
        "lbl_15s",
        "lbl_15s_2",
        "lbl_250ms",
        "lbl_250ms_2",
        "settings_version",
    )

    private fun resourceFile(path: String): File {
        val candidates = listOf(File(path), File("app/$path"))
        return candidates.firstOrNull { it.exists() }
            ?: error("could not find $path from ${File(".").absolutePath}")
    }

    private fun names(file: File): List<String> =
        Regex("<string name=\"([^\"]+)\"").findAll(file.readText()).map { it.groupValues[1] }.toList()

    private fun values(file: File): Map<String, String> =
        Regex("<string name=\"([^\"]+)\"[^>]*>(.*?)</string>", RegexOption.DOT_MATCHES_ALL)
            .findAll(file.readText())
            .associate { it.groupValues[1] to it.groupValues[2] }

    @Test
    fun every_english_string_has_a_hindi_translation() {
        val english = names(resourceFile("src/main/res/values/strings.xml"))
        val hindi = names(resourceFile("src/main/res/values-hi/strings.xml"))
        assertEquals(emptySet<String>(), english.toSet() - hindi.toSet())
        assertEquals(emptySet<String>(), hindi.toSet() - english.toSet())
    }

    @Test
    fun no_hindi_string_is_left_in_english() {
        val english = values(resourceFile("src/main/res/values/strings.xml"))
        val hindi = values(resourceFile("src/main/res/values-hi/strings.xml"))
        val untranslated = hindi.filter { (name, text) ->
            name !in languageNeutral && text == english[name]
        }.keys
        assertEquals(emptySet<String>(), untranslated)
    }

    @Test
    fun the_hindi_file_keeps_every_format_argument() {
        val english = values(resourceFile("src/main/res/values/strings.xml"))
        val hindi = values(resourceFile("src/main/res/values-hi/strings.xml"))
        val argument = Regex("%\\d+\\\$[sd]")
        english.forEach { (name, text) ->
            val expected = argument.findAll(text).map { it.value }.toList()
            val actual = argument.findAll(hindi[name].orEmpty()).map { it.value }.toList()
            assertEquals("format arguments of $name", expected, actual)
        }
    }

    @Test
    fun the_hindi_file_is_not_empty() {
        assertTrue(names(resourceFile("src/main/res/values-hi/strings.xml")).size > 200)
    }
}
