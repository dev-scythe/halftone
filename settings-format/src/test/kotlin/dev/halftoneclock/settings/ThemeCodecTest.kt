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
}
