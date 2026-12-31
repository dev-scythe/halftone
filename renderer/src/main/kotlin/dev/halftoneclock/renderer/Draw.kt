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
    private val radii = FloatArray(8)

    /**
     * Draws a dot of radius [r] centered on (x, y).
     *
     * [corners] and [rounding] only matter for square dots: [corners] is a mask of the corners that
     * stick out of a lit shape ([CORNER_TL] and so on), and [rounding] (0..1) says how round they get.
     */
    fun draw(canvas: Canvas, x: Float, y: Float, r: Float, color: Int, corners: Int = 0, rounding: Float = 0f) {
        when (shape) {
            "square" -> {
                fill.color = color
                val h = r * 0.88f
                if (corners != 0 && rounding > 0f) {
                    val rad = h * rounding.coerceIn(0f, 1f)
                    radii[0] = if (corners and CORNER_TL != 0) rad else 0f
                    radii[1] = radii[0]
                    radii[2] = if (corners and CORNER_TR != 0) rad else 0f
                    radii[3] = radii[2]
                    radii[4] = if (corners and CORNER_BR != 0) rad else 0f
                    radii[5] = radii[4]
                    radii[6] = if (corners and CORNER_BL != 0) rad else 0f
                    radii[7] = radii[6]
                    path.rewind()
                    path.addRoundRect(x - h, y - h, x + h, y + h, radii, Path.Direction.CW)
                    canvas.drawPath(path, fill)
                } else {
                    canvas.drawRect(x - h, y - h, x + h, y + h, fill)
                }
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

    companion object {
        const val CORNER_TL = 1
        const val CORNER_TR = 2
        const val CORNER_BR = 4
        const val CORNER_BL = 8

        /** The corners of a lit cell that stick out, given which of its four neighbors are lit. */
        fun cornerMask(up: Boolean, down: Boolean, left: Boolean, right: Boolean): Int {
            var m = 0
            if (!up && !left) m = m or CORNER_TL
            if (!up && !right) m = m or CORNER_TR
            if (!down && !right) m = m or CORNER_BR
            if (!down && !left) m = m or CORNER_BL
            return m
        }
    }
}

/**
 * Collects the dots of one layer so they can be drawn in two passes: first a soft shadow under all of
 * them, then the dots themselves, so one dot's shadow never covers its neighbor.
 */
internal class DotBatch(capacity: Int) {
    private val xs = FloatArray(capacity)
    private val ys = FloatArray(capacity)
    private val rs = FloatArray(capacity)
    private val corners = IntArray(capacity)
    private val alphas = FloatArray(capacity)
    var size = 0
        private set

    /** @param alpha 0..1 multiplier on the batch color, for faded dots */
    fun add(x: Float, y: Float, r: Float, cornerMask: Int = 0, alpha: Float = 1f) {
        if (size >= xs.size) return
        xs[size] = x; ys[size] = y; rs[size] = r; corners[size] = cornerMask; alphas[size] = alpha
        size++
    }

    private fun withAlpha(color: Int, a: Float): Int {
        if (a >= 0.999f) return color
        val al = ((color ushr 24) * a).toInt().coerceIn(0, 255)
        return (al shl 24) or (color and 0xFFFFFF)
    }

    /**
     * @param shadow 0..1 strength, 0 draws no shadow
     * @param shadowRgb color of the shadow (alpha is ignored)
     * @param spread how far the shadow reaches past the dot, in pixels
     */
    fun draw(
        canvas: Canvas, painter: DotPainter, color: Int, rounding: Float = 0f,
        shadow: Float = 0f, shadowRgb: Int = 0, spread: Float = 0f,
    ) {
        if (shadow > 0.01f && spread > 0f) {
            val rgb = shadowRgb and 0xFFFFFF
            val outer = ((0.22f * shadow) * 255f).toInt().coerceIn(0, 255) shl 24 or rgb
            val inner = ((0.40f * shadow) * 255f).toInt().coerceIn(0, 255) shl 24 or rgb
            for (i in 0 until size) painter.draw(canvas, xs[i], ys[i], rs[i] + spread, withAlpha(outer, alphas[i]))
            for (i in 0 until size) painter.draw(canvas, xs[i], ys[i], rs[i] + spread * 0.5f, withAlpha(inner, alphas[i]))
        }
        for (i in 0 until size) painter.draw(canvas, xs[i], ys[i], rs[i], withAlpha(color, alphas[i]), corners[i], rounding)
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

    /**
     * The least empty space between two digits, in grid cells. Two cells keep the digits apart even when the
     * faint background dots fill the gap; very fine grids get a little less, because a cell is tiny there.
     */
    private fun minGapCells(grid: CellGrid): Float = if (grid.cols <= 80) 2f else 1.5f

    fun stacked(variant: String, area: RectF): Boolean = when (variant) {
        "stacked" -> true
        "inline" -> false
        else -> area.width() / area.height() < 1.3f
    }

    /** The part of the grid the digits are fitted into, for [build]. */
    fun bounds(grid: CellGrid, stacked: Boolean): RectF {
        val w = grid.cols * grid.cell
        val h = grid.rows * grid.cell
        val (fx0, fx1, fy0, fy1) = if (stacked) listOf(0.1f, 0.9f, 0.06f, 0.94f) else listOf(0.04f, 0.96f, 0.2f, 0.8f)
        return RectF(grid.ox + w * fx0, grid.oy + h * fy0, grid.ox + w * fx1, grid.oy + h * fy1)
    }

    /**
     * @param part 0 draws the whole time, 1 only the hours (and the colon), 2 only the minutes. The text
     * is placed exactly where it is in the whole time, so the two parts can be coloured separately.
     */
    fun build(grid: CellGrid, stacked: Boolean, hour: String, minute: String, typeface: Typeface, part: Int = 0, gap: Float = 0.06f): IntArray {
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
        val minGap = minGapCells(grid)
        // The mask has one pixel per grid cell. On a coarse grid the natural space between two digits can be
        // smaller than a cell, so the digits would touch. The tightest pair of digits in the font is measured
        // and letter spacing is added only for what is missing from [minGap]; fonts that are already airy
        // are left alone.
        val digitBounds = Rect()
        fun tightestGap(): Float {
            var tightest = Float.MAX_VALUE
            for (d in '0'..'9') {
                val s = d.toString()
                paint.getTextBounds(s, 0, 1, digitBounds)
                tightest = min(tightest, paint.measureText(s) - digitBounds.width())
            }
            return tightest
        }
        fun fitSpaced(reference: String, box: RectF) {
            paint.letterSpacing = 0f
            fitter.fit(reference, box)
            repeat(3) {
                paint.letterSpacing = 0f
                val missing = max(0f, minGap - tightestGap())
                paint.letterSpacing = missing / paint.textSize
                fitter.fit(reference, box)
            }
        }
        if (stacked) {
            // Each row is fitted into half of the height, then both are placed by their real digit
            // height, so the visible gap between them is [gap] for every font.
            val half = StackedRows.rowShare(gap)
            val box = RectF(cols * 0.1f, rows * 0.06f, cols * 0.9f, rows * (0.06f + half))
            fitSpaced("00", box)
            val ink = Rect()
            paint.getTextBounds("0", 0, 1, ink)
            val plan = StackedRows.plan(rows.toFloat(), gap.coerceAtLeast(minGap * 1.4f / rows), ink.height().toFloat())
            if (part != 2) fitter.drawCentered(canvas, hour, cols / 2f, plan.topCenter, white)
            if (part != 1) fitter.drawCentered(canvas, minute, cols / 2f, plan.bottomCenter, white)
        } else {
            val box = RectF(cols * 0.04f, rows * 0.2f, cols * 0.96f, rows * 0.8f)
            fitSpaced("00:00", box)
            // The colon is drawn as two round dots, not with the font's colon: a font colon is two wide
            // bars, which on a coarse grid read as an equals sign. It keeps the width the font gives it.
            val hourWidth = paint.measureText(hour)
            val colonWidth = paint.measureText(":")
            val minuteWidth = paint.measureText(minute)
            val left = box.centerX() - (hourWidth + colonWidth + minuteWidth) / 2f
            if (part != 2) fitter.drawCentered(canvas, hour, left + hourWidth / 2f, box.centerY(), white)
            if (part != 1) fitter.drawCentered(canvas, minute, left + hourWidth + colonWidth + minuteWidth / 2f, box.centerY(), white)
            if (part != 2) {
                val ink = Rect()
                paint.getTextBounds("0", 0, 1, ink)
                val digitH = ink.height().toFloat()
                val radius = max(digitH * 0.075f, 1.2f)
                val cx = left + hourWidth + colonWidth / 2f
                paint.style = Paint.Style.FILL
                paint.color = white
                canvas.drawCircle(cx, box.centerY() - digitH * 0.2f, radius, paint)
                canvas.drawCircle(cx, box.centerY() + digitH * 0.2f, radius, paint)
            }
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

/** Grows every true cell of [src] by [radius] cells in each direction (a box, done in two passes). */
internal fun dilate(src: BooleanArray, cols: Int, rows: Int, radius: Int): BooleanArray {
    val horizontal = BooleanArray(src.size)
    for (j in 0 until rows) {
        for (i in 0 until cols) {
            if (!src[j * cols + i]) continue
            for (k in max(0, i - radius)..min(cols - 1, i + radius)) horizontal[j * cols + k] = true
        }
    }
    val out = BooleanArray(src.size)
    for (j in 0 until rows) {
        for (i in 0 until cols) {
            if (!horizontal[j * cols + i]) continue
            for (k in max(0, j - radius)..min(rows - 1, j + radius)) out[k * cols + i] = true
        }
    }
    return out
}
