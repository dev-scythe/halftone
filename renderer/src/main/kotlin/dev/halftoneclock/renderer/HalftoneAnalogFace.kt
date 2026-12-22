package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import dev.halftoneclock.settings.Hand
import dev.halftoneclock.settings.Theme
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

/**
 * Analog clock whose dial is a halftone dot field.
 *
 * Variants:
 * - "radial": dots grow from the center toward the edge
 * - "corner": dots grow from the top right toward the bottom left
 *
 * Hands and hour markers have a dark halo so the time stays readable on any wallpaper.
 */
internal class HalftoneAnalogFace(private val variant: String) : FaceRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme) {
        val clock = theme.clock
        val opt = clock.options
        val size = min(area.width(), area.height())
        val cx = area.centerX()
        val cy = area.centerY()
        val radius = size * 0.48f

        val spacing = size * opt.dotSpacing
        val maxDot = spacing * 0.46f * opt.dotSize * (1f - 0.4f * opt.clarity)
        val dotLimit = spacing * 0.65f
        val corner = variant == "corner"
        val cornerSpan = radius * 2f * 1.4142135f

        paint.style = Paint.Style.FILL
        paint.color = clock.dotColor.toArgb(1f - 0.55f * opt.clarity)

        val steps = ceil(radius / spacing).toInt()
        for (i in -steps..steps) {
            for (j in -steps..steps) {
                val x = cx + i * spacing
                val y = cy + j * spacing
                val d = hypot(x - cx, y - cy)
                if (d > radius) continue
                val grow = if (corner) {
                    val fromCorner = hypot(x - (cx - radius), y - (cy + radius))
                    (1f - (fromCorner / cornerSpan).coerceIn(0f, 1f)).pow(1.4f)
                } else {
                    (d / radius).pow(1.5f)
                }
                val r = min(maxDot * (0.12f + 0.88f * grow), dotLimit)
                if (r < 0.4f) continue
                canvas.drawCircle(x, y, r, paint)
            }
        }

        drawMarkers(canvas, cx, cy, size, radius * 0.82f, theme)
    }

    private fun drawMarkers(canvas: Canvas, cx: Float, cy: Float, size: Float, ring: Float, theme: Theme) {
        val clock = theme.clock
        for (k in 0 until 12) {
            val deg = k * 30f
            val x = cx + ring * sinDeg(deg)
            val y = cy - ring * cosDeg(deg)
            val r = size * if (k % 3 == 0) 0.022f else 0.013f
            paint.style = Paint.Style.FILL
            paint.color = clock.hands.halo.toArgb()
            canvas.drawCircle(x, y, r + size * 0.008f, paint)
            paint.color = clock.markerColor.toArgb()
            canvas.drawCircle(x, y, r, paint)
        }
    }

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, time: ClockTime) {
        val clock = theme.clock
        val size = min(area.width(), area.height())
        val cx = area.centerX()
        val cy = area.centerY()

        val hourDeg = ((time.hour % 12) + time.minute / 60f) * 30f
        val minuteDeg = (time.minute + time.second / 60f) * 6f

        drawHand(canvas, cx, cy, size, hourDeg, clock.hands.hour, theme)
        drawHand(canvas, cx, cy, size, minuteDeg, clock.hands.minute, theme)

        paint.style = Paint.Style.FILL
        paint.color = clock.hands.halo.toArgb()
        canvas.drawCircle(cx, cy, size * 0.032f, paint)
        paint.color = clock.accent.toArgb()
        canvas.drawCircle(cx, cy, size * 0.022f, paint)
    }

    private fun drawHand(canvas: Canvas, cx: Float, cy: Float, size: Float, deg: Float, hand: Hand, theme: Theme) {
        val ex = cx + size * hand.length * sinDeg(deg)
        val ey = cy - size * hand.length * cosDeg(deg)
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND

        paint.strokeWidth = size * (hand.width + 0.014f)
        paint.color = theme.clock.hands.halo.toArgb()
        canvas.drawLine(cx, cy, ex, ey, paint)

        paint.strokeWidth = size * hand.width
        paint.color = hand.color.toArgb()
        canvas.drawLine(cx, cy, ex, ey, paint)

        paint.style = Paint.Style.FILL
    }

    private fun sinDeg(deg: Float): Float = sin(Math.toRadians(deg.toDouble())).toFloat()
    private fun cosDeg(deg: Float): Float = cos(Math.toRadians(deg.toDouble())).toFloat()
}
