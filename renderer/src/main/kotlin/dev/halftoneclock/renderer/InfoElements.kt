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

    class Item(val element: Element, val text: String?, val width: Float, val height: Float, val paint: Paint) {
        var cx = 0f
        var cy = 0f
        var scale = 1f
    }

    class Layout(val clockArea: RectF, val items: List<Item>)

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
            val attempt = place(use, area, base)
            if (min(attempt.clockArea.width(), attempt.clockArea.height()) >= MIN_CLOCK_SHARE * base) return attempt
        }
        return Layout(area, emptyList())
    }

    private fun place(items: List<Item>, area: RectF, base: Float): Layout {
        val gap = base * 0.03f
        for (item in items) item.scale = 1f

        fun rowOf(slot: String) = items.filter { it.element.slot == slot }
        val above = rowOf("above")
        val below = rowOf("below")
        val left = rowOf("left")
        val right = rowOf("right")

        // Rows: side by side, shrunk together when they do not fit the width.
        fun rowSize(row: List<Item>): FloatArray {
            if (row.isEmpty()) return floatArrayOf(0f, 0f)
            val w = row.sumOf { it.width.toDouble() }.toFloat() + gap * (row.size - 1)
            val s = min(1f, (area.width() - 2 * gap) / w)
            for (it in row) it.scale = s
            return floatArrayOf(w * s, row.maxOf { it.height } * s * 1.3f)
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

        val aboveSize = rowSize(above)
        val belowSize = rowSize(below)
        val leftSize = columnSize(left)
        val rightSize = columnSize(right)

        val top = area.top + if (above.isEmpty()) 0f else aboveSize[1] + gap
        val bottom = area.bottom - if (below.isEmpty()) 0f else belowSize[1] + gap
        val leftEdge = area.left + if (left.isEmpty()) 0f else leftSize[0] + gap * 2f
        val rightEdge = area.right - if (right.isEmpty()) 0f else rightSize[0] + gap * 2f
        val clock = RectF(leftEdge, top, max(rightEdge, leftEdge + 1f), max(bottom, top + 1f))

        fun placeRow(row: List<Item>, size: FloatArray, centerY: Float) {
            var x = area.centerX() - size[0] / 2f
            for (it in row) {
                it.cx = x + it.width * it.scale / 2f
                it.cy = centerY
                x += it.width * it.scale + gap
            }
        }
        placeRow(above, aboveSize, area.top + aboveSize[1] / 2f)
        placeRow(below, belowSize, area.bottom - belowSize[1] / 2f)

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
            val px = item.height * item.scale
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
        val px = item.height * item.scale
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
        var x = item.cx - totalWidth / 2f + dot / 2f
        val perDot = 100f / n
        for (i in 0 until n) {
            val f = (percent / perDot - i).coerceIn(0f, 1f)
            val r = dot / 2f * (0.35f + 0.65f * f)
            if ((halo ushr 24) > 0) {
                fill.color = halo
                canvas.drawCircle(x, item.cy, r + px * 0.05f, fill)
            }
            fill.color = withAlphaScale(tint, 0.3f + 0.7f * f)
            canvas.drawCircle(x, item.cy, r, fill)
            x += dot + gap
        }
        if (el.flag) {
            val paint = item.paint
            paint.textSize = px
            val fm = paint.fontMetrics
            val baseline = item.cy - (fm.ascent + fm.descent) / 2f
            val label = "$percent%"
            val textCx = item.cx - totalWidth / 2f + dotsWidth + gap * 2f + paint.measureText("100%") / 2f
            if ((halo ushr 24) > 0) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = px * 0.16f
                paint.color = halo
                canvas.drawText(label, textCx, baseline, paint)
            }
            paint.style = Paint.Style.FILL
            paint.color = tint
            canvas.drawText(label, textCx, baseline, paint)
        }
    }

    private fun withAlphaScale(color: Int, a: Float): Int {
        val alpha = ((color ushr 24) * a).toInt().coerceIn(0, 255)
        return (alpha shl 24) or (color and 0xFFFFFF)
    }

    // ------------------------------------------------------------ AM/PM next to the digits

    /** The small AM or PM marker of text faces: room reserved at the right of the face, and the marker itself. */
    class Badge(val faceArea: RectF, val text: String, val paint: Paint, val cx: Float, val cy: Float, val color: Int, val halo: Int)

    fun badge(theme: Theme, area: RectF, env: RenderEnv, face: FaceRenderer, supported: Boolean): Badge? {
        val ampm: AmPm = theme.clock.ampm
        if (!ampm.enabled || !supported) return null
        val use24 = TimeFmt.use24(theme, env)
        if (use24 && ampm.onlyIn12Hour) return null
        val text = if (env.time.hour < 12) "AM" else "PM"
        val base = min(area.width(), area.height())
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = FontLibrary.typeface(ampm.font, defaultFace)
            textSize = ampm.size * base
            textAlign = Paint.Align.CENTER
        }
        val widest = max(paint.measureText("AM"), paint.measureText("PM"))
        val reserve = widest + base * 0.04f
        if (reserve > area.width() * 0.4f) return null
        val faceArea = RectF(area.left, area.top, area.right - reserve, area.bottom)
        // Where the digits are: asked from the face, or estimated.
        val digits = face.textBounds(faceArea, theme, env) ?: run {
            val h = min(faceArea.height() * 0.8f, faceArea.width() * 0.42f)
            RectF(faceArea.left, faceArea.centerY() - h / 2f, faceArea.right, faceArea.centerY() + h / 2f)
        }
        val textH = ampm.size * base
        val cy = when (ampm.position) {
            "bottom" -> digits.bottom - textH / 2f
            "middle" -> digits.centerY()
            else -> digits.top + textH / 2f
        }
        val cx = area.right - reserve + base * 0.02f + widest / 2f
        val color = (ampm.color ?: theme.clock.textColor).toArgb()
        return Badge(faceArea, text, paint, cx, cy, color, theme.clock.hands.halo.toArgb())
    }

    fun drawBadge(canvas: Canvas, badge: Badge) {
        val paint = badge.paint
        val fm = paint.fontMetrics
        val baseline = badge.cy - (fm.ascent + fm.descent) / 2f
        if ((badge.halo ushr 24) > 0) {
            paint.style = Paint.Style.STROKE
            paint.strokeJoin = Paint.Join.ROUND
            paint.strokeWidth = paint.textSize * 0.16f
            paint.color = badge.halo
            canvas.drawText(badge.text, badge.cx, baseline, paint)
        }
        paint.style = Paint.Style.FILL
        paint.color = badge.color
        canvas.drawText(badge.text, badge.cx, baseline, paint)
    }
}
