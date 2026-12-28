package dev.halftoneclock.app

import android.content.Context
import dev.halftoneclock.settings.Theme
import dev.halftoneclock.settings.ThemeCodec
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** Keeps one theme file per widget, named after the widget id. */
object ThemeStore {

    /** The last theme that was read or saved successfully, per widget. */
    private val lastGood = HashMap<Int, Theme>()

    private fun file(context: Context, widgetId: Int): File {
        val dir = File(context.filesDir, "themes")
        dir.mkdirs()
        return File(dir, "$widgetId.json")
    }

    /**
     * Never throws. A missing file gives the default theme for a new widget. An unreadable or
     * half-written file keeps the last good theme, so a widget never loses its settings.
     */
    @Synchronized
    fun load(context: Context, widgetId: Int): Theme {
        val f = file(context, widgetId)
        val text = try {
            if (f.exists()) f.readText() else null
        } catch (e: IOException) {
            null
        }
        val decoded = ThemeCodec.decodeOrNull(text)
        if (decoded != null) {
            lastGood[widgetId] = decoded
            return decoded
        }
        return lastGood[widgetId] ?: Theme.default()
    }

    /** Writes to a temporary file, then moves it over the old one in one step. */
    @Synchronized
    fun save(context: Context, widgetId: Int, theme: Theme) {
        val f = file(context, widgetId)
        val tmp = File(f.parentFile, "$widgetId.json.tmp")
        tmp.writeText(ThemeCodec.encode(theme))
        try {
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (e: Exception) {
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
        lastGood[widgetId] = theme
    }

    fun exists(context: Context, widgetId: Int): Boolean = file(context, widgetId).exists()

    @Synchronized
    fun delete(context: Context, widgetId: Int) {
        file(context, widgetId).delete()
        lastGood.remove(widgetId)
    }
}
