package com.dted.android

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Stilizare vizuală Liquid Glass (iOS 26 / VisionOS) pentru tastatura D&Ted:
 * - Standard (opac cald editorial — implicit)
 * - Liquid Glass Întunecat (obsidian translucid + reflexie speculară fină)
 * - Liquid Glass Luminos (perlă translucidă + margine albă speculară)
 * - Liquid Glass Safir (albastru-safir translucid + accent cyan-cer)
 */
object KeyboardThemeStyler {

    const val STYLE_STANDARD = "standard"
    const val STYLE_GLASS_DARK = "glass_dark"
    const val STYLE_GLASS_LIGHT = "glass_light"
    const val STYLE_GLASS_SAPPHIRE = "glass_sapphire"

    data class GlassPalette(
        val rootBg: Int,
        val keyTop: Int,
        val keyBottom: Int,
        val keyStroke: Int,
        val actionTop: Int,
        val actionBottom: Int,
        val actionStroke: Int,
        val accentTop: Int,
        val accentBottom: Int,
        val accentStroke: Int,
        val reviewTop: Int,
        val reviewBottom: Int,
        val reviewStroke: Int,
        val textColor: Int,
        val mutedTextColor: Int,
        val onAccentTextColor: Int,
    )

    fun paletteFor(style: String): GlassPalette? = when (style) {
        STYLE_GLASS_DARK -> GlassPalette(
            rootBg = Color.parseColor("#E011141B"),
            keyTop = Color.parseColor("#33FFFFFF"),
            keyBottom = Color.parseColor("#16FFFFFF"),
            keyStroke = Color.parseColor("#44FFFFFF"),
            actionTop = Color.parseColor("#24FFFFFF"),
            actionBottom = Color.parseColor("#10FFFFFF"),
            actionStroke = Color.parseColor("#36FFFFFF"),
            accentTop = Color.parseColor("#E6E0B17A"),
            accentBottom = Color.parseColor("#D4C28E55"),
            accentStroke = Color.parseColor("#66FFF3E0"),
            reviewTop = Color.parseColor("#2EFFFFFF"),
            reviewBottom = Color.parseColor("#18FFFFFF"),
            reviewStroke = Color.parseColor("#48FFFFFF"),
            textColor = Color.parseColor("#F5F7FA"),
            mutedTextColor = Color.parseColor("#B8C0CC"),
            onAccentTextColor = Color.parseColor("#141413"),
        )
        STYLE_GLASS_LIGHT -> GlassPalette(
            rootBg = Color.parseColor("#E6E8EEF5"),
            keyTop = Color.parseColor("#EBFFFFFF"),
            keyBottom = Color.parseColor("#C7F1F5FA"),
            keyStroke = Color.parseColor("#FFFFFFFF"),
            actionTop = Color.parseColor("#C4DCE4EE"),
            actionBottom = Color.parseColor("#A8CED8E5"),
            actionStroke = Color.parseColor("#E6FFFFFF"),
            accentTop = Color.parseColor("#F0E0A86A"),
            accentBottom = Color.parseColor("#E0C98D4F"),
            accentStroke = Color.parseColor("#A6FFFFFF"),
            reviewTop = Color.parseColor("#E6FFFFFF"),
            reviewBottom = Color.parseColor("#CCF0F4FA"),
            reviewStroke = Color.parseColor("#FFFFFFFF"),
            textColor = Color.parseColor("#141820"),
            mutedTextColor = Color.parseColor("#4B5565"),
            onAccentTextColor = Color.parseColor("#141413"),
        )
        STYLE_GLASS_SAPPHIRE -> GlassPalette(
            rootBg = Color.parseColor("#E40B1528"),
            keyTop = Color.parseColor("#3460A5FA"),
            keyBottom = Color.parseColor("#183B82F6"),
            keyStroke = Color.parseColor("#527DD3FC"),
            actionTop = Color.parseColor("#2638BDF8"),
            actionBottom = Color.parseColor("#121D4ED8"),
            actionStroke = Color.parseColor("#4260A5FA"),
            accentTop = Color.parseColor("#E638BDF8"),
            accentBottom = Color.parseColor("#D40284C7"),
            accentStroke = Color.parseColor("#80E0F2FE"),
            reviewTop = Color.parseColor("#3038BDF8"),
            reviewBottom = Color.parseColor("#1A1E3A8A"),
            reviewStroke = Color.parseColor("#587DD3FC"),
            textColor = Color.parseColor("#F0F9FF"),
            mutedTextColor = Color.parseColor("#93C5FD"),
            onAccentTextColor = Color.parseColor("#08111E"),
        )
        else -> null
    }

    fun makeGlassDrawable(top: Int, bottom: Int, stroke: Int, radiusDp: Float, density: Float): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(top, bottom)).apply {
            cornerRadius = radiusDp * density
            setStroke((1f * density).toInt().coerceAtLeast(1), stroke)
        }

    fun applyToKeyboardRoot(root: View, style: String, accentIds: Set<Int>, actionIds: Set<Int>, reviewBarId: Int) {
        val p = paletteFor(style) ?: return
        val density = root.resources.displayMetrics.density
        root.setBackgroundColor(p.rootBg)
        applyRecursive(root, p, density, accentIds, actionIds, reviewBarId)
    }

    fun applySingleButton(tv: TextView, style: String, isAccent: Boolean, isAction: Boolean) {
        val p = paletteFor(style) ?: return
        val density = tv.resources.displayMetrics.density
        when {
            isAccent -> {
                tv.background = makeGlassDrawable(p.accentTop, p.accentBottom, p.accentStroke, 10f, density)
                tv.setTextColor(p.onAccentTextColor)
            }
            isAction -> {
                tv.background = makeGlassDrawable(p.actionTop, p.actionBottom, p.actionStroke, 10f, density)
                tv.setTextColor(p.textColor)
            }
            else -> {
                tv.background = makeGlassDrawable(p.keyTop, p.keyBottom, p.keyStroke, 9f, density)
                tv.setTextColor(p.textColor)
            }
        }
    }

    private fun applyRecursive(
        view: View,
        p: GlassPalette,
        density: Float,
        accentIds: Set<Int>,
        actionIds: Set<Int>,
        reviewBarId: Int,
    ) {
        if (view.id == reviewBarId) {
            view.background = makeGlassDrawable(p.reviewTop, p.reviewBottom, p.reviewStroke, 10f, density)
        } else if (view is FrameLayout && view.background != null) {
            view.background = makeGlassDrawable(p.keyTop, p.keyBottom, p.keyStroke, 9f, density)
            for (i in 0 until view.childCount) {
                val child = view.getChildAt(i)
                if (child is TextView) {
                    val isHint = child.textSize <= 11f * density
                    child.setTextColor(if (isHint) p.mutedTextColor else p.textColor)
                }
            }
            return
        } else if (view is TextView && view.background != null) {
            when (view.id) {
                in accentIds -> {
                    view.background = makeGlassDrawable(p.accentTop, p.accentBottom, p.accentStroke, 10f, density)
                    view.setTextColor(p.onAccentTextColor)
                }
                in actionIds -> {
                    view.background = makeGlassDrawable(p.actionTop, p.actionBottom, p.actionStroke, 10f, density)
                    view.setTextColor(p.textColor)
                }
                R.id.keySpace -> {
                    view.background = makeGlassDrawable(p.keyTop, p.keyBottom, p.keyStroke, 9f, density)
                    view.setTextColor(p.mutedTextColor)
                }
                else -> {
                    view.background = makeGlassDrawable(p.keyTop, p.keyBottom, p.keyStroke, 9f, density)
                    view.setTextColor(p.textColor)
                }
            }
        } else if (view is TextView) {
            if (view.id == R.id.txtReviewStatus) {
                view.setTextColor(p.textColor)
            } else if (view.textSize <= 11f * density) {
                view.setTextColor(p.mutedTextColor)
            }
        }
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) {
                applyRecursive(view.getChildAt(i), p, density, accentIds, actionIds, reviewBarId)
            }
        }
    }
}
