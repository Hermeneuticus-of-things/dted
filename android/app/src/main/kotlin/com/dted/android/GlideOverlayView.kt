package com.dted.android

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat

/**
 * Strat grafic vectorial care desenează traseul cald Hallmark al degetului în timpul Glide Typing.
 */
class GlideOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private val path = Path()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 10f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        alpha = 190
    }

    fun updateTrail(points: List<GlideTypingEngine.Point>) {
        paint.color = ContextCompat.getColor(context, R.color.dted_accent)
        paint.alpha = 185
        path.reset()
        if (points.size >= 2) {
            path.moveTo(points.first().x, points.first().y)
            for (i in 1 until points.size) {
                path.lineTo(points[i].x, points[i].y)
            }
        }
        invalidate()
    }

    fun clearTrail() {
        path.reset()
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!path.isEmpty) {
            canvas.drawPath(path, paint)
        }
    }
}
