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
    private var cachedStatic: Bitmap? = null

    @Synchronized
    fun render(theme: Theme, widthPx: Int, heightPx: Int, time: ClockTime = ClockTime.now()): Bitmap {
        val w = widthPx.coerceIn(1, MAX_SIDE)
        val h = heightPx.coerceIn(1, MAX_SIDE)
        val face = FaceRegistry.find(theme.clock)
        val area = faceArea(theme, w, h)

        val staticLayer = staticLayer(theme, w, h, face, area)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(staticLayer, 0f, 0f, null)
        face.drawDynamic(canvas, area, theme, time)
        return out
    }

    private fun staticLayer(theme: Theme, w: Int, h: Int, face: FaceRenderer, area: RectF): Bitmap {
        val cached = cachedStatic
        if (cached != null && !cached.isRecycled && cachedTheme == theme && cachedWidth == w && cachedHeight == h) {
            return cached
        }
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        theme.container?.let { ContainerPainter.draw(canvas, w.toFloat(), h.toFloat(), it) }
        face.drawStatic(canvas, area, theme)
        cachedTheme = theme
        cachedWidth = w
        cachedHeight = h
        cachedStatic = bitmap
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
