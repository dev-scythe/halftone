package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import dev.halftoneclock.settings.Theme
import kotlin.math.min

/** Draws one dot in the chosen shape. One instance per face, so paints are never shared. */
internal class DotPainter(private val shape: String) {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val path = Path()

    fun draw(canvas: Canvas, x: Float, y: Float, r: Float, color: Int) {
        when (shape) {
            "square" -> {
                fill.color = color
                val h = r * 0.88f
                canvas.drawRect(x - h, y - h, x + h, y + h, fill)
            }
            "diamond" -> {
                fill.color = color
                val h = r * 1.22f
                path.rewind()
                path.moveTo(x, y - h)
                path.lineTo(x + h, y)
                path.lineTo(x, y + h)
                path.lineTo(x - h, y)
                path.close()
                canvas.drawPath(path, fill)
            }
            "ring" -> {
                stroke.color = color
                stroke.strokeWidth = r * 0.45f
                canvas.drawCircle(x, y, r * 0.78f, stroke)
            }
            else -> {
                fill.color = color
                canvas.drawCircle(x, y, r, fill)
            }
        }
    }
}

/** Fits text into a box and draws it centered, with an optional dark outline (halo). */
internal class TextFitter(val paint: Paint) {
    private val bounds = Rect()

    /** Sets the text size so that [reference] fills [box] as large as possible. */
    fun fit(reference: String, box: RectF) {
        paint.textSize = 100f
        paint.getTextBounds(reference, 0, reference.length, bounds)
        val sx = box.width() / bounds.width().coerceAtLeast(1)
        val sy = box.height() / bounds.height().coerceAtLeast(1)
        paint.textSize = 100f * min(sx, sy)
    }

    /** Draws [text] centered on (cx, cy); vertical centering uses the height of a digit. */
    fun drawCentered(canvas: Canvas, text: String, cx: Float, cy: Float, color: Int, halo: Int = 0, haloWidth: Float = 0f) {
        paint.getTextBounds("0", 0, 1, bounds)
        val y = cy - (bounds.top + bounds.bottom) / 2f
        val x = cx - paint.measureText(text) / 2f
        if (haloWidth > 0f && (halo ushr 24) > 0) {
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = haloWidth
            paint.color = halo
            canvas.drawText(text, x, y, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = color
        canvas.drawText(text, x, y, paint)
    }
}

internal object TimeFmt {
    fun use24(theme: Theme, env: RenderEnv): Boolean = when (theme.clock.timeFormat) {
        "24h" -> true
        "12h" -> false
        else -> env.is24Hour
    }

    fun hour(time: ClockTime, use24: Boolean): Int =
        if (use24) time.hour else (time.hour % 12).let { if (it == 0) 12 else it }

    /** The hour as text: padded to two digits in 24 hour mode only. */
    fun hourText(time: ClockTime, use24: Boolean): String {
        val h = hour(time, use24)
        return if (use24 && h < 10) "0$h" else h.toString()
    }

    fun minuteText(time: ClockTime): String = if (time.minute < 10) "0${time.minute}" else time.minute.toString()

    /** Four digits (hour tens, hour ones, minute tens, minute ones); the first is -1 when blank. */
    fun digits(time: ClockTime, use24: Boolean): IntArray {
        val h = hour(time, use24)
        val tens = if (h < 10 && !use24) -1 else h / 10
        return intArrayOf(tens, h % 10, time.minute / 10, time.minute % 10)
    }
}
