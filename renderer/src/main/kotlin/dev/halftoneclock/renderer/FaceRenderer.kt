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
    fun drawStatic(canvas: Canvas, area: RectF, theme: Theme)
    fun drawDynamic(canvas: Canvas, area: RectF, theme: Theme, env: RenderEnv)
}

data class VariantInfo(val id: String, val label: String)

/**
 * What the settings screen needs to know about a face.
 *
 * @param capabilities which controls make sense: "dotShape", "dotSize", "dotSpacing", "clarity",
 *   "hands", "markers", "text", "cards"
 * @param defaultOptions halftone options applied when the user switches to this face
 */
data class FaceInfo(
    val id: String,
    val label: String,
    /** "analog" or "digital". */
    val kind: String,
    val variants: List<VariantInfo>,
    val capabilities: Set<String>,
    val defaultOptions: FaceOptions = FaceOptions(),
) {
    val defaultVariant: String get() = variants.first().id
}

object FaceRegistry {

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
            capabilities = setOf("dotShape", "dotSize", "dotSpacing", "clarity"),
            defaultOptions = FaceOptions(dotSpacing = 0.034f, clarity = 0.5f),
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
            capabilities = setOf("text", "cards"),
        ),
        FaceInfo(
            id = "dot-matrix",
            label = "Dot matrix",
            kind = "digital",
            variants = listOf(
                VariantInfo("round", "Round"),
                VariantInfo("square", "Square"),
            ),
            capabilities = setOf("dotSize", "clarity"),
            defaultOptions = FaceOptions(dotSize = 1f, clarity = 0.4f),
        ),
        FaceInfo(
            id = "ring",
            label = "Rings",
            kind = "digital",
            variants = listOf(
                VariantInfo("arcs", "Two rings"),
                VariantInfo("single", "One ring"),
            ),
            capabilities = setOf("text"),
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
