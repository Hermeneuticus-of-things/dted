package com.dted.android

import android.text.InputType

/**
 * Stare pură (fără dependențe Android UI) pentru tastatura D&Ted IME.
 * Suportă RO / FR / EN, layout-uri QWERTY / AZERTY / QWERTZ / Colemak / Dvorak,
 * NumPad separat, panou Emoji, moduri Full / One-Handed / Split și protecție parole.
 */
class KeyboardState {

    enum class Mode { LETTERS, SYMBOLS, NUMPAD, EMOJI }
    enum class ShiftState { OFF, ONCE, CAPS_LOCK }

    enum class Language(val code: String, val spaceLabel: String) {
        RO("ro", "Română · D&Ted"),
        FR("fr", "Français · D&Ted"),
        EN("en", "English · D&Ted"),
    }

    enum class LayoutType(val label: String) {
        QWERTY("QWERTY"),
        AZERTY("AZERTY"),
        QWERTZ("QWERTZ"),
        COLEMAK("Colemak"),
        DVORAK("Dvorak"),
    }

    enum class ViewMode(val label: String) {
        FULL("Complet"),
        ONE_HANDED_LEFT("O mână (Stânga)"),
        ONE_HANDED_RIGHT("O mână (Dreapta)"),
        SPLIT("Split (Degete mari)"),
    }

    var mode: Mode = Mode.LETTERS
        private set

    var shift: ShiftState = ShiftState.ONCE
        private set

    var language: Language = Language.RO
    var layoutType: LayoutType = LayoutType.QWERTY
    var viewMode: ViewMode = ViewMode.FULL

    /** Dacă e true, grila QWERTY se pliază într-o bară compactă de dictare ca să vezi aplicația din spate. */
    var compactVoiceMode: Boolean = false

    private var lastShiftTapMs: Long = 0L
    private var lastSpaceTapMs: Long = 0L

    fun cycleLanguage(): Language {
        language = when (language) {
            Language.RO -> Language.FR
            Language.FR -> Language.EN
            Language.EN -> Language.RO
        }
        return language
    }

    // Compatibilitate cu testele anterioare
    fun toggleLanguage(): Language {
        language = if (language == Language.RO) Language.EN else Language.RO
        return language
    }

    fun shouldShowDiacriticsRow(): Boolean =
        mode == Mode.LETTERS && (language == Language.RO || language == Language.FR)

    fun toggleMode() {
        mode = if (mode == Mode.LETTERS) Mode.SYMBOLS else Mode.LETTERS
    }

    fun setMode(newMode: Mode) {
        mode = newMode
    }

    fun registerSpaceTap(textBeforeCursor: CharSequence?, nowMs: Long = System.currentTimeMillis()): Boolean {
        val isDouble = (nowMs - lastSpaceTapMs) in 1L..320L
        lastSpaceTapMs = nowMs
        if (!isDouble) return false
        val before = textBeforeCursor?.toString().orEmpty()
        return before.length >= 2 && before.endsWith(" ") && before[before.length - 2].isLetterOrDigit()
    }

    fun numberRow(): List<String> = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")

    fun numpadRows(): List<List<String>> = listOf(
        listOf("1", "2", "3", "+"),
        listOf("4", "5", "6", "-"),
        listOf("7", "8", "9", "*"),
        listOf(".", "0", ",", "/"),
    )

    fun emojiCategories(): List<Pair<String, List<String>>> = listOf(
        "😊" to listOf("😊", "😂", "❤️", "👍", "🙏", "🔥", "🎉", "😍", "🤔", "😎", "😢", "👏", "🤝", "✨", "💯", "🙌"),
        "💼" to listOf("📌", "📝", "📎", "📅", "⏰", "✅", "❌", "⚠️", "💡", "📞", "📧", "🔒", "🔑", "🚀", "⭐", "🎯"),
        "🌍" to listOf("🇷🇴", "🇫🇷", "🇬🇧", "🇪🇺", "☀️", "🌧️", "☕", "🍕", "🚗", "✈️", "🏠", "📱", "💻", "🎵", "📚", "🏆"),
    )

    fun longPressAlternate(key: String): String? {
        val lower = key.lowercase()
        val alt = when (lower) {
            "q" -> "1"
            "w" -> "2"
            "e" -> if (language == Language.FR) "é" else "3"
            "r" -> "4"
            "t" -> if (language == Language.RO) "ț" else "5"
            "y" -> "6"
            "u" -> if (language == Language.FR) "ù" else "7"
            "i" -> if (language == Language.RO) "î" else "8"
            "o" -> if (language == Language.FR) "ô" else "9"
            "p" -> "0"
            "a" -> if (language == Language.FR) "à" else "ă"
            "s" -> "ș"
            "c" -> "ç"
            else -> null
        } ?: return null
        return if (key[0].isUpperCase()) alt.uppercase() else alt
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
        val base = when (language) {
            Language.FR -> listOf("é", "è", "ê", "à", "ç", "ù", "ô")
            else -> listOf("ă", "â", "î", "ș", "ț", "„", "”")
        }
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
        val raw = when (layoutType) {
            LayoutType.AZERTY -> listOf(
                listOf("a", "z", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("q", "s", "d", "f", "g", "h", "j", "k", "l", "m"),
                listOf("w", "x", "c", "v", "b", "n", "'"),
            )
            LayoutType.QWERTZ -> listOf(
                listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("y", "x", "c", "v", "b", "n", "m"),
            )
            LayoutType.COLEMAK -> listOf(
                listOf("q", "w", "f", "p", "g", "j", "l", "u", "y", ";"),
                listOf("a", "r", "s", "t", "d", "h", "n", "e", "i", "o"),
                listOf("z", "x", "c", "v", "b", "k", "m"),
            )
            LayoutType.DVORAK -> listOf(
                listOf("'", ",", ".", "p", "y", "f", "g", "c", "r", "l"),
                listOf("a", "o", "e", "u", "i", "d", "h", "t", "n", "s"),
                listOf(";", "q", "j", "k", "x", "b", "m", "w", "v", "z"),
            )
            LayoutType.QWERTY -> listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l"),
                listOf("z", "x", "c", "v", "b", "n", "m"),
            )
        }
        return if (isUppercase()) {
            raw.map { row -> row.map { it.uppercase() } }
        } else {
            raw
        }
    }

    companion object {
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
