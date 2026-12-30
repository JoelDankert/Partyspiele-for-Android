package de.joeld.partyspiele

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageTest {
    @Test fun followsTheFirstSupportedSystemLanguage() {
        assertEquals(GameLanguage.ENGLISH, GameLanguage.resolve("", listOf("fr-FR", "en-GB", "de-AT")))
        assertEquals(GameLanguage.GERMAN, GameLanguage.resolve("", listOf("de-CH", "en-US")))
        assertEquals(GameLanguage.ITALIAN, GameLanguage.resolve("", listOf("fr-FR", "it-IT", "en-GB")))
    }

    @Test fun defaultsToGermanWithoutASupportedSystemLanguage() {
        assertEquals(GameLanguage.GERMAN, GameLanguage.resolve("", listOf("fr-FR", "ja-JP")))
        assertEquals(GameLanguage.GERMAN, GameLanguage.resolve("", emptyList()))
    }

    @Test fun explicitChoiceOverridesTheSystem() {
        assertEquals(GameLanguage.ENGLISH, GameLanguage.resolve("en", listOf("de-DE")))
        assertEquals(GameLanguage.GERMAN, GameLanguage.resolve("de", listOf("en-US")))
        assertEquals(GameLanguage.ITALIAN, GameLanguage.resolve("it", listOf("en-US")))
        assertEquals(GameLanguage.ENGLISH, GameLanguage.resolve("fr", listOf("en-US")))
    }

    @Test fun assetsUseTheChosenLanguageFolder() {
        assertEquals("de/imposter", GameLanguage.GERMAN.asset("imposter"))
        assertEquals("en/pantomime.txt", GameLanguage.ENGLISH.asset("pantomime.txt"))
        assertEquals("it/narrator/101.ogg", GameLanguage.ITALIAN.asset("narrator/101.ogg"))
        assertEquals("en/narrator/101.ogg", GameLanguage.ENGLISH.asset("narrator/101.ogg"))
    }

    @Test fun formattingUsesTheGameLanguage() {
        assertEquals("1,5", GameLanguage.GERMAN.format("%.1f", 1.5))
        assertEquals("1.5", GameLanguage.ENGLISH.format("%.1f", 1.5))
        assertEquals("1,5", GameLanguage.ITALIAN.format("%.1f", 1.5))
    }

    @Test fun germanDrawResumesLegacyHistoryWithoutSharingItWithEnglish() {
        val oldLoad = Draw.load
        val oldSave = Draw.save
        val history = mutableMapOf("quiz" to setOf("a"), "en:quiz" to setOf("b"))
        try {
            Draw.forget()
            Draw.load = { history[it].orEmpty() }
            Draw.save = { key, values -> history[key] = values }
            Draw.language = GameLanguage.ENGLISH
            assertEquals("a", Draw.pick("quiz", listOf("a", "b")))
            assertEquals(setOf("a"), history["quiz"])
            Draw.language = GameLanguage.GERMAN
            assertEquals("b", Draw.pick("quiz", listOf("a", "b")))
            assertEquals(setOf("a", "b"), history["en:quiz"])
            assertEquals(setOf("a", "b"), history["quiz"])
        } finally {
            Draw.load = oldLoad
            Draw.save = oldSave
            Draw.language = GameLanguage.GERMAN
            Draw.forget()
        }
    }
}
