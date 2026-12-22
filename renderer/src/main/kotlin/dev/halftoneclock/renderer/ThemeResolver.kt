package dev.halftoneclock.renderer

import android.graphics.Color
import dev.halftoneclock.settings.Clock
import dev.halftoneclock.settings.ColorSpec
import dev.halftoneclock.settings.Theme

/**
 * Turns the saved theme into the theme that is actually drawn right now.
 * The saved theme is never changed; this only adapts colors to the wallpaper:
 *
 * - Material You colors, when the theme asks for them and the phone has them
 * - otherwise auto-contrast: light ink becomes dark ink on a light wallpaper
 *
 * Both are skipped when the theme has a container (the container is its own backdrop)
 * and for the flip clock (its cards carry their own colors).
 */
internal object ThemeResolver {

    private const val DARK_INK = "#1B1B1B"

    fun resolve(theme: Theme, env: RenderEnv): Theme {
        val clock = theme.clock
        if (theme.container != null || clock.face == "flip") return theme

        val ink = env.systemInk
        val accent = env.systemAccent
        if (clock.useSystemColors && ink != null && accent != null) {
            return theme.copy(clock = recolor(clock, hex(ink), hex(accent)))
        }
        if (clock.autoContrast && env.lightWallpaper) {
            return theme.copy(clock = darken(clock))
        }
        return theme
    }

    private fun recolor(c: Clock, ink: String, accent: String): Clock {
        val inkIsLight = isLight(ink)
        return c.copy(
            dotColor = c.dotColor.copy(hex = ink),
            markerColor = c.markerColor.copy(hex = ink),
            textColor = c.textColor.copy(hex = ink),
            accent = c.accent.copy(hex = accent),
            hands = c.hands.copy(
                hour = c.hands.hour.copy(color = c.hands.hour.color.copy(hex = ink)),
                minute = c.hands.minute.copy(color = c.hands.minute.color.copy(hex = ink)),
                halo = c.hands.halo.copy(hex = if (inkIsLight) "#000000" else "#FFFFFF"),
            ),
        )
    }

    private fun darken(c: Clock): Clock = c.copy(
        dotColor = darkenColor(c.dotColor),
        markerColor = darkenColor(c.markerColor),
        textColor = darkenColor(c.textColor),
        hands = c.hands.copy(
            hour = c.hands.hour.copy(color = darkenColor(c.hands.hour.color)),
            minute = c.hands.minute.copy(color = darkenColor(c.hands.minute.color)),
            halo = if (isLight(c.hands.halo.hex)) c.hands.halo else c.hands.halo.copy(hex = "#FFFFFF"),
        ),
    )

    private fun darkenColor(c: ColorSpec): ColorSpec = if (isLight(c.hex)) c.copy(hex = DARK_INK) else c

    private fun isLight(hex: String): Boolean = try {
        Color.luminance(Color.parseColor(hex)) > 0.5f
    } catch (e: Exception) {
        false
    }

    private fun hex(argb: Int): String = String.format("#%06X", 0xFFFFFF and argb)
}
