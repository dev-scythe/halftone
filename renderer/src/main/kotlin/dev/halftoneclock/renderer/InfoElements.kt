package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import dev.halftoneclock.settings.AmPm
import dev.halftoneclock.settings.Element
import dev.halftoneclock.settings.Theme
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * The extra information around the clock: weekday, date, week, day of year, AM/PM, battery, a second
 * time zone, the next alarm and free text. Elements sit in four slots: a row above, a row below,
 * a column on the left and a column on the right.
 *
 * The layout takes the room the elements need from the widget and gives the rest to the clock.
 * When the widget is too small for that, the side columns go first, then the rows, so the clock
 * itself always keeps most of the space.
 *
 * Everything here is drawn in the dynamic layer, because the content changes (date, battery).
 */
internal object InfoElements {

    class Item(val element: Element, val text: String?, val width: Float, val height: Float, val paint: Paint, val px: Float = height, val vertical: Boolean = false) {
        var cx = 0f
        var cy = 0f
        var scale = 1f
    }

    class Layout(val clockArea: RectF, val items: List<Item>, val hidden: List<Element> = emptyList())

    private const val MIN_CLOCK_SHARE = 0.6f
    private val defaultFace: Typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    // ------------------------------------------------------------ content

    private fun datePattern(format: String): String = when (format) {
        "weekday" -> "EEE, d MMM"
        "long" -> "d MMMM yyyy"
        "numeric" -> "dd/MM"
        "full" -> "dd/MM/yyyy"
        "us" -> "MMM d"
        else -> "d MMM"
    }

    private fun clockPattern(use24: Boolean) = if (use24) "HH:mm" else "h:mm a"

    private fun text(el: Element, env: RenderEnv, use24: Boolean): String? {
        val locale = Locale.getDefault()
        val system = ZoneId.systemDefault()
        val now = Instant.ofEpochMilli(env.nowMillis).atZone(system)
        val raw: String? = when (el.type) {
            "weekday" -> DateTimeFormatter.ofPattern(if (el.format == "long") "EEEE" else "EEE", locale).format(now)
            "date" -> DateTimeFormatter.ofPattern(datePattern(el.format), locale).format(now)
            "week" -> {
                val week = now.get(WeekFields.ISO.weekOfWeekBasedYear())
                if (el.format == "long") "Week $week" else "W$week"
            }
            "dayOfYear" -> if (el.format == "long") "Day ${now.dayOfYear}" else "D${now.dayOfYear}"
            "ampm" -> if (use24 && el.format != "always") null else if (env.time.hour < 12) "AM" else "PM"
            "zone" -> {
                val zone = try { ZoneId.of(el.text) } catch (e: Exception) { null }
                if (zone == null) {
                    null
                } else {
                    val label = el.label.ifBlank { el.text.substringAfterLast('/').replace('_', ' ').take(3).uppercase(locale) }
                    val time = DateTimeFormatter.ofPattern(clockPattern(use24), locale).format(Instant.ofEpochMilli(env.nowMillis).atZone(zone))
                    "$label $time"
                }
            }
            "alarm" -> if (env.nextAlarmMillis <= 0L) {
                null
            } else {
                val at = Instant.ofEpochMilli(env.nextAlarmMillis).atZone(system)
                val day = if (at.toLocalDate() == now.toLocalDate()) "" else DateTimeFormatter.ofPattern("EEE ", locale).format(at)
                val time = day + DateTimeFormatter.ofPattern(clockPattern(use24), locale).format(at)
                if (el.format == "time") time else "${el.label.ifBlank { "Alarm" }} $time"
            }
            "text" -> el.text.ifBlank { null }
            else -> null
        }
        return if (el.caps) raw?.uppercase(locale) else raw
    }

    private fun batteryDots(el: Element): Int = when (el.format) {
        "10" -> 10
        "20" -> 20
        else -> 5
    }

    // ------------------------------------------------------------ layout

    private fun item(el: Element, base: Float, env: RenderEnv, use24: Boolean): Item? {
        val px = el.size * base
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = FontLibrary.typeface(el.font, defaultFace)
            textSize = px
            textAlign = Paint.Align.CENTER
        }
        if (el.type == "battery") {
            if (env.batteryPercent < 0) return null
            val n = batteryDots(el)
            val dot = px * if (n > 10) 0.42f else if (n > 5) 0.55f else 0.7f
            val gap = dot * 0.4f
            if (el.slot == "left" || el.slot == "right") {
                // Beside the clock the battery stands up: dots in a column, the percentage underneath.
                var h = n * dot + (n - 1) * gap
                var w = dot
                if (el.flag) {
                    h += gap * 2f + px
                    w = max(w, paint.measureText("100%"))
                }
                return Item(el, null, w, h, paint, px, true)
            }
            var w = n * dot + (n - 1) * gap
            if (el.flag) w += gap * 2f + paint.measureText("100%")
            return Item(el, null, w, px, paint)
        }
        val t = text(el, env, use24) ?: return null
        return Item(el, t, paint.measureText(t), px, paint)
    }

    fun layout(theme: Theme, area: RectF, env: RenderEnv): Layout {
        if (theme.elements.isEmpty()) return Layout(area, emptyList())
        val use24 = TimeFmt.use24(theme, env)
        val base = min(area.width(), area.height())
        val items = theme.elements.withIndex()
            .sortedWith(compareBy({ it.value.order }, { it.index }))
            .mapNotNull { item(it.value, base, env, use24) }
        if (items.isEmpty()) return Layout(area, emptyList())

        // Try everything, then without the side columns, then without anything.
        for (level in 0..1) {
            val use = if (level == 0) items else items.filter { it.element.slot == "above" || it.element.slot == "below" }
            if (use.isEmpty()) continue
            val attempt = place(use, area, base, theme.behavior.keepCentered)
            if (min(attempt.clockArea.width(), attempt.clockArea.height()) >= MIN_CLOCK_SHARE * base) {
                return Layout(attempt.clockArea, attempt.items, items.filter { it !in use }.map { it.element })
            }
        }
        return Layout(area, emptyList(), items.map { it.element })
    }

    private fun place(items: List<Item>, area: RectF, base: Float, keepCentered: Boolean): Layout {
        val gap = base * 0.03f
        for (item in items) item.scale = 1f

        fun rowOf(slot: String) = items.filter { it.element.slot == slot }
        val above = rowOf("above")
        val below = rowOf("below")
        val left = rowOf("left")
        val right = rowOf("right")

        // Rows: every element gets its own line, unless it asks to share the line before it.
        // A line that is too wide shrinks on its own; the lines are stacked.
        fun linesOf(row: List<Item>): List<List<Item>> {
            val out = ArrayList<MutableList<Item>>()
            for (item in row) {
                if (out.isEmpty() || !item.element.sameLine) out.add(arrayListOf(item)) else out.last().add(item)
            }
            return out
        }
        class Block(val lines: List<List<Item>>, val widths: FloatArray, val heights: FloatArray, val height: Float)
        fun rowBlock(row: List<Item>): Block {
            val lines = linesOf(row)
            val widths = FloatArray(lines.size)
            val heights = FloatArray(lines.size)
            for ((i, line) in lines.withIndex()) {
                val w = line.sumOf { it.width.toDouble() }.toFloat() + gap * (line.size - 1)
                val s = min(1f, (area.width() - 2 * gap) / max(w, 1f))
                for (it in line) it.scale = s
                widths[i] = w * s
                heights[i] = line.maxOf { it.height } * s * 1.3f
            }
            val total = heights.sum() + gap * max(0, lines.size - 1)
            return Block(lines, widths, heights, total)
        }
        // Columns: stacked, shrunk together when they do not fit the height or take over the width.
        fun columnSize(col: List<Item>): FloatArray {
            if (col.isEmpty()) return floatArrayOf(0f, 0f)
            val h = col.sumOf { (it.height * 1.3f).toDouble() }.toFloat() + gap * (col.size - 1)
            // Rounded up in steps, so the clock does not shift sideways when "Wed" becomes "Thu".
            val step = base * 0.06f
            val w = Math.ceil((col.maxOf { it.width } / step).toDouble()).toFloat() * step
            val s = min(1f, min((area.height() - 2 * gap) / h, area.width() * 0.28f / max(w, 1f)))
            for (it in col) it.scale = s
            return floatArrayOf(w * s, h * s)
        }

        val aboveBlock = rowBlock(above)
        val belowBlock = rowBlock(below)
        val leftSize = columnSize(left)
        val rightSize = columnSize(right)

        var topReserve = if (above.isEmpty()) 0f else aboveBlock.height + gap
        var bottomReserve = if (below.isEmpty()) 0f else belowBlock.height + gap
        var leftReserve = if (left.isEmpty()) 0f else leftSize[0] + gap * 2f
        var rightReserve = if (right.isEmpty()) 0f else rightSize[0] + gap * 2f
        if (keepCentered) {
            // Mirror the room taken on the left or right, so the clock stays exactly in the middle
            // sideways. Rows above and below only take what they need, so the clock keeps its room.
            leftReserve = max(leftReserve, rightReserve)
            rightReserve = leftReserve
        }
        val top = area.top + topReserve
        val bottom = area.bottom - bottomReserve
        val leftEdge = area.left + leftReserve
        val rightEdge = area.right - rightReserve
        val clock = RectF(leftEdge, top, max(rightEdge, leftEdge + 1f), max(bottom, top + 1f))

        fun placeBlock(block: Block, top: Float) {
            var y = top
            for ((i, line) in block.lines.withIndex()) {
                var x = area.centerX() - block.widths[i] / 2f
                for (it in line) {
                    it.cx = x + it.width * it.scale / 2f
                    it.cy = y + block.heights[i] / 2f
                    x += it.width * it.scale + gap
                }
                y += block.heights[i] + gap
            }
        }
        placeBlock(aboveBlock, area.top)
        placeBlock(belowBlock, area.bottom - belowBlock.height)

        fun placeColumn(col: List<Item>, size: FloatArray, centerX: Float) {
            var y = area.centerY() - size[1] / 2f
            for (it in col) {
                val h = it.height * 1.3f * it.scale
                it.cx = centerX
                it.cy = y + h / 2f
                y += h + gap
            }
        }
        placeColumn(left, leftSize, area.left + leftSize[0] / 2f)
        placeColumn(right, rightSize, area.right - rightSize[0] / 2f)

        return Layout(clock, items)
    }

    // ------------------------------------------------------------ drawing

    fun draw(canvas: Canvas, layout: Layout, theme: Theme, env: RenderEnv) {
        val clock = theme.clock
        val halo = clock.hands.halo.toArgb()
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        for (item in layout.items) {
            val el = item.element
            val color = (el.color ?: clock.textColor).toArgb()
            val px = item.px * item.scale
            if (el.type == "battery") {
                drawBattery(canvas, item, color, halo, env, fill)
                continue
            }
            val text = item.text ?: continue
            val paint = item.paint
            paint.textSize = px
            val fm = paint.fontMetrics
            val baseline = item.cy - (fm.ascent + fm.descent) / 2f
            if ((halo ushr 24) > 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeJoin = Paint.Join.ROUND
                paint.strokeWidth = px * 0.16f
                paint.color = halo
                canvas.drawText(text, item.cx, baseline, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = color
            canvas.drawText(text, item.cx, baseline, paint)
        }
    }

    private fun drawBattery(canvas: Canvas, item: Item, color: Int, halo: Int, env: RenderEnv, fill: Paint) {
        val el = item.element
        val n = batteryDots(el)
        val px = item.px * item.scale
        val dot = px * if (n > 10) 0.42f else if (n > 5) 0.55f else 0.7f
        val gap = dot * 0.4f
        val percent = env.batteryPercent.coerceIn(0, 100)
        val tint = when {
            env.charging -> 0xFF5BD38A.toInt()
            percent <= 15 -> 0xFFFF6B5E.toInt()
            else -> color
        }
        val dotsWidth = n * dot + (n - 1) * gap
        val totalWidth = item.width * item.scale
        val totalHeight = item.height * item.scale
        val perDot = 100f / n
        fun dotAt(i: Int, x: Float, y: Float) {
            val f = (percent / perDot - i).coerceIn(0f, 1f)
            val r = dot / 2f * (0.35f + 0.65f * f)
            if ((halo ushr 24) > 0) {
                fill.color = halo
                canvas.drawCircle(x, y, r + px * 0.05f, fill)
            }
            fill.color = withAlphaScale(tint, 0.3f + 0.7f * f)
            canvas.drawCircle(x, y, r, fill)
        }
        fun label(textCx: Float, centerY: Float) {
            val paint = item.paint
            paint.textSize = px
            val fm = paint.fontMetrics
            val baseline = centerY - (fm.ascent + fm.descent) / 2f
            val value = "$percent%"
            if ((halo ushr 24) > 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = px * 0.16f
                paint.color = halo
                canvas.drawText(value, textCx, baseline, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = tint
            canvas.drawText(value, textCx, baseline, paint)
        }
        if (item.vertical) {
            // Standing up: the column fills from the bottom, the percentage sits underneath.
            val top = item.cy - totalHeight / 2f
            for (i in 0 until n) dotAt(i, item.cx, top + (n - 1 - i) * (dot + gap) + dot / 2f)
            if (el.flag) label(item.cx, top + dotsWidth + gap * 2f + px / 2f)
            return
        }
        var x = item.cx - totalWidth / 2f + dot / 2f
        for (i in 0 until n) {
            dotAt(i, x, item.cy)
            x += dot + gap
        }
        if (el.flag) {
            val paint = item.paint
            paint.textSize = px
            label(item.cx - totalWidth / 2f + dotsWidth + gap * 2f + paint.measureText("100%") / 2f, item.cy)
        }
    }

    private fun withAlphaScale(color: Int, a: Float): Int {
        val alpha = ((color ushr 24) * a).toInt().coerceIn(0, 255)
        return (alpha shl 24) or (color and 0xFFFFFF)
    }

    // ------------------------------------------------------------ AM/PM next to the digits

    /**
     * The small AM or PM marker. [faceArea] is the area the face should draw in: normally the whole
     * clock area, shrunk by a few percent on one side only when the digits leave no free margin for
     * the marker. [draw] paints the marker in the face's own style.
     */
    class Badge(val faceArea: RectF, val textH: Float, val draw: (Canvas) -> Unit)

    fun badge(theme: Theme, area: RectF, env: RenderEnv, face: FaceRenderer, supported: Boolean): Badge? {
        val ampm: AmPm = theme.clock.ampm
        if (!ampm.enabled || !supported) return null
        val use24 = TimeFmt.use24(theme, env)
        if (use24 && ampm.onlyIn12Hour) return null
        if (face.textBounds(area, theme, env) == null && face.ampmCards(area, theme, env) == null) return null
        val text = if (env.time.hour < 12) "AM" else "PM"
        val base = min(area.width(), area.height())
        // The marker always uses the clock's own font, so it matches the digits.
        val typeface = FontLibrary.typeface(theme.clock.font, defaultFace)
        return when (face.ampmStyle) {
            "flip" -> flipBadge(theme, area, env, face, text, base, typeface)
            "dots" -> dotsBadge(theme, area, env, face, text, base, typeface)
            "segments" -> segmentsBadge(theme, area, env, face, text, base)
            else -> textBadge(theme, area, env, face, text, base, typeface)
        }
    }

    // ---- the marker printed on a flip card corner

    private fun flipBadge(theme: Theme, area: RectF, env: RenderEnv, face: FaceRenderer, text: String, base: Float, typeface: Typeface): Badge? {
        val cards = face.ampmCards(area, theme, env) ?: return null
        val ampm = theme.clock.ampm
        val union = RectF(cards[0])
        for (c in cards) union.union(c)
        val position = ampm.position
        val card = if (position == "beside" && cards.size > 2) {
            cards[2]
        } else {
            val cornerX = if (position.endsWith("left")) union.left else union.right
            val cornerY = if (position.startsWith("top")) union.top else union.bottom
            cards.minByOrNull { c ->
                val x = if (position.endsWith("left")) c.left else c.right
                val y = if (position.startsWith("top")) c.top else c.bottom
                (x - cornerX) * (x - cornerX) + (y - cornerY) * (y - cornerY)
            } ?: cards[0]
        }
        // The digits leave about a fifth of the card height free at the top and bottom; the marker stays
        // inside that band, so it never touches a digit.
        val textH = min(ampm.size * base, 0.105f * card.height())
        val inset = card.height() * 0.045f
        val left = position.endsWith("left") || position == "beside"
        val top = position.startsWith("top") || position == "beside"
        val color = (ampm.color ?: theme.clock.textColor).toArgb()
        val draw: (Canvas) -> Unit = { canvas ->
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.typeface = typeface
                textSize = textH * 1.35f
                textAlign = if (left) Paint.Align.LEFT else Paint.Align.RIGHT
                this.color = withAlphaScale(color, 0.85f)
            }
            val bounds = android.graphics.Rect()
            paint.getTextBounds("AM", 0, 2, bounds)
            val x = if (left) card.left + inset else card.right - inset
            val y = if (top) card.top + inset - bounds.top else card.bottom - inset - bounds.bottom
            canvas.drawText(text, x, y, paint)
        }
        return Badge(area, textH, draw)
    }

    // ---- shared placement around the digits

    private class Spot(val faceArea: RectF, val cx: Float, val cy: Float)

    /**
     * Finds room for a marker of [w] by [h] in the margin around the digits. The face is shrunk evenly
     * around its center, by at most a few percent, only when the margin is too small. [snap] moves the
     * marker onto the face's dot lattice for the shrunk area.
     */
    private fun marginSpot(
        area: RectF, theme: Theme, env: RenderEnv, face: FaceRenderer, position: String,
        w: Float, h: Float, gap: Float, snap: Boolean,
    ): Spot? {
        val side = position == "beside"
        val cap = if (side) 0.12f * area.width() else 0.10f * area.height()
        for (step in 0..4) {
            val d = cap * step / 4f / 2f
            val shrunk = RectF(area)
            if (side) shrunk.inset(d, 0f) else shrunk.inset(0f, d)
            val digits = face.textBounds(shrunk, theme, env) ?: continue
            var cx: Float
            var cy: Float
            when (position) {
                "top-left" -> { cx = digits.left + w / 2f; cy = digits.top - gap - h / 2f }
                "bottom-left" -> { cx = digits.left + w / 2f; cy = digits.bottom + gap + h / 2f }
                "bottom-right" -> { cx = digits.right - w / 2f; cy = digits.bottom + gap + h / 2f }
                "beside" -> { cx = digits.right + gap + w / 2f; cy = digits.centerY() }
                else -> { cx = digits.right - w / 2f; cy = digits.top - gap - h / 2f }
            }
            if (snap) {
                val lat = face.ampmLattice(shrunk, theme, env)
                if (lat != null && lat[2] > 0f) {
                    cx = lat[0] + Math.round((cx - w / 2f - lat[0]) / lat[2]) * lat[2] + w / 2f
                    cy = lat[1] + Math.round((cy - h / 2f - lat[1]) / lat[2]) * lat[2] + h / 2f
                }
            }
            val fits = cx - w / 2f >= area.left - 0.5f && cx + w / 2f <= area.right + 0.5f &&
                cy - h / 2f >= area.top - 0.5f && cy + h / 2f <= area.bottom + 0.5f
            if (fits) return Spot(shrunk, cx, cy)
        }
        return null
    }

    // ---- dots: the clock's font turned into dots on the face's own grid

    private val glyphA = listOf("01110", "10001", "10001", "11111", "10001", "10001", "10001")
    private val glyphP = listOf("11110", "10001", "10001", "11110", "10000", "10000", "10000")
    private val glyphM = listOf("10001", "11011", "10101", "10101", "10001", "10001", "10001")

    /** "AM" or "PM" in a hand-drawn 5 by 7 pixel alphabet, every pixel [k] by [k] dots: width in dots and which dots are lit. */
    private fun pixelGlyph(label: String, k: Int): Pair<Int, BooleanArray> {
        val cols = 11 * k
        val rows = 7 * k
        val lit = BooleanArray(cols * rows)
        for ((index, ch) in label.withIndex()) {
            val glyph = when (ch) {
                'A' -> glyphA
                'P' -> glyphP
                else -> glyphM
            }
            for (gy in 0 until 7) for (gx in 0 until 5) {
                if (glyph[gy][gx] != '1') continue
                for (dy in 0 until k) for (dx in 0 until k) {
                    lit[(gy * k + dy) * cols + (index * 6 + gx) * k + dx] = true
                }
            }
        }
        return cols to lit
    }

    private fun dotsBadge(theme: Theme, area: RectF, env: RenderEnv, face: FaceRenderer, text: String, base: Float, typeface: Typeface): Badge? {
        val ampm = theme.clock.ampm
        val opt = theme.clock.options
        val position = ampm.position
        val gap = base * 0.04f
        val lattice = face.ampmLattice(area, theme, env)
        val mask = face.ampmMask(area, theme, env)
        val left = position.endsWith("left") || position == "beside"

        for (scale in floatArrayOf(1f, 0.85f, 0.7f, 0.55f, 0.4f)) {
            val textH = ampm.size * base * scale
            val cell = if (lattice != null && lattice[2] > 0f) lattice[2] else max(1.5f, textH / 7f)
            // Whole multiples only, so the letters keep one-dot strokes and open counters at every size.
            val k = max(1, Math.round(textH / (7f * cell)))
            val rows = 7 * k
            val cells = pixelGlyph(text, k)
            val cols = cells.first
            val w = cols * cell
            val h = rows * cell

            var spot: Spot? = null
            // 1. Empty cells inside the face's own grid, nearest to the chosen corner.
            if (mask != null && lattice != null) spot = gridSpot(mask, cols, rows, position, area)
            // 2. The margin around the digits.
            if (spot == null) spot = marginSpot(area, theme, env, face, position, w, h, gap, lattice != null)
            if (spot == null) continue

            val faceArea = spot.faceArea
            val cx = spot.cx
            val cy = spot.cy
            val drawn = cells
            val color = (ampm.color ?: theme.clock.dotColor).toArgb()
            val halo = theme.clock.hands.halo.toArgb()
            val offAlpha = face.ampmOffAlpha(theme)
            val r = cell * 0.5f * 0.82f * opt.dotSize * (1f - 0.2f * opt.clarity)
            val shape = face.ampmDotShape(theme)
            val draw: (Canvas) -> Unit = { canvas ->
                val x0 = cx - w / 2f
                val y0 = cy - h / 2f
                val painter = DotPainter(shape)
                if (offAlpha > 0f) {
                    val off = withAlphaScale(color, offAlpha * 0.6f)
                    for (j in 0 until rows) for (i in 0 until cols) painter.draw(canvas, x0 + (i + 0.5f) * cell, y0 + (j + 0.5f) * cell, r, off)
                }
                val batch = DotBatch(cols * rows)
                // Left positions line the word up with the left edge, right positions with the right edge.
                val shift = if (left) 0 else cols - drawn.first
                for (j in 0 until rows) for (i in 0 until drawn.first) {
                    if (drawn.second[j * drawn.first + i]) batch.add(x0 + (i + shift + 0.5f) * cell, y0 + (j + 0.5f) * cell, r)
                }
                batch.draw(canvas, painter, color, 0f, opt.shadow, halo, cell * 0.3f)
            }
            return Badge(faceArea, textH, draw)
        }
        return null
    }

    /** The free spot of [cols] by [rows] cells nearest to the chosen corner, with one empty cell around it. */
    private fun gridSpot(mask: LitMask, cols: Int, rows: Int, position: String, area: RectF): Spot? {
        if (cols + 2 > mask.cols || rows + 2 > mask.rows) return null
        val w = mask.cols
        val h = mask.rows
        // Summed-area table of lit cells.
        val sum = IntArray((w + 1) * (h + 1))
        for (j in 0 until h) for (i in 0 until w) {
            sum[(j + 1) * (w + 1) + i + 1] = (if (mask.lit[j * w + i]) 1 else 0) +
                sum[j * (w + 1) + i + 1] + sum[(j + 1) * (w + 1) + i] - sum[j * (w + 1) + i]
        }
        fun litIn(c0: Int, r0: Int, c1: Int, r1: Int): Int {
            val a = c0.coerceIn(0, w)
            val b = r0.coerceIn(0, h)
            val c = c1.coerceIn(0, w)
            val d = r1.coerceIn(0, h)
            return sum[d * (w + 1) + c] - sum[b * (w + 1) + c] - sum[d * (w + 1) + a] + sum[b * (w + 1) + a]
        }
        val targetC = if (position.endsWith("left")) 0 else w - cols
        val targetR = when {
            position == "beside" -> (h - rows) / 2
            position.startsWith("top") -> 0
            else -> h - rows
        }
        // The marker stays in the chosen corner: a free spot farther than a third of the face away is not
        // used (the margin around the digits is tried instead, and the marker is hidden when there is none).
        val maxDc = (w * 0.34f).toInt()
        val maxDr = (h * 0.34f).toInt()
        var best = -1L
        var bestC = 0
        var bestR = 0
        for (r0 in 0..h - rows) for (c0 in 0..w - cols) {
            if (litIn(c0 - 1, r0 - 1, c0 + cols + 1, r0 + rows + 1) != 0) continue
            if (Math.abs(c0 - targetC) > maxDc || Math.abs(r0 - targetR) > maxDr) continue
            val dc = (c0 - targetC).toLong()
            val dr = (r0 - targetR).toLong()
            val score = dc * dc + dr * dr
            if (best < 0 || score < best) {
                best = score
                bestC = c0
                bestR = r0
            }
        }
        if (best < 0) return null
        val cell = mask.cell
        return Spot(
            area,
            mask.ox + (bestC + cols / 2f) * cell,
            mask.oy + (bestR + rows / 2f) * cell,
        )
    }

    // ---- 7-segment letters: A and P from the same pointed segments as the digits, M from a top bar and three uprights

    /** A horizontal segment with pointed ends, centered on y (the shape the 7-segment digits use). */
    private fun segBar(out: android.graphics.Path, xl: Float, xr: Float, yc: Float, t: Float) {
        val h = t / 2f
        out.moveTo(xl, yc)
        out.lineTo(xl + h, yc - h)
        out.lineTo(xr - h, yc - h)
        out.lineTo(xr, yc)
        out.lineTo(xr - h, yc + h)
        out.lineTo(xl + h, yc + h)
        out.close()
    }

    /** A vertical segment with pointed ends, centered on x. */
    private fun segPost(out: android.graphics.Path, xc: Float, yt: Float, yb: Float, t: Float) {
        val h = t / 2f
        out.moveTo(xc, yt)
        out.lineTo(xc + h, yt + h)
        out.lineTo(xc + h, yb - h)
        out.lineTo(xc, yb)
        out.lineTo(xc - h, yb - h)
        out.lineTo(xc - h, yt + h)
        out.close()
    }

    /**
     * One 7-segment letter in the box [x], [y], [w] by [h]. [segments] names the lit segments (a to g).
     * Every segment is separated from its neighbours by [gap], so the letter reads as separate segments.
     */
    private fun addLetter(out: android.graphics.Path, x: Float, y: Float, w: Float, h: Float, t: Float, gap: Float, segments: String) {
        val half = t / 2f
        val left = x + half
        val right = x + w - half
        val top = y + half
        val mid = y + h / 2f
        val bottom = y + h - half
        for (c in segments) when (c) {
            'a' -> segBar(out, left + gap, right - gap, top, t)
            'g' -> segBar(out, left + gap, right - gap, mid, t)
            'd' -> segBar(out, left + gap, right - gap, bottom, t)
            'f' -> segPost(out, left, top + gap, mid - gap, t)
            'b' -> segPost(out, right, top + gap, mid - gap, t)
            'e' -> segPost(out, left, mid + gap, bottom - gap, t)
            'c' -> segPost(out, right, mid + gap, bottom - gap, t)
        }
    }

    private fun segmentsBadge(theme: Theme, area: RectF, env: RenderEnv, face: FaceRenderer, text: String, base: Float): Badge? {
        val ampm = theme.clock.ampm
        val opt = theme.clock.options
        val gap = base * 0.04f
        for (scale in floatArrayOf(1f, 0.85f, 0.7f, 0.55f)) {
            val h = ampm.size * base * scale
            val t = (h * opt.segThickness * 1.1f).coerceIn(h * 0.1f, h * 0.2f)
            // Small letters need a wider gap than the big digits for the segments to stay apart.
            val segGap = t * 0.22f
            val w = h * 0.55f
            val between = t * 1.3f
            // The M is wider than a digit: a top bar and three uprights, the middle one only half way down.
            val mWidth = w * 1.5f
            val totalW = w + between + mWidth
            val spot = marginSpot(area, theme, env, face, ampm.position, totalW, h, gap, false) ?: continue
            val lit = (ampm.color ?: theme.clock.dotColor).toArgb()
            val slant = opt.segSlant
            val draw: (Canvas) -> Unit = { canvas ->
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; color = lit }
                canvas.save()
                canvas.translate(spot.cx, spot.cy)
                canvas.skew(-slant, 0f)
                canvas.translate(-spot.cx, -spot.cy)
                val x0 = spot.cx - totalW / 2f
                val y0 = spot.cy - h / 2f
                val path = android.graphics.Path()
                // No faint unlit segments here: at this size they make a "P" look like an "8".
                addLetter(path, x0, y0, w, h, t, segGap, if (text.startsWith("A")) "abcefg" else "abefg")
                // The M: segments a, f, e, b, c of a wide letter, plus a short middle upright.
                val mx = x0 + w + between
                addLetter(path, mx, y0, mWidth, h, t, segGap, "afebc")
                val half = t / 2f
                segPost(path, mx + mWidth / 2f, y0 + half + segGap, y0 + h / 2f - segGap, t)
                canvas.drawPath(path, paint)
                canvas.restore()
            }
            return Badge(spot.faceArea, h, draw)
        }
        return null
    }

    // ---- plain text marker (faces without dots or cards)

    private fun textBadge(theme: Theme, area: RectF, env: RenderEnv, face: FaceRenderer, text: String, base: Float, typeface: Typeface): Badge? {
        val ampm = theme.clock.ampm
        val gap = base * 0.04f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textAlign = Paint.Align.CENTER
        }
        for (scale in floatArrayOf(1f, 0.85f, 0.7f, 0.55f)) {
            val textH = ampm.size * base * scale
            paint.textSize = textH
            val w = max(paint.measureText("AM"), paint.measureText("PM"))
            val spot = marginSpot(area, theme, env, face, ampm.position, w, textH, gap, false) ?: continue
            val halo = theme.clock.hands.halo.toArgb()
            val color = (ampm.color ?: theme.clock.textColor).toArgb()
            val draw: (Canvas) -> Unit = { canvas ->
                val fm = paint.fontMetrics
                val baseline = spot.cy - (fm.ascent + fm.descent) / 2f
                if ((halo ushr 24) > 0) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeJoin = Paint.Join.ROUND
                    paint.strokeWidth = paint.textSize * 0.16f
                    paint.color = halo
                    canvas.drawText(text, spot.cx, baseline, paint)
                }
                paint.style = Paint.Style.FILL
                paint.color = color
                canvas.drawText(text, spot.cx, baseline, paint)
            }
            return Badge(spot.faceArea, textH, draw)
        }
        return null
    }

    fun drawBadge(canvas: Canvas, badge: Badge) = badge.draw(canvas)

    private fun shadeColor(argb: Int, factor: Float): Int = android.graphics.Color.argb(
        android.graphics.Color.alpha(argb),
        (android.graphics.Color.red(argb) * factor).toInt().coerceIn(0, 255),
        (android.graphics.Color.green(argb) * factor).toInt().coerceIn(0, 255),
        (android.graphics.Color.blue(argb) * factor).toInt().coerceIn(0, 255),
    )
}
