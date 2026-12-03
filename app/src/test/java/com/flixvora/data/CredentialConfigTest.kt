package com.flixvora.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Credentials must come from the build machine, never from the repository.
 *
 * The three API keys used to be literal fallbacks in `app/build.gradle.kts`,
 * which put them in BuildConfig (trivially readable from any APK) and in the
 * public git history. This test fails if a literal is put back, and it also
 * pins the degradation path: a build with no keys must still be configurable
 * and the helper must refuse to call an API it has no key for.
 */
class CredentialConfigTest {

    private fun repoFile(path: String): File {
        // Unit tests run with app/ as the working directory in AGP's default layout.
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, path)
            if (candidate.exists()) return candidate
            dir = dir.parentFile
        }
        error("could not locate $path from ${File("").absolutePath}")
    }

    private fun buildScript(): String = repoFile("app/build.gradle.kts").readText()

    @Test
    fun `tmdb and opensubtitles keys are not hardcoded`() {
        val script = buildScript()
        // A 32-char hex literal would be a TMDB v3 key; the OpenSubtitles key is 32 chars too.
        val hex32 = Regex("""["'][0-9a-fA-F]{32}["']""")
        assertTrue(
            "build.gradle.kts must not embed a 32-char hex API key",
            hex32.find(script) == null
        )
        // No credential-shaped assignment may appear either: `X = "<32 chars>"`
        // is exactly the shape the removed fallbacks had. (The old values are not
        // repeated here on purpose — a test is not a safe place for a secret.)
        val assignment = Regex("=\\s*\"[A-Za-z0-9]{32}\"")
        assertTrue(
            "build.gradle.kts must not assign a 32-char credential literal",
            assignment.find(script) == null
        )
    }

    @Test
    fun `keys are read from project properties and default to empty`() {
        val script = buildScript()
        assertTrue(
            "keys must be read via findProperty (never as literals)",
            script.contains("project.findProperty(name)") ||
                script.contains("project.findProperty(\"tmdbApiKey1\")")
        )
        // Empty (not a literal) is the fallback, so CI without -P flags still builds.
        assertTrue(
            "missing key must fall back to empty",
            script.contains("?.trim().orEmpty()")
        )
    }

    @Test
    fun `subtitle helper refuses to call the api without a key`() {
        val helper = repoFile("app/src/main/java/com/flixvora/util/OpenSubtitlesHelper.kt").readText()
        assertTrue(
            "OpenSubtitlesHelper must short-circuit on a blank key",
            helper.contains("if (API_KEY.isBlank()) return null")
        )
    }

    @Test
    fun `tmdb service short-circuits when no key is configured`() {
        val service = repoFile("app/src/main/java/com/flixvora/data/network/TmdbOttService.kt").readText()
        assertTrue(
            "TmdbOttService must not request with an empty api_key",
            service.contains("if (API_KEY_1.isBlank() && API_KEY_2.isBlank()) return emptyList()")
        )
    }

    @Test
    fun `no bearer token literal is special-cased in the proxy`() {
        val server = repoFile("app/src/main/java/com/flixvora/data/network/LocalMovieBoxServer.kt").readText()
        val jwt = Regex("""eyJhbGciOi[A-Za-z0-9._-]{20,}""")
        assertTrue(
            "LocalMovieBoxServer must not embed a JWT literal",
            jwt.find(server) == null
        )
    }

    @Test
    fun `build scripts do not hardcode a workspace path`() {
        listOf(
            "build_drive_apk.sh",
            "tools/build_source_archive.sh",
            "build_release.sh",
            "publish_update.sh"
        ).forEach { name ->
            // Ignore comment lines: the regression this guards is an *executable*
            // path, and the scripts legitimately explain the old hardcoding.
            val offenders = repoFile(name).readLines()
                .withIndex()
                .filter { (_, line) ->
                    // Two-char strings, not char literals: '//' does not compile in Kotlin.
                    val code = line.substringBefore('#').substringBefore("//")
                    code.contains("/workspace/")
                }
                .map { (i, line) -> "${i + 1}: ${line.trim()}" }
            assertTrue(
                "$name still runs against /workspace: $offenders",
                offenders.isEmpty()
            )
        }
    }
}
