package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Suită de audit și regresie lingvistică românească pentru LocalDictionary:
 * - Zero poluare EN/FR când limba activă este RO;
 * - Zero modificări false pe cele 13 perechi omonime/contextuale, nume proprii și termeni specializați;
 * - Restaurare conservatoare doar pentru diacritice lipsă univoce.
 */
class RomanianLinguisticAuditTest {

    @Test
    fun romanianSuggestionsDoNotPolluteWithEnglishOrFrenchWords() {
        val roHello = LocalDictionary.suggest("hel", KeyboardState.Language.RO)
        assertFalse("Nu trebuie să apară 'hello' în modul RO: $roHello", roHello.any { it.equals("hello", ignoreCase = true) })

        val roBonjour = LocalDictionary.suggest("bonj", KeyboardState.Language.RO)
        assertFalse("Nu trebuie să apară 'bonjour' în modul RO: $roBonjour", roBonjour.any { it.equals("bonjour", ignoreCase = true) })

        val roKeyboard = LocalDictionary.suggest("keyb", KeyboardState.Language.RO)
        assertFalse("Nu trebuie să apară 'keyboard' în modul RO: $roKeyboard", roKeyboard.any { it.equals("keyboard", ignoreCase = true) })
    }

    @Test
    fun contextualHomonymsAndAmbiguousPairsAreNeverAutoMutated() {
        val protectedForms = listOf(
            "sa", "s-a", "sau", "s-au", "ia", "i-a", "la", "l-a",
            "neam", "ne-am", "mai", "m-ai", "măi", "nai", "n-ai",
            "cea", "ce-a", "cel", "ce-l", "niciun", "nicio",
            "odată", "odata", "demult", "fata", "fața",
            "peste", "pește", "copii", "copiii", "fi", "fii",
        )
        for (word in protectedForms) {
            val corr = LocalDictionary.bestAutoCorrection(word, KeyboardState.Language.RO)
            assertNull("Forma contextuală '$word' NU trebuie modificată automat (a devenit '$corr')", corr)
        }
    }

    @Test
    fun properNounsTechnicalAndPhilosophicalTermsAreProtected() {
        val protectedTerms = listOf(
            "hermeneutică", "epistemologie", "fenomenologie", "transcendental", "ireductibilitate",
            "Brâncuși", "Eminescu", "Cluj-Napoca", "Timișoara", "ANAF", "ONNX", "NPU", "WER",
            "Snapdragon", "heideggerian", "metodologic", "fenomenologic",
        )
        for (term in protectedTerms) {
            val corr = LocalDictionary.bestAutoCorrection(term, KeyboardState.Language.RO)
            assertNull("Termenul protejat '$term' NU trebuie modificat automat (a devenit '$corr')", corr)
        }
    }

    @Test
    fun unambiguousMissingDiacriticsAreRestoredAndWordClassIsAccurate() {
        assertEquals("bună", LocalDictionary.bestAutoCorrection("buna", KeyboardState.Language.RO))
        assertEquals("mulțumesc", LocalDictionary.bestAutoCorrection("multumesc", KeyboardState.Language.RO))
        assertEquals("românește", LocalDictionary.bestAutoCorrection("romaneste", KeyboardState.Language.RO))
        assertEquals("aplicație", LocalDictionary.bestAutoCorrection("aplicatie", KeyboardState.Language.RO))

        assertEquals(LocalDictionary.WordClass.VALID, LocalDictionary.classifyWord("hermeneutică", KeyboardState.Language.RO))
        assertEquals(LocalDictionary.WordClass.CERTAIN_DIACRITIC_FIX, LocalDictionary.classifyWord("multumesc", KeyboardState.Language.RO))
        assertEquals(LocalDictionary.WordClass.UNKNOWN, LocalDictionary.classifyWord("heideggerian", KeyboardState.Language.RO))
        assertTrue(LocalDictionary.baseWordsFor(KeyboardState.Language.RO).none { "\u015f" in it || "\u0163" in it })
    }
}
