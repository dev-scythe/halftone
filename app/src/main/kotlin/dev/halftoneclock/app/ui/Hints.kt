package dev.halftoneclock.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.halftoneclock.renderer.ClockRenderer
import dev.halftoneclock.renderer.HintWording
import dev.halftoneclock.settings.Element
import dev.halftoneclock.settings.Theme

/** How serious a hint is: a quiet note, or a warning that something is missing or cut off. */
enum class HintLevel { Note, Warning }

/** Tabs of the editor that a hint can point at (they show a small dot while the hint is there). */
const val TAB_STYLE = 1
const val TAB_ELEMENTS = 2

/** A one-tap change that helps. [label] is on the button, [message] is shown afterwards with Undo. */
class HintFix(val label: String, val message: String, val change: (Theme) -> Theme)

/**
 * One thing the app tells the person. [text] is the short line on the card; the sheet that opens
 * on a tap shows [title], then what is happening, [why] and the [steps] that would help.
 * [tab] is the editor tab where it can be handled, if there is one.
 */
class Hint(
    val id: String,
    val level: HintLevel,
    val text: String,
    val why: String = "",
    val steps: List<String> = emptyList(),
    val title: String = "",
    val tab: Int? = null,
    val fix: HintFix? = null,
)

/** The names of element types, as people see them. */
internal fun elementName(type: String): String = when (type) {
    "weekday" -> "Weekday"
    "date" -> "Date"
    "week" -> "Week number"
    "dayOfYear" -> "Day of year"
    "battery" -> "Battery"
    "zone" -> "Second time zone"
    "alarm" -> "Next alarm"
    "text" -> "Custom text"
    else -> "Element"
}

private fun onSide(e: Element) = e.slot == "left" || e.slot == "right"

/** The hints about size that belong under the preview: hidden elements, AM / PM, tiny text and tall widgets. */
fun previewHints(report: ClockRenderer.Report, theme: Theme, widgetDp: Pair<Int, Int>): List<Hint> {
    val out = ArrayList<Hint>()
    if (report.hiddenElements.isNotEmpty()) {
        val names = HintWording.joinNames(report.hiddenElements.map { elementName(it.type) })
        val many = report.hiddenElements.size > 1
        out += Hint(
            "hidden", HintLevel.Warning,
            "The widget is too small to show the $names, so ${if (many) "they are" else "it is"} hidden. A bigger widget would show ${if (many) "them" else "it"}.",
            why = "Elements only appear when the clock still has enough room left.",
            steps = listOf("Make the widget bigger.", "Make the element smaller in the Elements tab.", "Remove an element you do not need."),
            title = "Elements are hidden", tab = TAB_ELEMENTS,
        )
    }
    if (report.ampmHidden) {
        out += Hint(
            "ampm", HintLevel.Warning,
            "AM / PM does not fit at this size. A bigger widget or a smaller clock would give it room.",
            why = "The AM / PM mark needs a free spot next to the digits.",
            steps = listOf("Make the widget bigger.", "Make the clock smaller in the Style tab.", "Choose another AM / PM position."),
            title = "AM / PM does not fit", tab = TAB_STYLE,
        )
    }
    val smallest = report.smallestTextDp
    if (smallest != null && smallest < 9f) {
        if (report.smallestIsAmPm) {
            out += Hint(
                "tinyAmpm", HintLevel.Note,
                "AM / PM is about ${smallest.toInt()} dp tall, which is hard to read. A bigger widget or a smaller clock would give it more room.",
                why = "AM / PM shrinks to fit the free space around the digits.",
                steps = listOf("Make the widget bigger.", "Make the clock smaller in the Style tab.", "Choose another AM / PM position in the Style tab."),
                title = "Small AM / PM", tab = TAB_STYLE,
            )
        } else {
            out += Hint(
                "tiny", HintLevel.Note,
                "The smallest text is about ${smallest.toInt()} dp tall, which is hard to read. A bigger widget would make it easier to read.",
                why = "Text gets smaller when the widget is small or when there are many elements.",
                steps = listOf("Make the widget bigger.", "Make the text larger in the Elements tab.", "Remove an element."),
                title = "Small text", tab = TAB_ELEMENTS,
            )
        }
    }
    if (isWideFace(theme) && widgetDp.second > widgetDp.first * 0.8f) {
        out += Hint(
            "tall", HintLevel.Note,
            "This clock is made for a wide, short widget, so the hours and minutes are stacked in a tall one.",
            why = "Wide faces show the time in one row when there is room, and stack it when the widget is tall.",
            steps = listOf("Press and hold the widget on your home screen.", "Drag its top or bottom edge to make it shorter."),
            title = "Tall widget",
        )
    }
    return out
}

/** The hint about the clock sharing the widget with its elements, or null when there are no elements. */
fun shrinkHint(report: ClockRenderer.Report, theme: Theme, measure: ((Theme) -> Float)? = null): Hint? {
    if (theme.elements.isEmpty()) return null
    if (report.shrink < HintWording.NOTICEABLE_SHRINK) {
        return Hint(
            "shrinkCalm", HintLevel.Note, HintWording.CALM,
            why = "Everything around the clock takes a little of the widget's space.",
            steps = listOf("Make the widget bigger for more room.", "Move elements above or below the clock."),
            title = "The clock shares its space", tab = TAB_ELEMENTS,
        )
    }
    val names = theme.elements.map { elementName(it.type) }
    val costly = report.costliest
    val extra = HintWording.costliest(costly?.let { elementName(it.type) }, costly != null && onSide(costly))
    val level = if (report.shrink >= HintWording.WARNING_SHRINK) HintLevel.Warning else HintLevel.Note
    return Hint(
        "shrink", level,
        HintWording.shrink(report.shrink, names) + if (extra != null) " $extra" else "",
        why = "The clock is drawn in the space left after your elements.",
        steps = listOf(
            "Make the widget bigger.",
            "Move elements from the sides to above or below the clock.",
            "Make an element smaller or remove it.",
        ),
        title = "The clock shares its space", tab = TAB_ELEMENTS,
        fix = fitBetterFix(theme, costly, measure),
    )
}


/**
 * The safest change that gives the clock more room: move a side element below the clock, or make the
 * element smaller. With [measure] (lower is better) only a change that really helps is offered.
 */
private fun fitBetterFix(theme: Theme, costly: Element?, measure: ((Theme) -> Float)?): HintFix? {
    if (costly == null) return null
    val index = theme.elements.indexOf(costly)
    if (index < 0) return null
    val name = elementName(costly.type).lowercase()
    fun edit(change: (Element) -> Element): (Theme) -> Theme = { t ->
        if (index < t.elements.size) {
            t.copy(elements = t.elements.mapIndexed { n, e -> if (n == index) change(e) else e })
        } else {
            t
        }
    }
    val candidates = ArrayList<HintFix>()
    if (onSide(costly)) {
        candidates += HintFix("Move the $name below the clock", "Moved the $name below the clock", edit { it.copy(slot = "below") })
    }
    if (costly.size > 0.04f) {
        candidates += HintFix("Make the $name smaller", "Made the $name smaller", edit { it.copy(size = (it.size * 0.8f).coerceAtLeast(0.03f)) })
    }
    if (measure == null) return candidates.firstOrNull()
    val base = measure(theme)
    return candidates.firstOrNull { measure(it.change(theme)) < base - 0.02f }
}

private const val MAX_FULL_CARDS = 2

/** A card with a short line and an icon at the top right; tapping it opens the details. */
@Composable
fun HintCard(hint: Hint, onFix: ((HintFix) -> Unit)?, onOpen: () -> Unit) {
    val warning = hint.level == HintLevel.Warning
    val ink = if (warning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (warning) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clickable(onClick = onOpen),
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 10.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(hint.text, style = MaterialTheme.typography.bodySmall, color = ink, modifier = Modifier.weight(1f))
                Icon(
                    if (warning) Icons.Filled.Warning else Icons.Filled.Info,
                    contentDescription = if (warning) "Warning, tap for details" else "Note, tap for details",
                    tint = ink,
                    modifier = Modifier.padding(start = 8.dp).size(20.dp),
                )
            }
            val fix = hint.fix
            if (fix != null && onFix != null) {
                OutlinedButton(
                    onClick = { onFix(fix) },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = ink),
                    border = BorderStroke(1.dp, ink.copy(alpha = 0.6f)),
                    modifier = Modifier.padding(top = 8.dp).heightIn(min = 48.dp),
                ) { Text(fix.label) }
            }
        }
    }
}

/** The details of one hint, with next and previous when there are several. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HintSheet(
    hints: List<Hint>,
    index: Int,
    onIndex: (Int) -> Unit,
    onFix: ((HintFix) -> Unit)?,
    onDismiss: ((Hint) -> Unit)?,
    onClose: () -> Unit,
) {
    val hint = hints[index]
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    // The text area has one fixed height, so the pager below it is in the same place on every note;
    // a longer note scrolls inside it.
    val textArea = (LocalConfiguration.current.screenHeightDp * 0.4f).dp
    val body = MaterialTheme.typography.bodyMedium
    val label = MaterialTheme.typography.titleSmall
    val accent = MaterialTheme.colorScheme.primary
    ModalBottomSheet(onDismissRequest = onClose, sheetState = state, scrimColor = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    hint.title.ifEmpty { "Note" },
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onClose, modifier = Modifier.heightIn(min = 48.dp)) { Text("Close") }
            }
            // A new note starts at the top of the text.
            key(index) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(if (hints.size > 1) Modifier.height(textArea) else Modifier.heightIn(max = textArea))
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("What is happening", style = label, color = accent)
                    Text(hint.text, style = body)
                    if (hint.why.isNotEmpty()) {
                        Text("Why", style = label, color = accent, modifier = Modifier.padding(top = 10.dp))
                        Text(hint.why, style = body)
                    }
                    if (hint.steps.isNotEmpty()) {
                        Text("What you can do", style = label, color = accent, modifier = Modifier.padding(top = 10.dp))
                        for (step in hint.steps) Text("\u2022  $step", style = body)
                    }
                    val fix = hint.fix
                    if (fix != null && onFix != null) {
                        Button(
                            onClick = { onFix(fix); onClose() },
                            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text(fix.label) }
                    }
                    // Far from the pager on purpose, so a quick double tap on Next can never reach it.
                    if (hint.level == HintLevel.Note && onDismiss != null) {
                        OutlinedButton(
                            onClick = { onDismiss(hint); onClose() },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
                            modifier = Modifier.padding(top = 12.dp).fillMaxWidth().heightIn(min = 48.dp),
                        ) { Text("Turn off this note for this widget") }
                    }
                }
            }
            if (hints.size > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = { onIndex(index - 1) },
                        enabled = index > 0,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Previous") }
                    Text(
                        "${index + 1} of ${hints.size}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    OutlinedButton(
                        onClick = { onIndex(index + 1) },
                        enabled = index < hints.size - 1,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) { Text("Next") }
                }
            }
        }
    }
}

/** A bordered row that opens or closes the folded notes. */
@Composable
private fun FoldRow(text: String, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(action, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
    }
}

/** The hints the person can still see: warnings first, then the quiet notes that are not turned off. */
fun activeHints(hints: List<Hint>, dismissed: Set<String>): List<Hint> =
    hints.sortedBy { if (it.level == HintLevel.Warning) 0 else 1 }
        .filter { it.level == HintLevel.Warning || it.id !in dismissed }

/**
 * The hints as cards. Warnings always show. Quiet notes fill what is left of two full cards and the rest
 * fold into one row. A tap on any card opens the details of all of them, one after the other.
 * Passing [onFix] shows the one-tap fixes, [onDismiss] lets quiet notes be turned off, and [onRestore]
 * brings turned-off notes back; the Home screen passes none of them.
 */
@Composable
fun HintStack(
    hints: List<Hint>,
    dismissed: Set<String> = emptySet(),
    onFix: ((HintFix) -> Unit)? = null,
    onDismiss: ((Hint) -> Unit)? = null,
    onRestore: (() -> Unit)? = null,
    openId: String? = null,
    onOpenId: ((String?) -> Unit)? = null,
    visibleFor: ((Hint) -> Boolean)? = null,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var localOpen by remember { mutableStateOf(-1) }
    val active = activeHints(hints, dismissed)
    // Only the cards for [visibleFor] are listed here; the details sheet still pages through all of them.
    val cards = if (visibleFor == null) active else active.filter(visibleFor)
    val turnedOff = hints.count { it.level == HintLevel.Note && it.id in dismissed && (visibleFor?.invoke(it) ?: true) }
    // With [onOpenId] the caller decides which hint's sheet is open, so it can open one from elsewhere.
    val open = if (onOpenId != null) active.indexOfFirst { it.id == openId } else localOpen
    fun setOpen(index: Int) {
        if (onOpenId != null) onOpenId(active.getOrNull(index)?.id) else localOpen = index
    }
    val warnings = cards.count { it.level == HintLevel.Warning }
    val notes = cards.size - warnings
    val room = (MAX_FULL_CARDS - warnings).coerceAtLeast(0)
    val shown = if (expanded || notes <= room) cards else cards.take(warnings + room)

    for (hint in shown) HintCard(hint, onFix) { setOpen(active.indexOf(hint)) }
    val folded = cards.size - shown.size
    if (folded > 0) {
        FoldRow(if (folded == 1) "1 more note" else "$folded more notes", "Show \u25BE") { expanded = true }
    } else if (expanded && notes > room) {
        FoldRow("Showing all notes", "Show fewer \u25B4") { expanded = false }
    }
    if (turnedOff > 0 && onRestore != null) {
        FoldRow(if (turnedOff == 1) "1 note is turned off" else "$turnedOff notes are turned off", "Show again", onRestore)
    }
    if (open in active.indices) {
        HintSheet(active, open, onIndex = { setOpen(it) }, onFix = onFix, onDismiss = onDismiss, onClose = { setOpen(-1) })
    }
}


/** A one-line card that floats over the settings for a few seconds when a hint is new. Tapping it opens the details. */
@Composable
fun FloatingHint(hint: Hint, modifier: Modifier = Modifier, onOpen: () -> Unit) {
    val warning = hint.level == HintLevel.Warning
    val ink = if (warning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (warning) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth().clickable(onClick = onOpen),
    ) {
        Row(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (warning) Icons.Filled.Warning else Icons.Filled.Info,
                contentDescription = null,
                tint = ink,
                modifier = Modifier.size(18.dp),
            )
            Text(
                hint.title.ifEmpty { hint.text },
                style = MaterialTheme.typography.bodySmall,
                color = ink,
                maxLines = 2,
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
            )
            Text("Details", style = MaterialTheme.typography.labelLarge, color = ink)
        }
    }
}

/** A small count of the hints, shown on the shrunken preview. Red when one of them is a warning. */
@Composable
fun HintBadge(count: Int, warning: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val ink = if (warning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
    Surface(
        shape = RoundedCornerShape(50),
        color = if (warning) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (warning) Icons.Filled.Warning else Icons.Filled.Info,
                contentDescription = if (warning) "Warnings, tap for details" else "Notes, tap for details",
                tint = ink,
                modifier = Modifier.size(16.dp),
            )
            Text("$count", style = MaterialTheme.typography.labelMedium, color = ink, modifier = Modifier.padding(start = 4.dp))
        }
    }
}
