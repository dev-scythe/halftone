package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.RectF
import dev.halftoneclock.settings.Theme
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Analog clock whose dial is a halftone dot field, always a true circle.
 *
 * Dot layouts (option "pattern"): "halftone" (a tilted hex lattice whose rim voids are filled with
 * fitted dots), sunflower (golden-angle spiral), square grid and hex grid. The halftone layout and the
 * sunflower fit the circle by construction. The two plain grids keep their grid, and the stepped rim
 * is filled with smaller dots on a finer sub-grid of the same lattice (option "edgeDetail").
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
        val maxDot = spacing * 0.46f * opt.dotSize
        val dotLimit = spacing * 0.65f
        val cornerSpan = radius * 2f * 1.4142135f
        val color = clock.dotColor.toArgb(1f - 0.3f * opt.clarity)
        val painter = DotPainter(opt.dotShape)

        // How steeply dots grow from the center: a stronger gradient means a smaller smallest dot and a sharper curve.
        val gradientPower = 1.1f + 1.4f * opt.gradient
        val smallest = 0.2f - 0.15f * opt.gradient

        /** How strongly the dot at (x, y) grows, 0..1, or -1 when the variant leaves this spot empty. */
        fun grow(x: Float, y: Float, d: Float): Float = when (variant) {
            "corner" -> {
                val fromCorner = hypot(x - (cx - radius), y - (cy + radius))
                (1f - (fromCorner / cornerSpan).coerceIn(0f, 1f)).pow(1.4f)
            }
            "bottom" -> ((y - (cy - radius)) / (2f * radius)).coerceIn(0f, 1f).pow(1.2f)
            "ring" -> if (d < radius * 0.5f) -1f else ((d - radius * 0.5f) / (radius * 0.5f)).coerceIn(0f, 1f)
            else -> (d / radius).pow(gradientPower)
        }

        /** Halftone size by position, blended toward one even size as clarity rises. */
        fun dotRadius(g: Float): Float = min(maxDot * ((smallest + (1f - smallest) * g) * (1f - opt.clarity) + opt.clarity), dotLimit)

        /** The full dot radius at (x, y); 0 where the variant leaves the spot empty. */
        fun fullRadius(x: Float, y: Float): Float {
            val g = grow(x, y, hypot(x - cx, y - cy))
            return if (g < 0f) 0f else dotRadius(g)
        }

        // 1. Hour marker positions (each sits at its exact hour angle).
        val integrated = clock.markerStyle == "dots"
        val markerRadius = radius * 0.82f
        val markerX = FloatArray(12) { cx + markerRadius * sinDeg(it * 30f) }
        val markerY = FloatArray(12) { cy - markerRadius * cosDeg(it * 30f) }

        // 2. The dot positions.
        val pts = Points()
        when (opt.pattern) {
            "sunflower" -> sunflower(pts, cx, cy, radius, spacing)
            "grid" -> lattice(pts, cx, cy, radius, spacing, spacing, false, opt.edgeDetail.coerceIn(0, 2))
            "hex" -> lattice(pts, cx, cy, radius, spacing, spacing * HEX_ROW, true, opt.edgeDetail.coerceIn(0, 2))
            else -> {
                // The marker dots are obstacles for the rim fill, so no small dot lands under a marker.
                val obstacleR = FloatArray(12) { spacing * (if (it % 3 == 0) 0.8f else 0.58f) }
                halftone(pts, cx, cy, radius, spacing, { x, y -> fullRadius(x, y) }, integrated, markerX, markerY, obstacleR)
            }
        }

        // 3. Dots under an hour marker are removed, and for the four main markers the dots around it
        // shrink a little instead of leaving a bald patch. Numerals clear a spot behind each number.
        val removed = BooleanArray(pts.n)
        val shrink = FloatArray(pts.n) { 1f }
        if (integrated) {
            for (k in 0 until 12) {
                for (i in 0 until pts.n) {
                    val d = hypot(pts.xs[i] - markerX[k], pts.ys[i] - markerY[k])
                    if (d < spacing * 0.55f) removed[i] = true
                    else if (k % 3 == 0 && d < spacing * 1.15f) shrink[i] = min(shrink[i], 0.6f)
                }
            }
        } else if (clock.markerStyle == "numerals") {
            val numeralRing = radius * 0.78f
            val clear = size * 0.062f
            for (k in 1..12) {
                val nx = cx + numeralRing * sinDeg(k * 30f)
                val ny = cy - numeralRing * cosDeg(k * 30f)
                for (i in 0 until pts.n) {
                    if (hypot(pts.xs[i] - nx, pts.ys[i] - ny) < clear) removed[i] = true
                }
            }
        }

        // 4. Fade out.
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

        // 5. Draw the dial dots.
        val batch = DotBatch(pts.n + 16)
        for (i in 0 until pts.n) {
            if (removed[i]) continue
            val x = pts.xs[i]
            val y = pts.ys[i]
            val d = hypot(x - cx, y - cy)
            val g = grow(x, y, d)
            if (g < 0f) continue
            val r = dotRadius(g) * pts.ws[i] * shrink[i]
            if (r < 0.4f) continue
            val a = fade(x, y, d)
            if (a < 0.03f) continue
            batch.add(x, y, r, alpha = a)
        }
        val haloRgb = clock.hands.halo.toArgb()
        batch.draw(canvas, painter, color, shadow = opt.shadow, shadowRgb = haloRgb, spread = spacing * 0.35f)

        // 6. Markers.
        if (integrated) {
            val markerColor = clock.markerColor.toArgb()
            val markers = DotBatch(12)
            for (k in 0 until 12) {
                val r = spacing * (if (k % 3 == 0) 0.8f else 0.58f) * opt.dotSize.coerceIn(0.7f, 1.4f)
                markers.add(markerX[k], markerY[k], r)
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

    /** Plain distance; much cheaper than hypot, which matters in the fill loops. */
    private fun dist(dx: Float, dy: Float): Float = sqrt(dx * dx + dy * dy)

    /**
     * The halftone layout: a hex lattice tilted by 15 degrees, keeping only the dots that lie wholly
     * inside the circle. The voids this leaves along the rim are then filled, largest void first, with
     * dots that are exactly as big as the void allows (never bigger than the dial's dot there), but only
     * in the outermost dot-width and never smaller than about a quarter of a dot, so the rim stays
     * calm. The middle of the dial is left alone, so the lattice stays clean. There is no extra rim ring.
     *
     * @param fullRadius the dot radius the dial would draw at a point (0 where the variant is empty)
     */
    private fun halftone(
        pts: Points, cx: Float, cy: Float, radius: Float, spacing: Float,
        fullRadius: (Float, Float) -> Float,
        useObstacles: Boolean, obsX: FloatArray, obsY: FloatArray, obsR: FloatArray,
    ) {
        val rowStep = spacing * HEX_ROW
        val rows = (radius / rowStep).toInt() + 2
        val cols = (radius / spacing).toInt() + 2
        val tilt = Math.toRadians(HALFTONE_TILT.toDouble())
        val cosT = kotlin.math.cos(tilt).toFloat()
        val sinT = kotlin.math.sin(tilt).toFloat()

        // The lattice dots that fit, kept as lists so the fill can treat them as obstacles.
        val dx = ArrayList<Float>()
        val dy = ArrayList<Float>()
        val dr = ArrayList<Float>()
        for (j in -rows..rows) {
            val shift = if ((j and 1) != 0) spacing / 2f else 0f
            for (i in -cols..cols) {
                val lx = i * spacing + shift
                val ly = j * rowStep
                val x = cx + lx * cosT - ly * sinT
                val y = cy + lx * sinT + ly * cosT
                val r = fullRadius(x, y)
                if (r <= 0f) continue
                if (dist(x - cx, y - cy) + r > radius) continue
                pts.add(x, y, 1f)
                dx.add(x); dy.add(y); dr.add(r)
            }
        }
        if (useObstacles) {
            for (k in 0 until 12) { dx.add(obsX[k]); dy.add(obsY[k]); dr.add(obsR[k]) }
        }

        // Candidate spots in the rim band, on a fine grid.
        val band = spacing * 1.1f
        val step = spacing * 0.2f
        val cxs = ArrayList<Float>()
        val cys = ArrayList<Float>()
        val n = (radius / step).toInt() + 1
        for (iy in -n..n) for (ix in -n..n) {
            val x = cx + ix * step
            val y = cy + iy * step
            val d = dist(x - cx, y - cy)
            if (d <= radius && d >= radius - band) { cxs.add(x); cys.add(y) }
        }
        val count = cxs.size
        if (count == 0) return
        val px = FloatArray(count) { cxs[it] }
        val py = FloatArray(count) { cys[it] }

        // Free room around every candidate: to the circle's edge and to the nearest dot.
        val free = FloatArray(count)
        for (c in 0 until count) {
            var f = radius - dist(px[c] - cx, py[c] - cy)
            for (k in 0 until dx.size) {
                val ddx = px[c] - dx[k]
                if (ddx > spacing * 2f || ddx < -spacing * 2f) continue
                val ddy = py[c] - dy[k]
                if (ddy > spacing * 2f || ddy < -spacing * 2f) continue
                val room = dist(ddx, ddy) - dr[k]
                if (room < f) f = room
            }
            free[c] = f
        }

        val gap = spacing * 0.05f
        val tiniest = spacing * 0.28f
        var added = 0
        while (added < MAX_FILL) {
            var best = 0
            for (c in 1 until count) if (free[c] > free[best]) best = c
            val x = px[best]
            val y = py[best]
            val full = fullRadius(x, y)
            val r = min(full, free[best] - gap)
            if (full <= 0f || r < tiniest) break
            pts.add(x, y, r / full)
            added++
            for (c in 0 until count) {
                val room = dist(px[c] - x, py[c] - y) - r
                if (room < free[c]) free[c] = room
            }
        }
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
        const val HALFTONE_TILT = 15f
        const val MAX_FILL = 120
    }
}
