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

    /** Where the digits are drawn inside [area], so the AM/PM marker can sit beside them. null = unknown. */
    fun textBounds(area: RectF, theme: Theme, env: RenderEnv): RectF? = null

    /** How the AM/PM marker is drawn: "text" (the default), "dots" (small dot letters) or "flip" (a small flip card). */
    val ampmStyle: String get() = "text"

    /** The dot shape of the "dots" AM/PM marker. */
    fun ampmDotShape(theme: Theme): String = theme.clock.options.dotShape

    /** The dot lattice of the face as [x origin, y origin, cell size], so a "dots" marker can snap to it. null = none. */
    fun ampmLattice(area: RectF, theme: Theme, env: RenderEnv): FloatArray? = null

    /** The lit cells of the current time on the face's lattice, so the marker can sit in empty cells. null = unknown. */
    fun ampmMask(area: RectF, theme: Theme, env: RenderEnv): LitMask? = null

    /** The faint "off" dot alpha the face draws behind its digits, 0 when it draws none. */
    fun ampmOffAlpha(theme: Theme): Float = 0f

    /** The cards of a "flip" face in reading order, so the marker can be printed on a card corner. */
    fun ampmCards(area: RectF, theme: Theme, env: RenderEnv): List<RectF>? = null
}

/** Which cells of a dot grid are lit: a grid of [cols] by [rows] cells of size [cell] starting at ([ox], [oy]). */
class LitMask(val cols: Int, val rows: Int, val cell: Float, val ox: Float, val oy: Float, val lit: BooleanArray)

data class VariantInfo(val id: String, val label: String)

/** One color the user can change on a face, with a plain-words hint about what it affects. */
data class ColorRoleInfo(val role: String, val label: String, val hint: String)

/**
 * What the settings screen needs to know about a face.
 *
 * @param capabilities which controls make sense: "dotShape", "dotSize", "dotSpacing", "clarity",
 *   "resolution", "hands", "markers", "text", "cards", "ringWidth", "leadingZero", "date",
 *   "cornerRounding", "shadow", "pattern", "edgeDetail", "fade", "bgDots", "font"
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

    /** Hand lengths as a fraction of the clock size. */
    private fun handLengths(c: Clock, hour: Float, minute: Float): Clock =
        c.copy(hands = c.hands.copy(
            hour = c.hands.hour.copy(length = hour),
            minute = c.hands.minute.copy(length = minute),
        ))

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
            capabilities = setOf("dotShape", "dotSize", "dotSpacing", "clarity", "hands", "markers", "pattern", "edgeDetail", "fade", "shadow", "font"),
            colorRoles = listOf(
                ColorRoleInfo("dots", "Dial dots", "The halftone pattern of the dial"),
                ColorRoleInfo("markers", "Hour markers", "The twelve hour positions"),
                ColorRoleInfo("hands", "Hands", "Hour and minute hands"),
                ColorRoleInfo("accent", "Center dot", "The small dot where the hands meet"),
            ),
            // The minute hand stops short of the hour markers so its tip never sits on one.
            onSelect = { handLengths(haloAlpha(it.copy(options = FaceOptions(pattern = "sunflower", gradient = 0.8f, fadeOut = 0.3f)), 0.55f), 0.25f, 0.36f) },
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
            capabilities = setOf("dotShape", "dotSize", "resolution", "clarity", "leadingZero", "cornerRounding", "shadow", "bgDots", "font", "ampm", "rowGap"),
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
            capabilities = setOf("cards", "font", "ampm"),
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
            capabilities = setOf("dotSize", "resolution", "clarity", "leadingZero", "cornerRounding", "shadow", "font", "ampm"),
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
            capabilities = setOf("ringWidth", "leadingZero", "date", "font", "ampm", "ringLines"),
            colorRoles = listOf(
                ColorRoleInfo("dots", "Minute ring", "The outer ring that shows minutes"),
                ColorRoleInfo("accent", "Hour ring", "The inner ring that shows hours"),
                ColorRoleInfo("text", "Time text", "The digits in the middle"),
            ),
            onSelect = { it.copy(options = FaceOptions(), leadingZero = false) },
        ),
        FaceInfo(
            id = "segment",
            label = "Segment display",
            kind = "digital",
            variants = listOf(
                VariantInfo("lcd", "LCD"),
                VariantInfo("clean", "Clean"),
            ),
            capabilities = setOf("segments", "digitSize", "leadingZero", "ampm"),
            colorRoles = listOf(
                ColorRoleInfo("dots", "Lit segments", "The segments that are on"),
                ColorRoleInfo("markers", "Unlit segments", "The faint segments that are off (LCD)"),
            ),
            onSelect = { it.copy(options = FaceOptions(), leadingZero = false) },
        ),
        FaceInfo(
            id = "line-art",
            label = "Minimal",
            kind = "analog",
            variants = listOf(
                VariantInfo("classic", "Classic"),
                VariantInfo("minimal", "Sparse"),
            ),
            capabilities = setOf("hands", "markers", "font", "outline", "markerOffset", "dialFill"),
            colorRoles = listOf(
                ColorRoleInfo("dots", "Outer ring", "The thin circle around the dial"),
                ColorRoleInfo("markers", "Ticks and numbers", "Tick marks and hour numbers"),
                ColorRoleInfo("hands", "Hands", "Hour and minute hands"),
                ColorRoleInfo("accent", "Center dot", "The small dot where the hands meet"),
            ),
            onSelect = { handLengths(haloAlpha(it.copy(options = FaceOptions()), 0f), 0.27f, 0.40f) },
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
        "segment" -> SegmentFace(clock.variant)
        else -> HalftoneAnalogFace(clock.variant)
    }
}
