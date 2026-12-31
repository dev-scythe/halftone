package dev.halftoneclock.renderer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import dev.halftoneclock.settings.Theme
import kotlin.math.min

/**
 * Draws a theme into a bitmap, the way the home screen widget needs it.
 *
 * The static layer (container, dial, markers) is cached in memory and reused while the
 * theme and size stay the same, so each minute only the hands are drawn again.
 * The cache lives as long as the process; a disk cache is left until it has been measured.
 */
class ClockRenderer {

    private var cachedTheme: Theme? = null
    private var cachedWidth = 0
    private var cachedHeight = 0
    private var cachedDensity = 0f
    private var cachedStatic: Bitmap? = null
    private var cachedArea: RectF? = null

    /**
     * Draws [saved] for the given [env]. The saved theme is first adapted to the wallpaper
     * (auto-contrast, Material You), and the static-layer cache is keyed on that adapted theme.
     */
    @Synchronized
    fun render(saved: Theme, widthPx: Int, heightPx: Int, env: RenderEnv = RenderEnv()): Bitmap {
        val theme = ThemeResolver.resolve(saved, env)
        val w = widthPx.coerceIn(1, MAX_SIDE)
        val h = heightPx.coerceIn(1, MAX_SIDE)
        val plan = plan(theme, w, h, env)
        val face = plan.face
        val info0 = plan.info
        val badge = plan.badge
        val area = plan.area

        val staticLayer = staticLayer(theme, w, h, face, area, env)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val shift = pixelShift(theme.behavior.pixelShift, env)
        canvas.translate(shift.first, shift.second)
        canvas.drawBitmap(staticLayer, 0f, 0f, null)
        face.drawDynamic(canvas, area, theme, env)
        if (badge != null) InfoElements.drawBadge(canvas, badge)
        InfoElements.draw(canvas, info0, theme, env)
        return out
    }

    /** A step of one or two dp that changes every ten minutes, walking slowly around the starting position. */
    private fun pixelShift(mode: String, env: RenderEnv): Pair<Float, Float> {
        val amount = when (mode) {
            "subtle" -> 1f
            "normal" -> 2f
            else -> return 0f to 0f
        } * env.density
        val steps = arrayOf(0 to 0, 1 to 0, 1 to 1, 0 to 1, -1 to 1, -1 to 0, -1 to -1, 0 to -1)
        val step = steps[((env.nowMillis / 600_000L) % steps.size).toInt()]
        return step.first * amount to step.second * amount
    }

    private class Plan(val face: FaceRenderer, val info: InfoElements.Layout, val badge: InfoElements.Badge?, val area: RectF, val ampmWanted: Boolean)

    /** The info elements take their room first, then the AM/PM marker finds a place around the digits. */
    private fun plan(theme: Theme, w: Int, h: Int, env: RenderEnv): Plan {
        val face = FaceRegistry.find(theme.clock)
        val info = FaceRegistry.info(theme.clock.face)
        val info0 = InfoElements.layout(theme, faceArea(theme, w, h), env)
        val ampmSupported = "ampm" in info.capabilities && "ringLines" !in info.capabilities
        val badge = InfoElements.badge(theme, info0.clockArea, env, face, ampmSupported)
        val wanted = ampmSupported && theme.clock.ampm.enabled && !(TimeFmt.use24(theme, env) && theme.clock.ampm.onlyIn12Hour)
        return Plan(face, info0, badge, badge?.faceArea ?: info0.clockArea, wanted)
    }

    /**
     * What a drawing at this size leaves out or makes tiny, so the editor can say so.
     * Elements and AM/PM that do not fit are hidden; text under about 9 dp is hard to read.
     */
    class Report(
        val hiddenElements: List<dev.halftoneclock.settings.Element>,
        val ampmHidden: Boolean,
        val smallestTextDp: Float?,
        /** How much smaller the clock is than it would be with no elements, from 0 to 1. */
        val shrink: Float = 0f,
        /** The element whose removal would give the clock the most room, when the shrink is noticeable. */
        val costliest: dev.halftoneclock.settings.Element? = null,
        /** True when the smallest text is the AM / PM marker and not one of the elements. */
        val smallestIsAmPm: Boolean = false,
    )

    /** The visible width of the clock when it is drawn in [area]: its own bounds, or the dial diameter. */
    private fun clockSize(theme: Theme, face: FaceRenderer, area: RectF, env: RenderEnv): Float =
        (face.textBounds(area, theme, env)?.width() ?: min(area.width(), area.height())).coerceAtLeast(1f)

    @Synchronized
    fun report(saved: Theme, widthPx: Int, heightPx: Int, env: RenderEnv = RenderEnv(), findCostliest: Boolean = true): Report {
        val theme = ThemeResolver.resolve(saved, env)
        val plan = plan(theme, widthPx.coerceIn(1, MAX_SIDE), heightPx.coerceIn(1, MAX_SIDE), env)
        val sizes = ArrayList<Float>()
        for (item in plan.info.items) sizes += item.px * item.scale
        val smallestElement = sizes.minOrNull()
        val badgeSize = plan.badge?.textH
        val smallestPx = listOfNotNull(smallestElement, badgeSize).minOrNull()
        val smallest = smallestPx?.let { it / env.density }
        val smallestIsAmPm = badgeSize != null && badgeSize <= (smallestElement ?: Float.MAX_VALUE)
        var shrink = 0f
        var costliest: dev.halftoneclock.settings.Element? = null
        if (theme.elements.isNotEmpty()) {
            val full = faceArea(theme, widthPx.coerceIn(1, MAX_SIDE), heightPx.coerceIn(1, MAX_SIDE))
            val alone = clockSize(theme, plan.face, full, env)
            val withElements = clockSize(theme, plan.face, plan.info.clockArea, env)
            shrink = (1f - withElements / alone).coerceIn(0f, 1f)
            if (findCostliest && shrink >= HintWording.NOTICEABLE_SHRINK) {
                var best = withElements
                for (item in plan.info.items.map { it.element }.distinct()) {
                    val without = theme.copy(elements = theme.elements.filter { it != item })
                    val size = clockSize(without, plan.face, InfoElements.layout(without, full, env).clockArea, env)
                    if (size > best * 1.03f) {
                        best = size
                        costliest = item
                    }
                }
            }
        }
        return Report(plan.info.hidden, plan.ampmWanted && plan.badge == null, smallest, shrink, costliest, smallestIsAmPm)
    }

    private fun staticLayer(theme: Theme, w: Int, h: Int, face: FaceRenderer, area: RectF, env: RenderEnv): Bitmap {
        val cached = cachedStatic
        if (cached != null && !cached.isRecycled && cachedTheme == theme && cachedWidth == w && cachedHeight == h && cachedDensity == env.density && cachedArea == area) {
            return cached
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        theme.container?.let { ContainerPainter.draw(canvas, w.toFloat(), h.toFloat(), it) }
        face.drawStatic(canvas, area, theme, env)
        cachedTheme = theme
        cachedWidth = w
        cachedHeight = h
        cachedDensity = env.density
        cachedStatic = bitmap
        cachedArea = RectF(area)
        return bitmap
    }

    private fun faceArea(theme: Theme, w: Int, h: Int): RectF {
        val pad = (theme.container?.padding ?: 0f) * min(w, h)
        return RectF(pad, pad, w - pad, h - pad)
    }

    companion object {
        /** Hard cap per side; the app lowers it further to fit the widget memory limit. */
        const val MAX_SIDE = 2048
    }
}
