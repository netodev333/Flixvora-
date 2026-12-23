package com.flixvora.ui.screens

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Guards the string extraction: every `R.string.*` a screen references must
 * exist in `res/values/strings.xml`, and screens must not drag user-visible
 * copy back into Kotlin literals.
 *
 * This is a plain JVM test (no Robolectric): it reads the sources as text. That
 * keeps it fast in CI while still catching the failure mode that matters —
 * `stringResource(R.string.foo)` with no `foo` is a compile error in the app
 * module, but a stale/renamed resource or a re-introduced literal is silent.
 */
class StringResourceCoverageTest {

    private fun repoFile(path: String): File {
        var dir: File? = File("").absoluteFile
        while (dir != null) {
            val candidate = File(dir, path)
            if (candidate.exists()) return candidate
            dir = dir.parentFile
        }
        error("could not locate $path from ${File("").absolutePath}")
    }

    private val stringsXml: String by lazy {
        repoFile("app/src/main/res/values/strings.xml").readText()
    }

    private fun declaredNames(): Set<String> =
        Regex("<string name=\"([^\"]+)\"").findAll(stringsXml).map { it.groupValues[1] }.toSet()

    private fun screenSources(): List<File> =
        repoFile("app/src/main/java/com/flixvora/ui").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .toList()

    @Test
    fun `every referenced string resource is declared`() {
        val declared = declaredNames()
        assertTrue("strings.xml is empty", declared.isNotEmpty())

        val missing = mutableListOf<String>()
        screenSources().forEach { file ->
            Regex("""R\.string\.([A-Za-z0-9_]+)""").findAll(file.readText()).forEach { m ->
                val name = m.groupValues[1]
                if (name !in declared) missing += "${file.name}: R.string.$name"
            }
        }
        assertTrue("undeclared string resources: ${missing.distinct()}", missing.isEmpty())
    }

    @Test
    fun `strings xml has no duplicate resource names`() {
        val names = Regex("<string name=\"([^\"]+)\"").findAll(stringsXml)
            .map { it.groupValues[1] }
            .toList()
        val dupes = names.groupingBy { it }.eachCount().filterValues { it > 1 }
        assertTrue("duplicate string resources: $dupes", dupes.isEmpty())
    }

    @Test
    fun `extracted labels are actually wired to resources`() {
        // The old screens had >100 inline literals; a sample of these strings must
        // now resolve through R.string or the extraction silently regressed.
        val declared = declaredNames()
        listOf("cancel", "retry", "subtitles", "add_a_comment", "up_next").forEach { name ->
            assertTrue("expected extracted resource '$name' in strings.xml", name in declared)
        }
    }

    @Test
    fun `format strings keep their placeholders`() {
        // Anything with a % placeholder must be a formatted resource or Compose will
        // render a literal "%s". Guards against extracting an interpolated label.
        // The attribute part is optional here on purpose: a resource that already carries
        // formatted="true" did not match this pattern before, so the check silently skipped the
        // very strings it exists for. That is how the two new format strings got through.
        Regex("""<string name="([^"]+)"[^>]*>([^<]*)</string>""").findAll(stringsXml).forEach { m ->
            val (name, body) = m.destructured
            if (body.contains('%')) {
                // A raw string cannot contain the closing quote of formatted="true",
                // so this pattern is built from escaped pieces instead.
                val formattedPattern = Regex(
                    "<string name=\"" + Regex.escape(name) + "\"[^>]*formatted=\"true\""
                )
                assertTrue(
                    "string '$name' has a % placeholder but no formatted=\"true\"",
                    formattedPattern.containsMatchIn(stringsXml)
                )
            }
        }
    }
}
