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
        RO("ro", "Română · FR · EN"),
        FR("fr", "Français · EN · RO"),
        EN("en", "English · RO · FR"),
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

    enum class ErgonomicPreset(val label: String) {
        SIMPLE("Simplă"),
        FULL("Completă"),
        ONE_HANDED("O mână"),
        COMPACT("Compactă"),
        CUSTOM("Personalizată"),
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

    fun shouldShowDiacriticsRow(dedicatedRowEnabled: Boolean = true): Boolean =
        dedicatedRowEnabled && mode == Mode.LETTERS && (language == Language.RO || language == Language.FR)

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
        "Ω" to listOf("€", "£", "±", "×", "÷", "≠", "≈", "≤", "≥", "∞", "√", "∫", "∑", "π", "→", "←", "↔", "⇒", "„", "”", "«", "»", "—", "…"),
        "☺" to listOf(":)", ";)", ":D", "<3", "^_^", ":-P", "¯\\_(ツ)_/¯", "•", "§", "©", "®", "™", "{", "}", "[", "]"),
    )

    /** Punctuație rapidă adaptată limbii active la apăsare lungă pe '.' */
    fun punctuationPopupVariants(): List<String> = when (language) {
        Language.FR -> listOf("?", "!", ",", ":", ";", "«", "»", "'")
        Language.EN -> listOf("?", "!", ",", ":", ";", "\"", "'", "-")
        Language.RO -> listOf("?", "!", ",", ":", ";", "„", "”", "-")
    }

    /**
     * Variantele disponibile la apăsare prelungită + glisare pe literă.
     * Pentru română: A -> [ă, â], I -> [î], S -> [ș], T -> [ț].
     */
    fun longPressVariants(key: String): List<String> {
        if (key.isEmpty()) return emptyList()
        val lower = key.lowercase()
        val variants = when (language) {
            Language.RO -> when (lower) {
                "a" -> listOf("ă", "â")
                "i" -> listOf("î")
                "s" -> listOf("ș")
                "t" -> listOf("ț")
                "q" -> listOf("1")
                "w" -> listOf("2")
                "e" -> listOf("3")
                "r" -> listOf("4")
                "y" -> listOf("6")
                "u" -> listOf("7")
                "o" -> listOf("9")
                "p" -> listOf("0")
                else -> emptyList()
            }
            Language.FR -> when (lower) {
                "e" -> listOf("é", "è", "ê", "ë")
                "a" -> listOf("à", "â")
                "c" -> listOf("ç")
                "u" -> listOf("ù", "û")
                "o" -> listOf("ô")
                "i" -> listOf("î", "ï")
                "q" -> listOf("1")
                "w" -> listOf("2")
                "r" -> listOf("4")
                "t" -> listOf("5")
                "y" -> listOf("6")
                "p" -> listOf("0")
                else -> emptyList()
            }
            Language.EN -> when (lower) {
                "q" -> listOf("1")
                "w" -> listOf("2")
                "e" -> listOf("3")
                "r" -> listOf("4")
                "t" -> listOf("5")
                "y" -> listOf("6")
                "u" -> listOf("7")
                "i" -> listOf("8")
                "o" -> listOf("9")
                "p" -> listOf("0")
                "a" -> listOf("ă", "â")
                "s" -> listOf("ș")
                else -> emptyList()
            }
        }
        if (variants.isEmpty()) return emptyList()
        return if (key[0].isUpperCase()) variants.map { it.uppercase() } else variants
    }

    /** Indiciu discret afișat în colțul tastei (ex. ă pe A, î pe I, ș pe S, ț pe T). */
    fun keyCornerHint(key: String): String? {
        val variants = longPressVariants(key)
        if (variants.isEmpty()) return null
        val first = variants.first()
        return if (first.length == 1 && first[0].isLetter()) first else null
    }

    fun longPressAlternate(key: String): String? = longPressVariants(key).firstOrNull()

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
        enum class FieldContext { TEXT, NUMBER_OR_PHONE, EMAIL, URI }

        fun detectFieldContext(inputType: Int): FieldContext {
            val klass = inputType and InputType.TYPE_MASK_CLASS
            if (klass == InputType.TYPE_CLASS_NUMBER || klass == InputType.TYPE_CLASS_PHONE) {
                return FieldContext.NUMBER_OR_PHONE
            }
            if (klass == InputType.TYPE_CLASS_TEXT) {
                val variation = inputType and InputType.TYPE_MASK_VARIATION
                if (variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                    variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
                ) {
                    return FieldContext.EMAIL
                }
                if (variation == InputType.TYPE_TEXT_VARIATION_URI) {
                    return FieldContext.URI
                }
            }
            return FieldContext.TEXT
        }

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
