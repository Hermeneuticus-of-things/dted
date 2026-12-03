package com.dted.android

import android.content.Context
import android.content.SharedPreferences
import android.content.res.Configuration
import android.os.UserManager
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Preferințe centralizate D&Ted Android (temă, model local activ, layout, scalare vectorială,
 * mod Incognito, comportament tastatură și NPU/CPU).
 * Sigur în modul Direct Boot (înainte de deblocarea ecranului după repornire).
 */
object DtedPrefs {

    private const val PREFS_NAME = "dted_prefs"

    const val THEME_SYSTEM = "system"
    const val THEME_LIGHT = "light"
    const val THEME_DARK = "dark"

    private fun safeStorageContext(context: Context): Context {
        val um = context.getSystemService(Context.USER_SERVICE) as? UserManager
        return if (um != null && !um.isUserUnlocked) {
            context.createDeviceProtectedStorageContext()
        } else {
            context
        }
    }

    fun prefs(context: Context): SharedPreferences =
        safeStorageContext(context).getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    /** Asigură iconițe închise pe bara de stare în tema Luminos și albe în tema Întunecat. */
    fun applySystemBarsAppearance(activity: AppCompatActivity) {
        val isNight = when (getTheme(activity)) {
            THEME_LIGHT -> false
            THEME_DARK -> true
            else -> (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        }
        val controller = WindowInsetsControllerCompat(activity.window, activity.window.decorView)
        controller.isAppearanceLightStatusBars = !isNight
        controller.isAppearanceLightNavigationBars = !isNight
    }

    fun getActiveModelId(context: Context): String? =
        prefs(context).getString("active_model_id", null)

    fun setActiveModelId(context: Context, modelId: String) {
        prefs(context).edit().putString("active_model_id", modelId).apply()
    }

    fun getKeyboardStyle(context: Context): String =
        prefs(context).getString("ime_visual_style", KeyboardThemeStyler.STYLE_STANDARD)
            ?: KeyboardThemeStyler.STYLE_STANDARD

    fun setKeyboardStyle(context: Context, style: String) {
        prefs(context).edit().putString("ime_visual_style", style).apply()
    }

    fun isCompactOnDictate(context: Context): Boolean =
        prefs(context).getBoolean("ime_compact_on_dictate", false)

    fun setCompactOnDictate(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_compact_on_dictate", enabled).apply()
    }

    fun isHapticEnabled(context: Context): Boolean =
        getHapticLevel(context) != FeedbackManager.HapticLevel.OFF

    fun setHapticEnabled(context: Context, enabled: Boolean) {
        setHapticLevel(
            context,
            if (enabled) FeedbackManager.HapticLevel.LIGHT else FeedbackManager.HapticLevel.OFF,
        )
    }

    fun getHapticLevel(context: Context): FeedbackManager.HapticLevel {
        val raw = prefs(context).getString("ime_haptic_level", null)
        if (raw != null) {
            return FeedbackManager.HapticLevel.entries.firstOrNull { it.name == raw }
                ?: FeedbackManager.HapticLevel.LIGHT
        }
        return if (prefs(context).getBoolean("ime_haptic", true)) {
            FeedbackManager.HapticLevel.LIGHT
        } else {
            FeedbackManager.HapticLevel.OFF
        }
    }

    fun setHapticLevel(context: Context, level: FeedbackManager.HapticLevel) {
        prefs(context).edit()
            .putString("ime_haptic_level", level.name)
            .putBoolean("ime_haptic", level != FeedbackManager.HapticLevel.OFF)
            .apply()
    }

    fun getVisualStyle(context: Context): FeedbackManager.VisualStyle {
        val raw = prefs(context).getString("ime_visual_style", null)
        if (raw != null) {
            return FeedbackManager.VisualStyle.entries.firstOrNull { it.name == raw }
                ?: FeedbackManager.VisualStyle.GLOW
        }
        return if (prefs(context).getBoolean("ime_visual_feedback", true)) {
            FeedbackManager.VisualStyle.GLOW
        } else {
            FeedbackManager.VisualStyle.NONE
        }
    }

    fun setVisualStyle(context: Context, style: FeedbackManager.VisualStyle) {
        prefs(context).edit()
            .putString("ime_visual_style", style.name)
            .putBoolean("ime_visual_feedback", style != FeedbackManager.VisualStyle.NONE)
            .apply()
    }

    fun isSoundEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_sound_enabled", false)

    fun setSoundEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_sound_enabled", enabled).apply()
    }

    fun getSoundVolumePercent(context: Context): Int =
        prefs(context).getInt("ime_sound_volume", 55).coerceIn(0, 100)

    fun setSoundVolumePercent(context: Context, pct: Int) {
        prefs(context).edit().putInt("ime_sound_volume", pct.coerceIn(0, 100)).apply()
    }

    /** Durata apăsării prelungite pentru diacritice (180..500 ms, implicit 260 ms). */
    fun getLongPressDelayMs(context: Context): Long =
        prefs(context).getLong("ime_long_press_ms", 260L).coerceIn(180L, 500L)

    fun setLongPressDelayMs(context: Context, ms: Long) {
        prefs(context).edit().putLong("ime_long_press_ms", ms.coerceIn(180L, 500L)).apply()
    }

    /** Mod Contrast Ridicat (accesibilitate). */
    fun isHighContrastEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_high_contrast", false)

    fun setHighContrastEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_high_contrast", enabled).apply()
    }

    /** Majuscule automate la început de propoziție (dezactivabil). */
    fun isAutoCapEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_auto_cap", true)

    fun setAutoCapEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_auto_cap", enabled).apply()
    }

    /** Dublu-spațiu -> '. ' (dezactivabil). */
    fun isDoubleSpacePeriodEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_double_space_period", true)

    fun setDoubleSpacePeriodEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_double_space_period", enabled).apply()
    }

    /** Comportament glisare pe bara de spațiu: CURSOR / LANGUAGE / OFF. */
    fun getSpaceSwipeMode(context: Context): String =
        prefs(context).getString("ime_space_swipe_mode", "CURSOR") ?: "CURSOR"

    fun setSpaceSwipeMode(context: Context, mode: String) {
        prefs(context).edit().putString("ime_space_swipe_mode", mode).apply()
    }

    /** Mod Economisire Baterie (oprește animațiile și vibrațiile neesențiale). */
    fun isBatterySaverEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_battery_saver", false)

    fun setBatterySaverEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_battery_saver", enabled).apply()
    }

    /** Resetează doar personalizarea tastaturii (păstrează modelele locale descărcate!). */
    fun resetPersonalization(context: Context) {
        val activeModel = getActiveModelId(context)
        prefs(context).edit()
            .remove("theme_mode")
            .remove("ime_compact_on_dictate")
            .remove("ime_haptic")
            .remove("ime_haptic_level")
            .remove("ime_visual_feedback")
            .remove("ime_visual_style")
            .remove("ime_sound_enabled")
            .remove("ime_sound_volume")
            .remove("ime_long_press_ms")
            .remove("ime_high_contrast")
            .remove("ime_auto_cap")
            .remove("ime_double_space_period")
            .remove("ime_space_swipe_mode")
            .remove("ime_battery_saver")
            .remove("ime_number_row")
            .remove("ime_diacritics_row")
            .remove("ime_show_suggestions")
            .remove("ime_show_toolbar")
            .remove("ime_tb_emoji")
            .remove("ime_tb_clipboard")
            .remove("ime_tb_cursor")
            .remove("ime_tb_numpad")
            .remove("ime_tb_undo")
            .remove("ime_glide")
            .remove("ime_autocorrect")
            .remove("ime_incognito")
            .remove("ime_scale_pct")
            .remove("ime_layout")
            .remove("ime_view_mode")
            .remove("ime_preset")
            .apply()
        if (activeModel != null) setActiveModelId(context, activeModel)
        applyTheme(context)
    }

    fun isNumberRowEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_number_row", false)

    fun setNumberRowEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_number_row", enabled).apply()
    }

    /** Rând separat de diacritice (OPȚIONAL, implicit dezactivat — diacriticele sunt direct pe A/I/S/T!). */
    fun isDiacriticsRowEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_diacritics_row", false)

    fun setDiacriticsRowEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_diacritics_row", enabled).apply()
    }

    /** Bara de sugestii/predicții (opțională și independentă). */
    fun isSuggestionsBarEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_show_suggestions", true)

    fun setSuggestionsBarEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_show_suggestions", enabled).apply()
    }

    /** Bara de instrumente de deasupra literelor (opțională — butonul 🎤 rămâne permanent accesibil!). */
    fun isToolbarEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_show_toolbar", true)

    fun setToolbarEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_show_toolbar", enabled).apply()
    }

    fun isToolbarEmojiEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_tb_emoji", true)

    fun setToolbarEmojiEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_tb_emoji", enabled).apply()
    }

    fun isToolbarClipboardEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_tb_clipboard", true)

    fun setToolbarClipboardEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_tb_clipboard", enabled).apply()
    }

    fun isToolbarCursorEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_tb_cursor", true)

    fun setToolbarCursorEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_tb_cursor", enabled).apply()
    }

    fun isToolbarNumpadEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_tb_numpad", true)

    fun setToolbarNumpadEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_tb_numpad", enabled).apply()
    }

    fun isToolbarUndoEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_tb_undo", true)

    fun setToolbarUndoEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_tb_undo", enabled).apply()
    }

    /** Feedback vizual discret la apăsarea tastelor (configurabil). */
    fun isVisualKeyFeedbackEnabled(context: Context): Boolean =
        prefs(context).getBoolean("ime_visual_feedback", true)

    fun setVisualKeyFeedbackEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("ime_visual_feedback", enabled).apply()
    }

    fun getErgonomicPreset(context: Context): KeyboardState.ErgonomicPreset {
        val raw = prefs(context).getString("ime_preset", KeyboardState.ErgonomicPreset.CUSTOM.name)
        return KeyboardState.ErgonomicPreset.entries.firstOrNull { it.name == raw }
            ?: KeyboardState.ErgonomicPreset.CUSTOM
    }

    fun setErgonomicPresetLabel(context: Context, preset: KeyboardState.ErgonomicPreset) {
        prefs(context).edit().putString("ime_preset", preset.name).apply()
    }

    /** Aplică instant unul dintre preseturile ergonomice (Simplă / Completă / O mână / Compactă). */
    fun applyErgonomicPreset(context: Context, preset: KeyboardState.ErgonomicPreset) {
        val ed = prefs(context).edit().putString("ime_preset", preset.name)
        when (preset) {
            KeyboardState.ErgonomicPreset.SIMPLE -> {
                ed.putBoolean("ime_number_row", false)
                    .putBoolean("ime_diacritics_row", false)
                    .putBoolean("ime_show_suggestions", false)
                    .putBoolean("ime_show_toolbar", false)
                    .putInt("ime_scale_pct", 100)
                    .putString("ime_view_mode", KeyboardState.ViewMode.FULL.name)
            }
            KeyboardState.ErgonomicPreset.FULL -> {
                ed.putBoolean("ime_number_row", true)
                    .putBoolean("ime_diacritics_row", false)
                    .putBoolean("ime_show_suggestions", true)
                    .putBoolean("ime_show_toolbar", true)
                    .putBoolean("ime_tb_emoji", true)
                    .putBoolean("ime_tb_clipboard", true)
                    .putBoolean("ime_tb_cursor", true)
                    .putBoolean("ime_tb_numpad", true)
                    .putBoolean("ime_tb_undo", true)
                    .putInt("ime_scale_pct", 100)
                    .putString("ime_view_mode", KeyboardState.ViewMode.FULL.name)
            }
            KeyboardState.ErgonomicPreset.ONE_HANDED -> {
                ed.putBoolean("ime_number_row", false)
                    .putBoolean("ime_diacritics_row", false)
                    .putBoolean("ime_show_suggestions", true)
                    .putBoolean("ime_show_toolbar", true)
                    .putInt("ime_scale_pct", 95)
                    .putString("ime_view_mode", KeyboardState.ViewMode.ONE_HANDED_RIGHT.name)
            }
            KeyboardState.ErgonomicPreset.COMPACT -> {
                ed.putBoolean("ime_number_row", false)
                    .putBoolean("ime_diacritics_row", false)
                    .putBoolean("ime_show_suggestions", true)
                    .putBoolean("ime_show_toolbar", true)
                    .putBoolean("ime_tb_undo", false)
                    .putInt("ime_scale_pct", 85)
                    .putString("ime_view_mode", KeyboardState.ViewMode.FULL.name)
            }
            KeyboardState.ErgonomicPreset.CUSTOM -> {
                // Păstrează setările individuale curente
            }
        }
        ed.apply()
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
