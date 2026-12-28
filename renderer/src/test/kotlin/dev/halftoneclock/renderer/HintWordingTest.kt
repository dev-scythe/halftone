package dev.halftoneclock.renderer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HintWordingTest {

    @Test
    fun percentIsRoundedToFive() {
        assertEquals(25, HintWording.roundedPercent(0.24f))
        assertEquals(25, HintWording.roundedPercent(0.26f))
        assertEquals(40, HintWording.roundedPercent(0.41f))
        assertEquals(5, HintWording.roundedPercent(0.01f))
    }

    @Test
    fun namesAreJoinedInPlainWords() {
        assertEquals("date", HintWording.joinNames(listOf("Date")))
        assertEquals("date and battery", HintWording.joinNames(listOf("Date", "Battery")))
        assertEquals("date, battery and custom text", HintWording.joinNames(listOf("Date", "Battery", "Custom text", "Date")))
        assertEquals("elements", HintWording.joinNames(emptyList()))
    }

    @Test
    fun shrinkSentenceStatesTheRealNumber() {
        val text = HintWording.shrink(0.25f, listOf("Date", "Battery"))
        assertTrue("25%" in text)
        assertTrue("date and battery" in text)
    }

    @Test
    fun costliestNamesTheElementAndNeverBlames() {
        assertNull(HintWording.costliest(null, false))
        val side = HintWording.costliest("Battery", true)!!
        assertTrue(side.startsWith("Battery uses the most room."))
        assertTrue("above or below" in side)
        val row = HintWording.costliest("Date", false)!!
        assertTrue("wider" !in row)
        for (text in listOf(side, row, HintWording.CALM)) {
            assertTrue("you " !in text.lowercase() || "your" in text.lowercase())
        }
    }
}
