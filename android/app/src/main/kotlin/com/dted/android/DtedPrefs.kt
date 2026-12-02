package com.dted.android

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate

/**
 * Preferințe centralizate D&Ted Android (temă, model local activ, layout, scalare vectorială,
 * mod Incognito, comportament tastatură și NPU/CPU).
 */
object DtedPrefs {

    private const val PREFS_NAME = "dted_prefs"

    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    fun prefs(context: Context): SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getTheme(context: Context): String =
        prefs(context).getString("theme_mode", THEME_SYSTEM) ?: THEME_SYSTEM

    fun setTheme(context: Context, mode: String) {
        prefs(context).edit().putString("theme_mode", mode).apply()
        applyTheme(context)
    }

    fun applyTheme(context: Context) {
        val nightMode = when (getTheme(context)) {
            THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
            THEME_DARK -> AppCompatDelegate.MODE_NIGHT_YES
            else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
        }
        AppCompatDelegate.setDefaultNightMode(nightMode)
    }

    fun getActiveModelId(context: Context): String? =
        prefs(context).getString("active_model_id", null)

    fun setActiveModelId(context: Context, modelId: String) {
        prefs(context).edit().putString("active_model_id", modelId).apply()
    }

    fun isCompactOnDictate(context: Context): Boolean =
        prefs(context).getBoolean("ime_compact_on_dictate", true)

    fun setCompactOnDictate(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_compact_on_dictate", enabled).apply()
    }

    fun isHapticEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_haptic", true)

    fun setHapticEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_haptic", enabled).apply()
    }

    fun isNumberRowEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_number_row", false)

    fun setNumberRowEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_number_row", enabled).apply()
    }

    fun isIncognito(context: Context): Boolean =
        prefs(context).getBoolean("ime_incognito", false)

    fun setIncognito(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_incognito", enabled).apply()
    }

    fun isGlideEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_glide", false)

    fun setGlideEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_glide", enabled).apply()
    }

    fun isAutoCorrectEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_autocorrect", true)

    fun setAutoCorrectEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_autocorrect", enabled).apply()
    }

    /** Scalare vectorială a tastaturii: 80% .. 135% (implicit 100%). */
    fun getScalePercent(context: Context): Int =
        prefs(context).getInt("ime_scale_pct", 100).coerceIn(80, 135)

    fun setScalePercent(context: Context, pct: Int) {
        prefs(context).edit().putInt("ime_scale_pct", pct.coerceIn(80, 135)).apply()
    }

    fun getLayoutType(context: Context): KeyboardState.LayoutType {
        val raw = prefs(context).getString("ime_layout", KeyboardState.LayoutType.QWERTY.name)
        return KeyboardState.LayoutType.entries.firstOrNull { it.name == raw } ?: KeyboardState.LayoutType.QWERTY
    }

    fun setLayoutType(context: Context, layout: KeyboardState.LayoutType) {
        prefs(context).edit().putString("ime_layout", layout.name).apply()
    }

    fun getViewMode(context: Context): KeyboardState.ViewMode {
        val raw = prefs(context).getString("ime_view_mode", KeyboardState.ViewMode.FULL.name)
        return KeyboardState.ViewMode.entries.firstOrNull { it.name == raw } ?: KeyboardState.ViewMode.FULL
    }

    fun setViewMode(context: Context, mode: KeyboardState.ViewMode) {
        prefs(context).edit().putString("ime_view_mode", mode.name).apply()
    }

    fun getInferenceProvider(context: Context): String =
        prefs(context).getString("asr_provider", "cpu") ?: "cpu"

    fun setInferenceProvider(context: Context, provider: String) {
        prefs(context).edit().putString("asr_provider", provider).apply()
    }

    fun getTerms(context: Context): String =
        prefs(context).getString("terms", "").orEmpty()

    fun setTerms(context: Context, terms: String) {
        prefs(context).edit().putString("terms", terms.trim()).apply()
    }

    fun getKeyboardLanguage(context: Context): String =
        prefs(context).getString("ime_language", "ro") ?: "ro"

    fun setKeyboardLanguage(context: Context, lang: String) {
        prefs(context).edit().putString("ime_language", lang).apply()
    }

    fun clearPersonalData(context: Context) {
        prefs(context).edit()
            .remove("draft_text")
            .remove("terms")
            .apply()
        ClipboardStore.clearAll(context)
        LocalDictionary.clearLearnedWords(context)
    }
}
