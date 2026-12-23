package dev.halftoneclock.renderer

import android.graphics.Canvas
import android.graphics.RectF
import dev.halftoneclock.settings.Clock
import dev.halftoneclock.settings.FaceOptions
import dev.halftoneclock.settings.Theme

/**
 * A clock face draws in two layers so the expensive part is drawn once:
 * the static layer (dial, dots, cards) is cached as a bitmap, and only the
 * dynamic layer (hands, digits) is redrawn on each update.
 *
 * The same face can later draw straight onto a live screen for the desk clock mode.
 */
interface FaceRenderer {
    fun drawStatic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv)
    fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv)
}

data class VariantInfo(val id: String, val label: String)

/** One color the user can change on a face, with a plain-words hint about what it affects. */
data class ColorRoleInfo(val role: String, val label: String, val hint: String)

/**
 * What the settings screen needs to know about a face.
 *
 * @param capabilities which controls make sense: "dotShape", "dotSize", "dotSpacing", "clarity",
 *   "resolution", "hands", "markers", "text", "cards", "ringWidth", "leadingZero", "date"
 * @param colorRoles the colors to offer, in order. Roles: dots, markers, hands, accent, text, card
 * @param onSelect adjusts a clock when the user switches to this face (default options and the like)
 */
data class FaceInfo(
    val id: String,
    val label: String,
    /** "analog" or "digital". */
    val kind: String,
    val variants: List<VariantInfo>,
    val capabilities: Set<String>,
    val colorRoles: List<ColorRoleInfo>,
    val onSelect: (Clock) -> Clock = { it },
) {
    val defaultVariant: String get() = variants.first().id
}

object FaceRegistry {

    private fun haloAlpha(c: Clock, alpha: Float): Clock =
        c.copy(hands = c.hands.copy(halo = c.hands.halo.copy(alpha = alpha)))

    val faces: List<FaceInfo> = listOf(
        FaceInfo(
            id = "halftone-analog",
            label = "Halftone analog",
            kind = "analog",
            variants = listOf(
                VariantInfo("radial", "Radial"),
                VariantInfo("corner", "Corner"),
                VariantInfo("bottom", "Rising"),
                VariantInfo("ring", "Ring"),
            ),
            capabilities = setOf("dotShape", "dotSize", "dotSpacing", "clarity", "hands", "markers"),
            colorRoles = listOf(
                ColorRoleInfo("dots", "Dial dots", "The halftone pattern of the dial"),
                ColorRoleInfo("markers", "Hour markers", "The twelve hour positions"),
                ColorRoleInfo("hands", "Hands", "Hour and minute hands"),
                ColorRoleInfo("accent", "Center dot", "The small dot where the hands meet"),
            ),
            onSelect = { haloAlpha(it.copy(options = FaceOptions()), 0.55f) },
        ),
        FaceInfo(
            id = "halftone-digital",
            label = "Halftone digital",
            kind = "digital",
            variants = listOf(
                VariantInfo("auto", "Auto"),
                VariantInfo("inline", "Inline"),
                VariantInfo("stacked", "Stacked"),
            ),
            capabilities = setOf("dotShape", "dotSize", "resolution", "clarity", "leadingZero"),
            colorRoles = listOf(
                ColorRoleInfo("dots", "Dots", "The digits and the faint dots behind them"),
            ),
            onSelect = { it.copy(options = FaceOptions(clarity = 0.5f), leadingZero = false) },
        ),
        FaceInfo(
            id = "flip",
            label = "Flip clock",
            kind = "digital",
            variants = listOf(
                VariantInfo("auto", "Auto"),
                VariantInfo("horizontal", "Horizontal"),
                VariantInfo("vertical", "Vertical"),
            ),
            capabilities = setOf("cards"),
            colorRoles = listOf(
                ColorRoleInfo("text", "Digits", "The numbers on the cards"),
                ColorRoleInfo("card", "Cards", "The flip cards themselves"),
            ),
            onSelect = { it.copy(options = FaceOptions()) },
        ),
        FaceInfo(
            id = "dot-matrix",
            label = "Dot matrix",
            kind = "digital",
            variants = listOf(
                VariantInfo("round", "Round"),
                VariantInfo("square", "Square"),
            ),
            capabilities = setOf("dotSize", "resolution", "clarity", "leadingZero"),
            colorRoles = listOf(
                ColorRoleInfo("dots", "Lit dots", "The dots that make up the digits"),
                ColorRoleInfo("accent", "Colon", "The colon between hours and minutes (classic resolution)"),
            ),
            onSelect = { it.copy(options = FaceOptions(clarity = 0.4f), leadingZero = true) },
        ),
        FaceInfo(
            id = "ring",
            label = "Rings",
            kind = "digital",
            variants = listOf(
                VariantInfo("arcs", "Two rings"),
                VariantInfo("single", "One ring"),
                VariantInfo("fade", "Fade"),
                VariantInfo("segments", "Segments"),
                VariantInfo("dots", "Dots"),
            ),
            capabilities = setOf("ringWidth", "leadingZero", "date"),
            colorRoles = listOf(
                ColorRoleInfo("dots", "Minute ring", "The outer ring that shows minutes"),
                ColorRoleInfo("accent", "Hour ring", "The inner ring that shows hours"),
                ColorRoleInfo("text", "Time text", "The digits in the middle"),
            ),
            onSelect = { it.copy(options = FaceOptions(), leadingZero = false) },
        ),
        FaceInfo(
            id = "line-art",
            label = "Line art",
            kind = "analog",
            variants = listOf(
                VariantInfo("classic", "Classic"),
                VariantInfo("minimal", "Minimal"),
            ),
            capabilities = setOf("hands", "markers"),
            colorRoles = listOf(
                ColorRoleInfo("dots", "Outer ring", "The thin circle around the dial"),
                ColorRoleInfo("markers", "Ticks and numbers", "Tick marks and hour numbers"),
                ColorRoleInfo("hands", "Hands", "Hour and minute hands"),
                ColorRoleInfo("accent", "Center dot", "The small dot where the hands meet"),
            ),
            onSelect = { haloAlpha(it.copy(options = FaceOptions()), 0f) },
        ),
    )

    /** Unknown ids fall back to the first face instead of failing. */
    fun info(id: String): FaceInfo = faces.firstOrNull { it.id == id } ?: faces.first()

    fun find(clock: Clock): FaceRenderer = when (info(clock.face).id) {
        "halftone-digital" -> HalftoneDigitalFace(clock.variant)
        "flip" -> FlipFace(clock.variant)
        "dot-matrix" -> DotMatrixFace(clock.variant)
        "ring" -> RingFace(clock.variant)
        "line-art" -> LineArtAnalogFace(clock.variant)
        else -> HalftoneAnalogFace(clock.variant)
    }
}
