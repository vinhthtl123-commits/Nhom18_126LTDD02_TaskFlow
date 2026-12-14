package com.example.taskflow.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import androidx.core.content.ContextCompat
import com.example.taskflow.R

class WeeklyBarChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var values: List<Int> = listOf(4, 6, 3, 7, 5, 8, 2)
        set(value) {
            field = value
            invalidate()
        }

    var labels: List<String> = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")
    var highlightIndex: Int = 5 // T7 = 8

    private val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
    }
    private val rect = RectF()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (values.isEmpty()) return

        val density = resources.displayMetrics.density
        val scaledDensity = resources.displayMetrics.scaledDensity

        val activeColor = ContextCompat.getColor(context, R.color.primary)
        val inactiveColor = ContextCompat.getColor(context, R.color.stat_bar_inactive)
        val labelColor = ContextCompat.getColor(context, R.color.text_secondary)

        valuePaint.textSize = 12.5f * scaledDensity
        labelPaint.textSize = 12.5f * scaledDensity
        labelPaint.color = labelColor

        val maxVal = (values.maxOrNull() ?: 8).coerceAtLeast(1)
        val count = values.size
        val slotWidth = width.toFloat() / count
        val barWidth = (slotWidth * 0.50f).coerceAtMost(28f * density)
        val cornerRadius = 8f * density

        val bottomLabelArea = 26f * density
        val topValueArea = 26f * density
        val maxBarHeight = (height - bottomLabelArea - topValueArea).coerceAtLeast(20f * density)
        val baselineY = height - bottomLabelArea

        for (i in 0 until count) {
            val cx = slotWidth * i + slotWidth / 2f
            val v = values[i]
            val barH = (v.toFloat() / maxVal) * maxBarHeight
            val top = baselineY - barH

            val isHighlight = i == highlightIndex
            barPaint.color = if (isHighlight) activeColor else inactiveColor
            rect.set(cx - barWidth / 2f, top, cx + barWidth / 2f, baselineY)
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, barPaint)

            valuePaint.color = if (isHighlight) activeColor else labelColor
            canvas.drawText(v.toString(), cx, top - 8f * density, valuePaint)

            val dayLabel = labels.getOrElse(i) { "" }
            canvas.drawText(dayLabel, cx, height - 6f * density, labelPaint)
        }
    }
}
