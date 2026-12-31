package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import dev.halftoneclock.settings.Theme
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Flip clock with one card per digit. The cards are still; the flip animation
 * (only when the minute changes) comes in a later milestone and reuses this layout.
 *
 * Variants:
 * - "horizontal": four cards in a row (HH MM)
 * - "vertical": two rows of two cards (HH over MM)
 * - "auto": whichever gives larger cards for the widget's shape
 */
internal class FlipFace(private val variant: String) : FaceRenderer {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val condensedBold = Typeface.create("sans-serif-condensed", Typeface.BOLD)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = condensedBold }
    private val fitter = TextFitter(textPaint)

    private class Layout(val cards: List<RectF>, val cardWidth: Float, val cardHeight: Float)

    private fun horizontal(area: RectF): Layout {
        val cw = min(area.width() / 4.32f, area.height() * CARD_RATIO)
        val ch = cw / CARD_RATIO
        val inner = cw * 0.06f
        val group = cw * 0.2f
        val total = 4 * cw + 2 * inner + group
        val x0 = area.centerX() - total / 2f
        val y0 = area.centerY() - ch / 2f
        val xs = floatArrayOf(x0, x0 + cw + inner, x0 + 2 * cw + inner + group, x0 + 3 * cw + 2 * inner + group)
        return Layout(xs.map { RectF(it, y0, it + cw, y0 + ch) }, cw, ch)
    }

    private fun vertical(area: RectF): Layout {
        val cw = min(area.width() / 2.06f, area.height() / 2.15f * CARD_RATIO)
        val ch = cw / CARD_RATIO
        val inner = cw * 0.06f
        val rowGap = ch * 0.15f
        val x0 = area.centerX() - (2 * cw + inner) / 2f
        val y0 = area.centerY() - (2 * ch + rowGap) / 2f
        val cards = ArrayList<RectF>(4)
        for (row in 0..1) {
            val y = y0 + row * (ch + rowGap)
            cards.add(RectF(x0, y, x0 + cw, y + ch))
            cards.add(RectF(x0 + cw + inner, y, x0 + 2 * cw + inner, y + ch))
        }
        return Layout(cards, cw, ch)
    }

    private fun layout(area: RectF): Layout = when (variant) {
        "horizontal" -> horizontal(area)
        "vertical" -> vertical(area)
        else -> {
            val h = horizontal(area)
            val v = vertical(area)
            if (h.cardWidth >= v.cardWidth) h else v
        }
    }

    override val ampmStyle: String get() = "flip"

    override fun ampmCards(area: RectF, theme: Theme, env: RenderEnv): List<RectF> = layout(area).cards

    override fun textBounds(area: RectF, theme: Theme, env: RenderEnv): RectF {
        val cards = layout(area).cards
        val box = RectF(cards[0])
        for (c in cards) box.union(c)
        return box
    }

    override fun drawStatic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val layout = layout(area)
        val card = theme.clock.cardColor.toArgb()
        val radius = layout.cardWidth * 0.12f
        paint.style = Paint.Style.FILL
        for (rect in layout.cards) {
            // Top half in the card color, bottom half a little darker, like the two flaps.
            canvas.save()
            canvas.clipRect(rect.left, rect.top, rect.right, rect.centerY())
            paint.color = card
            canvas.drawRoundRect(rect, radius, radius, paint)
            canvas.restore()

            canvas.save()
            canvas.clipRect(rect.left, rect.centerY(), rect.right, rect.bottom)
            paint.color = shade(card, 0.86f)
            canvas.drawRoundRect(rect, radius, radius, paint)
            canvas.restore()
        }
    }

    override fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv) {
        val layout = layout(area)
        val use24 = TimeFmt.use24(theme, env)
        // The flip clock always shows two digits per number, so the cards never move.
        val h = TimeFmt.hour(env.time, use24)
        val digits = intArrayOf(h / 10, h % 10, env.time.minute / 10, env.time.minute % 10)
        val color = theme.clock.textColor.toArgb()
        val minuteColor = (theme.clock.minuteColor ?: theme.clock.textColor).toArgb()
        textPaint.typeface = FontLibrary.typeface(theme.clock.font, condensedBold)

        // With an AM/PM marker the digits are a little smaller, so the marker has a clear band of its own.
        val marker = theme.clock.ampm.enabled && !(use24 && theme.clock.ampm.onlyIn12Hour)
        val box = RectF(0f, 0f, layout.cardWidth * 0.72f, layout.cardHeight * if (marker) 0.56f else 0.62f)
        fitter.fit("0", box)
        for (i in 0 until 4) {
            val rect = layout.cards[i]
            fitter.drawCentered(canvas, digits[i].toString(), rect.centerX(), rect.centerY(), if (i < 2) color else minuteColor)

            // The hinge line across the middle of the card.
            paint.style = Paint.Style.FILL
            paint.color = Color.argb(120, 0, 0, 0)
            val thick = max(1f, layout.cardHeight * 0.010f)
            canvas.drawRect(rect.left, rect.centerY() - thick / 2f, rect.right, rect.centerY() + thick / 2f, paint)
        }
    }

    private fun shade(argb: Int, factor: Float): Int = Color.argb(
        Color.alpha(argb),
        (Color.red(argb) * factor).roundToInt(),
        (Color.green(argb) * factor).roundToInt(),
        (Color.blue(argb) * factor).roundToInt(),
    )

    private companion object {
        /** Card width divided by height. */
        const val CARD_RATIO = 0.75f
    }
}
