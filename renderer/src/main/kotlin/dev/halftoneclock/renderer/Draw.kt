package dev.halftoneclock.renderer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import dev.halftoneclock.settings.Theme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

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

/** A grid of square cells that fills an area, centered. Dots are drawn at cell centers. */
internal class CellGrid(val cols: Int, val rows: Int, val cell: Float, val ox: Float, val oy: Float) {
    fun x(i: Int) = ox + (i + 0.5f) * cell
    fun y(j: Int) = oy + (j + 0.5f) * cell

    companion object {
        /** Cells larger than the wanted size are used when the grid would get too big to draw cheaply. */
        fun fit(area: RectF, cellPx: Float, maxCells: Float = 14000f): CellGrid {
            var c = max(cellPx, 2f)
            val cells = (area.width() / c) * (area.height() / c)
            if (cells > maxCells) c *= sqrt(cells / maxCells)
            val cols = max(1, (area.width() / c).toInt())
            val rows = max(1, (area.height() / c).toInt())
            return CellGrid(cols, rows, c, area.centerX() - cols * c / 2f, area.centerY() - rows * c / 2f)
        }

        /** Wanted cell size in dp for a resolution name. */
        fun cellDp(resolution: String): Float = when (resolution) {
            "low" -> 8f
            "medium" -> 6f
            "high" -> 4f
            "ultra" -> 3f
            else -> 5f
        }
    }
}

/** Draws the time as text into a small bitmap with one pixel per grid cell and returns the coverage (0..255). */
internal object TextMask {

    fun stacked(variant: String, area: RectF): Boolean = when (variant) {
        "stacked" -> true
        "inline" -> false
        else -> area.width() / area.height() < 1.3f
    }

    fun build(grid: CellGrid, stacked: Boolean, hour: String, minute: String, typeface: Typeface): IntArray {
        val mask = Bitmap.createBitmap(grid.cols, grid.rows, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(mask)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            this.typeface = typeface
        }
        val fitter = TextFitter(paint)
        val cols = grid.cols.toFloat()
        val rows = grid.rows.toFloat()
        val white = 0xFFFFFFFF.toInt()
        if (stacked) {
            val top = RectF(cols * 0.1f, rows * 0.06f, cols * 0.9f, rows * 0.47f)
            val bottom = RectF(cols * 0.1f, rows * 0.53f, cols * 0.9f, rows * 0.94f)
            fitter.fit("00", top)
            fitter.drawCentered(canvas, hour, top.centerX(), top.centerY(), white)
            fitter.drawCentered(canvas, minute, bottom.centerX(), bottom.centerY(), white)
        } else {
            val box = RectF(cols * 0.04f, rows * 0.2f, cols * 0.96f, rows * 0.8f)
            fitter.fit("00:00", box)
            fitter.drawCentered(canvas, "$hour:$minute", box.centerX(), box.centerY(), white)
        }
        val pixels = IntArray(grid.cols * grid.rows)
        mask.getPixels(pixels, 0, grid.cols, 0, 0, grid.cols, grid.rows)
        mask.recycle()
        for (i in pixels.indices) pixels[i] = pixels[i] ushr 24
        return pixels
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

    /** The hour as text: padded to two digits in 24 hour mode, or in 12 hour mode when [leadingZero] is set. */
    fun hourText(time: ClockTime, use24: Boolean, leadingZero: Boolean = false): String {
        val h = hour(time, use24)
        return if ((use24 || leadingZero) && h < 10) "0$h" else h.toString()
    }

    fun minuteText(time: ClockTime): String = if (time.minute < 10) "0${time.minute}" else time.minute.toString()

    /** Four digits (hour tens, hour ones, minute tens, minute ones); the first is -1 when blank. */
    fun digits(time: ClockTime, use24: Boolean, leadingZero: Boolean = false): IntArray {
        val h = hour(time, use24)
        val tens = if (h < 10 && !use24 && !leadingZero) -1 else h / 10
        return intArrayOf(tens, h % 10, time.minute / 10, time.minute % 10)
    }
}
