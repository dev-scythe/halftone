package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.RectF
import dev.halftoneclock.settings.Theme
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Analog clock whose dial is a halftone dot field, always a true circle.
 *
 * Dot layouts (option "pattern"): concentric rings, sunflower (golden-angle spiral), square grid
 * and hex grid. The rings and the sunflower fit the circle by construction. The two grids keep their
 * grid, and the stepped rim is filled with smaller dots on a finer sub-grid of the same lattice
 * (option "edgeDetail").
 *
 * Variants (how the dot size changes over the dial): "radial", "corner", "bottom", "ring".
 *
 * Fade out (options "fadeOut", "fadeStyle", "fadeAngle") makes dots more transparent toward the rim,
 * toward one side, or away from an off-center spot. It works on every layout and variant. The hour
 * markers are never faded.
 *
 * With the "dots" marker style, each hour marker is a dot of the field itself: the point nearest to
 * the marker position becomes a larger dot, and the dots around the main four are cleared.
 */
internal class HalftoneAnalogFace(private val variant: String) : FaceRenderer {

    /** A growable list of dot positions with a size factor (1 = full size, 0.5 = half, and so on). */
    private class Points {
        var xs = FloatArray(512)
        var ys = FloatArray(512)
        var ws = FloatArray(512)
        var n = 0
        fun add(x: Float, y: Float, w: Float) {
            if (n >= MAX_POINTS) return
            if (n == xs.size) {
                xs = xs.copyOf(n * 2); ys = ys.copyOf(n * 2); ws = ws.copyOf(n * 2)
            }
            xs[n] = x; ys[n] = y; ws[n] = w
            n++
        }
    }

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

        // 1. The dot positions.
        val pts = Points()
        var markerRadius = radius * 0.82f
        when (opt.pattern) {
            "sunflower" -> sunflower(pts, cx, cy, radius, spacing)
            "grid" -> lattice(pts, cx, cy, radius, spacing, spacing, false, opt.edgeDetail.coerceIn(0, 2))
            "hex" -> lattice(pts, cx, cy, radius, spacing, spacing * HEX_ROW, true, opt.edgeDetail.coerceIn(0, 2))
            else -> markerRadius = rings(pts, cx, cy, radius, spacing)
        }

        // 2. Hour markers: the nearest full-size point of each hour position.
        val integrated = clock.markerStyle == "dots"
        val markerAt = IntArray(12) { -1 }
        val removed = BooleanArray(pts.n)
        if (integrated) {
            for (k in 0 until 12) {
                val tx = cx + markerRadius * sinDeg(k * 30f)
                val ty = cy - markerRadius * cosDeg(k * 30f)
                var best = -1
                var bestD = Float.MAX_VALUE
                for (i in 0 until pts.n) {
                    if (pts.ws[i] < 0.99f) continue
                    val d = hypot(pts.xs[i] - tx, pts.ys[i] - ty)
                    if (d < bestD) { bestD = d; best = i }
                }
                markerAt[k] = best
            }
            for (k in 0 until 12) {
                val m = markerAt[k]
                if (m < 0) continue
                removed[m] = true
                if (k % 3 == 0) {
                    for (i in 0 until pts.n) {
                        if (hypot(pts.xs[i] - pts.xs[m], pts.ys[i] - pts.ys[m]) < spacing * 1.05f) removed[i] = true
                    }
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

        // 3. Fade out.
        val fadeAmount = opt.fadeOut
        val fadeSin = sinDeg(opt.fadeAngle)
        val fadeCos = cosDeg(opt.fadeAngle)
        val spotX = cx + radius * 0.45f * fadeSin
        val spotY = cy - radius * 0.45f * fadeCos
        fun fade(x: Float, y: Float, d: Float): Float {
            if (fadeAmount <= 0.01f) return 1f
            val t = when (opt.fadeStyle) {
                "direction" -> smooth(-0.15f, 1f, ((x - cx) * fadeSin - (y - cy) * fadeCos) / radius)
                "spot" -> smooth(0.1f, 1.15f, hypot(x - spotX, y - spotY) / radius)
                else -> smooth(0.3f, 1f, d / radius)
            }
            return 1f - fadeAmount * t
        }

        // 4. Draw the dial dots.
        val batch = DotBatch(pts.n + 16)
        for (i in 0 until pts.n) {
            if (removed[i]) continue
            val x = pts.xs[i]
            val y = pts.ys[i]
            val d = hypot(x - cx, y - cy)
            val g = grow(x, y, d)
            if (g < 0f) continue
            val r = dotRadius(g) * pts.ws[i]
            if (r < 0.4f) continue
            val a = fade(x, y, d)
            if (a < 0.03f) continue
            batch.add(x, y, r, alpha = a)
        }
        val haloRgb = clock.hands.halo.toArgb()
        batch.draw(canvas, painter, color, shadow = opt.shadow, shadowRgb = haloRgb, spread = spacing * 0.35f)

        // 5. Markers.
        if (integrated) {
            val markerColor = clock.markerColor.toArgb()
            val markers = DotBatch(12)
            for (k in 0 until 12) {
                val m = markerAt[k]
                if (m < 0) continue
                val r = spacing * (if (k % 3 == 0) 0.8f else 0.58f) * opt.dotSize.coerceIn(0.7f, 1.4f)
                markers.add(pts.xs[m], pts.ys[m], r)
            }
            markers.draw(canvas, painter, markerColor, shadow = opt.shadow, shadowRgb = haloRgb, spread = spacing * 0.35f)
        } else {
            AnalogParts(theme).drawMarkers(canvas, cx, cy, size, radius * if (clock.markerStyle == "numerals") 0.78f else 0.82f)
        }
    }

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val size = min(area.width(), area.height())
        AnalogParts(theme).drawHands(canvas, area.centerX(), area.centerY(), size, env.time)
    }

    private fun smooth(lo: Float, hi: Float, v: Float): Float {
        val t = ((v - lo) / (hi - lo)).coerceIn(0f, 1f)
        return t * t * (3f - 2f * t)
    }

    /**
     * Concentric rings. The spacing is adjusted so the outermost ring lies exactly on the rim. Every
     * ring from the second has a multiple of twelve dots so the hour markers land exactly on dots.
     * Neighboring rings are staggered by half a step, except the marker ring.
     * @return the radius of the ring the hour markers sit on
     */
    private fun rings(pts: Points, cx: Float, cy: Float, radius: Float, spacing: Float): Float {
        val count = max(2, (radius / spacing).roundToInt())
        val step = radius / count
        val markerRing = max(2, (count * 0.82f).roundToInt())
        pts.add(cx, cy, 1f)
        for (k in 1..count) {
            val r = k * step
            val circumference = (2.0 * PI * r / spacing).toFloat()
            val n = if (k == 1) 6 else max(12, 12 * (circumference / 12f).roundToInt())
            val offset = if (k == markerRing || k % 2 == 0) 0f else 180f / n
            for (i in 0 until n) {
                val deg = i * 360f / n + offset
                pts.add(cx + r * sinDeg(deg), cy - r * cosDeg(deg), 1f)
            }
        }
        return markerRing * step
    }

    /** Sunflower: points at radius R*sqrt((i+0.5)/N), turned by the golden angle each time. */
    private fun sunflower(pts: Points, cx: Float, cy: Float, radius: Float, spacing: Float) {
        val n = ((PI * radius * radius) / (spacing * spacing)).toInt().coerceIn(12, 3000)
        for (i in 0 until n) {
            val r = radius * sqrt((i + 0.5f) / n)
            val deg = i * GOLDEN_ANGLE
            pts.add(cx + r * sinDeg(deg), cy - r * cosDeg(deg), 1f)
        }
    }

    /**
     * Square or hex lattice cut to a circle. Cells that cross the rim are split into 2x2 smaller cells,
     * up to [detail] times; what remains is sized by how much of the cell lies inside the circle.
     */
    private fun lattice(pts: Points, cx: Float, cy: Float, radius: Float, w: Float, h: Float, hex: Boolean, detail: Int) {
        val rows = (radius / h).toInt() + 2
        val cols = (radius / w).toInt() + 2
        for (j in -rows..rows) {
            val shift = if (hex && (j and 1) != 0) w / 2f else 0f
            for (i in -cols..cols) {
                cell(pts, cx, cy, radius, cx + i * w + shift, cy + j * h, w, h, 0, detail, w)
            }
        }
    }

    private fun cell(
        pts: Points, cx: Float, cy: Float, radius: Float,
        x: Float, y: Float, w: Float, h: Float, depth: Int, maxDepth: Int, baseW: Float,
    ) {
        val d = hypot(x - cx, y - cy)
        val halfDiagonal = hypot(w, h) / 2f
        val scale = w / baseW
        if (d + halfDiagonal <= radius) { pts.add(x, y, scale); return }
        if (d - halfDiagonal > radius) return
        if (maxDepth == 0) {
            if (d <= radius) pts.add(x, y, 1f)
            return
        }
        if (depth < maxDepth) {
            for (sx in intArrayOf(-1, 1)) for (sy in intArrayOf(-1, 1)) {
                cell(pts, cx, cy, radius, x + sx * w / 4f, y + sy * h / 4f, w / 2f, h / 2f, depth + 1, maxDepth, baseW)
            }
            return
        }
        // Smallest cell: the dot shrinks with the part of the cell inside the circle.
        val coverage = ((radius - d) / hypot(w, h) + 0.5f).coerceIn(0f, 1f)
        if (coverage < 0.2f) return
        pts.add(x, y, scale * (0.45f + 0.55f * coverage))
    }

    private companion object {
        const val MAX_POINTS = 6000
        const val GOLDEN_ANGLE = 137.50777f
        const val HEX_ROW = 0.8660254f
    }
}
