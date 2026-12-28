package dev.halftoneclock.settings

import kotlinx.serialization.json.Json

/**
 * Reads and writes theme files.
 *
 * Reading never throws: unknown fields are ignored, out-of-range values are clamped,
 * and a broken or empty file falls back to the default theme.
 */
object ThemeCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val tapActions = setOf("open-settings", "none")
    private val faceSwitchModes = setOf("ask", "keep", "discard")
    private val pixelShiftModes = setOf("off", "subtle", "normal")
    private val faceIdPattern = Regex("^[a-z0-9-]{1,24}$")
    private val dotShapes = setOf("circle", "square", "diamond", "ring")
    private val handStyles = setOf("rounded", "tapered", "needle", "bar")
    private val markerStyles = setOf("dots", "bars", "numerals", "none")
    private val timeFormats = setOf("system", "12h", "24h")
    private val resolutions = setOf("auto", "classic", "low", "medium", "high", "ultra")
    private val bgDotModes = setOf("all", "fade", "text", "off")
    private val patterns = setOf("halftone", "sunflower", "grid", "hex")
    private val fadeStyles = setOf("edge", "direction", "spot")
    private val fontIdPattern = Regex("^[a-z0-9-]{1,40}$")
    private val elementTypes = setOf("weekday", "date", "week", "dayOfYear", "ampm", "battery", "zone", "alarm", "text")
    private val slots = setOf("above", "below", "left", "right")
    private val ampmPositions = setOf("top-left", "top-right", "bottom-left", "bottom-right", "beside")
    private val ringLines = setOf("none", "weekday", "date", "ampm")
    private val colonModes = setOf("auto", "always", "never")

    /** Positions from older versions ("top", "middle", "bottom") map to the nearest new one. */
    private fun ampmPosition(old: String): String = when {
        old in ampmPositions -> old
        old == "bottom" -> "bottom-right"
        old == "middle" -> "beside"
        else -> "top-right"
    }
    private val zoneIdPattern = Regex("^[A-Za-z0-9_+\\-]{1,30}(/[A-Za-z0-9_+\\-]{1,30}){0,2}$")
    const val MAX_ELEMENTS = 8
    const val MAX_REMEMBERED_FACES = 12

    fun encode(theme: Theme): String = json.encodeToString(Theme.serializer(), theme)

    fun decode(text: String?): Theme = decodeOrNull(text) ?: Theme.default()

    /** Like [decode], but returns null for blank or broken input so callers can keep a last good copy. */
    fun decodeOrNull(text: String?): Theme? {
        if (text.isNullOrBlank()) return null
        return try {
            sanitize(migrate(json.decodeFromString(Theme.serializer(), text)))
        } catch (e: Exception) {
            null
        }
    }

    /** Upgrades old files. Version 1 is the first format, so there is nothing to convert yet. */
    internal fun migrate(theme: Theme): Theme =
        if (theme.version < 1) theme.copy(version = 1) else theme

    internal fun sanitize(theme: Theme): Theme = theme.copy(
        container = theme.container?.let { sanitizeContainer(it) },
        clock = sanitizeClock(theme.clock),
        elements = theme.elements.filter { it.type != "ampm" }.take(MAX_ELEMENTS).map { sanitizeElement(it) },
        faces = theme.faces.entries
            .filter { faceIdPattern.matches(it.key) }
            .take(MAX_REMEMBERED_FACES)
            .associate { it.key to sanitizeClock(it.value) },
        behavior = theme.behavior.copy(
            faceSwitch = if (theme.behavior.faceSwitch in faceSwitchModes) theme.behavior.faceSwitch else "ask",
            pixelShift = if (theme.behavior.pixelShift in pixelShiftModes) theme.behavior.pixelShift else "off",
            tapAction = if (theme.behavior.tapAction in tapActions) theme.behavior.tapAction else "open-settings",
            seconds = theme.behavior.seconds.copy(
                intervalSeconds = theme.behavior.seconds.intervalSeconds.coerceIn(1, 60),
            ),
        ),
    )

    private fun sanitizeContainer(c: Container): Container = c.copy(
        shape = c.shape.copy(radius = clamp(c.shape.radius, 0f, 0.5f)),
        padding = clamp(c.padding, 0f, 0.2f),
        fill = c.fill.copy(
            color = clampColor(c.fill.color),
            colors = c.fill.colors.take(8).map { clampColor(it) },
        ),
        outline = c.outline?.let { o ->
            o.copy(width = clamp(o.width, 0f, 0.05f), color = clampColor(o.color))
        },
        opacity = clamp(c.opacity, 0f, 1f),
    )

    private fun sanitizeClock(c: Clock): Clock = c.copy(
        dotColor = clampColor(c.dotColor),
        markerColor = clampColor(c.markerColor),
        accent = clampColor(c.accent),
        textColor = clampColor(c.textColor),
        cardColor = clampColor(c.cardColor),
        markerStyle = if (c.markerStyle in markerStyles) c.markerStyle else "dots",
        font = if (fontIdPattern.matches(c.font)) c.font else "default",
        timeFormat = if (c.timeFormat in timeFormats) c.timeFormat else "system",
        options = c.options.copy(
            dotShape = if (c.options.dotShape in dotShapes) c.options.dotShape else "circle",
            resolution = if (c.options.resolution in resolutions) c.options.resolution else "auto",
            ringWidth = clamp(c.options.ringWidth, 0.02f, 0.12f),
            dotSize = clamp(c.options.dotSize, 0.3f, 2.5f),
            // The lower bound keeps the dot count, and so the drawing cost, bounded.
            dotSpacing = clamp(c.options.dotSpacing, 0.03f, 0.12f),
            clarity = clamp(c.options.clarity, 0f, 1f),
            cornerRounding = clamp(c.options.cornerRounding, 0f, 1f),
            shadow = clamp(c.options.shadow, 0f, 1f),
            bgDots = if (c.options.bgDots in bgDotModes) c.options.bgDots else "all",
            pattern = if (c.options.pattern in patterns) c.options.pattern else "halftone",
            edgeDetail = c.options.edgeDetail.coerceIn(0, 2),
            fadeOut = clamp(c.options.fadeOut, 0f, 1f),
            fadeStyle = if (c.options.fadeStyle in fadeStyles) c.options.fadeStyle else "edge",
            fadeAngle = clamp(c.options.fadeAngle, 0f, 360f),
            segThickness = clamp(c.options.segThickness, 0.08f, 0.3f),
            segSlant = clamp(c.options.segSlant, 0f, 0.4f),
            ghost = clamp(c.options.ghost, 0f, 1f),
            minuteScale = clamp(c.options.minuteScale, 0.5f, 1.5f),
            gradient = clamp(c.options.gradient, 0f, 1f),
            colonMode = if (c.options.colonMode in colonModes) c.options.colonMode else "auto",
            markerOffset = clamp(c.options.markerOffset, -0.15f, 0.05f),
            rowGap = clamp(c.options.rowGap, 0.02f, 0.16f),
        ),
        lineAbove = if (c.lineAbove in ringLines) c.lineAbove else "weekday",
        lineBelow = if (c.lineBelow in ringLines) c.lineBelow else "date",
        minuteColor = c.minuteColor?.let { clampColor(it) },
        dialFill = c.dialFill?.let { clampColor(it) },
        ampm = c.ampm.copy(
            position = ampmPosition(c.ampm.position),
            font = if (c.ampm.font == "default" || fontIdPattern.matches(c.ampm.font)) c.ampm.font else "default",
            size = clamp(c.ampm.size, 0.03f, 0.2f),
            color = c.ampm.color?.let { clampColor(it) },
        ),
        hands = c.hands.copy(
            hour = sanitizeHand(c.hands.hour),
            minute = sanitizeHand(c.hands.minute),
            halo = clampColor(c.hands.halo),
            style = if (c.hands.style in handStyles) c.hands.style else "rounded",
        ),
    )

    private fun sanitizeElement(e: Element): Element = e.copy(
        type = if (e.type in elementTypes) e.type else "date",
        slot = if (e.slot in slots) e.slot else "below",
        order = e.order.coerceIn(-100, 100),
        font = if (e.font == "default" || fontIdPattern.matches(e.font)) e.font else "default",
        size = clamp(e.size, 0.03f, 0.2f),
        color = e.color?.let { clampColor(it) },
        format = e.format.take(20),
        text = if (e.type == "zone") (if (zoneIdPattern.matches(e.text)) e.text else "UTC") else e.text.take(40),
        label = e.label.take(12),
    )

    private fun sanitizeHand(h: Hand): Hand = h.copy(
        length = clamp(h.length, 0.05f, 0.48f),
        width = clamp(h.width, 0.005f, 0.08f),
        color = clampColor(h.color),
    )

    private fun clampColor(c: ColorSpec): ColorSpec = c.copy(alpha = clamp(c.alpha, 0f, 1f))

    private fun clamp(value: Float, lo: Float, hi: Float): Float =
        if (value.isNaN()) lo else value.coerceIn(lo, hi)
}
