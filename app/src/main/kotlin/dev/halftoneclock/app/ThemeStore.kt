package dev.halftoneclock.app

import android.content.Context
import dev.halftoneclock.settings.Theme
import dev.halftoneclock.settings.ThemeCodec
import java.io.File
import java.io.IOException

/** Keeps one theme file per widget, named after the widget id. */
object ThemeStore {

    private fun file(context: Context, widgetId: Int): File {
        val dir = File(context.filesDir, "themes")
        dir.mkdirs()
        return File(dir, "$widgetId.json")
    }

    /** Never throws: a missing or unreadable file gives the default theme. */
    fun load(context: Context, widgetId: Int): Theme {
        val f = file(context, widgetId)
        val text = try {
            if (f.exists()) f.readText() else null
        } catch (e: IOException) {
            null
        }
        return ThemeCodec.decode(text)
    }

    /** Writes to a temporary file first, so a crash never leaves a half-written theme. */
    fun save(context: Context, widgetId: Int, theme: Theme) {
        val f = file(context, widgetId)
        val tmp = File(f.parentFile, "$widgetId.json.tmp")
        tmp.writeText(ThemeCodec.encode(theme))
        if (!tmp.renameTo(f)) {
            f.delete()
            tmp.renameTo(f)
        }
    }

    fun delete(context: Context, widgetId: Int) {
        file(context, widgetId).delete()
    }
}
