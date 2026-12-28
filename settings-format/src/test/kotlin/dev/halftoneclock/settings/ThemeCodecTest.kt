package dev.halftoneclock.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ThemeCodecTest {

    @Test
    fun defaultThemeSurvivesARoundTrip() {
        val theme = Theme.default()
        assertEquals(theme, ThemeCodec.decode(ThemeCodec.encode(theme)))
    }

    @Test
    fun emptyObjectGivesDefaultsAndNoContainer() {
        val theme = ThemeCodec.decode("{}")
        assertEquals(Theme.CURRENT_VERSION, theme.version)
        assertNull(theme.container)
        assertEquals("halftone-analog", theme.clock.face)
        assertEquals("radial", theme.clock.variant)
        assertEquals(false, theme.behavior.seconds.enabled)
    }

    @Test
    fun unknownFieldsAreIgnored() {
        val theme = ThemeCodec.decode(
            """{"futureThing":{"x":1},"clock":{"variant":"corner","newOption":true}}""",
        )
        assertEquals("corner", theme.clock.variant)
    }

    @Test
    fun brokenOrBlankInputFallsBackToTheDefaultTheme() {
        assertEquals(Theme.default(), ThemeCodec.decode("{ not json"))
        assertEquals(Theme.default(), ThemeCodec.decode(""))
        assertEquals(Theme.default(), ThemeCodec.decode(null))
    }

    @Test
    fun outOfRangeValuesAreClamped() {
        val theme = ThemeCodec.decode(
            """{"clock":{"options":{"dotSpacing":0.0001,"dotSize":99,"clarity":-4},
                "dotColor":{"hex":"#FFFFFF","alpha":7}},
               "behavior":{"tapAction":"launch-missiles"}}""",
        )
        assertTrue(theme.clock.options.dotSpacing >= 0.03f)
        assertEquals(2.5f, theme.clock.options.dotSize)
        assertEquals(0f, theme.clock.options.clarity)
        assertEquals(1f, theme.clock.dotColor.alpha)
        assertEquals("open-settings", theme.behavior.tapAction)
    }

    @Test
    fun containerRoundTripsWhenPresent() {
        val theme = Theme.default().copy(container = Container(outline = Outline()))
        val back = ThemeCodec.decode(ThemeCodec.encode(theme))
        assertEquals(theme.container, back.container)
    }

    @Test
    fun invalidNullForANonNullFieldFallsBackToItsDefault() {
        val theme = ThemeCodec.decode("""{"clock":{"variant":null}}""")
        assertEquals("radial", theme.clock.variant)
    }

    @Test
    fun aMilestone0FileStillLoadsAndGetsDefaultsForNewFields() {
        val old = """{"version":1,"clock":{"face":"halftone-analog","variant":"corner",
            "dotColor":{"hex":"#FFFFFF","alpha":0.8}}}"""
        val theme = ThemeCodec.decode(old)
        assertEquals("corner", theme.clock.variant)
        assertEquals("circle", theme.clock.options.dotShape)
        assertEquals("rounded", theme.clock.hands.style)
        assertEquals("dots", theme.clock.markerStyle)
        assertEquals("system", theme.clock.timeFormat)
        assertTrue(theme.clock.autoContrast)
        assertEquals(false, theme.clock.useSystemColors)
    }

    @Test
    fun unknownStyleNamesFallBackToTheirDefaults() {
        val theme = ThemeCodec.decode(
            """{"clock":{"markerStyle":"sparkles","timeFormat":"13h",
                "options":{"dotShape":"star"},"hands":{"style":"sword"}}}""",
        )
        assertEquals("dots", theme.clock.markerStyle)
        assertEquals("system", theme.clock.timeFormat)
        assertEquals("circle", theme.clock.options.dotShape)
        assertEquals("rounded", theme.clock.hands.style)
    }

    @Test
    fun newFieldsRoundTrip() {
        val base = Theme.default()
        val theme = base.copy(
            clock = base.clock.copy(
                face = "flip",
                variant = "vertical",
                markerStyle = "numerals",
                timeFormat = "24h",
                autoContrast = false,
                useSystemColors = true,
                cardColor = ColorSpec("#202020", 0.8f),
                options = base.clock.options.copy(dotShape = "diamond"),
                hands = base.clock.hands.copy(style = "tapered"),
            ),
        )
        assertEquals(theme, ThemeCodec.decode(ThemeCodec.encode(theme)))
    }

    @Test
    fun newColorAlphaIsClamped() {
        val theme = ThemeCodec.decode("""{"clock":{"cardColor":{"hex":"#000000","alpha":-2}}}""")
        assertEquals(0f, theme.clock.cardColor.alpha)
    }

    @Test
    fun decodeOrNullReturnsNullForBrokenOrBlankInput() {
        assertNull(ThemeCodec.decodeOrNull("{ nope"))
        assertNull(ThemeCodec.decodeOrNull(""))
        assertNull(ThemeCodec.decodeOrNull(null))
        assertEquals("corner", ThemeCodec.decodeOrNull("""{"clock":{"variant":"corner"}}""")?.clock?.variant)
    }

    @Test
    fun resolutionAndRingWidthAreSanitized() {
        val theme = ThemeCodec.decode(
            """{"clock":{"options":{"resolution":"megapixel","ringWidth":9}}}""",
        )
        assertEquals("auto", theme.clock.options.resolution)
        assertEquals(0.12f, theme.clock.options.ringWidth)
        val ok = ThemeCodec.decode("""{"clock":{"options":{"resolution":"ultra","ringWidth":0.03}}}""")
        assertEquals("ultra", ok.clock.options.resolution)
    }

    @Test
    fun milestone1FilesGetDefaultsForNewFields() {
        val theme = ThemeCodec.decode("""{"clock":{"face":"ring","variant":"arcs"}}""")
        assertEquals(false, theme.clock.leadingZero)
        assertEquals(false, theme.clock.showDate)
        assertEquals("auto", theme.clock.options.resolution)
    }

    @Test
    fun milestone2FieldsAreSanitized() {
        val theme = ThemeCodec.decode(
            """{"clock":{"font":"Not A Font!","options":{"cornerRounding":4,"shadow":-2,"bgDots":"sparkle"}}}""",
        )
        assertEquals("default", theme.clock.font)
        assertEquals(1f, theme.clock.options.cornerRounding)
        assertEquals(0f, theme.clock.options.shadow)
        assertEquals("all", theme.clock.options.bgDots)
        val ok = ThemeCodec.decode(
            """{"clock":{"font":"pacifico","options":{"cornerRounding":0.5,"shadow":0.4,"bgDots":"text","roundEdge":false}}}""",
        )
        assertEquals("pacifico", ok.clock.font)
        assertEquals(0.5f, ok.clock.options.cornerRounding)
        assertEquals("text", ok.clock.options.bgDots)
        assertEquals(false, ok.clock.options.roundEdge)
    }

    @Test
    fun milestone11FilesGetDefaultsForMilestone2Fields() {
        val theme = ThemeCodec.decode("""{"clock":{"face":"dot-matrix","options":{"resolution":"high"}}}""")
        assertEquals("default", theme.clock.font)
        assertEquals(0f, theme.clock.options.cornerRounding)
        assertEquals(0f, theme.clock.options.shadow)
        assertEquals(true, theme.clock.options.roundEdge)
        assertEquals("all", theme.clock.options.bgDots)
    }

    @Test
    fun milestone3FieldsAreSanitized() {
        val bad = ThemeCodec.decode(
            """{"clock":{"options":{"pattern":"spiral","edgeDetail":9,"fadeOut":3,"fadeStyle":"zigzag","fadeAngle":-40}}}""",
        )
        assertEquals("halftone", bad.clock.options.pattern)
        assertEquals(2, bad.clock.options.edgeDetail)
        assertEquals(1f, bad.clock.options.fadeOut)
        assertEquals("edge", bad.clock.options.fadeStyle)
        assertEquals(0f, bad.clock.options.fadeAngle)
        val ok = ThemeCodec.decode(
            """{"clock":{"options":{"pattern":"sunflower","edgeDetail":0,"fadeOut":0.5,"fadeStyle":"spot","fadeAngle":120}}}""",
        )
        assertEquals("sunflower", ok.clock.options.pattern)
        assertEquals(0, ok.clock.options.edgeDetail)
        assertEquals("spot", ok.clock.options.fadeStyle)
        assertEquals(120f, ok.clock.options.fadeAngle)
    }

    @Test
    fun olderFilesGetDefaultsForMilestone3Fields() {
        val theme = ThemeCodec.decode("""{"clock":{"face":"halftone-analog"}}""")
        assertEquals("halftone", theme.clock.options.pattern)
        assertEquals(1, theme.clock.options.edgeDetail)
        assertEquals(0f, theme.clock.options.fadeOut)
    }

    @Test
    fun elementsAndAmPmAreSanitized() {
        val theme = ThemeCodec.decode(
            """{"elements":[
                {"type":"sparkle","slot":"diagonal","size":9,"font":"Bad Font!"},
                {"type":"zone","text":"../etc/passwd"},
                {"type":"zone","text":"Europe/London","label":"LONDON-LONGER-THAN-12"},
                {"type":"battery","slot":"left","flag":true}
            ],"clock":{"ampm":{"enabled":true,"position":"sideways","size":-1}}}""",
        )
        assertEquals("date", theme.elements[0].type)
        assertEquals("below", theme.elements[0].slot)
        assertEquals(0.2f, theme.elements[0].size)
        assertEquals("default", theme.elements[0].font)
        assertEquals("UTC", theme.elements[1].text)
        assertEquals("Europe/London", theme.elements[2].text)
        assertEquals(12, theme.elements[2].label.length)
        assertEquals("left", theme.elements[3].slot)
        assertEquals(true, theme.clock.ampm.enabled)
        assertEquals("top-right", theme.clock.ampm.position)
        assertEquals(0.03f, theme.clock.ampm.size)
    }

    @Test
    fun elementCountIsLimited() {
        val many = (1..20).joinToString(",") { """{"type":"date"}""" }
        assertEquals(ThemeCodec.MAX_ELEMENTS, ThemeCodec.decode("""{"elements":[$many]}""").elements.size)
    }

    @Test
    fun segmentOptionsAreClamped() {
        val o = ThemeCodec.decode("""{"clock":{"options":{"segThickness":5,"segSlant":-1,"ghost":2,"minuteScale":0}}}""").clock.options
        assertEquals(0.3f, o.segThickness)
        assertEquals(0f, o.segSlant)
        assertEquals(1f, o.ghost)
        assertEquals(0.5f, o.minuteScale)
    }

    @Test
    fun elementsRoundTrip() {
        val theme = Theme(elements = listOf(Element(type = "weekday", slot = "above", caps = true, format = "long")))
        val back = ThemeCodec.decode(ThemeCodec.encode(theme))
        assertEquals(theme.elements, back.elements)
    }

    @Test
    fun oldAmPmPositionsMapToCorners() {
        fun pos(old: String) = ThemeCodec.decode("""{"clock":{"ampm":{"position":"$old"}}}""").clock.ampm.position
        assertEquals("top-right", pos("top"))
        assertEquals("bottom-right", pos("bottom"))
        assertEquals("beside", pos("middle"))
        assertEquals("bottom-left", pos("bottom-left"))
        assertEquals("top-right", pos("nonsense"))
    }

    @Test
    fun ampmElementsAreDropped() {
        val theme = ThemeCodec.decode("""{"elements":[{"type":"ampm"},{"type":"date"}]}""")
        assertEquals(1, theme.elements.size)
        assertEquals("date", theme.elements[0].type)
    }

    @Test
    fun newFourPointTwoOptionsAreSanitized() {
        val c = ThemeCodec.decode(
            """{"clock":{"lineAbove":"zzz","lineBelow":"ampm","minuteColor":{"hex":"#FF0000"},
                "options":{"gradient":9,"colonMode":"sometimes"}}}""",
        ).clock
        assertEquals(1f, c.options.gradient)
        assertEquals("auto", c.options.colonMode)
        assertEquals("weekday", c.lineAbove)
        assertEquals("ampm", c.lineBelow)
        assertTrue(c.minuteColor != null)
        assertNull(ThemeCodec.decode("{}").clock.minuteColor)
    }

    @Test
    fun rememberedFacesAndFaceSwitchAreSanitized() {
        val theme = Theme(
            faces = mapOf("flip" to Clock(face = "flip"), "BAD ID!" to Clock()),
            behavior = Behavior(faceSwitch = "nonsense"),
        )
        val back = ThemeCodec.decode(ThemeCodec.encode(theme))
        assertEquals(setOf("flip"), back.faces.keys)
        assertEquals("ask", back.behavior.faceSwitch)
    }

    @Test
    fun minimalFaceOptionsAndKeepCenteredAreSanitized() {
        val theme = Theme(
            clock = Clock(
                dialFill = ColorSpec("#102030", 0.5f),
                options = FaceOptions(markerOffset = 9f, outline = false),
            ),
        )
        val back = ThemeCodec.decode(ThemeCodec.encode(theme))
        assertEquals(0.05f, back.clock.options.markerOffset)
        assertEquals(false, back.clock.options.outline)
        assertEquals("#102030", back.clock.dialFill?.hex)
        assertEquals(true, back.behavior.keepCentered)
        assertNull(ThemeCodec.decode("{}").clock.dialFill)
    }

    @Test
    fun rowGapAndPixelShiftAreSanitized() {
        val theme = Theme(
            clock = Clock(options = FaceOptions(rowGap = 5f)),
            behavior = Behavior(pixelShift = "wild"),
        )
        val back = ThemeCodec.decode(ThemeCodec.encode(theme))
        assertEquals(0.16f, back.clock.options.rowGap)
        assertEquals("off", back.behavior.pixelShift)
        val ok = ThemeCodec.decode(ThemeCodec.encode(Theme(behavior = Behavior(pixelShift = "subtle"))))
        assertEquals("subtle", ok.behavior.pixelShift)
        assertEquals(0.06f, Theme.default().clock.options.rowGap)
    }
}
