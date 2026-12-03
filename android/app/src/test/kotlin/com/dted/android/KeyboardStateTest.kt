package com.dted.android

import android.text.InputType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardStateTest {

    @Test
    fun shiftOnceAndCapsLockWorkCorrectly() {
        val state = KeyboardState()
        assertTrue(state.isUppercase())
        assertEquals("Q", state.rows()[0][0])
        assertEquals("Ă", state.diacriticsRow()[0])

        state.consumeCharacterTyped()
        assertFalse(state.isUppercase())
        assertEquals("q", state.rows()[0][0])
        assertEquals("ă", state.diacriticsRow()[0])

        // Double tap -> CAPS_LOCK
        state.onShiftTap(1000L)
        assertEquals(KeyboardState.ShiftState.ONCE, state.shift)
        state.onShiftTap(1200L)
        assertEquals(KeyboardState.ShiftState.CAPS_LOCK, state.shift)
        state.consumeCharacterTyped()
        assertTrue(state.isUppercase())
    }

    @Test
    fun modeToggleSwitchesLettersAndSymbols() {
        val state = KeyboardState()
        assertEquals(KeyboardState.Mode.LETTERS, state.mode)
        state.toggleMode()
        assertEquals(KeyboardState.Mode.SYMBOLS, state.mode)
        assertEquals("1", state.rows()[0][0])
        state.toggleMode()
        assertEquals(KeyboardState.Mode.LETTERS, state.mode)
    }

    @Test
    fun autoShiftActivatesAtSentenceStartOnly() {
        val state = KeyboardState()
        state.setAutoShiftForEmptyOrSentenceEnd("")
        assertTrue(state.isUppercase())
        state.setAutoShiftForEmptyOrSentenceEnd("Salut ")
        assertFalse(state.isUppercase())
        state.setAutoShiftForEmptyOrSentenceEnd("Salut. ")
        assertTrue(state.isUppercase())
    }

    @Test
    fun passwordFieldsAreDetectedReliably() {
        assertTrue(
            KeyboardState.isPasswordInputType(
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            ),
        )
        assertTrue(
            KeyboardState.isPasswordInputType(
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            ),
        )
        assertTrue(
            KeyboardState.isPasswordInputType(
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
            ),
        )
        assertFalse(
            KeyboardState.isPasswordInputType(
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
            ),
        )
    }

    @Test
    fun doubleSpaceAndLongPressWork() {
        val state = KeyboardState()
        assertFalse(state.registerSpaceTap("Salut", 1000L))
        assertTrue(state.registerSpaceTap("Salut ", 1200L))
        assertFalse(state.registerSpaceTap("Salut ", 2000L))

        assertEquals("ă", state.longPressAlternate("a"))
        assertEquals("Ș", state.longPressAlternate("S"))
        assertEquals("1", state.longPressAlternate("q"))

        assertTrue(state.shouldShowDiacriticsRow())
        assertFalse(state.shouldShowDiacriticsRow(dedicatedRowEnabled = false))
        assertEquals(KeyboardState.Language.EN, state.toggleLanguage())
        assertFalse(state.shouldShowDiacriticsRow())
        assertEquals("English · RO · FR", state.language.spaceLabel)
    }

    @Test
    fun romanianLongPressVariantsAndCornerHintsMatchSpec() {
        val state = KeyboardState()
        assertEquals(listOf("ă", "â"), state.longPressVariants("a"))
        assertEquals(listOf("Ă", "Â"), state.longPressVariants("A"))
        assertEquals(listOf("î"), state.longPressVariants("i"))
        assertEquals(listOf("ș"), state.longPressVariants("s"))
        assertEquals(listOf("ț"), state.longPressVariants("t"))

        assertEquals("ă", state.keyCornerHint("a"))
        assertEquals("î", state.keyCornerHint("i"))
        assertEquals("ș", state.keyCornerHint("s"))
        assertEquals("ț", state.keyCornerHint("t"))
        assertEquals(null, state.keyCornerHint("q"))
    }

    @Test
    fun fieldContextDetectionAdaptsForPhoneEmailAndUrl() {
        assertEquals(
            KeyboardState.Companion.FieldContext.NUMBER_OR_PHONE,
            KeyboardState.detectFieldContext(InputType.TYPE_CLASS_PHONE),
        )
        assertEquals(
            KeyboardState.Companion.FieldContext.NUMBER_OR_PHONE,
            KeyboardState.detectFieldContext(InputType.TYPE_CLASS_NUMBER),
        )
        assertEquals(
            KeyboardState.Companion.FieldContext.EMAIL,
            KeyboardState.detectFieldContext(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),
        )
        assertEquals(
            KeyboardState.Companion.FieldContext.URI,
            KeyboardState.detectFieldContext(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI),
        )
        assertEquals(
            KeyboardState.Companion.FieldContext.TEXT,
            KeyboardState.detectFieldContext(InputType.TYPE_CLASS_TEXT),
        )
    }

    @Test
    fun punctuationPopupAndNextWordPredictionWorkPerLanguage() {
        val state = KeyboardState()
        assertTrue(state.punctuationPopupVariants().contains("„"))
        state.cycleLanguage() // FR
        assertTrue(state.punctuationPopupVariants().contains("«"))

        val roNext = LocalDictionary.predictNextWord("bună", KeyboardState.Language.RO)
        assertTrue(roNext.contains("ziua"))
        val enNext = LocalDictionary.predictNextWord("thank", KeyboardState.Language.EN)
        assertTrue(enNext.contains("you"))
    }

    @Test
    fun romanianDiacriticsUseStrictCommaBelowUnicodeCodepoints() {
        val state = KeyboardState()
        // Verificare strictă Unicode: Ș/ș = U+0218/U+0219, Ț/ț = U+021A/U+021B (NICIODATĂ sedilă U+015E/U+015F/U+0162/U+0163!)
        assertEquals("\u0103", state.longPressVariants("a")[0]) // ă
        assertEquals("\u00E2", state.longPressVariants("a")[1]) // â
        assertEquals("\u00EE", state.longPressVariants("i")[0]) // î
        assertEquals("\u0219", state.longPressVariants("s")[0]) // ș (comma below)
        assertEquals("\u021B", state.longPressVariants("t")[0]) // ț (comma below)
        assertEquals("\u0218", state.longPressVariants("S")[0]) // Ș (comma below)
        assertEquals("\u021A", state.longPressVariants("T")[0]) // Ț (comma below)
        assertFalse(state.longPressVariants("s")[0] == "\u015F")
        assertFalse(state.longPressVariants("t")[0] == "\u0163")
    }
}
