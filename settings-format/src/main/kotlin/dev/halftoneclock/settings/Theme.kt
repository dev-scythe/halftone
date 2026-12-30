package dev.halftoneclock.settings

import kotlinx.serialization.Serializable

/**
 * Settings format v1.
 *
 * Rules (see the build plan):
 * - every field has a default, so a missing field never breaks a theme
 * - sizes are fractions of the widget's shorter side unless stated otherwise
 * - colors are a hex string plus a separate alpha value
 * - a theme is data only and can never run code
 */
@Serializable
data class Theme(
    val version: Int = CURRENT_VERSION,
    val meta: Meta = Meta(),
    /** null means no container: the clock is drawn straight onto the home screen. */
    val container: Container? = null,
    val clock: Clock = Clock(),
    val behavior: Behavior = Behavior(),
    /** Extra information shown around the clock: date, weekday, battery and so on. */
    val elements: List<Element> = emptyList(),
    /** The saved clock settings of the other faces used in this widget, by face id, so switching back restores them. */
    val faces: Map<String, Clock> = emptyMap(),
) {
    companion object {
        const val CURRENT_VERSION = 1

        fun default(): Theme = Theme(
            meta = Meta(name = "Halftone dusk", id = "halftone-dusk"),
            // Sunflower with a soft fade toward the rim looks best, so new widgets start with it.
            clock = Clock(options = FaceOptions(pattern = "sunflower", gradient = 0.8f, fadeOut = 0.3f)),
        )
    }
}

@Serializable
data class Meta(
    val name: String = "Untitled",
    val id: String = "untitled",
    val author: String = "",
)

@Serializable
data class ColorSpec(
    val hex: String = "#FFFFFF",
    val alpha: Float = 1f,
)

@Serializable
data class Shape(
    /** "roundedRect", "circle" or "pill". */
    val type: String = "roundedRect",
    /** Corner radius as a fraction of the shorter side (roundedRect only). */
    val radius: Float = 0.12f,
)

@Serializable
data class Fill(
    /** "solid" or "linear". */
    val type: String = "solid",
    val color: ColorSpec = ColorSpec("#121212", 0.85f),
    /** For "linear": two or more colors, evenly spaced. */
    val colors: List<ColorSpec> = emptyList(),
    /** Degrees: 0 = left to right, 90 = top to bottom. */
    val angle: Float = 45f,
)

@Serializable
data class Outline(
    /** Fraction of the shorter side. */
    val width: Float = 0.006f,
    val color: ColorSpec = ColorSpec("#FFFFFF", 0.2f),
)

@Serializable
data class Container(
    val shape: Shape = Shape(),
    /** Space between the container edge and the clock, fraction of the shorter side. */
    val padding: Float = 0.04f,
    val fill: Fill = Fill(),
    val outline: Outline? = null,
    val opacity: Float = 1f,
)

@Serializable
data class FaceOptions(
    /** Multiplier on the largest dot size. */
    val dotSize: Float = 1f,
    /** Distance between dot centers, fraction of the clock size. Larger means fewer dots. */
    val dotSpacing: Float = 0.045f,
    /** 0 = full halftone effect, 1 = quiet and plain (dimmer, smaller dots). */
    val clarity: Float = 0.6f,
    /** "circle", "square", "diamond" or "ring". */
    val dotShape: String = "circle",
    /**
     * Dot density of the digital dot faces: "auto", "classic" (dot matrix only), "low", "medium",
     * "high" or "ultra". Cell size is a real size in dp, so a bigger widget gets more dots, not bigger ones.
     */
    val resolution: String = "auto",
    /** Thickness of the rings in the ring face, fraction of the clock size. */
    val ringWidth: Float = 0.05f,
    /** Rounds the outer corners of square dots on the digital dot faces: 0 = sharp, 1 = fully round. */
    val cornerRounding: Float = 0f,
    /** Soft shadow under the dots, 0 = none. Helps on busy or half-light wallpapers. */
    val shadow: Float = 0f,
    /** Old option, kept so older files still load. The dial is always round now. */
    val roundEdge: Boolean = true,
    /** Halftone analog dot layout: "halftone" (tilted hex with a filled rim), "sunflower", "grid" or "hex". */
    val pattern: String = "halftone",
    /** Grid and hex patterns: fills the stepped rim with smaller dots. 0 = off, 1 = fine, 2 = finest. */
    val edgeDetail: Int = 1,
    /** Halftone analog: how much the dots fade out, 0 = not at all. */
    val fadeOut: Float = 0f,
    /** "edge" (toward the rim), "direction" (toward one side) or "spot" (away from an off-center spot). */
    val fadeStyle: String = "edge",
    /** Degrees, 0 = top, clockwise. Used by the direction and spot fades. */
    val fadeAngle: Float = 0f,
    /** Segment display: segment thickness as a fraction of the digit width. */
    val segThickness: Float = 0.16f,
    /** Segment display: how far the digits lean, 0 = upright. */
    val segSlant: Float = 0f,
    /** Segment display, LCD variant: how visible the unlit segments are. */
    val ghost: Float = 0.15f,
    /** Segment display: size of the minutes relative to the hours, 1 = same size. */
    val minuteScale: Float = 1f,
    /** Halftone analog: how steeply dot sizes grow from the center to the rim, 0 = gentle, 1 = very steep. */
    val gradient: Float = 0.6f,
    /** Segment display: the colon between hours and minutes: "auto" (hidden when the sizes differ), "always" or "never". */
    val colonMode: String = "auto",
    /** Draw the thin outline circle of the Minimal analog face. */
    val outline: Boolean = true,
    /** Moves the markers on the Minimal analog face: positive outward, negative inward, fraction of the clock size. */
    val markerOffset: Float = 0f,
    /** Visible gap between the hour row and the minute row in stacked digital faces (share of the face height). */
    val rowGap: Float = 0.06f,
    /** Halftone digital, faint dots behind the digits: "all", "fade" (toward the edges), "text" (around the digits) or "off". */
    val bgDots: String = "all",
)

@Serializable
data class Hand(
    /** Fraction of the clock size. */
    val length: Float = 0.3f,
    /** Fraction of the clock size. */
    val width: Float = 0.02f,
    val color: ColorSpec = ColorSpec("#F2EFE6"),
)

@Serializable
data class Hands(
    val hour: Hand = Hand(length = 0.27f, width = 0.03f),
    val minute: Hand = Hand(length = 0.40f, width = 0.02f),
    /** Dark outline drawn under hands and markers so they stay readable on any wallpaper. */
    val halo: ColorSpec = ColorSpec("#000000", 0.55f),
    /** "rounded", "tapered", "needle" or "bar". */
    val style: String = "rounded",
)

@Serializable
data class Clock(
    val face: String = "halftone-analog",
    /** Face-specific variant. An unknown variant falls back to the face's first one. */
    val variant: String = "radial",
    val dotColor: ColorSpec = ColorSpec("#F2EFE6", 0.9f),
    val markerColor: ColorSpec = ColorSpec("#F2EFE6"),
    val accent: ColorSpec = ColorSpec("#FF5A36"),
    /** Digits of the ring, flip and similar faces. */
    val textColor: ColorSpec = ColorSpec("#F2EFE6"),
    /** Card of the flip clock. */
    val cardColor: ColorSpec = ColorSpec("#1E1E1E", 0.95f),
    /** "dots", "bars", "numerals" or "none". */
    val markerStyle: String = "dots",
    /** Id of a bundled font, or "default" for the face's own font. An unknown id falls back to the default. */
    val font: String = "default",
    /** "system" follows the phone, otherwise "12h" or "24h". */
    val timeFormat: String = "system",
    /** Shows 09 instead of 9 in 12 hour mode (digital faces). */
    val leadingZero: Boolean = false,
    /** Shows the two small lines above and below the time (ring face). */
    val showDate: Boolean = false,
    /** Ring face: what the line above the time shows: "none", "weekday", "date" or "ampm". */
    val lineAbove: String = "weekday",
    /** Ring face: what the line below the time shows: "none", "weekday", "date" or "ampm". */
    val lineBelow: String = "date",
    /** Color of the minutes on the digital faces; null uses the same color as the hours. */
    val minuteColor: ColorSpec? = null,
    /** A solid color behind the dial of the Minimal analog face, null for none. */
    val dialFill: ColorSpec? = null,
    /** Swaps light ink for dark ink on a light wallpaper (only when there is no container). */
    val autoContrast: Boolean = true,
    /** Uses the Material You colors of the wallpaper on Android 12 and later. */
    val useSystemColors: Boolean = false,
    val options: FaceOptions = FaceOptions(),
    val ampm: AmPm = AmPm(),
    val hands: Hands = Hands(),
)

@Serializable
data class Seconds(
    /** Off by default. Not used by milestone 0; reserved so old files stay valid. */
    val enabled: Boolean = false,
    val intervalSeconds: Int = 1,
)

@Serializable
data class Behavior(
    /** "open-settings" or "none". */
    val tapAction: String = "open-settings",
    val seconds: Seconds = Seconds(),
    /** What to do with unsaved changes when the face is switched: "ask", "keep" or "discard". */
    val faceSwitch: String = "ask",
    /** Keep the clock in the middle: extras reserve room on both sides, not only on the side they sit on. */
    val keepCentered: Boolean = true,
    /** Moves the whole clock by a tiny step every ten minutes to spare OLED screens: "off", "subtle" or "normal". */
    val pixelShift: String = "off",
)

/** The small AM or PM marker next to the digits of text-based faces. */
@Serializable
data class AmPm(
    val enabled: Boolean = false,
    /** "top-left", "top-right", "bottom-left", "bottom-right" or "beside" (next to the digits). */
    val position: String = "top-right",
    /** "default" or a bundled font id. */
    val font: String = "default",
    /** Text height as a fraction of the clock's shorter side. */
    val size: Float = 0.08f,
    /** null follows the text color. */
    val color: ColorSpec? = null,
    /** Only show it when the clock is in 12 hour mode. */
    val onlyIn12Hour: Boolean = true,
)

/**
 * One piece of extra information around the clock.
 *
 * type: "weekday", "date", "week", "dayOfYear", "ampm", "battery", "zone", "alarm" or "text".
 * slot: "above" or "below" (a row) or "left" or "right" (a column).
 */
@Serializable
data class Element(
    val type: String = "date",
    val slot: String = "below",
    /** Position within the slot, lowest first. */
    val order: Int = 0,
    /** "default" or a bundled font id. */
    val font: String = "default",
    /** Text height as a fraction of the widget's shorter side. */
    val size: Float = 0.07f,
    /** null follows the clock's text color. */
    val color: ColorSpec? = null,
    /** Variant of the type, for example "short" or "long". Empty means the default. */
    val format: String = "",
    /** Custom text, or the time zone id for "zone". */
    val text: String = "",
    /** A short label, for example the city shown before a second time zone. */
    val label: String = "",
    /** Battery: also show the percentage. */
    val flag: Boolean = false,
    /** Show the text in capital letters. */
    val caps: Boolean = false,
    /** Put it on the same line as the element before it in the slot (rows only). Otherwise it gets its own line. */
    val sameLine: Boolean = false,
)
