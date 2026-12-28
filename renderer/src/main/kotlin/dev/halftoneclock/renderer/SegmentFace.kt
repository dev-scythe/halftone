package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import dev.halftoneclock.settings.Theme
import kotlin.math.max
import kotlin.math.min

/**
 * A seven-segment display, like a calculator or a digital watch.
 *
 * Variants:
 * - "lcd": the segments that are off stay faintly visible behind the lit ones
 * - "clean": only the lit segments are drawn
 *
 * Options: segment thickness, slant, how visible the unlit segments are, and the size of the
 * minutes relative to the hours (digits sit on a common baseline). The lit segments use the dot
 * color, the unlit ones the marker color.
 */
internal class SegmentFace(private val variant: String) : FaceRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val path = Path()

    private class Geometry(
        val digitX: FloatArray,
        val digitW: FloatArray,
        val digitH: FloatArray,
        val thickness: FloatArray,
        val bottom: Float,
        val colonX: Float,
        val colonSize: Float,
        val pivotX: Float,
        val bounds: RectF,
    )

    private fun geometry(area: RectF, theme: Theme, env: RenderEnv): Geometry {
        val opt = theme.clock.options
        val use24 = TimeFmt.use24(theme, env)
        val digits = TimeFmt.digits(env.time, use24, theme.clock.leadingZero)
        val collapse = variant == "clean" && digits[0] < 0
        val minuteScale = opt.minuteScale
        val widthRatio = 0.56f
        // The gap between two digits grows with the segment thickness, so thick segments never touch.
        val gap = max(0.22f, 1.5f * opt.segThickness)
        val hw = widthRatio
        val mw = widthRatio * minuteScale
        val hourBlock = if (collapse) hw else 2 * hw + gap * hw
        val showColon = showColon(opt.colonMode, minuteScale)
        // Without a colon the hours and minutes are still set apart by a clear gap.
        val colon = if (showColon) hw * 0.4f else 0f
        val colonPad = if (showColon) hw * 0.12f else hw * 0.2f
        val minuteBlock = 2 * mw + gap * mw
        val height = max(1f, minuteScale)
        val total = hourBlock + colonPad + colon + colonPad + minuteBlock + opt.segSlant * height
        val k = min(area.width() * 0.96f / total, area.height() * 0.92f / height)

        val x0 = area.centerX() - total * k / 2f
        val bottom = area.centerY() + height * k / 2f
        val xs = FloatArray(4)
        val ws = FloatArray(4)
        val hs = FloatArray(4)
        val ts = FloatArray(4)
        var x = x0
        for (i in 0..3) {
            val hour = i < 2
            ws[i] = (if (hour) hw else mw) * k
            hs[i] = (if (hour) 1f else minuteScale) * k
            ts[i] = ws[i] * opt.segThickness
        }
        if (!collapse) {
            xs[0] = x; x += ws[0] + gap * ws[0]
        } else {
            xs[0] = x
        }
        xs[1] = x; x += ws[1]
        val colonX = if (showColon) x + (colonPad + colon / 2f) * k else Float.NaN
        x += (colonPad * 2 + colon) * k
        xs[2] = x; x += ws[2] + gap * ws[2]
        xs[3] = x; x += ws[3]
        val bounds = RectF(x0, bottom - height * k, x0 + total * k, bottom)
        return Geometry(xs, ws, hs, ts, bottom, colonX, ws[1] * opt.segThickness * 1.1f, area.centerX(), bounds)
    }

    /** "auto" hides the colon when the hours and minutes differ in size (the size already tells them apart). */
    private fun showColon(mode: String, minuteScale: Float): Boolean = when (mode) {
        "always" -> true
        "never" -> false
        else -> kotlin.math.abs(minuteScale - 1f) < 0.02f
    }

    override val ampmStyle: String get() = "segments"

    override fun ampmDotShape(theme: Theme): String = "square"

    override fun textBounds(area: RectF, theme: Theme, env: RenderEnv): RectF = geometry(area, theme, env).bounds

    private fun withSlant(canvas: Canvas, g: Geometry, slant: Float, block: () -> Unit) {
        canvas.save()
        if (slant > 0f) {
            canvas.translate(g.pivotX, g.bottom)
            canvas.skew(-slant, 0f)
            canvas.translate(-g.pivotX, -g.bottom)
        }
        block()
        canvas.restore()
    }

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val g = geometry(area, theme, env)
        val opt = theme.clock.options
        withSlant(canvas, g, opt.segSlant) {
            if (variant == "lcd") {
                path.rewind()
                for (i in 0..3) addDigit(path, g.digitX[i], g.bottom - g.digitH[i], g.digitW[i], g.digitH[i], g.thickness[i], ALL)
                paint.color = theme.clock.markerColor.toArgb(opt.ghost)
                canvas.drawPath(path, paint)
            }
        }
    }

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val g = geometry(area, theme, env)
        val use24 = TimeFmt.use24(theme, env)
        val digits = TimeFmt.digits(env.time, use24, theme.clock.leadingZero)
        withSlant(canvas, g, theme.clock.options.segSlant) {
            val hourColor = theme.clock.dotColor.toArgb()
            val minuteColor = (theme.clock.minuteColor ?: theme.clock.dotColor).toArgb()
            for (part in 0..1) {
                path.rewind()
                for (i in part * 2..part * 2 + 1) {
                    val d = digits[i]
                    if (d < 0) continue
                    addDigit(path, g.digitX[i], g.bottom - g.digitH[i], g.digitW[i], g.digitH[i], g.thickness[i], GLYPHS[d])
                }
                paint.color = if (part == 0) hourColor else minuteColor
                canvas.drawPath(path, paint)
            }
            // The colon is drawn here, not in the cached layer: its place depends on the digits.
            if (!g.colonX.isNaN()) {
                paint.color = hourColor
                val half = g.colonSize / 2f
                val top = g.bottom - g.digitH[1]
                for (f in floatArrayOf(0.33f, 0.67f)) {
                    val cy = top + g.digitH[1] * f
                    canvas.drawRect(g.colonX - half, cy - half, g.colonX + half, cy + half, paint)
                }
            }
        }
    }

    /** Adds the segments in [mask] (bit 0 = a ... bit 6 = g) of one digit to [out]. */
    private fun addDigit(out: Path, x: Float, y: Float, w: Float, h: Float, t: Float, mask: Int) {
        val gap = t * 0.1f
        val half = t / 2f
        val left = x + half
        val right = x + w - half
        val top = y + half
        val mid = y + h / 2f
        val bottom = y + h - half
        // Horizontal bars a, g, d.
        if (mask and A != 0) bar(out, left + gap, right - gap, top, t)
        if (mask and G != 0) bar(out, left + gap, right - gap, mid, t)
        if (mask and D != 0) bar(out, left + gap, right - gap, bottom, t)
        // Vertical bars f, b (upper) and e, c (lower).
        if (mask and F != 0) post(out, left, top + gap, mid - gap, t)
        if (mask and B != 0) post(out, right, top + gap, mid - gap, t)
        if (mask and E != 0) post(out, left, mid + gap, bottom - gap, t)
        if (mask and C != 0) post(out, right, mid + gap, bottom - gap, t)
    }

    /** A horizontal bar with pointed ends, centered on y. */
    private fun bar(out: Path, xl: Float, xr: Float, yc: Float, t: Float) {
        val h = t / 2f
        out.moveTo(xl, yc)
        out.lineTo(xl + h, yc - h)
        out.lineTo(xr - h, yc - h)
        out.lineTo(xr, yc)
        out.lineTo(xr - h, yc + h)
        out.lineTo(xl + h, yc + h)
        out.close()
    }

    /** A vertical bar with pointed ends, centered on x. */
    private fun post(out: Path, xc: Float, yt: Float, yb: Float, t: Float) {
        val h = t / 2f
        out.moveTo(xc, yt)
        out.lineTo(xc + h, yt + h)
        out.lineTo(xc + h, yb - h)
        out.lineTo(xc, yb)
        out.lineTo(xc - h, yb - h)
        out.lineTo(xc - h, yt + h)
        out.close()
    }

    private companion object {
        const val A = 1
        const val B = 2
        const val C = 4
        const val D = 8
        const val E = 16
        const val F = 32
        const val G = 64
        const val ALL = 127
        val GLYPHS = intArrayOf(
            A or B or C or D or E or F,      // 0
            B or C,                          // 1
            A or B or D or E or G,           // 2
            A or B or C or D or G,           // 3
            B or C or F or G,                // 4
            A or C or D or F or G,           // 5
            A or C or D or E or F or G,      // 6
            A or B or C,                     // 7
            ALL,                             // 8
            A or B or C or D or F or G,      // 9
        )
    }
}
