package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.RectF
import dev.halftoneclock.settings.Theme
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Analog clock whose dial is a halftone dot field.
 *
 * Variants:
 * - "radial": dots grow from the center toward the edge
 * - "corner": dots grow from the top right toward the bottom left
 * - "bottom": dots grow from the top toward the bottom
 * - "ring": a band of dots around an empty middle, the easiest to read
 *
 * A square grid cut into a circle has a stair-stepped edge. With the "round edge" option the grid
 * stops a little short of the rim, and two rings of smaller dots, placed exactly on circles, finish
 * the dial so its outline is a true circle.
 *
 * With the "dots" marker style, the hour markers are part of the dot field: the grid dot at each
 * hour position becomes a larger marker dot, and the dots around the main four are cleared.
 * The other marker styles (bars, numerals) are drawn over the dial with a halo.
 */
internal class HalftoneAnalogFace(private val variant: String) : FaceRenderer {

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val clock = theme.clock
        val opt = clock.options
        val size = min(area.width(), area.height())
        val cx = area.centerX()
        val cy = area.centerY()
        val radius = size * 0.48f

        val spacing = size * opt.dotSpacing
        val maxDot = spacing * 0.46f * opt.dotSize * (1f - 0.4f * opt.clarity)
        val dotLimit = spacing * 0.65f
        val cornerSpan = radius * 2f * 1.4142135f
        val color = clock.dotColor.toArgb(1f - 0.55f * opt.clarity)
        val painter = DotPainter(opt.dotShape)
        val steps = ceil(radius / spacing).toInt()
        val roundEdge = opt.roundEdge

        // Marker cells: where the hour markers sit on the grid. Map of cell to "major".
        val integrated = clock.markerStyle == "dots"
        val markerCells = HashMap<Long, Boolean>()
        val cleared = HashSet<Long>()
        val markerRing = radius * 0.82f
        if (integrated) {
            for (k in 0 until 12) {
                val major = k % 3 == 0
                val i = ((markerRing * sinDeg(k * 30f)) / spacing).roundToInt()
                val j = ((-markerRing * cosDeg(k * 30f)) / spacing).roundToInt()
                markerCells[key(i, j)] = major
                cleared.add(key(i, j))
                if (major) {
                    cleared.add(key(i + 1, j)); cleared.add(key(i - 1, j))
                    cleared.add(key(i, j + 1)); cleared.add(key(i, j - 1))
                }
            }
        }

        /** How strongly the dot at (x, y) grows, 0..1, or -1 when the variant leaves this spot empty. */
        fun grow(x: Float, y: Float, d: Float): Float = when (variant) {
            "corner" -> {
                val fromCorner = hypot(x - (cx - radius), y - (cy + radius))
                (1f - (fromCorner / cornerSpan).coerceIn(0f, 1f)).pow(1.4f)
            }
            "bottom" -> ((y - (cy - radius)) / (2f * radius)).coerceIn(0f, 1f).pow(1.2f)
            "ring" -> if (d < radius * 0.5f) -1f else ((d - radius * 0.5f) / (radius * 0.5f)).coerceIn(0f, 1f)
            else -> (d / radius).pow(1.5f)
        }

        fun dotRadius(g: Float): Float = min(maxDot * (0.12f + 0.88f * g), dotLimit)

        val ringCount = max(8, ceil(2.0 * PI * radius / spacing).toInt())
        val batch = DotBatch((2 * steps + 1) * (2 * steps + 1) + 2 * ringCount + 16)

        // The grid. With a round edge it stops short of the rim, where the rings of small dots take over.
        val gridLimit = if (roundEdge) radius - spacing * 1.5f else radius
        for (i in -steps..steps) {
            for (j in -steps..steps) {
                if (key(i, j) in cleared) continue
                val x = cx + i * spacing
                val y = cy + j * spacing
                val d = hypot(x - cx, y - cy)
                if (d > gridLimit) continue
                val g = grow(x, y, d)
                if (g < 0f) continue
                val r = dotRadius(g)
                if (r < 0.4f) continue
                batch.add(x, y, r)
            }
        }

        // The edge: an outer ring and a smaller inner ring, both exactly on circles.
        if (roundEdge) {
            val markerSpots = ArrayList<FloatArray>()
            if (integrated) {
                for (cell in markerCells.keys) {
                    markerSpots.add(floatArrayOf(cx + (cell shr 32).toInt() * spacing, cy + cell.toInt() * spacing))
                }
            }
            fun nearMarker(x: Float, y: Float): Boolean =
                markerSpots.any { hypot(x - it[0], y - it[1]) < spacing * 1.15f }

            val outerR = radius
            val innerR = radius - spacing
            val innerCount = max(8, ceil(2.0 * PI * innerR / spacing).toInt())
            for (k in 0 until ringCount) {
                val deg = k * 360f / ringCount
                val x = cx + outerR * sinDeg(deg)
                val y = cy - outerR * cosDeg(deg)
                val g = grow(x, y, outerR)
                if (g < 0f) continue
                val r = dotRadius(g) * 0.8f
                if (r >= 0.4f) batch.add(x, y, r)
            }
            for (k in 0 until innerCount) {
                val deg = (k + 0.5f) * 360f / innerCount
                val x = cx + innerR * sinDeg(deg)
                val y = cy - innerR * cosDeg(deg)
                if (nearMarker(x, y)) continue
                val g = grow(x, y, innerR)
                if (g < 0f) continue
                val r = dotRadius(g) * 0.6f
                if (r >= 0.4f) batch.add(x, y, r)
            }
        }

        val haloRgb = clock.hands.halo.toArgb()
        batch.draw(canvas, painter, color, shadow = opt.shadow, shadowRgb = haloRgb, spread = spacing * 0.35f)

        if (integrated) {
            val markerColor = clock.markerColor.toArgb()
            val markers = DotBatch(16)
            for ((cell, major) in markerCells) {
                val i = (cell shr 32).toInt()
                val j = cell.toInt()
                val r = spacing * if (major) 0.8f else 0.58f
                markers.add(cx + i * spacing, cy + j * spacing, r * opt.dotSize.coerceIn(0.7f, 1.4f))
            }
            markers.draw(canvas, painter, markerColor, shadow = opt.shadow, shadowRgb = haloRgb, spread = spacing * 0.35f)
        } else {
            AnalogParts(theme).drawMarkers(canvas, cx, cy, size, radius * if (clock.markerStyle == "numerals") 0.78f else 0.82f)
        }
    }

    private fun key(i: Int, j: Int): Long = (i.toLong() shl 32) or (j.toLong() and 0xFFFFFFFFL)

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val size = min(area.width(), area.height())
        AnalogParts(theme).drawHands(canvas, area.centerX(), area.centerY(), size, env.time)
    }
}
