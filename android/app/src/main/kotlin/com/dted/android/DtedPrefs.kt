package com.dted.android

import android.content.Context
import android.content.SharedPreferences
import androidx.appcompat.app.AppCompatDelegate

/**
 * Preferințe centralizate D&TED Android (temă, model local activ, comportament tastatură).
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

    fun isReviewMode(context: Context): Boolean =
        prefs(context).getBoolean("ime_review_mode", false)

    fun setReviewMode(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_review_mode", enabled).apply()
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
}
