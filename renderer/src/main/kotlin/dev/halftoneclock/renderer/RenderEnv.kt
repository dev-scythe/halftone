package dev.halftoneclock.renderer

/**
 * Everything about the moment and the phone that a drawing depends on, besides the theme.
 *
 * @param lightWallpaper true when the wallpaper behind the widget is light
 * @param systemInk Material You ink color (ARGB) for the current wallpaper, null before Android 12
 * @param systemAccent Material You accent color (ARGB), null before Android 12
 */
data class RenderEnv(
    val time: ClockTime = ClockTime.now(),
    val is24Hour: Boolean = false,
    val lightWallpaper: Boolean = false,
    val systemInk: Int? = null,
    val systemAccent: Int? = null,
)
