package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.graphics.Typeface
import dev.halftoneclock.settings.Theme
import kotlin.math.max
import kotlin.math.min

/**
 * Digital time inside progress rings. The outer ring shows minutes, the inner ring hours.
 *
 * Variants:
 * - "arcs": two plain progress arcs
 * - "single": one ring for the minute
 * - "fade": two arcs that fade out toward their tail, brightest at the current moment
 * - "segments": sixty small dashes for minutes and twelve for hours, lit up to now
 * - "dots": halftone dots around the rings that grow toward the current moment
 *
 * Optionally the weekday and date are drawn under the time.
 */
internal class RingFace(private val variant: String) : FaceRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val lightSans = Typeface.create("sans-serif-light", Typeface.NORMAL)
    private val regularSans = Typeface.create("sans-serif", Typeface.NORMAL)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = lightSans }
    private val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = regularSans }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val fitter = TextFitter(textPaint)
    private val dateFitter = TextFitter(datePaint)
    private val matrix = Matrix()

    private fun single() = variant == "single"

    private class Geometry(val cx: Float, val cy: Float, val width: Float, val outerR: Float, val innerR: Float, val size: Float)

    private fun geometry(area: RectF, theme: Theme): Geometry {
        val size = min(area.width(), area.height())
        val w = size * theme.clock.options.ringWidth
        val outer = size * 0.46f - w / 2f
        val inner = outer - w - size * 0.035f
        return Geometry(area.centerX(), area.centerY(), w, outer, inner, size)
    }

    private fun oval(g: Geometry, r: Float) = RectF(g.cx - r, g.cy - r, g.cx + r, g.cy + r)

    // ------------------------------------------------------------ static

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val g = geometry(area, theme)
        val clock = theme.clock
        val faint = clock.dotColor.toArgb(0.2f)
        when (variant) {
            "segments" -> {
                paint.color = faint
                dashes(canvas, g, g.outerR, 60, g.width * 0.25f, g.width)
                if (!single()) dashes(canvas, g, g.innerR, 12, g.width * 0.45f, g.width)
            }
            "dots" -> {
                val painter = DotPainter(clock.options.dotShape)
                for (k in 0 until 60) painter.draw(canvas, px(g, g.outerR, k * 6f), py(g, g.outerR, k * 6f), g.width * 0.14f, faint)
                for (k in 0 until 12) painter.draw(canvas, px(g, g.innerR, k * 30f), py(g, g.innerR, k * 30f), g.width * 0.2f, faint)
            }
            else -> {
                paint.color = faint
                paint.strokeWidth = g.width
                canvas.drawOval(oval(g, g.outerR), paint)
                if (!single()) canvas.drawOval(oval(g, g.innerR), paint)
            }
        }
    }

    private fun px(g: Geometry, r: Float, deg: Float) = g.cx + r * sinDeg(deg)
    private fun py(g: Geometry, r: Float, deg: Float) = g.cy - r * cosDeg(deg)

    private fun dash(canvas: Canvas, g: Geometry, r: Float, deg: Float, strokeW: Float, len: Float) {
        paint.strokeWidth = strokeW
        canvas.drawLine(
            px(g, r - len / 2f, deg), py(g, r - len / 2f, deg),
            px(g, r + len / 2f, deg), py(g, r + len / 2f, deg),
            paint,
        )
    }

    private fun dashes(canvas: Canvas, g: Geometry, r: Float, count: Int, strokeW: Float, len: Float) {
        val step = 360f / count
        for (k in 0 until count) dash(canvas, g, r, k * step, strokeW, len)
    }

    // ------------------------------------------------------------ dynamic

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val g = geometry(area, theme)
        val clock = theme.clock
        val time = env.time
        val minuteFraction = (time.minute + time.second / 60f) / 60f
        val hourFraction = ((time.hour % 12) + time.minute / 60f) / 12f
        val minuteColor = clock.dotColor.toArgb()
        val hourColor = clock.accent.toArgb()

        when (variant) {
            "fade" -> {
                fadeArc(canvas, g, g.outerR, minuteFraction, minuteColor)
                if (!single()) fadeArc(canvas, g, g.innerR, hourFraction, hourColor)
            }
            "segments" -> {
                paint.color = minuteColor
                for (k in 0..time.minute) dash(canvas, g, g.outerR, k * 6f, g.width * 0.25f, g.width)
                paint.color = hourColor
                for (k in 0..(time.hour % 12)) dash(canvas, g, g.innerR, k * 30f, g.width * 0.45f, g.width)
            }
            "dots" -> {
                val painter = DotPainter(clock.options.dotShape)
                val m = time.minute
                for (k in 0..m) {
                    val grow = 0.35f + 0.65f * (if (m == 0) 1f else k / m.toFloat())
                    painter.draw(canvas, px(g, g.outerR, k * 6f), py(g, g.outerR, k * 6f), g.width * 0.5f * grow, minuteColor)
                }
                val h = time.hour % 12
                for (k in 0..h) {
                    val grow = 0.5f + 0.5f * (if (h == 0) 1f else k / h.toFloat())
                    painter.draw(canvas, px(g, g.innerR, k * 30f), py(g, g.innerR, k * 30f), g.width * 0.6f * grow, hourColor)
                }
            }
            else -> {
                paint.shader = null
                paint.strokeWidth = g.width
                paint.color = minuteColor
                canvas.drawArc(oval(g, g.outerR), -90f, max(minuteFraction * 360f, 0.5f), false, paint)
                if (!single()) {
                    paint.color = hourColor
                    canvas.drawArc(oval(g, g.innerR), -90f, max(hourFraction * 360f, 0.5f), false, paint)
                }
            }
        }
        drawTime(canvas, g, theme, env)
    }

    /**
     * An arc that is transparent at its tail and fully colored at its head, with a round head.
     *
     * Two details matter here. A paint with a shader still multiplies the shader by the paint's own
     * alpha, so the paint is made fully opaque first (the faint track rings leave it at about 20%).
     * And the arc has flat ends: a round cap at the tail would reach back past twelve o'clock and
     * pick up the bright end of the gradient there. The round head is a separate dot.
     */
    private fun fadeArc(canvas: Canvas, g: Geometry, r: Float, fraction: Float, color: Int) {
        val frac = fraction.coerceIn(0.002f, 1f)
        val rgb = color and 0xFFFFFF
        val maxAlpha = Color.alpha(color)

        // Ease the fade so the tail dies out smoothly and the head stays strong.
        val stops = FADE_STEPS + 1
        val colors = IntArray(stops + 1)
        val positions = FloatArray(stops + 1)
        for (k in 0 until stops) {
            val t = k / FADE_STEPS.toFloat()
            val a = (maxAlpha * Math.pow(t.toDouble(), FADE_CURVE)).toInt().coerceIn(0, 255)
            colors[k] = (a shl 24) or rgb
            positions[k] = frac * t
        }
        colors[stops] = color
        positions[stops] = 1f

        val shader = SweepGradient(g.cx, g.cy, colors, positions)
        // The gradient starts at three o'clock; turn it to start at twelve.
        matrix.setRotate(-90f, g.cx, g.cy)
        shader.setLocalMatrix(matrix)

        paint.shader = shader
        paint.color = Color.BLACK
        paint.alpha = 255
        paint.strokeWidth = g.width
        paint.strokeCap = Paint.Cap.BUTT
        canvas.drawArc(oval(g, r), -90f, max(frac * 360f, 0.5f), false, paint)
        paint.shader = null
        paint.strokeCap = Paint.Cap.ROUND

        // The round head of the arc. Only the half of the dot that reaches past the end of the arc is drawn:
        // a whole dot would overlap the arc, and where the color is see-through the overlap shows as a
        // brighter circle at the end of the ring.
        val headDeg = frac * 360f
        fillPaint.color = color
        canvas.save()
        canvas.rotate(headDeg, g.cx, g.cy)
        canvas.clipRect(g.cx, g.cy - r - g.width, g.cx + g.width, g.cy - r + g.width)
        canvas.drawCircle(g.cx, g.cy - r, g.width / 2f, fillPaint)
        canvas.restore()
    }

    private fun lineText(kind: String, env: RenderEnv, use24: Boolean, theme: Theme): String = when (kind) {
        "weekday" -> env.weekdayText.ifBlank { env.dateText.substringBefore(' ') }
        "date" -> env.shortDateText.ifBlank { env.dateText.substringAfter(' ', "") }
        "ampm" -> if (use24 && theme.clock.ampm.onlyIn12Hour) "" else if (env.time.hour < 12) "AM" else "PM"
        else -> ""
    }

    private fun drawTime(canvas: Canvas, g: Geometry, theme: Theme, env: RenderEnv) {
        val clock = theme.clock
        textPaint.typeface = FontLibrary.typeface(clock.font, lightSans)
        datePaint.typeface = FontLibrary.typeface(clock.font, regularSans)
        val use24 = TimeFmt.use24(theme, env)
        val text = TimeFmt.hourText(env.time, use24, clock.leadingZero) + ":" + TimeFmt.minuteText(env.time)
        val clearR = if (single() || variant == "dots" || variant == "segments") {
            (if (single()) g.outerR else g.innerR) - g.width
        } else {
            g.innerR - g.width
        }

        // The two optional lines, one above and one under the time.
        var above = if (clock.showDate) lineText(clock.lineAbove, env, use24, theme) else ""
        var below = if (clock.showDate) lineText(clock.lineBelow, env, use24, theme) else ""
        val ampmShown = clock.ampm.enabled && (!use24 || !clock.ampm.onlyIn12Hour)
        val hasAmPmLine = clock.showDate && (clock.lineAbove == "ampm" || clock.lineBelow == "ampm")
        // A small AM/PM raised after the time, unless it already has a line of its own.
        val mark = if (ampmShown && !hasAmPmLine) (if (env.time.hour < 12) "AM" else "PM") else null
        val top = above.isNotBlank()
        val bottom = below.isNotBlank()
        val lines = (if (top) 1 else 0) + (if (bottom) 1 else 0)

        val boxW = clearR * 2f * 0.78f
        val boxH = g.size * (if (lines == 2) 0.17f else if (lines == 1) 0.2f else 0.22f)
        fitter.fit("00:00", RectF(0f, 0f, boxW, boxH))
        if (mark != null) {
            // The time stays exactly centered and gives up only a little size (8%), because the mark
            // hangs on its right shoulder and may use the free margin inside the ring.
            fitter.fit("00:00", RectF(0f, 0f, boxW * 0.92f, boxH))
        }
        val textSize = textPaint.textSize

        val offset = textSize * 0.8f
        val timeY = g.cy + offset * ((if (top) 1 else 0) - (if (bottom) 1 else 0)) / 2f
        fitter.drawCentered(canvas, text, g.cx, timeY, clock.textColor.toArgb())
        if (mark != null) {
            val timeWidth = textPaint.measureText(text)
            val spacing = textSize * 0.08f
            var markSize = textSize * 0.28f
            datePaint.textSize = markSize
            var markWidth = datePaint.measureText(mark)
            // Shrink the mark itself, never the clock further, if it would touch the ring.
            val room = clearR * 0.97f - (timeWidth / 2f + spacing)
            if (markWidth > room && room > 0f) {
                markSize *= room / markWidth
                datePaint.textSize = markSize
                markWidth = datePaint.measureText(mark)
            }
            val markCx = g.cx + timeWidth / 2f + spacing + markWidth / 2f
            dateFitter.drawCentered(canvas, mark, markCx, timeY - textSize * 0.25f, clock.textColor.toArgb(0.75f))
        }

        val lineColor = clock.textColor.toArgb(0.75f)
        fun drawLine(value: String, centerY: Float) {
            val wanted = textSize * 0.3f
            val dy = kotlin.math.abs(centerY - g.cy) + wanted * 0.4f
            val chord = 2f * kotlin.math.sqrt(max(0f, clearR * clearR - dy * dy)) * 0.92f
            dateFitter.fit(value, RectF(0f, 0f, min(chord, boxW), wanted))
            dateFitter.drawCentered(canvas, value, g.cx, centerY, lineColor)
        }
        if (top) drawLine(above, timeY - offset)
        if (bottom) drawLine(below, timeY + offset)
    }

    private companion object {
        const val FADE_STEPS = 5
        const val FADE_CURVE = 1.4
    }
}
