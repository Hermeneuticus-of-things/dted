package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RomanianTextProcessorTest {

    @Test
    fun normalizeDiacriticsReplacesCedillaWithCommaBelow() {
        assertEquals("Știință și țară", RomanianTextProcessor.normalizeDiacritics("Ştiinţă şi ţară"))
    }

    @Test
    fun voiceCommandsConvertPunctuationAndParagraphs() {
        val out = RomanianTextProcessor.applyVoiceCommands("Bună ziua virgulă cum ești semn de întrebare paragraf nou Bine punct")
        assertEquals("Bună ziua, cum ești?\n\nBine.", out)
    }

    @Test
    fun undoCommandMatchesOnlyIsolatedUtterance() {
        assertTrue(RomanianTextProcessor.isUndoCommand("Șterge ultima propoziție."))
        assertTrue(RomanianTextProcessor.isUndoCommand("sterge asta!"))
        assertFalse(RomanianTextProcessor.isUndoCommand("Nu vreau să spui șterge asta în text."))
    }

    @Test
    fun cleanRepetitionsRemovesTripleStutterOnly() {
        assertEquals("nu cred", RomanianTextProcessor.cleanRepetitions("nu, nu, nu, nu cred"))
        assertEquals("foarte, foarte bun", RomanianTextProcessor.cleanRepetitions("foarte, foarte bun"))
    }

    @Test
    fun customTermsFixCasingAndRemoveLastSentenceWorks() {
        val fixed = RomanianTextProcessor.processDictatedChunk("am trimis la anaf din cluj-napoca punct", "ANAF, Cluj-Napoca")
        assertEquals("am trimis la ANAF din Cluj-Napoca.", fixed)
        assertEquals("Prima frază.", RomanianTextProcessor.removeLastSentence("Prima frază. A doua frază"))
    }

    @Test
    fun foreignCyrillicHallucinationsAreFilteredOut() {
        assertTrue(RomanianTextProcessor.containsForeignNonLatinScript("Привет мир"))
        assertEquals("", RomanianTextProcessor.processDictatedChunk("Привет, как дела"))
        assertFalse(RomanianTextProcessor.containsForeignNonLatinScript("Bună ziua, ce faci?"))

        // Halucinații YouTube Whisper (izolate sau repetate) -> respinse
        assertEquals("", RomanianTextProcessor.processDictatedChunk("Să vă mulțumesc pentru vizionare!"))
        assertEquals(
            "",
            RomanianTextProcessor.processDictatedChunk("Să vă mulțumesc pentru vizionare! Să vă mulțumim pentru vizionare!"),
        )
        // Propoziție reală care menționează fraza -> păstrată!
        assertTrue(
            RomanianTextProcessor.processDictatedChunk("Asta acum mulțumesc pentru vizionare de unde este.")
                .contains("mulțumesc pentru vizionare"),
        )
    }
}
