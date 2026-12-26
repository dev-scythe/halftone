package dev.halftoneclock.renderer

/**
 * Everything about the moment and the phone that a drawing depends on, besides the theme.
 *
 * @param lightWallpaper true when the wallpaper behind the widget is light
 * @param systemInk Material You ink color (ARGB) for the current wallpaper, null before Android 12
 * @param systemAccent Material You accent color (ARGB), null before Android 12
 * @param density pixels per dp of the bitmap being drawn; faces with real-size dot grids use it
 * @param dateText short weekday and date such as "Wed 23 Dec", empty when not provided
 * @param weekdayText short weekday such as "Wed", empty when not provided
 * @param shortDateText day and month such as "23 Dec", empty when not provided
 * @param nowMillis the moment being drawn, for the date, week and time zone elements
 * @param batteryPercent 0..100, or -1 when unknown
 * @param charging true while the phone is charging
 * @param nextAlarmMillis when the next alarm rings, 0 when none is set
 */
data class RenderEnv(
    val time: ClockTime = ClockTime.now(),
    val is24Hour: Boolean = false,
    val lightWallpaper: Boolean = false,
    val systemInk: Int? = null,
    val systemAccent: Int? = null,
    val density: Float = 2.75f,
    val dateText: String = "",
    val weekdayText: String = "",
    val shortDateText: String = "",
    val nowMillis: Long = System.currentTimeMillis(),
    val batteryPercent: Int = -1,
    val charging: Boolean = false,
    val nextAlarmMillis: Long = 0L,
)
