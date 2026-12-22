package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import dev.halftoneclock.settings.Theme
import kotlin.math.max
import kotlin.math.min

/**
 * Digital time inside progress rings.
 *
 * Variants:
 * - "arcs": outer ring is the minute, inner ring is the hour (of twelve)
 * - "single": one ring for the minute
 */
internal class RingFace(private val variant: String) : FaceRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
    }
    private val fitter = TextFitter(textPaint)

    private fun single() = variant == "single"

    private fun ringRect(area: RectF, radius: Float) =
        RectF(area.centerX() - radius, area.centerY() - radius, area.centerX() + radius, area.centerY() + radius)

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme) {
        val size = min(area.width(), area.height())
        paint.color = theme.clock.dotColor.toArgb(0.2f)
        if (single()) {
            paint.strokeWidth = size * 0.07f
            canvas.drawOval(ringRect(area, size * 0.44f), paint)
        } else {
            paint.strokeWidth = size * 0.055f
            canvas.drawOval(ringRect(area, size * 0.45f), paint)
            canvas.drawOval(ringRect(area, size * 0.355f), paint)
        }
    }

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val clock = theme.clock
        val size = min(area.width(), area.height())
        val time = env.time
        val minuteSweep = max((time.minute + time.second / 60f) / 60f * 360f, 0.5f)

        paint.color = clock.dotColor.toArgb()
        if (single()) {
            paint.strokeWidth = size * 0.07f
            canvas.drawArc(ringRect(area, size * 0.44f), -90f, minuteSweep, false, paint)
        } else {
            paint.strokeWidth = size * 0.055f
            canvas.drawArc(ringRect(area, size * 0.45f), -90f, minuteSweep, false, paint)
            val hourSweep = max(((time.hour % 12) + time.minute / 60f) / 12f * 360f, 0.5f)
            paint.color = clock.accent.toArgb()
            canvas.drawArc(ringRect(area, size * 0.355f), -90f, hourSweep, false, paint)
        }

        val use24 = TimeFmt.use24(theme, env)
        val text = TimeFmt.hourText(time, use24) + ":" + TimeFmt.minuteText(time)
        val boxW = size * if (single()) 0.62f else 0.5f
        val box = RectF(0f, 0f, boxW, size * 0.22f)
        fitter.fit("00:00", box)
        fitter.drawCentered(canvas, text, area.centerX(), area.centerY(), clock.textColor.toArgb())
    }
}
