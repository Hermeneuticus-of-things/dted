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
}
