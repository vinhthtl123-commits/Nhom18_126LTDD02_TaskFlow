package com.example.taskflow.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

class CircularProgressView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var progress: Float = 0.43f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    var strokeWidthDp: Float = 6f
        set(value) {
            field = value
            invalidate()
        }

    var trackColor: Int = Color.parseColor("#4DFFFFFF")
        set(value) {
            field = value
            invalidate()
        }

    var progressColor: Int = Color.WHITE
        set(value) {
            field = value
            invalidate()
        }

    var showOuterHalo: Boolean = false
        set(value) {
            field = value
            invalidate()
        }

    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    private val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.parseColor("#18FFFFFF")
        strokeWidth = 2f
    }

    private val arcRect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val strokePx = strokeWidthDp * density
        val size = min(width, height).toFloat()
        val cx = width / 2f
        val cy = height / 2f

        if (showOuterHalo) {
            val haloRadius = (size / 2f) - 2f * density
            haloPaint.strokeWidth = 1.5f * density
            canvas.drawCircle(cx, cy, haloRadius, haloPaint)
        }

        val inset = if (showOuterHalo) 14f * density + strokePx / 2f else strokePx / 2f + 2f * density
        val half = size / 2f - inset
        arcRect.set(cx - half, cy - half, cx + half, cy + half)

        trackPaint.strokeWidth = strokePx
        trackPaint.color = trackColor
        canvas.drawOval(arcRect, trackPaint)

        progressPaint.strokeWidth = strokePx
        progressPaint.color = progressColor
        val sweep = 360f * progress
        canvas.drawArc(arcRect, -90f, sweep, false, progressPaint)
    }
}
