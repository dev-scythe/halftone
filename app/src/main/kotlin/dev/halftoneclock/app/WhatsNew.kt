package dev.halftoneclock.app

import android.content.Context

/**
 * The plain-language list of what changed in each release, newest first, and the release the person
 * has already read about. Only the foundation is here: nothing shows this list yet. A later "What's new"
 * sheet only needs [unseen] and [markSeen].
 *
 * Add an entry with every update (see DEVELOPERS.md).
 */
object WhatsNew {
    class Entry(val release: String, val changes: List<String>)

    val entries: List<Entry> = listOf(
        Entry(
            "4.2.8",
            listOf(
                "The Style tab is regrouped: every color now sits in the card of the part it colors (markers, hands, dots, rings, segments, dial). Colors only holds the ready-made schemes.",
                "Marker distance moved into the Hour markers card.",
                "Digit spacing is measured per font, so airy fonts are no longer spread wider and tight fonts still keep a gap.",
                "Quiet notes show only on the tab they are about. Warnings show everywhere.",
                "A small AM / PM now says so, instead of a note about elements.",
                "The preview keeps its middle for the clock: hint count top left, menu and size button on the right.",
                "The end of a ring no longer shows a brighter circle.",
                "The 7-segment AM / PM uses the same pointed segments as the digits, with visible gaps.",
            ),
        ),
        Entry(
            "4.2.7",
            listOf(
                "The preview no longer changes size while you scroll. A button on its corner switches between a large and a small preview, and your choice is kept.",
                "Widget size and Wallpaper moved into a menu on the preview corner, which gives the settings more room.",
                "My Looks, Save as look and Reset face scroll with the Faces list.",
                "Hint details have a fixed-size text area and Previous / Next stay in the same place. Turn off this note moved into the text.",
                "The 7-segment M is built from segments, and AM / PM has no faint unlit segments.",
                "Dot AM / PM stays in the corner you chose. The flip card AM / PM no longer touches a digit.",
                "The colon on the dotted clock is two round dots, and big dotted digits keep two empty cells between them.",
            ),
        ),
        Entry(
            "4.2.6",
            listOf(
                "The preview shrinks to a small live strip while you scroll the settings, and grows back at the top.",
                "My Looks is a dropdown, and Save as look and Reset face slide away while you scroll down.",
                "A new hint floats over the list for a few seconds, and a badge on the small preview keeps it one tap away.",
                "Jump to chips and folding cards in the Style tab.",
                "Hint sheet buttons look like buttons.",
                "The 7-segment AM / PM has a proper M, and coarse dot grids keep a gap between digits.",
                "Halftone analog starts as Sunflower with a soft fade, and its thumbnails match.",
                "Elements no longer list what the Rings face already shows.",
            ),
        ),
    )

    private const val PREFS = "whats_new"
    private const val KEY = "last_seen"

    /** The newest release in [entries]. */
    val current: String get() = entries.first().release

    /** Remembers the current release on a first start, so a fresh install has nothing to catch up on. */
    fun ensureInitialised(context: Context) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString(KEY, null) == null) prefs.edit().putString(KEY, current).apply()
    }

    fun lastSeen(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)

    fun markSeen(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, current).apply()
    }

    /** The entries newer than the last release the person has read about, newest first. */
    fun unseen(context: Context): List<Entry> {
        val seen = lastSeen(context) ?: return emptyList()
        val index = entries.indexOfFirst { it.release == seen }
        return if (index < 0) entries else entries.subList(0, index)
    }
}
