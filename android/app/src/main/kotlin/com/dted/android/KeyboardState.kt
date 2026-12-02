package com.dted.android

import android.text.InputType

/**
 * Stare pură (fără dependențe Android UI) pentru tastatura D&Ted IME.
 * Testabilă direct cu JUnit pe JVM.
 */
class KeyboardState {

    enum class Mode { LETTERS, SYMBOLS }
    enum class ShiftState { OFF, ONCE, CAPS_LOCK }
    enum class Language(val code: String, val spaceLabel: String) {
        RO("ro", "Română · D&Ted"),
        EN("en", "English · D&Ted"),
    }

    var mode: Mode = Mode.LETTERS
        private set

    var shift: ShiftState = ShiftState.ONCE
        private set

    var language: Language = Language.RO

    fun toggleLanguage(): Language {
        language = if (language == Language.RO) Language.EN else Language.RO
        return language
    }

    fun shouldShowDiacriticsRow(): Boolean = language == Language.RO && mode == Mode.LETTERS

    /** Dacă e true, textul dictat trece prin bara de revizuire înainte de inserare. */
    var reviewBeforeInsert: Boolean = false

    /** Dacă e true, grila QWERTY se pliază într-o bară compactă de dictare ca să vezi aplicația din spate. */
    var compactVoiceMode: Boolean = false

    private var lastShiftTapMs: Long = 0L
    private var lastSpaceTapMs: Long = 0L

    /** Returnează true dacă al doilea spațiu rapid trebuie convertit în ". ". */
    fun registerSpaceTap(textBeforeCursor: CharSequence?, nowMs: Long = System.currentTimeMillis()): Boolean {
        val isDouble = (nowMs - lastSpaceTapMs) in 1L..320L
        lastSpaceTapMs = nowMs
        if (!isDouble) return false
        val before = textBeforeCursor?.toString().orEmpty()
        return before.length >= 2 && before.endsWith(" ") && before[before.length - 2].isLetterOrDigit()
    }

    fun numberRow(): List<String> = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    fun longPressAlternate(key: String): String? {
        val lower = key.lowercase()
        val alt = when (lower) {
            "q" -> "1"
            "w" -> "2"
            "e" -> "3"
            "r" -> "4"
            "t" -> "ț"
            "y" -> "6"
            "u" -> "7"
            "i" -> "î"
            "o" -> "9"
            "p" -> "0"
            "a" -> "ă"
            "s" -> "ș"
            else -> null
        } ?: return null
        return if (key[0].isUpperCase()) alt.uppercase() else alt
    }

    fun toggleMode() {
        mode = if (mode == Mode.LETTERS) Mode.SYMBOLS else Mode.LETTERS
    }

    fun onShiftTap(nowMs: Long = System.currentTimeMillis()) {
        if (mode != Mode.LETTERS) return
        val isDoubleTap = (nowMs - lastShiftTapMs) in 1L..350L
        lastShiftTapMs = nowMs
        shift = when {
            isDoubleTap -> ShiftState.CAPS_LOCK
            shift == ShiftState.OFF -> ShiftState.ONCE
            else -> ShiftState.OFF
        }
    }

    fun isUppercase(): Boolean = mode == Mode.LETTERS && shift != ShiftState.OFF

    fun consumeCharacterTyped() {
        if (shift == ShiftState.ONCE) {
            shift = ShiftState.OFF
        }
    }

    fun setAutoShiftForEmptyOrSentenceEnd(textBeforeCursor: CharSequence?) {
        if (mode != Mode.LETTERS || shift == ShiftState.CAPS_LOCK) return
        val s = textBeforeCursor?.toString().orEmpty()
        val shouldCap = s.isEmpty() || s.endsWith(". ") || s.endsWith("! ") || s.endsWith("? ") || s.endsWith("\n")
        shift = if (shouldCap) ShiftState.ONCE else ShiftState.OFF
    }

    fun diacriticsRow(): List<String> {
        val base = listOf("ă", "â", "î", "ș", "ț", "„", "”")
        return if (isUppercase()) {
            base.map { ch -> if (ch == "„" || ch == "”") ch else ch.uppercase() }
        } else {
            base
        }
    }

    fun rows(): List<List<String>> {
        if (mode == Mode.SYMBOLS) {
            return listOf(
                listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
                listOf("@", "#", "$", "%", "&", "-", "+", "(", ")", "/"),
                listOf("*", "\"", "'", ":", ";", "!", "?", "_", "="),
            )
        }
        val raw = listOf(
            listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
            listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
            listOf("z", "x", "c", "v", "b", "n", "m"),
        )
        return if (isUppercase()) {
            raw.map { row -> row.map { it.uppercase() } }
        } else {
            raw
        }
    }

    companion object {
        /**
         * Detectează câmpurile de parolă / PIN unde dictarea vocală trebuie blocată
         * automat pentru confidențialitate.
         */
        fun isPasswordInputType(inputType: Int): Boolean {
            val klass = inputType and InputType.TYPE_MASK_CLASS
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            if (klass == InputType.TYPE_CLASS_TEXT) {
                return variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            }
            if (klass == InputType.TYPE_CLASS_NUMBER) {
                return variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            }
            return false
        }
    }
}
