package dev.halftoneclock.app

import android.content.Context
import dev.halftoneclock.settings.Theme
import dev.halftoneclock.settings.ThemeCodec
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** One saved look: a name and a complete theme. */
class Look(val id: String, val name: String, val theme: Theme)

/**
 * My Looks: themes the user saved to use again, kept in one file for the whole app.
 * Never throws; an unreadable file simply gives an empty list.
 */
object LookStore {

    const val MAX_LOOKS = 40
    private const val MAX_NAME = 32

    private fun file(context: Context) = File(context.filesDir, "looks.json")

    @Synchronized
    fun all(context: Context): List<Look> {
        val text = try {
            file(context).takeIf { it.exists() }?.readText()
        } catch (e: Exception) {
            null
        } ?: return emptyList()
        return try {
            val array = JSONArray(text)
            val out = ArrayList<Look>()
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                val theme = ThemeCodec.decodeOrNull(o.getString("theme")) ?: continue
                out += Look(o.getString("id"), cleanName(o.optString("name")), theme)
            }
            out
        } catch (e: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun add(context: Context, name: String, theme: Theme): Look? {
        val list = all(context)
        if (list.size >= MAX_LOOKS) return null
        val look = Look(UUID.randomUUID().toString(), cleanName(name), theme)
        write(context, list + look)
        return look
    }

    @Synchronized
    fun rename(context: Context, id: String, name: String) {
        write(context, all(context).map { if (it.id == id) Look(it.id, cleanName(name), it.theme) else it })
    }

    @Synchronized
    fun delete(context: Context, id: String) {
        write(context, all(context).filter { it.id != id })
    }

    /** A saved look with exactly these settings, if there is one. Remembered faces are not compared. */
    fun findIdentical(context: Context, theme: Theme): Look? {
        val key = ThemeCodec.encode(theme.copy(faces = emptyMap()))
        return all(context).firstOrNull { ThemeCodec.encode(it.theme.copy(faces = emptyMap())) == key }
    }

    /** [name] if it is free, otherwise "name 2", "name 3" and so on. */
    fun uniqueName(context: Context, name: String, exceptId: String? = null): String {
        val base = cleanName(name)
        val taken = all(context).filter { it.id != exceptId }.map { it.name.lowercase() }.toSet()
        if (base.lowercase() !in taken) return base
        var n = 2
        while (true) {
            val candidate = "${base.take(MAX_NAME - 3)} $n"
            if (candidate.lowercase() !in taken) return candidate
            n++
        }
    }

    @Synchronized
    fun update(context: Context, id: String, theme: Theme) {
        write(context, all(context).map { if (it.id == id) Look(it.id, it.name, theme) else it })
    }

    private fun cleanName(name: String): String = name.trim().take(MAX_NAME).ifEmpty { "My look" }

    private fun write(context: Context, looks: List<Look>) {
        val array = JSONArray()
        for (look in looks) {
            array.put(
                JSONObject()
                    .put("id", look.id)
                    .put("name", look.name)
                    .put("theme", ThemeCodec.encode(look.theme)),
            )
        }
        val f = file(context)
        val tmp = File(f.parentFile, "looks.json.tmp")
        tmp.writeText(array.toString())
        if (!tmp.renameTo(f)) {
            f.delete()
            tmp.renameTo(f)
        }
    }
}

/** Names the user gave to widgets, kept per widget id. */
object WidgetNames {
    private const val PREFS = "widget_names"

    fun get(context: Context, widgetId: Int): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(widgetId.toString(), null)

    fun set(context: Context, widgetId: Int, name: String) {
        val clean = name.trim().take(32)
        val edit = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        if (clean.isEmpty()) edit.remove(widgetId.toString()) else edit.putString(widgetId.toString(), clean)
        edit.apply()
    }

    fun clear(context: Context, widgetId: Int) = set(context, widgetId, "")
}

/** The quiet notes a person turned off for one widget. Warnings can never be turned off. */
object HintPrefs {
    private const val PREFS = "hint_prefs"

    fun dismissed(context: Context, widgetId: Int): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(widgetId.toString(), null)?.toSet() ?: emptySet()

    fun dismiss(context: Context, widgetId: Int, hintId: String) {
        val all = dismissed(context, widgetId) + hintId
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(widgetId.toString(), all).apply()
    }

    fun restoreAll(context: Context, widgetId: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(widgetId.toString()).apply()
    }
}

/** A theme waiting for the next widget the user adds, set by "Duplicate". */
object PendingCopy {
    private const val PREFS = "pending_copy"

    fun set(context: Context, theme: Theme) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("theme", ThemeCodec.encode(theme))
            .putLong("time", System.currentTimeMillis())
            .apply()
    }

    /** Returns the waiting theme once and forgets it. */
    fun take(context: Context): Theme? {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        // A copy that nobody used within two minutes is forgotten, so it cannot attach to a later widget.
        val fresh = System.currentTimeMillis() - prefs.getLong("time", 0L) < 120_000L
        val theme = if (fresh) ThemeCodec.decodeOrNull(prefs.getString("theme", null)) else null
        prefs.edit().remove("theme").remove("time").apply()
        return theme
    }
}
