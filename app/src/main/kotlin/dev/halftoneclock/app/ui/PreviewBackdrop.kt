package dev.halftoneclock.app.ui

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import java.io.File

/**
 * An optional picture (a screenshot of the home screen, or the wallpaper photo) shown behind the
 * preview in the settings screen. It is chosen with the system photo picker, so no storage
 * permission is needed. A small copy is kept in the app's private storage and used only for the preview.
 */
object PreviewBackdrop {

    private fun file(context: Context) = File(context.filesDir, "preview_backdrop.jpg")

    fun exists(context: Context): Boolean = file(context).exists()

    fun load(context: Context): Bitmap? = try {
        val f = file(context)
        if (f.exists()) BitmapFactory.decodeFile(f.path) else null
    } catch (e: Exception) {
        null
    }

    fun clear(context: Context) {
        file(context).delete()
    }

    /** Copies the picked picture, scaled down, into private storage. Returns false on any failure. */
    fun saveFrom(context: Context, uri: Uri): Boolean {
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 2400) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return false
            file(context).outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            return true
        } catch (e: Exception) {
            return false
        }
    }

    /** True when the picture is mostly light. Uses an 8 by 8 average. */
    fun isLight(bitmap: Bitmap): Boolean {
        val small = Bitmap.createScaledBitmap(bitmap, 8, 8, true)
        var sum = 0f
        for (y in 0 until 8) for (x in 0 until 8) sum += Color.luminance(small.getPixel(x, y))
        return sum / 64f > 0.5f
    }

    /** The wallpaper's main colors (no permission needed), for a gradient backdrop. Null when unavailable. */
    fun wallpaperColors(context: Context): Pair<Int, Int>? = try {
        val colors = WallpaperManager.getInstance(context).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        if (colors == null) {
            null
        } else {
            val primary = colors.primaryColor.toArgb()
            val secondary = colors.secondaryColor?.toArgb() ?: primary
            primary to secondary
        }
    } catch (e: Exception) {
        null
    }
}
