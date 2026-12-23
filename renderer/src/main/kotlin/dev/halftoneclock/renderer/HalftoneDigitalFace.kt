package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.Typeface
import dev.halftoneclock.settings.Theme
import kotlin.math.sqrt

/**
 * Digital time made of halftone dots: the time is drawn as text into a tiny bitmap with one pixel
 * per grid cell, and each cell becomes a dot whose size follows how much of the cell the text covers.
 * Dots are larger toward the bottom of the digits, which gives the printed halftone look.
 *
 * The grid is made of cells of a real size in dp (the "resolution" option), so a bigger widget
 * gets more dots, not bigger ones.
 *
 * Variants: "auto" (follows the widget shape), "inline" (HH:MM in one row), "stacked" (HH over MM).
 * The static layer is a faint dot field behind the digits.
 */
internal class HalftoneDigitalFace(private val variant: String) : FaceRenderer {

    private fun grid(area: RectF, theme: Theme, env: RenderEnv): CellGrid {
        val res = theme.clock.options.resolution
        return CellGrid.fit(area, CellGrid.cellDp(if (res == "classic") "auto" else res) * env.density)
    }

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val opt = theme.clock.options
        if (opt.clarity >= 0.95f) return
        val g = grid(area, theme, env)
        val painter = DotPainter(opt.dotShape)
        val color = theme.clock.dotColor.toArgb(0.3f)
        val base = g.cell * (0.08f + 0.22f * (1f - opt.clarity)) * opt.dotSize
        for (j in 0 until g.rows) {
            val ny = (j + 0.5f) / g.rows
            val r = base * (0.4f + 0.6f * ny)
            if (r < 0.4f) continue
            for (i in 0 until g.cols) painter.draw(canvas, g.x(i), g.y(j), r, color)
        }
    }

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val opt = theme.clock.options
        val g = grid(area, theme, env)
        val use24 = TimeFmt.use24(theme, env)
        val hour = TimeFmt.hourText(env.time, use24, theme.clock.leadingZero)
        val minute = TimeFmt.minuteText(env.time)
        val pixels = TextMask.build(
            g,
            TextMask.stacked(variant, area),
            hour,
            minute,
            Typeface.create("sans-serif-black", Typeface.NORMAL),
        )

        val painter = DotPainter(opt.dotShape)
        val color = theme.clock.dotColor.toArgb()
        val maxDot = g.cell * 0.5f * opt.dotSize * (1f - 0.25f * opt.clarity)
        val gradient = 0.7f * (1f - opt.clarity) + 0.1f

        for (j in 0 until g.rows) {
            val ny = (j + 0.5f) / g.rows
            val shade = 1f - gradient * (1f - ny)
            for (i in 0 until g.cols) {
                val coverage = pixels[j * g.cols + i] / 255f
                if (coverage < 0.12f) continue
                val r = maxDot * sqrt(coverage * shade)
                if (r < 0.4f) continue
                painter.draw(canvas, g.x(i), g.y(j), r, color)
            }
        }
    }
}
