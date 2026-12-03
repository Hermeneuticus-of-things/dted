package com.dted.android

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.TypedValue
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.content.ContextCompat

/**
 * Sistem modular cu 3 canale independente de confirmare la tastare:
 * 1. Haptic (dezactivat / discret / mediu / puternic + reacții distincte per acțiune)
 * 2. Vizual (Glow / Light Flash / Border Highlight / Ripple / Glass / Pop-up Preview / Dezactivat)
 * 3. Sonor (independent on/off + volum 0..100%)
 */
object FeedbackManager {

    enum class HapticLevel(val label: String, val durationMs: Long, val amplitude: Int) {
        OFF("Dezactivat", 0L, 0),
        LIGHT("Discretă", 10L, 65),
        MEDIUM("Medie", 20L, 130),
        STRONG("Puternică", 34L, 210),
    }

    enum class HapticEvent {
        KEY_TAP,
        LONG_PRESS,
        DIACRITIC_SELECT,
        DELETE,
        SUGGESTION_CONFIRM,
    }

    enum class VisualStyle(val label: String) {
        NONE("Dezactivat"),
        GLOW("Glow (lumină discretă)"),
        LIGHT_FLASH("Light Flash (iluminare scurtă)"),
        BORDER_HIGHLIGHT("Border Highlight (contur luminos)"),
        RIPPLE("Ripple (undă la atingere)"),
        GLASS("Glass (translucid + reflexie)"),
        POPUP_PREVIEW("Pop-up Preview (caracter mărit)"),
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var keyPreviewPopup: PopupWindow? = null

    fun performHaptic(context: Context, view: View?, event: HapticEvent) {
        if (DtedPrefs.isBatterySaverEnabled(context)) return
        val level = DtedPrefs.getHapticLevel(context)
        if (level == HapticLevel.OFF) return

        val vibrator = getVibrator(context)
        if (vibrator != null && vibrator.hasVibrator() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val (durMul, ampMul) = when (event) {
                HapticEvent.KEY_TAP -> 1.0f to 1.0f
                HapticEvent.DIACRITIC_SELECT -> 0.7f to 1.15f
                HapticEvent.LONG_PRESS -> 1.4f to 1.1f
                HapticEvent.DELETE -> 0.85f to 0.9f
                HapticEvent.SUGGESTION_CONFIRM -> 0.8f to 1.0f
            }
            val dur = (level.durationMs * durMul).toLong().coerceIn(5L, 50L)
            val amp = if (vibrator.hasAmplitudeControl()) {
                (level.amplitude * ampMul).toInt().coerceIn(1, 255)
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            try {
                vibrator.vibrate(VibrationEffect.createOneShot(dur, amp))
                return
            } catch (_: Exception) {
            }
        }

        // Fallback respectând setările de sistem Android
        val flag = when (event) {
            HapticEvent.LONG_PRESS -> HapticFeedbackConstants.LONG_PRESS
            HapticEvent.DIACRITIC_SELECT, HapticEvent.SUGGESTION_CONFIRM ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.KEYBOARD_TAP
            else -> HapticFeedbackConstants.KEYBOARD_TAP
        }
        view?.performHapticFeedback(flag)
    }

    fun performSound(context: Context, event: HapticEvent) {
        if (!DtedPrefs.isSoundEnabled(context)) return
        val volume = DtedPrefs.getSoundVolumePercent(context) / 100f
        if (volume <= 0.01f) return
        val am = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return
        val effect = when (event) {
            HapticEvent.DELETE -> AudioManager.FX_KEYPRESS_DELETE
            HapticEvent.SUGGESTION_CONFIRM -> AudioManager.FX_KEYPRESS_SPACEBAR
            else -> AudioManager.FX_KEYPRESS_STANDARD
        }
        try {
            am.playSoundEffect(effect, volume)
        } catch (_: Exception) {
        }
    }

    fun onKeyPressVisual(context: Context, keyView: View, rootView: View?, label: String) {
        if (DtedPrefs.isBatterySaverEnabled(context)) return
        val glassDrawable = keyView.background as? KeyboardThemeStyler.LiquidGlassDrawable
        if (glassDrawable != null) {
            glassDrawable.triggerPressIridescence()
            val density = context.resources.displayMetrics.density
            val isWide = keyView.width > (110 * density)
            val targetSx = if (isWide) 1.05f else 1.15f
            val targetSy = if (isWide) 1.14f else 1.18f
            keyView.animate().cancel()
            keyView.animate()
                .scaleX(targetSx)
                .scaleY(targetSy)
                .translationY(-3.5f * density)
                .translationZ(10f * density)
                .setDuration(75L)
                .setInterpolator(OvershootInterpolator(2.2f))
                .start()
            if (DtedPrefs.getVisualStyle(context) == VisualStyle.POPUP_PREVIEW) {
                showKeyPreviewPopup(context, keyView, rootView, label)
            }
            return
        }
        val style = DtedPrefs.getVisualStyle(context)
        if (style == VisualStyle.NONE) return
        val accent = ContextCompat.getColor(context, R.color.dted_accent)
        val density = context.resources.displayMetrics.density

        when (style) {
            VisualStyle.GLOW -> {
                keyView.alpha = 0.88f
                keyView.background = makeStyledDrawable(
                    fillColor = blendColor(ContextCompat.getColor(context, R.color.dted_paper), accent, 0.28f),
                    strokeColor = accent,
                    strokePx = (1.5f * density).toInt().coerceAtLeast(2),
                    radiusPx = 8f * density,
                )
            }
            VisualStyle.LIGHT_FLASH -> {
                keyView.background = makeStyledDrawable(
                    fillColor = blendColor(ContextCompat.getColor(context, R.color.dted_paper), Color.WHITE, 0.35f),
                    strokeColor = Color.TRANSPARENT,
                    strokePx = 0,
                    radiusPx = 8f * density,
                )
            }
            VisualStyle.BORDER_HIGHLIGHT -> {
                keyView.background = makeStyledDrawable(
                    fillColor = ContextCompat.getColor(context, R.color.dted_paper),
                    strokeColor = accent,
                    strokePx = (2.2f * density).toInt().coerceAtLeast(3),
                    radiusPx = 8f * density,
                )
            }
            VisualStyle.RIPPLE -> {
                val base = makeStyledDrawable(
                    fillColor = ContextCompat.getColor(context, R.color.dted_paper),
                    strokeColor = Color.TRANSPARENT,
                    strokePx = 0,
                    radiusPx = 8f * density,
                )
                keyView.background = RippleDrawable(
                    ColorStateList.valueOf(Color.argb(95, Color.red(accent), Color.green(accent), Color.blue(accent))),
                    base,
                    null,
                )
                keyView.isPressed = true
            }
            VisualStyle.GLASS -> {
                keyView.background = makeStyledDrawable(
                    fillColor = Color.argb(150, Color.red(accent), Color.green(accent), Color.blue(accent)),
                    strokeColor = Color.argb(210, 255, 255, 255),
                    strokePx = (1.5f * density).toInt().coerceAtLeast(2),
                    radiusPx = 10f * density,
                )
            }
            VisualStyle.POPUP_PREVIEW -> {
                keyView.alpha = 0.80f
                showKeyPreviewPopup(context, keyView, rootView, label)
            }
            VisualStyle.NONE -> {}
        }
    }

    fun onKeyReleaseVisual(context: Context, keyView: View) {
        keyView.alpha = 1.0f
        keyView.isPressed = false
        val glassDrawable = keyView.background as? KeyboardThemeStyler.LiquidGlassDrawable
        if (glassDrawable != null) {
            glassDrawable.triggerReleaseIridescence()
            keyView.animate().cancel()
            // Revenire elastică tip picătură Liquid Glass (ușor squash sub 1.0x apoi bounce curat la 1.0x)
            keyView.animate()
                .scaleX(0.95f)
                .scaleY(0.94f)
                .translationY(0f)
                .translationZ(0f)
                .setDuration(80L)
                .withEndAction {
                    keyView.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(190L)
                        .setInterpolator(OvershootInterpolator(3.0f))
                        .start()
                }
                .start()
            dismissKeyPreviewPopup()
            return
        }
        val highContrast = DtedPrefs.isHighContrastEnabled(context)
        val style = DtedPrefs.getVisualStyle(context)
        if (highContrast) {
            val density = context.resources.displayMetrics.density
            keyView.background = makeStyledDrawable(
                fillColor = ContextCompat.getColor(context, R.color.dted_paper),
                strokeColor = ContextCompat.getColor(context, R.color.dted_text),
                strokePx = (1.5f * density).toInt().coerceAtLeast(2),
                radiusPx = 8f * density,
            )
        } else if (style == VisualStyle.GLASS) {
            val density = context.resources.displayMetrics.density
            val keyBg = ContextCompat.getColor(context, R.color.dted_paper)
            keyView.background = makeStyledDrawable(
                fillColor = Color.argb(205, Color.red(keyBg), Color.green(keyBg), Color.blue(keyBg)),
                strokeColor = Color.argb(75, 255, 255, 255),
                strokePx = (1f * density).toInt().coerceAtLeast(1),
                radiusPx = 10f * density,
            )
        } else {
            keyView.setBackgroundResource(R.drawable.bg_key_normal)
        }
        dismissKeyPreviewPopup()
    }

    fun animateLiquidGlassTapBounce(context: Context, keyView: View) {
        if (DtedPrefs.isBatterySaverEnabled(context)) return
        val glassDrawable = keyView.background as? KeyboardThemeStyler.LiquidGlassDrawable ?: return
        glassDrawable.triggerTapIridescence()
        val density = context.resources.displayMetrics.density
        val isWide = keyView.width > (110 * density)
        val targetSx = if (isWide) 1.05f else 1.13f
        val targetSy = if (isWide) 1.13f else 1.16f
        keyView.animate().cancel()
        keyView.animate()
            .scaleX(targetSx)
            .scaleY(targetSy)
            .translationY(-3f * density)
            .translationZ(8f * density)
            .setDuration(75L)
            .setInterpolator(OvershootInterpolator(2.0f))
            .withEndAction {
                keyView.animate()
                    .scaleX(0.95f)
                    .scaleY(0.94f)
                    .translationY(0f)
                    .translationZ(0f)
                    .setDuration(75L)
                    .withEndAction {
                        keyView.animate()
                            .scaleX(1f)
                            .scaleY(1f)
                            .setDuration(180L)
                            .setInterpolator(OvershootInterpolator(3.0f))
                            .start()
                    }
                    .start()
            }
            .start()
    }

    fun showKeyPreviewPopup(context: Context, anchor: View, rootView: View?, label: String) {
        if (label.isBlank()) return
        dismissKeyPreviewPopup()
        val density = context.resources.displayMetrics.density
        val glassStyle = DtedPrefs.getKeyboardStyle(context)
        val tv = TextView(context).apply {
            text = label
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
            if (glassStyle != KeyboardThemeStyler.STYLE_STANDARD) {
                KeyboardThemeStyler.applySingleButton(this, glassStyle, isAccent = false, isAction = false)
                (background as? KeyboardThemeStyler.LiquidGlassDrawable)?.triggerPressIridescence()
            } else {
                setTextColor(ContextCompat.getColor(context, R.color.dted_on_accent))
                setBackgroundResource(R.drawable.bg_key_accent)
            }
            val padH = (16 * density).toInt()
            val padV = (8 * density).toInt()
            setPadding(padH, padV, padH, padV)
            elevation = 10 * density
        }
        val popup = PopupWindow(
            tv,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            false,
        ).apply {
            isTouchable = false
            isClippingEnabled = true
        }
        tv.measure(
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        val loc = IntArray(2)
        anchor.getLocationInWindow(loc)
        val x = (loc[0] + (anchor.width - tv.measuredWidth) / 2).coerceAtLeast(4)
        val y = (loc[1] - tv.measuredHeight - (8 * density).toInt()).coerceAtLeast(4)
        try {
            popup.showAtLocation(rootView ?: anchor, Gravity.NO_GRAVITY, x, y)
            keyPreviewPopup = popup
        } catch (_: Exception) {
        }
    }

    fun dismissKeyPreviewPopup() {
        mainHandler.post {
            try {
                keyPreviewPopup?.dismiss()
            } catch (_: Exception) {
            }
            keyPreviewPopup = null
        }
    }

    private fun getVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun makeStyledDrawable(fillColor: Int, strokeColor: Int, strokePx: Int, radiusPx: Float): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(fillColor)
            if (strokePx > 0 && strokeColor != Color.TRANSPARENT) {
                setStroke(strokePx, strokeColor)
            }
        }

    private fun blendColor(base: Int, overlay: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(base) * inv + Color.red(overlay) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(base) * inv + Color.green(overlay) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(base) * inv + Color.blue(overlay) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
