package com.dted.android

import android.animation.ValueAnimator
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.drawable.Drawable
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Stilizare optică Liquid Glass (stil iOS 26 / Apple) pentru tastatura D&Ted:
 * - Corp de sticlă translucidă cu gradient multi-strat
 * - Reflexie speculară Fresnel curbată pe marginea superioară (menisc luminos)
 * - Irizație prismatică de lumină (SweepGradient cromatic pe conturul teșit:
 *   alb-perlă → cyan → lavandă/roz → auriu cald → gheață, ca refracția reală în sticlă)
 * - Reflexie caustică fină la baza tastei + sclipire lichidă la apăsare (state_pressed)
 */
object KeyboardThemeStyler {

    const val STYLE_STANDARD = "standard"
    const val STYLE_GLASS_HALLMARK = "glass_hallmark"
    const val STYLE_GLASS_DARK = "glass_dark"
    const val STYLE_GLASS_LIGHT = "glass_light"
    const val STYLE_GLASS_SAPPHIRE = "glass_sapphire"

    data class GlassPalette(
        val rootTop: Int,
        val rootMid: Int,
        val rootBottom: Int,
        val rootTopRim: Int,
        val keyTop: Int,
        val keyMid: Int,
        val keyBottom: Int,
        val actionTop: Int,
        val actionMid: Int,
        val actionBottom: Int,
        val accentTop: Int,
        val accentMid: Int,
        val accentBottom: Int,
        val reviewTop: Int,
        val reviewMid: Int,
        val reviewBottom: Int,
        val specularTop: Int,
        val causticBottom: Int,
        val pressedGlow: Int,
        val iridescenceColors: IntArray,
        val textColor: Int,
        val mutedTextColor: Int,
        val onAccentTextColor: Int,
        val shadowAlpha: Int,
    )

    fun paletteFor(style: String, isDark: Boolean = true): GlassPalette? = when (style) {
        STYLE_GLASS_HALLMARK -> if (isDark) {
            // Paleta caldă Hallmark Întunecat (#1D1C1A / #2B2926 / #D9A066) cu optică Liquid Glass + irizații prismatice
            GlassPalette(
                rootTop = Color.parseColor("#ED1D1C1A"),
                rootMid = Color.parseColor("#EA24221F"),
                rootBottom = Color.parseColor("#F2171614"),
                rootTopRim = Color.parseColor("#88F0D2A8"),
                keyTop = Color.parseColor("#44524B42"),
                keyMid = Color.parseColor("#2E3B362F"),
                keyBottom = Color.parseColor("#382B2926"),
                actionTop = Color.parseColor("#363E3A34"),
                actionMid = Color.parseColor("#242B2824"),
                actionBottom = Color.parseColor("#3022201D"),
                accentTop = Color.parseColor("#F2E8B982"),
                accentMid = Color.parseColor("#E6D9A066"),
                accentBottom = Color.parseColor("#DCBE844A"),
                reviewTop = Color.parseColor("#404A443C"),
                reviewMid = Color.parseColor("#2A332F29"),
                reviewBottom = Color.parseColor("#34262422"),
                specularTop = Color.parseColor("#78FFF6E8"),
                causticBottom = Color.parseColor("#48E8B982"),
                pressedGlow = Color.parseColor("#60FFEAD0"),
                iridescenceColors = intArrayOf(
                    Color.parseColor("#CCFFF8ED"), // perlă caldă
                    Color.parseColor("#9CFDE68A"), // auriu Hallmark
                    Color.parseColor("#8867E8F9"), // cyan prismatic
                    Color.parseColor("#84D8B4FE"), // lavandă fină
                    Color.parseColor("#8CFDA4AF"), // roz-șampanie
                    Color.parseColor("#A4F0B97A"), // chihlimbar
                    Color.parseColor("#CCFFF8ED"),
                ),
                textColor = Color.parseColor("#E9E4DA"),
                mutedTextColor = Color.parseColor("#B5ADA0"),
                onAccentTextColor = Color.parseColor("#1D1C1A"),
                shadowAlpha = 72,
            )
        } else {
            // Paleta caldă Hallmark Luminos (#F6F4EF / #FFFDF8 / #8A5A2B) cu optică Liquid Glass + irizații prismatice
            GlassPalette(
                rootTop = Color.parseColor("#EEF6F4EF"),
                rootMid = Color.parseColor("#EAECE8DF"),
                rootBottom = Color.parseColor("#F0E5DFD3"),
                rootTopRim = Color.parseColor("#E0FFFDF8"),
                keyTop = Color.parseColor("#F5FFFDF8"),
                keyMid = Color.parseColor("#DCF8F4EB"),
                keyBottom = Color.parseColor("#E4EFE9DC"),
                actionTop = Color.parseColor("#E0ECE6DA"),
                actionMid = Color.parseColor("#C8E2DACB"),
                actionBottom = Color.parseColor("#D4D9D0BE"),
                accentTop = Color.parseColor("#F0A67240"),
                accentMid = Color.parseColor("#E68A5A2B"),
                accentBottom = Color.parseColor("#DC734921"),
                reviewTop = Color.parseColor("#F2FFFDF8"),
                reviewMid = Color.parseColor("#E0F6F2E8"),
                reviewBottom = Color.parseColor("#E6ECE6D8"),
                specularTop = Color.parseColor("#D6FFFFFF"),
                causticBottom = Color.parseColor("#4CD9A066"),
                pressedGlow = Color.parseColor("#78FFFDF8"),
                iridescenceColors = intArrayOf(
                    Color.parseColor("#FAFFFDF8"), // cristal cald
                    Color.parseColor("#A8F59E0B"), // auriu cald
                    Color.parseColor("#9838BDF8"), // cyan irizat
                    Color.parseColor("#94A78BFA"), // lavandă opal
                    Color.parseColor("#98FB7185"), // roz-perlă
                    Color.parseColor("#A4D9A066"), // bronz Hallmark
                    Color.parseColor("#FAFFFDF8"),
                ),
                textColor = Color.parseColor("#2A2723"),
                mutedTextColor = Color.parseColor("#645D55"),
                onAccentTextColor = Color.parseColor("#FFFFFF"),
                shadowAlpha = 30,
            )
        }

        STYLE_GLASS_DARK -> GlassPalette(
            rootTop = Color.parseColor("#EB0D111A"),
            rootMid = Color.parseColor("#E8131926"),
            rootBottom = Color.parseColor("#F00A0D14"),
            rootTopRim = Color.parseColor("#66E8F4FF"),
            keyTop = Color.parseColor("#42FFFFFF"),
            keyMid = Color.parseColor("#1EDCE8FF"),
            keyBottom = Color.parseColor("#2A9CC0FF"),
            actionTop = Color.parseColor("#2EE6EEFF"),
            actionMid = Color.parseColor("#14A8B8D8"),
            actionBottom = Color.parseColor("#227A90B8"),
            accentTop = Color.parseColor("#F0F2C38B"),
            accentMid = Color.parseColor("#E0D99B58"),
            accentBottom = Color.parseColor("#D6BC7B3E"),
            reviewTop = Color.parseColor("#3AF0F7FF"),
            reviewMid = Color.parseColor("#1EC8DDF8"),
            reviewBottom = Color.parseColor("#2C89B4F8"),
            specularTop = Color.parseColor("#78FFFFFF"),
            causticBottom = Color.parseColor("#3893E5FF"),
            pressedGlow = Color.parseColor("#55FFFFFF"),
            iridescenceColors = intArrayOf(
                Color.parseColor("#B8FFFFFF"), // sus-stânga: reflexie albă pură
                Color.parseColor("#8C67E8F9"), // cyan prismatic
                Color.parseColor("#78C084FC"), // violet-lavandă
                Color.parseColor("#80FDA4AF"), // roz-perlă cald
                Color.parseColor("#8CFDE68A"), // auriu-șampanie
                Color.parseColor("#8893C5FD"), // albastru-gheață
                Color.parseColor("#B8FFFFFF"), // închidere ciclu
            ),
            textColor = Color.parseColor("#F8FAFC"),
            mutedTextColor = Color.parseColor("#CBD5E1"),
            onAccentTextColor = Color.parseColor("#14120F"),
            shadowAlpha = 70,
        )

        STYLE_GLASS_LIGHT -> GlassPalette(
            rootTop = Color.parseColor("#EAE6EEF8"),
            rootMid = Color.parseColor("#E4DCE6F4"),
            rootBottom = Color.parseColor("#ECD2DFEF"),
            rootTopRim = Color.parseColor("#D8FFFFFF"),
            keyTop = Color.parseColor("#F4FFFFFF"),
            keyMid = Color.parseColor("#D6F2F7FF"),
            keyBottom = Color.parseColor("#E0E3EEFF"),
            actionTop = Color.parseColor("#D8E6EFFB"),
            actionMid = Color.parseColor("#BDD6E3F4"),
            actionBottom = Color.parseColor("#C8C7D9EF"),
            accentTop = Color.parseColor("#F5F0BC7E"),
            accentMid = Color.parseColor("#E8DC9D56"),
            accentBottom = Color.parseColor("#DFC78440"),
            reviewTop = Color.parseColor("#F2FFFFFF"),
            reviewMid = Color.parseColor("#DCF0F6FF"),
            reviewBottom = Color.parseColor("#E4E2EEFF"),
            specularTop = Color.parseColor("#CCFFFFFF"),
            causticBottom = Color.parseColor("#487DD3FC"),
            pressedGlow = Color.parseColor("#70FFFFFF"),
            iridescenceColors = intArrayOf(
                Color.parseColor("#FAFFFFFF"), // alb cristal
                Color.parseColor("#A838BDF8"), // cyan irizat
                Color.parseColor("#98A78BFA"), // lavandă fină
                Color.parseColor("#98F472B6"), // roz opal
                Color.parseColor("#A0FBBF24"), // auriu prismatic
                Color.parseColor("#A860A5FA"), // azur
                Color.parseColor("#FAFFFFFF"),
            ),
            textColor = Color.parseColor("#0F172A"),
            mutedTextColor = Color.parseColor("#475569"),
            onAccentTextColor = Color.parseColor("#14120F"),
            shadowAlpha = 32,
        )

        STYLE_GLASS_SAPPHIRE -> GlassPalette(
            rootTop = Color.parseColor("#EC071226"),
            rootMid = Color.parseColor("#EA0C1E3D"),
            rootBottom = Color.parseColor("#F2060E1F"),
            rootTopRim = Color.parseColor("#887DD3FC"),
            keyTop = Color.parseColor("#4A7DD3FC"),
            keyMid = Color.parseColor("#223B82F6"),
            keyBottom = Color.parseColor("#321D4ED8"),
            actionTop = Color.parseColor("#3638BDF8"),
            actionMid = Color.parseColor("#1A1E40AF"),
            actionBottom = Color.parseColor("#28172554"),
            accentTop = Color.parseColor("#F07DD3FC"),
            accentMid = Color.parseColor("#E438BDF8"),
            accentBottom = Color.parseColor("#DC0284C7"),
            reviewTop = Color.parseColor("#4260A5FA"),
            reviewMid = Color.parseColor("#242563EB"),
            reviewBottom = Color.parseColor("#321E3A8A"),
            specularTop = Color.parseColor("#8AE0F2FE"),
            causticBottom = Color.parseColor("#5238BDF8"),
            pressedGlow = Color.parseColor("#66BAE6FD"),
            iridescenceColors = intArrayOf(
                Color.parseColor("#CCE0F2FE"), // alb-gheață
                Color.parseColor("#B022D3EE"), // cyan electric
                Color.parseColor("#98818CF8"), // indigo-violet
                Color.parseColor("#8CE879F9"), // magenta-iris
                Color.parseColor("#9838BDF8"), // safir deschis
                Color.parseColor("#B0A5F3FC"), // cristal acvamarin
                Color.parseColor("#CCE0F2FE"),
            ),
            textColor = Color.parseColor("#F0F9FF"),
            mutedTextColor = Color.parseColor("#BAE6FD"),
            onAccentTextColor = Color.parseColor("#06101E"),
            shadowAlpha = 85,
        )

        else -> null
    }

    /**
     * Drawable optic real pentru fiecare tastă / bară Liquid Glass:
     * - Umbră fină de profunzime sub sticlă
     * - Corp translucid cu gradient vertical în 3 puncte
     * - Menisc specular curbat în partea superioară (reflexia de lentilă iOS 26)
     * - Caustică luminoasă la baza inferioară
     * - Contur prismatic irizat (SweepGradient) care simulează dispersia luminii pe marginea teșită
     * - Sclipire radială lichidă la apăsare (state_pressed)
     */
    class LiquidGlassDrawable(
        private val topColor: Int,
        private val midColor: Int,
        private val bottomColor: Int,
        private val specularTop: Int,
        private val causticBottom: Int,
        private val pressedGlow: Int,
        private val iridescenceColors: IntArray,
        private val radiusPx: Float,
        private val strokePx: Float,
        private val shadowAlpha: Int,
    ) : Drawable() {

        private val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val specularPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val causticPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = strokePx
        }
        private val innerBevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (strokePx * 0.65f).coerceAtLeast(1f)
        }
        private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(shadowAlpha, 0, 0, 0)
        }
        private val pressedPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val rimMatrix = Matrix()
        private var rimShader: SweepGradient? = null

        private val rect = RectF()
        private val shadowRect = RectF()
        private val innerRect = RectF()
        private val specularRect = RectF()
        private val clipPath = Path()
        private var isPressedState = false
        private var prismAngleDeg = -35f
        private var iridescenceBoost = 0f
        private var sheenProgress = -1f
        private var releaseAnimator: ValueAnimator? = null

        fun triggerPressIridescence() {
            releaseAnimator?.cancel()
            isPressedState = true
            iridescenceBoost = 1f
            prismAngleDeg = 45f
            sheenProgress = 0.18f
            updateRimMatrix()
            invalidateSelf()
        }

        fun triggerReleaseIridescence() {
            isPressedState = false
            releaseAnimator?.cancel()
            val startAngle = prismAngleDeg
            releaseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 340L
                interpolator = DecelerateInterpolator()
                addUpdateListener { anim ->
                    val t = anim.animatedValue as Float
                    prismAngleDeg = startAngle + t * 145f
                    iridescenceBoost = (1f - t).coerceIn(0f, 1f)
                    sheenProgress = if (t < 0.98f) (0.15f + t * 1.15f) else -1f
                    updateRimMatrix()
                    invalidateSelf()
                }
                start()
            }
        }

        fun triggerTapIridescence() {
            triggerPressIridescence()
            triggerReleaseIridescence()
        }

        private fun updateRimMatrix() {
            val shader = rimShader ?: return
            if (rect.isEmpty) return
            rimMatrix.reset()
            rimMatrix.setRotate(prismAngleDeg, rect.centerX(), rect.centerY())
            shader.setLocalMatrix(rimMatrix)
        }

        override fun isStateful(): Boolean = true

        override fun onStateChange(state: IntArray): Boolean {
            val pressed = state.contains(android.R.attr.state_pressed)
            if (pressed != isPressedState) {
                if (pressed) triggerPressIridescence() else triggerReleaseIridescence()
                return true
            }
            return false
        }

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return

            val inset = strokePx * 0.6f
            rect.set(
                bounds.left + inset,
                bounds.top + inset,
                bounds.right - inset,
                bounds.bottom - inset - (strokePx * 0.6f),
            )
            shadowRect.set(
                rect.left + strokePx * 0.3f,
                rect.top + strokePx * 1.1f,
                rect.right - strokePx * 0.3f,
                rect.bottom + strokePx * 1.1f,
            )
            innerRect.set(
                rect.left + strokePx * 0.9f,
                rect.top + strokePx * 0.9f,
                rect.right - strokePx * 0.9f,
                rect.bottom - strokePx * 0.9f,
            )
            specularRect.set(
                rect.left + strokePx,
                rect.top + strokePx * 0.5f,
                rect.right - strokePx,
                rect.top + h * 0.46f,
            )

            clipPath.reset()
            clipPath.addRoundRect(rect, radiusPx, radiusPx, Path.Direction.CW)

            // 1. Corp de sticlă translucidă (3-stop vertical)
            bodyPaint.shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                intArrayOf(topColor, midColor, bottomColor),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP,
            )

            // 2. Reflexie speculară Fresnel curbată în partea de sus (menisc luminos)
            specularPaint.shader = LinearGradient(
                specularRect.left, specularRect.top, specularRect.left, specularRect.bottom,
                intArrayOf(specularTop, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )

            // 3. Caustică luminoasă la baza tastei (lumină refractată adunată jos)
            causticPaint.shader = RadialGradient(
                rect.centerX(), rect.bottom, (w * 0.65f).coerceAtLeast(1f),
                intArrayOf(causticBottom, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )

            // 4. Irizație prismatică de lumină pe conturul exterior (SweepGradient rotativ)
            val positions = FloatArray(iridescenceColors.size) { i ->
                i.toFloat() / (iridescenceColors.size - 1).coerceAtLeast(1)
            }
            val sweep = SweepGradient(rect.centerX(), rect.centerY(), iridescenceColors, positions)
            rimShader = sweep
            rimPaint.shader = sweep
            updateRimMatrix()

            // 5. Dublu-contur interior (efect optic de lentilă teșită)
            innerBevelPaint.shader = LinearGradient(
                innerRect.left, innerRect.top, innerRect.right, innerRect.bottom,
                intArrayOf(specularTop, Color.TRANSPARENT, causticBottom),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP,
            )

            // 6. Sclipire lichidă la apăsare
            pressedPaint.shader = RadialGradient(
                rect.centerX(), rect.centerY(), (maxOf(w, h) * 0.78f).coerceAtLeast(1f),
                intArrayOf(pressedGlow, causticBottom, Color.TRANSPARENT),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }

        override fun draw(canvas: Canvas) {
            if (rect.isEmpty) return
            // Umbră discretă sub lentilă
            canvas.drawRoundRect(shadowRect, radiusPx, radiusPx, shadowPaint)

            // Corp + reflexii tăiate curat în forma tastei
            canvas.save()
            canvas.clipPath(clipPath)
            canvas.drawRoundRect(rect, radiusPx, radiusPx, bodyPaint)
            canvas.drawRoundRect(specularRect, radiusPx * 0.85f, radiusPx * 0.85f, specularPaint)
            canvas.drawRect(rect, causticPaint)
            if (isPressedState || iridescenceBoost > 0.02f) {
                pressedPaint.alpha = ((if (isPressedState) 1f else iridescenceBoost * 0.85f) * 255).toInt().coerceIn(0, 255)
                canvas.drawRect(rect, pressedPaint)
            }
            if (sheenProgress in 0f..1.3f && iridescenceBoost > 0.02f) {
                val w = rect.width()
                val h = rect.height()
                val bandCenterX = rect.left + (sheenProgress - 0.15f) * (w * 1.35f)
                val bandW = (w * 0.65f).coerceAtLeast(16f)
                sheenPaint.shader = LinearGradient(
                    bandCenterX - bandW, rect.top,
                    bandCenterX + bandW, rect.bottom,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb((125 * iridescenceBoost).toInt(), 103, 232, 249), // cyan
                        Color.argb((190 * iridescenceBoost).toInt(), 255, 255, 255), // pearl-white
                        Color.argb((130 * iridescenceBoost).toInt(), 192, 132, 252), // violet
                        Color.argb((125 * iridescenceBoost).toInt(), 253, 164, 175), // rose
                        Color.argb((115 * iridescenceBoost).toInt(), 253, 230, 138), // gold
                        Color.TRANSPARENT,
                    ),
                    floatArrayOf(0f, 0.2f, 0.42f, 0.58f, 0.74f, 0.88f, 1f),
                    Shader.TileMode.CLAMP,
                )
                canvas.drawRect(rect, sheenPaint)
            }
            canvas.restore()

            // Contur interior subtil + contur exterior cu irizații prismatice intensificate la atingere
            canvas.drawRoundRect(innerRect, (radiusPx - strokePx).coerceAtLeast(2f), (radiusPx - strokePx).coerceAtLeast(2f), innerBevelPaint)
            rimPaint.strokeWidth = strokePx * (1f + iridescenceBoost * 0.75f)
            canvas.drawRoundRect(rect, radiusPx, radiusPx, rimPaint)
        }

        override fun setAlpha(alpha: Int) {
            bodyPaint.alpha = alpha
            rimPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            bodyPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    /**
     * Fundalul de sticlă lichidă al întregii tastaturi: gradient atmosferic + reflexie prismatică pe muchia superioară.
     */
    class LiquidGlassPanelDrawable(
        private val palette: GlassPalette,
        private val density: Float,
    ) : Drawable() {

        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val topRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (1.25f * density).coerceAtLeast(1.5f)
        }

        override fun onBoundsChange(bounds: Rect) {
            super.onBoundsChange(bounds)
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return

            bgPaint.shader = LinearGradient(
                0f, 0f, w * 0.25f, h,
                intArrayOf(palette.rootTop, palette.rootMid, palette.rootBottom),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
            // Halo difuz prismatic în partea de sus a tastaturii
            topGlowPaint.shader = RadialGradient(
                w * 0.5f, 0f, w * 0.65f,
                intArrayOf(palette.causticBottom, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP,
            )
            // Linie superioară cu irizație de lumină
            topRimPaint.shader = LinearGradient(
                0f, 0f, w, 0f,
                palette.iridescenceColors,
                null,
                Shader.TileMode.CLAMP,
            )
        }

        override fun draw(canvas: Canvas) {
            val b = bounds
            canvas.drawRect(b, bgPaint)
            canvas.drawRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.top + 36f * density, topGlowPaint)
            val y = b.top + topRimPaint.strokeWidth * 0.5f
            canvas.drawLine(b.left.toFloat(), y, b.right.toFloat(), y, topRimPaint)
        }

        override fun setAlpha(alpha: Int) {
            bgPaint.alpha = alpha
        }

        override fun setColorFilter(colorFilter: ColorFilter?) {
            bgPaint.colorFilter = colorFilter
        }

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    private fun makeGlassKeyDrawable(
        p: GlassPalette,
        top: Int,
        mid: Int,
        bottom: Int,
        radiusDp: Float,
        density: Float,
    ): Drawable = LiquidGlassDrawable(
        topColor = top,
        midColor = mid,
        bottomColor = bottom,
        specularTop = p.specularTop,
        causticBottom = p.causticBottom,
        pressedGlow = p.pressedGlow,
        iridescenceColors = p.iridescenceColors,
        radiusPx = radiusDp * density,
        strokePx = (1.15f * density).coerceAtLeast(1.5f),
        shadowAlpha = p.shadowAlpha,
    )

    private fun isNightMode(view: View): Boolean =
        (view.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES

    fun applyToKeyboardRoot(root: View, style: String, accentIds: Set<Int>, actionIds: Set<Int>, reviewBarId: Int) {
        val p = paletteFor(style, isNightMode(root)) ?: return
        val density = root.resources.displayMetrics.density
        root.background = LiquidGlassPanelDrawable(p, density)
        applyRecursive(root, p, density, accentIds, actionIds, reviewBarId)
    }

    fun applySingleButton(tv: TextView, style: String, isAccent: Boolean, isAction: Boolean) {
        val p = paletteFor(style, isNightMode(tv)) ?: return
        val density = tv.resources.displayMetrics.density
        when {
            isAccent -> {
                tv.background = makeGlassKeyDrawable(p, p.accentTop, p.accentMid, p.accentBottom, 11f, density)
                tv.setTextColor(p.onAccentTextColor)
            }
            isAction -> {
                tv.background = makeGlassKeyDrawable(p, p.actionTop, p.actionMid, p.actionBottom, 10f, density)
                tv.setTextColor(p.textColor)
            }
            else -> {
                tv.background = makeGlassKeyDrawable(p, p.keyTop, p.keyMid, p.keyBottom, 10f, density)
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
            view.background = makeGlassKeyDrawable(p, p.reviewTop, p.reviewMid, p.reviewBottom, 12f, density)
        } else if (view is FrameLayout && view.background != null) {
            view.background = makeGlassKeyDrawable(p, p.keyTop, p.keyMid, p.keyBottom, 10f, density)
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
                    view.background = makeGlassKeyDrawable(p, p.accentTop, p.accentMid, p.accentBottom, 11f, density)
                    view.setTextColor(p.onAccentTextColor)
                }
                in actionIds -> {
                    view.background = makeGlassKeyDrawable(p, p.actionTop, p.actionMid, p.actionBottom, 10f, density)
                    view.setTextColor(p.textColor)
                }
                R.id.keySpace -> {
                    view.background = makeGlassKeyDrawable(p, p.keyTop, p.keyMid, p.keyBottom, 10f, density)
                    view.setTextColor(p.mutedTextColor)
                }
                else -> {
                    view.background = makeGlassKeyDrawable(p, p.keyTop, p.keyMid, p.keyBottom, 10f, density)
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
            // Permite tastelor Liquid Glass să facă bounce elastic deasupra rândurilor fără tăiere (clipping)
            view.clipChildren = false
            view.clipToPadding = false
            for (i in 0 until view.childCount) {
                applyRecursive(view.getChildAt(i), p, density, accentIds, actionIds, reviewBarId)
            }
        }
    }
}
