package dev.halftoneclock.renderer

import android.graphics.Color
import dev.halftoneclock.settings.ColorSpec
import kotlin.math.roundToInt

/**
 * Converts a theme color to an ARGB int. An unreadable hex string becomes magenta,
 * so a typo in a theme is visible instead of crashing the widget.
 */
internal fun ColorSpec.toArgb(alphaScale: Float = 1f): Int {
    val base = try {
        Color.parseColor(hex)
    } catch (e: Exception) {
        Color.MAGENTA
    }
    val a = (Color.alpha(base) / 255f * alpha * alphaScale).coerceIn(0f, 1f)
    return Color.argb((a * 255f).roundToInt(), Color.red(base), Color.green(base), Color.blue(base))
}
