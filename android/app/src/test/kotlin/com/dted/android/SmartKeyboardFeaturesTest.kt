package com.dted.android

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartKeyboardFeaturesTest {

    @Test
    fun multiLayoutAndLanguagesWorkCorrectly() {
        val state = KeyboardState()
        state.layoutType = KeyboardState.LayoutType.AZERTY
        assertEquals("A", state.rows()[0][0])
        assertEquals("Z", state.rows()[0][1])

        state.layoutType = KeyboardState.LayoutType.QWERTZ
        assertEquals("Z", state.rows()[0][5])

        assertEquals(KeyboardState.Language.FR, state.cycleLanguage())
        assertTrue(state.shouldShowDiacriticsRow())
        assertTrue(state.diacriticsRow().contains("É"))
        assertEquals(4, state.numpadRows().size)
        assertTrue(state.emojiCategories().isNotEmpty())
    }

    @Test
    fun localDictionarySuggestsAndAutoCorrectsRomanianFrenchEnglish() {
        val roSug = LocalDictionary.suggest("mult", KeyboardState.Language.RO)
        assertTrue(roSug.any { it.equals("mulțumesc", ignoreCase = true) })

        val roFix = LocalDictionary.bestAutoCorrection("multumesc", KeyboardState.Language.RO)
        assertEquals("mulțumesc", roFix)

        val frSug = LocalDictionary.suggest("bonj", KeyboardState.Language.FR)
        assertTrue(frSug.any { it.equals("bonjour", ignoreCase = true) })

        val enSug = LocalDictionary.suggest("keyb", KeyboardState.Language.EN)
        assertTrue(enSug.any { it.equals("keyboard", ignoreCase = true) })
    }

    @Test
    fun glideTypingRecognizesRomanianWordPath() {
        // Construim coordonatele sintetice ale tastelor QWERTY
        val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        val centers = mutableMapOf<Char, GlideTypingEngine.Point>()
        rows.forEachIndexed { rIdx, row ->
            row.forEachIndexed { cIdx, ch ->
                centers[ch] = GlideTypingEngine.Point(cIdx * 100f + rIdx * 30f, rIdx * 100f)
            }
        }
        // Traseu aproximativ pentru "salut": s -> a -> l -> u -> t
        val raw = listOf('s', 'a', 'l', 'u', 't').map { centers[it]!! }
        val results = GlideTypingEngine.recognize(raw, centers, KeyboardState.Language.RO)
        assertTrue("Expected 'salut' in $results", results.contains("salut"))
    }

    @Test
    fun clipboardShortcutsExpandCleanly() {
        val shortcuts = mapOf("adr" to "Str. Libertății 10, Cluj-Napoca")
        assertNotNull(ClipboardStore.expandShortcut(shortcuts, "ADR"))
        assertEquals("Str. Libertății 10, Cluj-Napoca", ClipboardStore.expandShortcut(shortcuts, "adr"))
    }
}
