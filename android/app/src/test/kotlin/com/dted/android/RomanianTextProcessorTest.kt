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

    @Test
    fun mergeWithPreviousSegmentFixesMidSentenceCapitalsAndDeduplicatesOverlap() {
        // Majusculă falsă la mijlocul propoziției (exact bug-ul din captura reală!)
        assertEquals(
            "era finanțat de ruși.",
            RomanianTextProcessor.mergeWithPreviousSegment("un candidat care", "Era finanțat de ruși."),
        )
        // După punct real -> majuscula se păstrează
        assertEquals(
            "Era finanțat de ruși.",
            RomanianTextProcessor.mergeWithPreviousSegment("Alegerile s-au anulat.", "Era finanțat de ruși."),
        )
        // Nume propriu sau acronim -> majuscula se păstrează chiar și în mijlocul propoziției
        assertEquals(
            "România este în Europa",
            RomanianTextProcessor.mergeWithPreviousSegment("pentru ca", "România este în Europa"),
        )
        assertEquals(
            "ANAF verifică",
            RomanianTextProcessor.mergeWithPreviousSegment("a transmis", "ANAF verifică"),
        )
        // Deduplicare cuvinte de la granița overlap-ului de 0,5 s
        assertEquals(
            "nu poate fi contestată",
            RomanianTextProcessor.mergeWithPreviousSegment(
                "anularea alegerilor din România",
                "din România nu poate fi contestată",
            ),
        )
    }

    @Test
    fun detectsAndStripsMultiWordWhisperRepetitionLoops() {
        val loop1 = "de sr-o.numpe de sr-o.numpe de sr-o.numpe de sr-o.numpe de sr-o.numpe"
        assertTrue(RomanianTextProcessor.isDegenerateRepetitionLoop(loop1))
        assertEquals("de sr-o.numpe", RomanianTextProcessor.cleanRepetitions(loop1))

        val loop2 = "în fața-numă în fața-numă în fața-numă în fața-numă în fața-numă"
        assertTrue(RomanianTextProcessor.isDegenerateRepetitionLoop(loop2))
        assertEquals("în fața-numă", RomanianTextProcessor.cleanRepetitions(loop2))

        val normal = "Bună ziua, testăm dictarea vocală în limba română pe telefon."
        assertFalse(RomanianTextProcessor.isDegenerateRepetitionLoop(normal))
        assertEquals("", RomanianTextProcessor.processDictatedChunk(loop1))
    }

    @Test
    fun normalizesCommonRomglishTechPhoneticsAutomatically() {
        assertEquals(
            "toate root cause-urile și problemele de UI/UX când dispare tastatura pe GitHub",
            RomanianTextProcessor.processDictatedChunk(
                "toate rude cozurile și problemele de cris ux când dispareta statura pe githab",
            ),
        )
    }
}
