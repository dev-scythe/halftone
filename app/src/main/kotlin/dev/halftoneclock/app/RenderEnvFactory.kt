package dev.halftoneclock.app

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.text.format.DateFormat
import dev.halftoneclock.renderer.ClockTime
import dev.halftoneclock.renderer.RenderEnv

/** Collects what the renderer needs to know about the phone right now. */
object RenderEnvFactory {

    /** True when the system wallpaper is mostly light. Any failure counts as dark. */
    fun detectLightWallpaper(context: Context): Boolean {
        return try {
            val colors = WallpaperManager.getInstance(context)
                .getWallpaperColors(WallpaperManager.FLAG_SYSTEM) ?: return false
            Color.luminance(colors.primaryColor.toArgb()) > 0.5f
        } catch (e: Exception) {
            false
        }
    }

    fun create(context: Context, lightWallpaper: Boolean): RenderEnv {
        var ink: Int? = null
        var accent: Int? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                ink = context.getColor(
                    if (lightWallpaper) android.R.color.system_neutral1_900 else android.R.color.system_neutral1_50,
                )
                accent = context.getColor(
                    if (lightWallpaper) android.R.color.system_accent1_600 else android.R.color.system_accent1_200,
                )
            } catch (e: Exception) {
                ink = null
                accent = null
            }
        }
        return RenderEnv(
            time = ClockTime.now(),
            is24Hour = DateFormat.is24HourFormat(context),
            lightWallpaper = lightWallpaper,
            systemInk = ink,
            systemAccent = accent,
        )
    }

    /** The environment for the real widget on the home screen. */
    fun forWidget(context: Context): RenderEnv = create(context, detectLightWallpaper(context))
}
