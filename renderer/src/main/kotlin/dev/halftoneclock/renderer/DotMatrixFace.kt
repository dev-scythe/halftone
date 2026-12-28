package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.Typeface
import dev.halftoneclock.settings.Theme
import kotlin.math.min

/**
 * Digital time on a dot matrix.
 *
 * Variants: "round" and "square" dots. The layout follows the widget shape:
 * one row (HH:MM) on wide widgets, two rows (HH over MM) on square or tall ones.
 * Unlit dots stay faintly visible in the static layer.
 *
 * Resolution (option "resolution"):
 * - "classic": the chunky hand-drawn 5 by 7 font; the dot size grows with the widget
 * - "low", "medium", "high", "ultra": smooth digits from the clock font sampled onto small dots of a
 *   real size, so a bigger widget gets more dots
 * - "auto": classic while its dots would stay small, otherwise sampled
 */
internal class DotMatrixFace(private val variant: String) : FaceRenderer {

    private class Layout(
        val cols: Int,
        val rows: Int,
        /** Top-left cell of each digit, in time order. */
        val digitOrigins: List<Pair<Int, Int>>,
        /** Column of the colon, or -1 when there is none. */
        val colonCol: Int,
    )

    private val wide = Layout(25, 7, listOf(0 to 0, 6 to 0, 14 to 0, 20 to 0), colonCol = 12)
    private val stacked = Layout(11, 15, listOf(0 to 0, 6 to 0, 0 to 8, 6 to 8), colonCol = -1)

    private fun layoutFor(area: RectF): Layout = if (area.width() / area.height() < 1.3f) stacked else wide

    private fun painter() = DotPainter(if (variant == "square") "square" else "circle")

    private fun classic(area: RectF, theme: Theme, env: RenderEnv): Boolean = when (theme.clock.options.resolution) {
        "classic" -> true
        "auto" -> {
            val l = layoutFor(area)
            min(area.width() / l.cols, area.height() / l.rows) / env.density <= CLASSIC_MAX_CELL_DP
        }
        else -> false
    }

    private fun sampledGrid(area: RectF, theme: Theme, env: RenderEnv): CellGrid {
        val res = theme.clock.options.resolution
        return CellGrid.fit(area, CellGrid.cellDp(if (res == "auto") "medium" else res) * env.density)
    }

    private fun sampledRadius(g: CellGrid, theme: Theme): Float =
        g.cell * 0.5f * 0.82f * theme.clock.options.dotSize * (1f - 0.2f * theme.clock.options.clarity)

    private fun offColor(theme: Theme): Int =
        theme.clock.dotColor.toArgb(0.13f * (1f - 0.5f * theme.clock.options.clarity))

    private class Grid(val unit: Float, val ox: Float, val oy: Float) {
        fun x(col: Int) = ox + (col + 0.5f) * unit
        fun y(row: Int) = oy + (row + 0.5f) * unit
    }

    private fun grid(area: RectF, layout: Layout): Grid {
        val unit = min(area.width() / layout.cols, area.height() / layout.rows)
        return Grid(
            unit,
            area.centerX() - layout.cols * unit / 2f,
            area.centerY() - layout.rows * unit / 2f,
        )
    }

    private fun radius(grid: Grid, theme: Theme): Float =
        grid.unit * 0.5f * 0.82f * theme.clock.options.dotSize * (1f - 0.2f * theme.clock.options.clarity)

    override val ampmStyle: String get() = "dots"

    override fun ampmOffAlpha(theme: Theme): Float = 0.13f * (1f - 0.5f * theme.clock.options.clarity)

    override fun ampmLattice(area: RectF, theme: Theme, env: RenderEnv): FloatArray {
        if (!classic(area, theme, env)) {
            val g = sampledGrid(area, theme, env)
            return floatArrayOf(g.ox, g.oy, g.cell)
        }
        val g = grid(area, layoutFor(area))
        return floatArrayOf(g.ox, g.oy, g.unit)
    }

    override fun ampmMask(area: RectF, theme: Theme, env: RenderEnv): LitMask? {
        if (classic(area, theme, env)) return null
        val g = sampledGrid(area, theme, env)
        val use24 = TimeFmt.use24(theme, env)
        val pixels = TextMask.build(
            g,
            TextMask.stacked("auto", area),
            TimeFmt.hourText(env.time, use24, theme.clock.leadingZero),
            TimeFmt.minuteText(env.time),
            FontLibrary.typeface(theme.clock.font, Typeface.create("sans-serif", Typeface.BOLD)),
            gap = theme.clock.options.rowGap,
        )
        return LitMask(g.cols, g.rows, g.cell, g.ox, g.oy, BooleanArray(pixels.size) { pixels[it] >= 64 })
    }

    override fun ampmDotShape(theme: Theme): String = if (variant == "square") "square" else "circle"

    override fun textBounds(area: RectF, theme: Theme, env: RenderEnv): RectF {
        if (!classic(area, theme, env)) {
            return TextMask.bounds(sampledGrid(area, theme, env), TextMask.stacked("auto", area))
        }
        val layout = layoutFor(area)
        val g = grid(area, layout)
        return RectF(g.ox, g.oy, g.ox + layout.cols * g.unit, g.oy + layout.rows * g.unit)
    }

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        if (!classic(area, theme, env)) {
            val g = sampledGrid(area, theme, env)
            val r = sampledRadius(g, theme)
            val painter = painter()
            val off = offColor(theme)
            for (j in 0 until g.rows) for (i in 0 until g.cols) painter.draw(canvas, g.x(i), g.y(j), r, off)
            return
        }
        val layout = layoutFor(area)
        val g = grid(area, layout)
        val r = radius(g, theme)
        val painter = painter()
        val off = theme.clock.dotColor.toArgb(0.13f * (1f - 0.5f * theme.clock.options.clarity))

        for ((ox, oy) in layout.digitOrigins) {
            for (row in 0 until 7) for (col in 0 until 5) painter.draw(canvas, g.x(ox + col), g.y(oy + row), r, off)
        }
        if (layout.colonCol >= 0) {
            painter.draw(canvas, g.x(layout.colonCol), g.y(2), r, off)
            painter.draw(canvas, g.x(layout.colonCol), g.y(4), r, off)
        }
    }

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val opt = theme.clock.options
        val use24 = TimeFmt.use24(theme, env)
        val rounding = if (variant == "square") opt.cornerRounding else 0f
        val haloRgb = theme.clock.hands.halo.toArgb()
        val on = theme.clock.dotColor.toArgb()
        val painter = painter()

        if (!classic(area, theme, env)) {
            val g = sampledGrid(area, theme, env)
            val r = sampledRadius(g, theme)
            val pixels = TextMask.build(
                g,
                TextMask.stacked("auto", area),
                TimeFmt.hourText(env.time, use24, theme.clock.leadingZero),
                TimeFmt.minuteText(env.time),
                FontLibrary.typeface(theme.clock.font, Typeface.create("sans-serif", Typeface.BOLD)),
                gap = theme.clock.options.rowGap,
            )
            val cols = g.cols
            val rows = g.rows
            fun lit(i: Int, j: Int) = i in 0 until cols && j in 0 until rows && pixels[j * cols + i] >= 128
            val minuteInk = theme.clock.minuteColor
            val minutePixels = if (minuteInk != null) {
                TextMask.build(
                    g,
                    TextMask.stacked("auto", area),
                    TimeFmt.hourText(env.time, use24, theme.clock.leadingZero),
                    TimeFmt.minuteText(env.time),
                    FontLibrary.typeface(theme.clock.font, Typeface.create("sans-serif", Typeface.BOLD)),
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
                    if (!lit(i, j)) continue
                    val mask = if (rounding > 0f) DotPainter.cornerMask(lit(i, j - 1), lit(i, j + 1), lit(i - 1, j), lit(i + 1, j)) else 0
                    if (minutePixels != null && minutePixels[j * cols + i] >= 128) {
                        minuteBatch.add(g.x(i), g.y(j), r, mask)
                    } else {
                        batch.add(g.x(i), g.y(j), r, mask)
                    }
                }
            }
            batch.draw(canvas, painter, on, rounding, opt.shadow, haloRgb, g.cell * 0.3f)
            if (minutePixels != null && minuteInk != null) {
                minuteBatch.draw(canvas, painter, minuteInk.toArgb(), rounding, opt.shadow, haloRgb, g.cell * 0.3f)
            }
            return
        }

        val layout = layoutFor(area)
        val g = grid(area, layout)
        val r = radius(g, theme)
        val batch = DotBatch(4 * 35 + 4)
        val minuteBatch = DotBatch(2 * 35 + 2)

        val digits = TimeFmt.digits(env.time, use24, theme.clock.leadingZero)
        for (i in digits.indices) {
            val digit = digits[i]
            if (digit < 0) continue
            val (ox, oy) = layout.digitOrigins[i]
            val glyph = GLYPHS[digit]
            fun lit(col: Int, row: Int) = col in 0 until 5 && row in 0 until 7 && glyph[row][col] == '1'
            for (row in 0 until 7) {
                for (col in 0 until 5) {
                    if (!lit(col, row)) continue
                    val mask = if (rounding > 0f) DotPainter.cornerMask(lit(col, row - 1), lit(col, row + 1), lit(col - 1, row), lit(col + 1, row)) else 0
                    (if (i >= 2) minuteBatch else batch).add(g.x(ox + col), g.y(oy + row), r, mask)
                }
            }
        }
        batch.draw(canvas, painter, on, rounding, opt.shadow, haloRgb, g.unit * 0.3f)
        val minuteInk = (theme.clock.minuteColor ?: theme.clock.dotColor).toArgb()
        minuteBatch.draw(canvas, painter, minuteInk, rounding, opt.shadow, haloRgb, g.unit * 0.3f)

        if (layout.colonCol >= 0) {
            val accent = theme.clock.accent.toArgb()
            val colon = DotBatch(2)
            val all = if (rounding > 0f) DotPainter.cornerMask(false, false, false, false) else 0
            colon.add(g.x(layout.colonCol), g.y(2), r, all)
            colon.add(g.x(layout.colonCol), g.y(4), r, all)
            colon.draw(canvas, painter, accent, rounding, opt.shadow, haloRgb, g.unit * 0.3f)
        }
    }

    private companion object {
        /** Above this dot cell size (dp) the classic font looks too chunky, and auto switches to sampled digits. */
        const val CLASSIC_MAX_CELL_DP = 14f

        val GLYPHS: List<List<String>> = listOf(
            listOf("01110", "10001", "10011", "10101", "11001", "10001", "01110"),
            listOf("00100", "01100", "00100", "00100", "00100", "00100", "01110"),
            listOf("01110", "10001", "00001", "00010", "00100", "01000", "11111"),
            listOf("11110", "00001", "00001", "01110", "00001", "00001", "11110"),
            listOf("00010", "00110", "01010", "10010", "11111", "00010", "00010"),
            listOf("11111", "10000", "11110", "00001", "00001", "10001", "01110"),
            listOf("00110", "01000", "10000", "11110", "10001", "10001", "01110"),
            listOf("11111", "00001", "00010", "00100", "01000", "01000", "01000"),
            listOf("01110", "10001", "10001", "01110", "10001", "10001", "01110"),
            listOf("01110", "10001", "10001", "01111", "00001", "00010", "01100"),
        )
    }
}
