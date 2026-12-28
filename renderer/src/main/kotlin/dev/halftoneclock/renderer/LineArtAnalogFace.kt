package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import dev.halftoneclock.settings.Theme
import kotlin.math.min

/**
 * Plain analog clock drawn with fine lines.
 *
 * Variants:
 * - "classic": a ring with sixty ticks (or sixty dots with the "dots" marker style), longer at the hours
 * - "minimal": a thin ring and the hour markers of the theme's marker style
 */
internal class LineArtAnalogFace(private val variant: String) : FaceRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val clock = theme.clock
        val size = min(area.width(), area.height())
        val cx = area.centerX()
        val cy = area.centerY()
        val outer = size * 0.47f

        val mo = size * clock.options.markerOffset
        val fillColor = clock.dialFill
        if (fillColor != null) {
            paint.style = Paint.Style.FILL
            paint.color = fillColor.toArgb()
            canvas.drawCircle(cx, cy, outer, paint)
        }
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = size * 0.006f
        paint.color = clock.dotColor.toArgb()
        if (clock.options.outline) canvas.drawCircle(cx, cy, outer, paint)

        val parts = AnalogParts(theme)
        if (variant == "minimal") {
            parts.drawMarkers(canvas, cx, cy, size, outer * 0.8f + mo)
            return
        }

        when (clock.markerStyle) {
            "none" -> Unit
            "dots" -> {
                // Sixty round dots on one circle: small at the minutes, larger at the hours.
                paint.style = Paint.Style.FILL
                val ring = outer - size * 0.03f + mo
                for (k in 0 until 60) {
                    val hour = k % 5 == 0
                    val quarter = k % 15 == 0
                    val r = size * if (quarter) 0.016f else if (hour) 0.011f else 0.0055f
                    paint.color = clock.markerColor.toArgb(if (hour) 1f else 0.6f)
                    canvas.drawCircle(cx + ring * sinDeg(k * 6f), cy - ring * cosDeg(k * 6f), r, paint)
                }
                paint.style = Paint.Style.STROKE
            }
            else -> {
                // "bars": sixty ticks, longer at the hours. "numerals": only the minute ticks,
                // the numbers take the place of the hour ticks.
                for (k in 0 until 60) {
                    val hour = k % 5 == 0
                    if (hour && clock.markerStyle == "numerals") continue
                    val len = size * if (hour) 0.05f else 0.022f
                    val deg = k * 6f
                    paint.strokeWidth = size * if (hour) 0.01f else 0.005f
                    paint.color = clock.markerColor.toArgb(if (hour) 1f else 0.6f)
                    canvas.drawLine(
                        cx + (outer + mo - size * 0.012f) * sinDeg(deg),
                        cy - (outer + mo - size * 0.012f) * cosDeg(deg),
                        cx + (outer + mo - size * 0.012f - len) * sinDeg(deg),
                        cy - (outer + mo - size * 0.012f - len) * cosDeg(deg),
                        paint,
                    )
                }
            }
        }
        paint.style = Paint.Style.FILL
        if (clock.markerStyle == "numerals") parts.drawMarkers(canvas, cx, cy, size, outer - size * 0.066f + mo, numeralBox = 0.07f)
    }

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val size = min(area.width(), area.height())
        // With numbers at the rim, the minute hand stops short so its tip never covers one.
        val shown = if (theme.clock.markerStyle == "numerals" && variant != "minimal") {
            val hands = theme.clock.hands
            theme.copy(clock = theme.clock.copy(hands = hands.copy(minute = hands.minute.copy(length = min(hands.minute.length, 0.36f)))))
        } else theme
        AnalogParts(shown).drawHands(canvas, area.centerX(), area.centerY(), size, env.time)
    }
}
