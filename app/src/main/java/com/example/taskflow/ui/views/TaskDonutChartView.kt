package com.example.taskflow.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.taskflow.R
import kotlin.math.min

class TaskDonutChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var completedRatio: Float = 0.68f
    var uncompletedRatio: Float = 0.22f
    var overdueRatio: Float = 0.10f

    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val rect = RectF()

    fun setRatios(completed: Float, uncompleted: Float, overdue: Float) {
        val sum = (completed + uncompleted + overdue).takeIf { it > 0f } ?: 1f
        completedRatio = completed / sum
        uncompletedRatio = uncompleted / sum
        overdueRatio = overdue / sum
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val density = resources.displayMetrics.density
        val stroke = 16f * density
        arcPaint.strokeWidth = stroke

        val size = min(width, height).toFloat()
        val half = size / 2f - stroke / 2f - 4f * density
        val cx = width / 2f
        val cy = height / 2f
        rect.set(cx - half, cy - half, cx + half, cy + half)

        val colorCompleted = ContextCompat.getColor(context, R.color.primary)
        val colorUncompleted = ContextCompat.getColor(context, R.color.stat_donut_uncompleted)
        val colorOverdue = ContextCompat.getColor(context, R.color.stat_donut_overdue)

        var startAngle = -90f
        val sweepCompleted = 360f * completedRatio
        arcPaint.color = colorCompleted
        canvas.drawArc(rect, startAngle, sweepCompleted, false, arcPaint)
        startAngle += sweepCompleted

        val sweepUncompleted = 360f * uncompletedRatio
        arcPaint.color = colorUncompleted
        canvas.drawArc(rect, startAngle, sweepUncompleted, false, arcPaint)
        startAngle += sweepUncompleted

        val sweepOverdue = 360f - sweepCompleted - sweepUncompleted
        if (sweepOverdue > 0.5f) {
            arcPaint.color = colorOverdue
            canvas.drawArc(rect, startAngle, sweepOverdue, false, arcPaint)
        }
    }
}
