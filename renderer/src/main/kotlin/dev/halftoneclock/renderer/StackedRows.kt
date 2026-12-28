package dev.halftoneclock.renderer

/**
 * Where the hour row and the minute row of a stacked digital clock sit.
 * Both rows are placed by the real height of their digits, so the visible gap between them is the same
 * for every font, however much empty space the font keeps above and below its numbers.
 */
internal object StackedRows {

    /** Vertical centers of the two rows, and the clear gap between the digits, all in the same unit as [rows]. */
    class Plan(val topCenter: Float, val bottomCenter: Float, val visibleGap: Float)

    /** @param rows height of the area, @param gap gap as a share of [rows], @param inkHeight height of one digit */
    fun plan(rows: Float, gap: Float, inkHeight: Float): Plan {
        val g = rows * gap
        val top = rows / 2f - g / 2f - inkHeight / 2f
        val bottom = rows / 2f + g / 2f + inkHeight / 2f
        return Plan(top, bottom, (bottom - inkHeight / 2f) - (top + inkHeight / 2f))
    }

    /** The height each row may take so that two rows and the gap fit in 88% of the area. */
    fun rowShare(gap: Float): Float = (0.88f - gap) / 2f
}
