package com.dted.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * Vumetru animat 60 fps pentru dictarea vocală D&Ted:
 * - [Mode.LISTENING]: respirație calmă aurie (7 bare rotunjite) — „Te ascult, vorbește…”
 * - [Mode.SPEAKING]: vumetru simetric reactiv la nivelul real al microfonului (auriu -> coral cald pe vârfuri)
 * - [Mode.PROCESSING]: val fluid stânga-dreapta cât timp NPU finalizează transcrierea
 * - [Mode.IDLE]: ascuns
 */
class VoicePulseView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : View(context, attrs, defStyleAttr) {

    enum class Mode {
        IDLE,
        LISTENING,
        SPEAKING,
        PROCESSING,
    }

    private val barCount = 7
    private val barHeights = FloatArray(barCount) { 0.22f }
    private val barWeights = floatArrayOf(0.45f, 0.72f, 0.92f, 1.0f, 0.92f, 0.72f, 0.45f)
    private val rect = RectF()

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = COLOR_GOLD
    }

    private var mode: Mode = Mode.IDLE
    private var targetLevel: Float = 0f
    private var smoothedLevel: Float = 0f
    private var animating: Boolean = false

    private val tickRunnable = object : Runnable {
        override fun run() {
            if (!animating || mode == Mode.IDLE || visibility != VISIBLE) {
                animating = false
                return
            }
            invalidate()
            postDelayed(this, 24L) // ~42 fps fluid și prietenos cu bateria
        }
    }

    fun setMode(newMode: Mode) {
        if (mode == newMode && (newMode == Mode.IDLE || animating)) return
        mode = newMode
        if (newMode == Mode.IDLE) {
            targetLevel = 0f
            smoothedLevel = 0f
            stopLoop()
            visibility = GONE
            return
        }
        visibility = VISIBLE
        startLoop()
    }

    fun updateAudioLevel(level: Float) {
        targetLevel = level.coerceIn(0f, 1f)
        if (mode == Mode.LISTENING && targetLevel >= 0.08f) {
            mode = Mode.SPEAKING
        } else if (mode == Mode.SPEAKING && targetLevel < 0.04f && smoothedLevel < 0.06f) {
            mode = Mode.LISTENING
        }
        if (mode != Mode.IDLE && !animating) {
            visibility = VISIBLE
            startLoop()
        }
    }

    private fun startLoop() {
        if (animating) return
        animating = true
        removeCallbacks(tickRunnable)
        post(tickRunnable)
    }

    private fun stopLoop() {
        animating = false
        removeCallbacks(tickRunnable)
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (mode == Mode.IDLE || width <= 0 || height <= 0) return

        val now = SystemClock.uptimeMillis() / 1000.0
        val w = width.toFloat()
        val h = height.toFloat()
        val gap = w / (barCount * 2.1f)
        val barW = max(2f, (w - gap * (barCount - 1)) / barCount)
        val radius = barW * 0.5f

        // Interpolare lină pentru nivelul microfonului (atac rapid, revenire moale)
        val alpha = if (targetLevel > smoothedLevel) 0.42f else 0.18f
        smoothedLevel += (targetLevel - smoothedLevel) * alpha

        for (i in 0 until barCount) {
            val desired = when (mode) {
                Mode.LISTENING -> {
                    val phase = now * 3.0 + i * 0.55
                    (0.20f + 0.14f * ((sin(phase) + 1.0) * 0.5).toFloat()) * (0.75f + 0.25f * barWeights[i])
                }
                Mode.SPEAKING -> {
                    val ripple = 0.82f + 0.18f * sin(now * 14.0 + i * 1.1).toFloat()
                    val v = (0.18f + smoothedLevel * 0.82f * barWeights[i] * ripple).coerceIn(0.18f, 1.0f)
                    v
                }
                Mode.PROCESSING -> {
                    // Val fluid stânga-dreapta
                    val wave = ((sin(now * 8.5 - i * 0.85) + 1.0) * 0.5).toFloat()
                    0.22f + 0.68f * wave * wave
                }
                Mode.IDLE -> 0.18f
            }
            barHeights[i] += (desired - barHeights[i]) * 0.35f
            val bh = max(barW, h * barHeights[i].coerceIn(0.16f, 1.0f))
            val left = i * (barW + gap)
            val top = (h - bh) * 0.5f

            barPaint.color = when (mode) {
                // Ascultare calmă: verde-mentă / smarald (clar distinct: microfon gata)
                Mode.LISTENING -> blendColor(COLOR_MINT, COLOR_MINT_LIGHT, ((sin(now * 3.0 + i * 0.55) + 1.0) * 0.5).toFloat())
                // Vorbire activă: auriu cald -> coral-teracotă pe vârfuri (voce detectată!)
                Mode.SPEAKING -> blendColor(COLOR_GOLD, COLOR_CORAL, (barHeights[i] - 0.30f).coerceIn(0f, 1f))
                // Procesare NPU: val electric violet-indigo -> albastru cyan stânga-dreapta
                Mode.PROCESSING -> blendColor(COLOR_VIOLET, COLOR_CYAN, ((sin(now * 8.5 - i * 0.85) + 1.0) * 0.5).toFloat())
                Mode.IDLE -> COLOR_MINT
            }
            rect.set(left, top, left + barW, top + bh)
            canvas.drawRoundRect(rect, radius, radius, barPaint)
        }
    }

    private fun blendColor(c1: Int, c2: Int, ratio: Float): Int {
        val t = ratio.coerceIn(0f, 1f)
        val r = (Color.red(c1) + (Color.red(c2) - Color.red(c1)) * t).toInt()
        val g = (Color.green(c1) + (Color.green(c2) - Color.green(c1)) * t).toInt()
        val b = (Color.blue(c1) + (Color.blue(c2) - Color.blue(c1)) * t).toInt()
        return Color.rgb(r, g, b)
    }

    companion object {
        private val COLOR_MINT = Color.parseColor("#38BFA7")
        private val COLOR_MINT_LIGHT = Color.parseColor("#80F0DC")
        private val COLOR_GOLD = Color.parseColor("#E0A96D")
        private val COLOR_CORAL = Color.parseColor("#E85D4A")
        private val COLOR_VIOLET = Color.parseColor("#7C6CF6")
        private val COLOR_CYAN = Color.parseColor("#38BDF8")
    }
}
