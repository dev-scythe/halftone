package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.RectF
import dev.halftoneclock.settings.Theme
import kotlin.math.min

/**
 * Digital time on a classic 5 by 7 dot matrix.
 *
 * Variants: "round" and "square" dots. The layout follows the widget shape:
 * one row (HH:MM) on wide widgets, two rows (HH over MM) on square or tall ones.
 * Unlit dots stay faintly visible in the static layer.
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

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme) {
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
        val layout = layoutFor(area)
        val g = grid(area, layout)
        val r = radius(g, theme)
        val painter = painter()
        val on = theme.clock.dotColor.toArgb()

        val digits = TimeFmt.digits(env.time, TimeFmt.use24(theme, env))
        for (i in digits.indices) {
            val digit = digits[i]
            if (digit < 0) continue
            val (ox, oy) = layout.digitOrigins[i]
            val glyph = GLYPHS[digit]
            for (row in 0 until 7) {
                val bits = glyph[row]
                for (col in 0 until 5) {
                    if (bits[col] == '1') painter.draw(canvas, g.x(ox + col), g.y(oy + row), r, on)
                }
            }
        }
        if (layout.colonCol >= 0) {
            val accent = theme.clock.accent.toArgb()
            painter.draw(canvas, g.x(layout.colonCol), g.y(2), r, accent)
            painter.draw(canvas, g.x(layout.colonCol), g.y(4), r, accent)
        }
    }

    private companion object {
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
