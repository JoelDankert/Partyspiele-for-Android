package de.joeld.partyspiele

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class FlavorParityTest {
    @Test fun onlyAdultDecksAreFlavorSpecific() {
        fun files(path: String): List<String> {
            val root = File(path)
            return root.walkTopDown().filter { it.isFile }.map { it.relativeTo(root).invariantSeparatorsPath }.sorted().toList()
        }
        val full = files("src/full")
        assertTrue(full.isNotEmpty())
        val extra = full.filterNot { it.matches(Regex("assets/(de|en|it)/(.*/)?[^/]*spicy\\.txt")) }
        assertEquals("Only 18+ assets may be in the full overlay", emptyList<String>(), extra)
        assertEquals("F-Droid must use the shared app without overrides", emptyList<String>(), files("src/fdroid"))
    }
    @Test fun gameTitlesUseTheirNewNamesInEveryLanguage() {
        fun title(folder: String, key: String) = Regex("<string name=\"$key\">([^<]+)</string>")
            .find(File("src/main/res/$folder/strings.xml").readText())!!.groupValues[1]
        assertEquals("Verräter", title("values", "g_imposter"))
        assertEquals("Traitor", title("values-en", "g_imposter"))
        assertEquals("Traditore", title("values-it", "g_imposter"))
        assertEquals("Wortverbot", title("values", "g_tabu"))
        assertEquals("Forbidden Words", title("values-en", "g_tabu"))
        assertEquals("Parole vietate", title("values-it", "g_tabu"))
        assertEquals("Feingefühl", title("values", "g_wave"))
        assertEquals("Fine Tuning", title("values-en", "g_wave"))
        assertEquals("Sintonia", title("values-it", "g_wave"))
    }
}
