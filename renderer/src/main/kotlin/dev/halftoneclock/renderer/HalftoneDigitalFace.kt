package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.Typeface
import dev.halftoneclock.settings.Theme
import kotlin.math.abs
import kotlin.math.max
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
 *
 * The faint dots behind the digits (option "bgDots"):
 * - "all": the whole grid, drawn once in the static layer
 * - "fade": the whole grid, fading out toward the edges, static layer
 * - "text": only the dots around the digits, drawn together with the digits each minute
 * - "off": none
 */
internal class HalftoneDigitalFace(private val variant: String) : FaceRenderer {

    private fun grid(area: RectF, theme: Theme, env: RenderEnv): CellGrid {
        val res = theme.clock.options.resolution
        return CellGrid.fit(area, CellGrid.cellDp(if (res == "classic") "auto" else res) * env.density)
    }

    /** Radius of a faint background dot in row [j], or 0 when it is too small to draw. */
    private fun faintRadius(g: CellGrid, theme: Theme, j: Int): Float {
        val opt = theme.clock.options
        val base = g.cell * (0.08f + 0.22f * (1f - opt.clarity)) * opt.dotSize
        val ny = (j + 0.5f) / g.rows
        val r = base * (0.4f + 0.6f * ny)
        return if (r < 0.4f) 0f else r
    }

    private fun faintColor(theme: Theme): Int = theme.clock.dotColor.toArgb(0.3f)

    override val ampmStyle: String get() = "dots"

    override fun ampmLattice(area: RectF, theme: Theme, env: RenderEnv): FloatArray {
        val g = grid(area, theme, env)
        return floatArrayOf(g.ox, g.oy, g.cell)
    }

    override fun ampmMask(area: RectF, theme: Theme, env: RenderEnv): LitMask {
        val g = grid(area, theme, env)
        val use24 = TimeFmt.use24(theme, env)
        val pixels = TextMask.build(
            g,
            TextMask.stacked(variant, area),
            TimeFmt.hourText(env.time, use24, theme.clock.leadingZero),
            TimeFmt.minuteText(env.time),
            FontLibrary.typeface(theme.clock.font, Typeface.create("sans-serif-black", Typeface.NORMAL)),
            gap = theme.clock.options.rowGap,
        )
        return LitMask(g.cols, g.rows, g.cell, g.ox, g.oy, BooleanArray(pixels.size) { pixels[it] >= 64 })
    }

    override fun textBounds(area: RectF, theme: Theme, env: RenderEnv): RectF =
        TextMask.bounds(grid(area, theme, env), TextMask.stacked(variant, area))

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val opt = theme.clock.options
        if (opt.clarity >= 0.95f) return
        if (opt.bgDots != "all" && opt.bgDots != "fade") return
        val g = grid(area, theme, env)
        val painter = DotPainter(opt.dotShape)
        val color = faintColor(theme)
        val fade = opt.bgDots == "fade"
        for (j in 0 until g.rows) {
            val r0 = faintRadius(g, theme, j)
            if (r0 == 0f) continue
            val ny = abs(2f * (j + 0.5f) / g.rows - 1f)
            for (i in 0 until g.cols) {
                var r = r0
                if (fade) {
                    val nx = abs(2f * (i + 0.5f) / g.cols - 1f)
                    val t = ((max(nx, ny) - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    val f = 1f - t
                    r *= f * f * (3f - 2f * f)
                    if (r < 0.4f) continue
                }
                painter.draw(canvas, g.x(i), g.y(j), r, color)
            }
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
            FontLibrary.typeface(theme.clock.font, Typeface.create("sans-serif-black", Typeface.NORMAL)),
            gap = theme.clock.options.rowGap,
        )

        val painter = DotPainter(opt.dotShape)
        val color = theme.clock.dotColor.toArgb()
        val maxDot = g.cell * 0.5f * opt.dotSize * (1f - 0.25f * opt.clarity)
        val gradient = 0.7f * (1f - opt.clarity) + 0.1f
        val cols = g.cols
        val rows = g.rows

        // Radius of every lit dot, 0 where nothing is drawn.
        val radii = FloatArray(cols * rows)
        for (j in 0 until rows) {
            val ny = (j + 0.5f) / rows
            val shade = 1f - gradient * (1f - ny)
            for (i in 0 until cols) {
                val coverage = pixels[j * cols + i] / 255f
                if (coverage < 0.12f) continue
                val r = maxDot * sqrt(coverage * shade)
                if (r >= 0.4f) radii[j * cols + i] = r
            }
        }

        // Faint dots only around the digits.
        if (opt.bgDots == "text" && opt.clarity < 0.95f) {
            val src = BooleanArray(cols * rows) { radii[it] > 0f }
            val near = dilate(src, cols, rows, 2)
            val faint = faintColor(theme)
            for (j in 0 until rows) {
                val r = faintRadius(g, theme, j)
                if (r == 0f) continue
                for (i in 0 until cols) {
                    if (near[j * cols + i] && radii[j * cols + i] == 0f) painter.draw(canvas, g.x(i), g.y(j), r, faint)
                }
            }
        }

        val rounding = if (opt.dotShape == "square") opt.cornerRounding else 0f
        fun lit(i: Int, j: Int) = i in 0 until cols && j in 0 until rows && radii[j * cols + i] > 0f
        val minuteInk = theme.clock.minuteColor
        val minutePixels = if (minuteInk != null) {
            TextMask.build(
                g,
                TextMask.stacked(variant, area),
                hour,
                minute,
                FontLibrary.typeface(theme.clock.font, Typeface.create("sans-serif-black", Typeface.NORMAL)),
                gap = theme.clock.options.rowGap,
                part = 2,
            )
        } else {
            null
        }
        val batch = DotBatch(cols * rows)
        val minuteBatch = DotBatch(if (minutePixels != null) cols * rows else 1)
        for (j in 0 until rows) {
            for (i in 0 until cols) {
                val r = radii[j * cols + i]
                if (r <= 0f) continue
                val mask = if (rounding > 0f) DotPainter.cornerMask(lit(i, j - 1), lit(i, j + 1), lit(i - 1, j), lit(i + 1, j)) else 0
                if (minutePixels != null && minutePixels[j * cols + i] >= 128) {
                    minuteBatch.add(g.x(i), g.y(j), r, mask)
                } else {
                    batch.add(g.x(i), g.y(j), r, mask)
                }
            }
        }
        val haloRgb = theme.clock.hands.halo.toArgb()
        batch.draw(canvas, painter, color, rounding, opt.shadow, haloRgb, g.cell * 0.3f)
        if (minutePixels != null && minuteInk != null) {
            minuteBatch.draw(canvas, painter, minuteInk.toArgb(), rounding, opt.shadow, haloRgb, g.cell * 0.3f)
        }
    }
}
