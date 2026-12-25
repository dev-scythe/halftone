package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import dev.halftoneclock.settings.Hand
import dev.halftoneclock.settings.Theme
import kotlin.math.cos
import kotlin.math.sin

/**
 * Markers, numerals and hands, shared by the analog faces.
 * Everything gets a halo (a dark or light outline) so it stays readable on any wallpaper.
 */
internal class AnalogParts(private val theme: Theme) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = FontLibrary.typeface(theme.clock.font, Typeface.create("sans-serif-medium", Typeface.NORMAL))
    }
    private val fitter = TextFitter(textPaint)
    private val path = Path()
    private val matrix = Matrix()

    /** Draws the twelve hour markers on a ring of radius [ring] in the theme's marker style. */
    fun drawMarkers(canvas: Canvas, cx: Float, cy: Float, size: Float, ring: Float, numeralBox: Float = 0.09f) {
        val clock = theme.clock
        val halo = clock.hands.halo.toArgb()
        val color = clock.markerColor.toArgb()

        when (clock.markerStyle) {
            "none" -> Unit
            "bars" -> {
                paint.style = Paint.Style.STROKE
                paint.strokeCap = Paint.Cap.ROUND
                for (k in 0 until 12) {
                    val major = k % 3 == 0
                    val half = size * (if (major) 0.04f else 0.022f)
                    val width = size * (if (major) 0.016f else 0.01f)
                    val sx = cx + (ring - half) * sinDeg(k * 30f)
                    val sy = cy - (ring - half) * cosDeg(k * 30f)
                    val ex = cx + (ring + half) * sinDeg(k * 30f)
                    val ey = cy - (ring + half) * cosDeg(k * 30f)
                    paint.strokeWidth = width + size * 0.012f
                    paint.color = halo
                    canvas.drawLine(sx, sy, ex, ey, paint)
                    paint.strokeWidth = width
                    paint.color = color
                    canvas.drawLine(sx, sy, ex, ey, paint)
                }
                paint.style = Paint.Style.FILL
            }
            "numerals" -> {
                val box = RectF(0f, 0f, size * numeralBox, size * numeralBox)
                fitter.fit("00", box)
                for (k in 1..12) {
                    val deg = k * 30f
                    fitter.drawCentered(
                        canvas,
                        k.toString(),
                        cx + ring * sinDeg(deg),
                        cy - ring * cosDeg(deg),
                        color,
                        halo,
                        size * 0.012f,
                    )
                }
            }
            else -> {
                paint.style = Paint.Style.FILL
                for (k in 0 until 12) {
                    val x = cx + ring * sinDeg(k * 30f)
                    val y = cy - ring * cosDeg(k * 30f)
                    val r = size * if (k % 3 == 0) 0.022f else 0.013f
                    paint.color = halo
                    canvas.drawCircle(x, y, r + size * 0.008f, paint)
                    paint.color = color
                    canvas.drawCircle(x, y, r, paint)
                }
            }
        }
    }

    /** Draws hour and minute hand and the centre cap. */
    fun drawHands(canvas: Canvas, cx: Float, cy: Float, size: Float, time: ClockTime) {
        val hands = theme.clock.hands
        val hourDeg = ((time.hour % 12) + time.minute / 60f) * 30f
        val minuteDeg = (time.minute + time.second / 60f) * 6f

        drawHand(canvas, cx, cy, size, hourDeg, hands.hour, hands.style)
        drawHand(canvas, cx, cy, size, minuteDeg, hands.minute, hands.style)

        paint.style = Paint.Style.FILL
        paint.color = hands.halo.toArgb()
        canvas.drawCircle(cx, cy, size * 0.032f, paint)
        paint.color = theme.clock.accent.toArgb()
        canvas.drawCircle(cx, cy, size * 0.022f, paint)
    }

    private fun drawHand(canvas: Canvas, cx: Float, cy: Float, size: Float, deg: Float, hand: Hand, style: String) {
        val len = size * hand.length
        val w = size * hand.width

        // Built pointing up with the pivot at (0, 0), then rotated and moved into place.
        path.rewind()
        when (style) {
            "tapered" -> {
                val base = w * 1.5f
                path.moveTo(-base / 2f, w * 0.6f)
                path.lineTo(base / 2f, w * 0.6f)
                path.lineTo(w * 0.12f, -len)
                path.lineTo(-w * 0.12f, -len)
                path.close()
            }
            "needle" -> {
                path.addRect(-w * 0.25f, -len, w * 0.25f, w * 2.4f, Path.Direction.CW)
                path.addCircle(0f, w * 2.4f, w * 0.9f, Path.Direction.CW)
            }
            "bar" -> path.addRect(-w * 0.8f, -len, w * 0.8f, w * 0.6f, Path.Direction.CW)
            else -> path.addRoundRect(RectF(-w / 2f, -len, w / 2f, w / 2f), w / 2f, w / 2f, Path.Direction.CW)
        }
        matrix.setRotate(deg)
        matrix.postTranslate(cx, cy)
        path.transform(matrix)

        paint.style = Paint.Style.FILL_AND_STROKE
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = size * 0.014f
        paint.color = theme.clock.hands.halo.toArgb()
        canvas.drawPath(path, paint)

        paint.style = Paint.Style.FILL
        paint.color = hand.color.toArgb()
        canvas.drawPath(path, paint)
    }
}

internal fun sinDeg(deg: Float): Float = sin(Math.toRadians(deg.toDouble())).toFloat()
internal fun cosDeg(deg: Float): Float = cos(Math.toRadians(deg.toDouble())).toFloat()
