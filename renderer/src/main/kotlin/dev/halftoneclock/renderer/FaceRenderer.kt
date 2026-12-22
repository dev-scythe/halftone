package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.RectF
import dev.halftoneclock.settings.Clock
import dev.halftoneclock.settings.Theme

/**
 * A clock face draws in two layers so the expensive part is drawn once:
 * the static layer (dial, dots, markers) is cached as a bitmap, and only the
 * dynamic layer (hands, digits) is redrawn on each update.
 *
 * The same face can later draw straight onto a live screen for the desk clock mode.
 */
interface FaceRenderer {
    fun drawStatic(canvas: Canvas, area: RectF, theme: Theme)
    fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, time: ClockTime)
}

object FaceRegistry {
    /** Face id to its variants, first one is the default. Used by the settings screen. */
    val variants: Map<String, List<String>> = mapOf(
        "halftone-analog" to listOf("radial", "corner"),
    )

    /** Unknown faces fall back to the default face instead of failing. */
    fun find(clock: Clock): FaceRenderer = when (clock.face) {
        "halftone-analog" -> HalftoneAnalogFace(clock.variant)
        else -> HalftoneAnalogFace("radial")
    }
}
