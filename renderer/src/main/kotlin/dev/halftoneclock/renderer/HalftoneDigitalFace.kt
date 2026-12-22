package dev.halftoneclock.renderer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import dev.halftoneclock.settings.Theme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Digital time made of halftone dots: the time is drawn as text into a tiny bitmap with one pixel
 * per grid cell, and each cell becomes a dot whose size follows how much of the cell the text covers.
 * Dots are larger toward the bottom of the digits, which gives the printed halftone look.
 *
 * Variants: "auto" (follows the widget shape), "inline" (HH:MM in one row), "stacked" (HH over MM).
 * The static layer is a faint dot field behind the digits.
 */
internal class HalftoneDigitalFace(private val variant: String) : FaceRenderer {

    private class Grid(val cols: Int, val rows: Int, val spacing: Float, val ox: Float, val oy: Float) {
        fun x(i: Int) = ox + (i + 0.5f) * spacing
        fun y(j: Int) = oy + (j + 0.5f) * spacing
    }

    private fun grid(area: RectF, theme: Theme): Grid {
        var spacing = min(area.width(), area.height()) * theme.clock.options.dotSpacing
        // Keeps the dot count, and so the drawing cost, bounded on very large widgets.
        val cells = (area.width() / spacing) * (area.height() / spacing)
        if (cells > MAX_CELLS) spacing *= sqrt(cells / MAX_CELLS)
        val cols = max(1, (area.width() / spacing).toInt())
        val rows = max(1, (area.height() / spacing).toInt())
        return Grid(
            cols,
            rows,
            spacing,
            area.centerX() - cols * spacing / 2f,
            area.centerY() - rows * spacing / 2f,
        )
    }

    private fun stacked(area: RectF): Boolean = when (variant) {
        "stacked" -> true
        "inline" -> false
        else -> area.width() / area.height() < 1.3f
    }

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme) {
        val opt = theme.clock.options
        if (opt.clarity >= 0.95f) return
        val g = grid(area, theme)
        val painter = DotPainter(opt.dotShape)
        val color = theme.clock.dotColor.toArgb(0.3f)
        val base = g.spacing * (0.08f + 0.22f * (1f - opt.clarity)) * opt.dotSize
        for (j in 0 until g.rows) {
            val ny = (j + 0.5f) / g.rows
            val r = base * (0.4f + 0.6f * ny)
            if (r < 0.4f) continue
            for (i in 0 until g.cols) painter.draw(canvas, g.x(i), g.y(j), r, color)
        }
    }

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val opt = theme.clock.options
        val g = grid(area, theme)
        val use24 = TimeFmt.use24(theme, env)
        val hour = TimeFmt.hourText(env.time, use24)
        val minute = TimeFmt.minuteText(env.time)

        val mask = Bitmap.createBitmap(g.cols, g.rows, Bitmap.Config.ARGB_8888)
        val maskCanvas = Canvas(mask)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFFFFF.toInt()
            typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
        }
        val fitter = TextFitter(textPaint)
        val cols = g.cols.toFloat()
        val rows = g.rows.toFloat()

        if (stacked(area)) {
            val top = RectF(cols * 0.1f, rows * 0.06f, cols * 0.9f, rows * 0.47f)
            val bottom = RectF(cols * 0.1f, rows * 0.53f, cols * 0.9f, rows * 0.94f)
            fitter.fit("00", top)
            fitter.drawCentered(maskCanvas, hour, top.centerX(), top.centerY(), 0xFFFFFFFF.toInt())
            fitter.drawCentered(maskCanvas, minute, bottom.centerX(), bottom.centerY(), 0xFFFFFFFF.toInt())
        } else {
            val box = RectF(cols * 0.04f, rows * 0.2f, cols * 0.96f, rows * 0.8f)
            fitter.fit("00:00", box)
            fitter.drawCentered(maskCanvas, "$hour:$minute", box.centerX(), box.centerY(), 0xFFFFFFFF.toInt())
        }

        val pixels = IntArray(g.cols * g.rows)
        mask.getPixels(pixels, 0, g.cols, 0, 0, g.cols, g.rows)
        mask.recycle()

        val painter = DotPainter(opt.dotShape)
        val color = theme.clock.dotColor.toArgb()
        val maxDot = g.spacing * 0.5f * opt.dotSize * (1f - 0.25f * opt.clarity)
        val gradient = 0.7f * (1f - opt.clarity) + 0.1f

        for (j in 0 until g.rows) {
            val ny = (j + 0.5f) / g.rows
            val shade = 1f - gradient * (1f - ny)
            for (i in 0 until g.cols) {
                val coverage = (pixels[j * g.cols + i] ushr 24) / 255f
                if (coverage < 0.12f) continue
                val r = maxDot * sqrt(coverage * shade)
                if (r < 0.4f) continue
                painter.draw(canvas, g.x(i), g.y(j), r, color)
            }
        }
    }

    private companion object {
        const val MAX_CELLS = 14000f
    }
}
