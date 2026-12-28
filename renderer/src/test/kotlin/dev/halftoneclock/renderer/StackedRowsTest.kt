package dev.halftoneclock.renderer

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class StackedRowsTest {

    @Test
    fun visibleGapIsTheRequestedShareForAnyDigitHeight() {
        for (inkHeight in listOf(10f, 25f, 40f)) {
            val plan = StackedRows.plan(rows = 100f, gap = 0.06f, inkHeight = inkHeight)
            assertEquals(6f, plan.visibleGap, 0.001f)
        }
    }

    @Test
    fun rowsAreSymmetricAroundTheMiddle() {
        val plan = StackedRows.plan(100f, 0.1f, 30f)
        assertEquals(50f, (plan.topCenter + plan.bottomCenter) / 2f, 0.001f)
    }

    @Test
    fun tallDigitsNeverTouch() {
        // A condensed font fills the whole row box, which is the case that used to collide.
        val gap = 0.02f
        val rowBox = 100f * StackedRows.rowShare(gap)
        val plan = StackedRows.plan(100f, gap, rowBox)
        assertTrue(plan.visibleGap > 1.5f)
    }

    @Test
    fun rowShareLeavesRoomForBothRowsAndTheGap() {
        for (gap in listOf(0.02f, 0.06f, 0.16f)) {
            assertTrue(2f * StackedRows.rowShare(gap) + gap <= 0.88f + 0.0001f)
        }
    }
}
