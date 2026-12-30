package dev.halftoneclock.app.ui

import android.graphics.Color
import dev.halftoneclock.renderer.FaceInfo
import dev.halftoneclock.settings.ColorSpec
import dev.halftoneclock.settings.Theme

/** Small helpers that change one aspect of a theme and return the new theme. */
object ThemeEdits {

    /** A new widget's theme with [face] chosen the way the face picker would choose it (used for thumbnails). */
    fun fresh(face: FaceInfo, variant: String = face.defaultVariant): Theme {
        val base = Theme.default()
        return base.copy(clock = face.onSelect(base.clock.copy(face = face.id, variant = variant)))
    }

    /**
     * Switches to a face and variant. Switching to a different face also loads that face's
     * default halftone options; switching only the variant keeps the user's options.
     */
    fun withFace(theme: Theme, face: FaceInfo, variant: String = face.defaultVariant): Theme {
        val c = theme.clock
        val switched = c.copy(face = face.id, variant = variant)
        return theme.copy(clock = if (c.face == face.id) switched else face.onSelect(switched))
    }

    /** One ink color for dots, markers, hands and digits. The halo flips so the ink stays readable. */
    fun withInk(theme: Theme, ink: ColorSpec): Theme {
        val c = theme.clock
        val halo = if (isLight(ink.hex)) "#000000" else "#FFFFFF"
        return theme.copy(
            clock = c.copy(
                dotColor = ink,
                markerColor = ink.copy(alpha = c.markerColor.alpha),
                textColor = ink.copy(alpha = 1f),
                hands = c.hands.copy(
                    hour = c.hands.hour.copy(color = ink.copy(alpha = 1f)),
                    minute = c.hands.minute.copy(color = ink.copy(alpha = 1f)),
                    halo = c.hands.halo.copy(hex = halo),
                ),
            ),
        )
    }

    /** Scales both hand widths together. 1 is the default thickness. */
    fun withHandThickness(theme: Theme, scale: Float): Theme {
        val h = theme.clock.hands
        return theme.copy(
            clock = theme.clock.copy(
                hands = h.copy(
                    hour = h.hour.copy(width = 0.03f * scale),
                    minute = h.minute.copy(width = 0.02f * scale),
                ),
            ),
        )
    }

    fun handThickness(theme: Theme): Float = (theme.clock.hands.minute.width / 0.02f).coerceIn(0.5f, 2.5f)

    fun isLight(hex: String): Boolean = try {
        Color.luminance(Color.parseColor(hex)) > 0.5f
    } catch (e: Exception) {
        false
    }
}
