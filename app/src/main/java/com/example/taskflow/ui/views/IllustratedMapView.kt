package com.example.taskflow.ui.views

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.View
import kotlin.math.min

class IllustratedMapView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var radiusMeters: Int = 300
        set(value) {
            field = value.coerceIn(100, 1000)
            invalidate()
        }

    var placeLabel: String = "Thư viện ĐH SPKT"
        set(value) {
            field = value
            invalidate()
        }

    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#ECEEEB") }
    private val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DFE2DF") }
    private val parkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#D5EBDC") }
    private val campusBlockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#CFD4EC") }
    private val roadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val mainRoadPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FBF1D4") }
    private val mainRoadBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E5D5A7")
        style = Paint.Style.STROKE
    }
    private val roadTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6B7280")
        textAlign = Paint.Align.CENTER
    }
    private val zoneFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#265B57F4")
        style = Paint.Style.FILL
    }
    private val zoneStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#885B57F4")
        style = Paint.Style.STROKE
    }
    private val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5B57F4")
        style = Paint.Style.FILL
    }
    private val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#111827")
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#6B7280")
        textAlign = Paint.Align.LEFT
    }
    private val navStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#5B57F4")
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val rect = RectF()
    private val clipPath = Path()
    private val pinPath = Path()

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = resources.displayMetrics.density
        val sp = resources.displayMetrics.scaledDensity
        val w = width.toFloat()
        val h = height.toFloat()

        clipPath.reset()
        rect.set(0f, 0f, w, h)
        clipPath.addRoundRect(rect, 22f * d, 22f * d, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clipPath)

        // Base map surface
        canvas.drawRect(0f, 0f, w, h, bgPaint)

        // White streets
        val r1Y = h * 0.20f
        val r2Y = h * 0.80f
        val c1X = w * 0.25f
        val c2X = w * 0.70f
        val streetW = 18f * d

        // City blocks & green park
        drawBlock(canvas, 14f * d, 12f * d, c1X - 14f * d, r1Y - 8f * d, 8f * d, blockPaint)
        drawBlock(canvas, c1X + 14f * d, 10f * d, c2X - 14f * d, r1Y - 8f * d, 8f * d, blockPaint)
        drawBlock(canvas, c2X + 14f * d, 12f * d, w - 14f * d, r1Y - 8f * d, 8f * d, blockPaint)

        drawBlock(canvas, 18f * d, r1Y + 18f * d, c1X - 18f * d, h * 0.48f, 8f * d, blockPaint)
        drawBlock(canvas, 14f * d, h * 0.53f, c1X - 16f * d, r2Y - 14f * d, 14f * d, parkPaint)

        // Campus buildings inside center block
        drawBlock(canvas, c1X + 26f * d, r1Y + 26f * d, c2X - 38f * d, h * 0.45f, 8f * d, campusBlockPaint)
        drawBlock(canvas, c1X + 22f * d, h * 0.50f, w * 0.46f, r2Y - 26f * d, 8f * d, campusBlockPaint)
        drawBlock(canvas, w * 0.54f, h * 0.48f, c2X - 20f * d, r2Y - 26f * d, 8f * d, campusBlockPaint)

        drawBlock(canvas, c2X + 16f * d, r1Y + 18f * d, w - 16f * d, h * 0.45f, 8f * d, blockPaint)
        drawBlock(canvas, c2X + 22f * d, h * 0.52f, w - 16f * d, r2Y - 18f * d, 8f * d, blockPaint)

        // Draw white grid roads
        canvas.drawRect(0f, r1Y - streetW / 2f, w, r1Y + streetW / 2f, roadPaint)
        canvas.drawRect(c1X - streetW / 2f, 0f, c1X + streetW / 2f, h, roadPaint)
        canvas.drawRect(c2X - streetW / 2f, 0f, c2X + streetW / 2f, h, roadPaint)

        // Yellow avenue: Vo Van Ngan
        val aveTop = r2Y - 12f * d
        val aveBottom = r2Y + 12f * d
        canvas.drawRect(0f, aveTop, w, aveBottom, mainRoadPaint)
        mainRoadBorderPaint.strokeWidth = 1f * d
        canvas.drawLine(0f, aveTop, w, aveTop, mainRoadBorderPaint)
        canvas.drawLine(0f, aveBottom, w, aveBottom, mainRoadBorderPaint)

        // Street labels
        roadTextPaint.textSize = 11.5f * sp
        canvas.drawText("Đường Hoàng Diệu 2", w * 0.47f, r1Y + 4f * d, roadTextPaint)
        roadTextPaint.color = Color.parseColor("#785A28")
        canvas.drawText("Võ Văn Ngân", w * 0.60f, r2Y + 4f * d, roadTextPaint)

        // Vertical street label: Le Van Viet
        roadTextPaint.color = Color.parseColor("#6B7280")
        canvas.save()
        canvas.rotate(90f, c2X, h * 0.52f)
        canvas.drawText("Lê Văn Việt", c2X, h * 0.52f + 4f * d, roadTextPaint)
        canvas.restore()

        // Geofence radius circle
        val cx = w * 0.49f
        val cy = h * 0.47f
        val minR = min(w, h) * 0.22f
        val maxR = min(w, h) * 0.39f
        val norm = (radiusMeters - 100f) / 900f
        val circleR = minR + norm * (maxR - minR)

        canvas.drawCircle(cx, cy, circleR, zoneFillPaint)
        zoneStrokePaint.strokeWidth = 1.8f * d
        zoneStrokePaint.pathEffect = DashPathEffect(floatArrayOf(6f * d, 5f * d), 0f)
        canvas.drawCircle(cx, cy, circleR, zoneStrokePaint)

        // Center purple map pin
        val pinW = 16f * d
        val pinTopY = cy - 26f * d
        pinPath.reset()
        pinPath.moveTo(cx, cy + 4f * d)
        pinPath.cubicTo(cx - pinW, cy - 8f * d, cx - pinW, pinTopY, cx, pinTopY)
        pinPath.cubicTo(cx + pinW, pinTopY, cx + pinW, cy - 8f * d, cx, cy + 4f * d)
        pinPath.close()
        canvas.drawPath(pinPath, pinPaint)
        canvas.drawCircle(cx, pinTopY + 11f * d, 5.5f * d, whitePaint)

        // White label pill below pin
        pillTextPaint.textSize = 12f * sp
        val textW = pillTextPaint.measureText(placeLabel)
        val pillW = textW + 24f * d
        val pillH = 26f * d
        val pillTop = cy + 10f * d
        rect.set(cx - pillW / 2f, pillTop, cx + pillW / 2f, pillTop + pillH)
        canvas.drawRoundRect(rect, 10f * d, 10f * d, whitePaint)
        canvas.drawText(placeLabel, cx, pillTop + 17.5f * d, pillTextPaint)

        // Top-right navigation button circle
        val fabCx = w - 30f * d
        val fabCy = 30f * d
        canvas.drawCircle(fabCx, fabCy, 18f * d, whitePaint)
        navStrokePaint.strokeWidth = 1.8f * d
        val navPath = Path().apply {
            moveTo(fabCx + 6f * d, fabCy - 6f * d)
            lineTo(fabCx - 7f * d, fabCy - 1f * d)
            lineTo(fabCx - 1f * d, fabCy + 1f * d)
            lineTo(fabCx + 1f * d, fabCy + 7f * d)
            close()
        }
        canvas.drawPath(navPath, navStrokePaint)

        // Bottom-left "Bản đồ minh họa" badge
        badgeTextPaint.textSize = 10.5f * sp
        val badgeLabel = "Bản đồ minh họa"
        val bw = badgeTextPaint.measureText(badgeLabel) + 16f * d
        rect.set(12f * d, h - 28f * d, 12f * d + bw, h - 8f * d)
        canvas.drawRoundRect(rect, 6f * d, 6f * d, whitePaint)
        canvas.drawText(badgeLabel, 20f * d, h - 14f * d, badgeTextPaint)

        canvas.restore()
    }

    private fun drawBlock(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, rad: Float, paint: Paint) {
        if (r > l && b > t) {
            rect.set(l, t, r, b)
            canvas.drawRoundRect(rect, rad, rad, paint)
        }
    }
}
