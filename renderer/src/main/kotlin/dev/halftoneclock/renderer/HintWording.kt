package dev.halftoneclock.renderer

import kotlin.math.roundToInt

/**
 * The plain wording of the hints about the clock shrinking, kept apart from the screens so it can be tested.
 * The tone is always the same: state the facts, say what would help, never blame the person.
 */
object HintWording {

    /** The share the clock lost, in whole percent rounded to the nearest 5 so it does not flicker. */
    fun roundedPercent(shrink: Float): Int = ((shrink * 100f) / 5f).roundToInt().coerceAtLeast(1) * 5

    /** "date", "date and battery", "date, battery and text"; names are lower-cased and repeats dropped. */
    fun joinNames(names: List<String>): String {
        val list = names.map { it.lowercase() }.distinct()
        return when (list.size) {
            0 -> "elements"
            1 -> list[0]
            else -> list.dropLast(1).joinToString(", ") + " and " + list.last()
        }
    }

    /** Shown when elements exist but hardly change the clock. */
    const val CALM = "The clock and your elements share the widget. A bigger widget gives the clock more room."

    /** The sentence about how much smaller the clock is. */
    fun shrink(shrink: Float, names: List<String>): String =
        "The clock is ${roundedPercent(shrink)}% smaller to fit the ${joinNames(names)}. A bigger widget would give it that room back."

    /** The sentence about the element that uses the most room, or null when none stands out. */
    fun costliest(name: String?, onSide: Boolean): String? {
        if (name == null) return null
        val fix = if (onSide) "Placing it above or below the clock, or making the widget wider," else "Making the widget bigger, or making this element smaller,"
        return "$name uses the most room. $fix gives the clock more room."
    }

    /** From this share lost, the hint becomes a warning instead of a note. */
    const val WARNING_SHRINK = 0.4f

    /** Below this share lost, the calm sentence is used. */
    const val NOTICEABLE_SHRINK = 0.1f
}
