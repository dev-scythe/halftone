package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import dev.halftoneclock.settings.Container
import dev.halftoneclock.settings.Fill
import dev.halftoneclock.settings.Shape
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Draws the optional container behind the clock: shape, fill (solid or linear gradient)
 * and outline. Shadows, images and textures arrive in a later milestone.
 */
internal object ContainerPainter {

    fun draw(canvas: Canvas, w: Float, h: Float, container: Container) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.style = Paint.Style.FILL
        val opacity = container.opacity

        if (container.fill.type == "linear") {
            paint.shader = gradient(w, h, container.fill, opacity)
        } else {
            paint.color = container.fill.color.toArgb(opacity)
        }
        canvas.drawPath(shapePath(w, h, container.shape, 0f), paint)
        paint.shader = null

        val outline = container.outline
        if (outline != null) {
            val strokeWidth = outline.width * min(w, h)
            if (strokeWidth > 0.01f) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = strokeWidth
                paint.color = outline.color.toArgb(opacity)
                canvas.drawPath(shapePath(w, h, container.shape, strokeWidth / 2f), paint)
            }
        }
    }

    private fun shapePath(w: Float, h: Float, shape: Shape, inset: Float): Path {
        val rect = RectF(inset, inset, w - inset, h - inset)
        val shorter = min(rect.width(), rect.height())
        val path = Path()
        when (shape.type) {
            "circle" -> path.addCircle(rect.centerX(), rect.centerY(), shorter / 2f, Path.Direction.CW)
            "pill" -> path.addRoundRect(rect, shorter / 2f, shorter / 2f, Path.Direction.CW)
            else -> {
                val r = shape.radius * min(w, h)
                path.addRoundRect(rect, r, r, Path.Direction.CW)
            }
        }
        return path
    }

    private fun gradient(w: Float, h: Float, fill: Fill, opacity: Float): Shader {
        val colors = if (fill.colors.size >= 2) {
            fill.colors.map { it.toArgb(opacity) }.toIntArray()
        } else {
            intArrayOf(fill.color.toArgb(opacity), fill.color.copy(alpha = 0f).toArgb())
        }
        val rad = Math.toRadians(fill.angle.toDouble())
        val dx = cos(rad).toFloat()
        val dy = sin(rad).toFloat()
        val half = (abs(w * dx) + abs(h * dy)) / 2f
        val cx = w / 2f
        val cy = h / 2f
        return LinearGradient(
            cx - dx * half, cy - dy * half,
            cx + dx * half, cy + dy * half,
            colors, null, Shader.TileMode.CLAMP,
        )
    }
}
