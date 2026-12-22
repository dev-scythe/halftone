package dev.halftoneclock.renderer

import java.util.Calendar

data class ClockTime(
    val hour: Int,
    val minute: Int,
    val second: Int = 0,
) {
    companion object {
        fun now(): ClockTime {
            val c = Calendar.getInstance()
            return ClockTime(c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), c.get(Calendar.SECOND))
        }
    }
}
