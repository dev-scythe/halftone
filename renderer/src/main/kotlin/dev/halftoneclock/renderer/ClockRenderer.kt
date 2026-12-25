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
        val face = FaceRegistry.find(theme.clock)
        val info = FaceRegistry.info(theme.clock.face)

        // The info elements take their room first, then the AM/PM marker takes some beside the digits.
        val info0 = InfoElements.layout(theme, faceArea(theme, w, h), env)
        val badge = InfoElements.badge(theme, info0.clockArea, env, face, "ampm" in info.capabilities)
        val area = badge?.faceArea ?: info0.clockArea

        val staticLayer = staticLayer(theme, w, h, face, area, env)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(staticLayer, 0f, 0f, null)
        face.drawDynamic(canvas, area, theme, env)
        if (badge != null) InfoElements.drawBadge(canvas, badge)
        InfoElements.draw(canvas, info0, theme, env)
        return out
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
