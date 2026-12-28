package dev.halftoneclock.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.halftoneclock.renderer.ClockRenderer
import dev.halftoneclock.renderer.HintWording
import dev.halftoneclock.settings.Element
import dev.halftoneclock.settings.Theme

/** How serious a hint is: a quiet note, or a warning that something is missing or cut off. */
enum class HintLevel { Note, Warning }

/**
 * One thing the app tells the person. [text] is the short line on the card; the sheet that opens
 * on a tap shows [happening], [why] and the [steps] that would help.
 */
class Hint(
    val id: String,
    val level: HintLevel,
    val text: String,
    val why: String = "",
    val steps: List<String> = emptyList(),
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
        )
    }
    if (report.ampmHidden) {
        out += Hint(
            "ampm", HintLevel.Warning,
            "AM / PM does not fit at this size. A bigger widget or a smaller clock would give it room.",
            why = "The AM / PM mark needs a free spot next to the digits.",
            steps = listOf("Make the widget bigger.", "Make the clock smaller in the Style tab.", "Choose another AM / PM position."),
        )
    }
    val smallest = report.smallestTextDp
    if (smallest != null && smallest < 9f) {
        out += Hint(
            "tiny", HintLevel.Note,
            "The smallest text is about ${smallest.toInt()} dp tall, which is hard to read. A bigger widget would make it easier to read.",
            why = "Text gets smaller when the widget is small or when there are many elements.",
            steps = listOf("Make the widget bigger.", "Make the text larger in the Elements tab.", "Remove an element."),
        )
    }
    if (isWideFace(theme) && widgetDp.second > widgetDp.first * 0.8f) {
        out += Hint(
            "tall", HintLevel.Note,
            "This clock is made for a wide, short widget, so the hours and minutes are stacked in a tall one.",
            why = "Wide faces show the time in one row when there is room, and stack it when the widget is tall.",
            steps = listOf("Press and hold the widget on your home screen.", "Drag its top or bottom edge to make it shorter."),
        )
    }
    return out
}

/** The hint about the clock sharing the widget with its elements, or null when there are no elements. */
fun shrinkHint(report: ClockRenderer.Report, theme: Theme): Hint? {
    if (theme.elements.isEmpty()) return null
    if (report.shrink < HintWording.NOTICEABLE_SHRINK) {
        return Hint(
            "shrink", HintLevel.Note, HintWording.CALM,
            why = "Everything around the clock takes a little of the widget's space.",
            steps = listOf("Make the widget bigger for more room.", "Move elements above or below the clock."),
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
    )
}

/** A card with a short line and an icon at the top right; tapping it opens the details. */
@Composable
fun HintCard(hint: Hint, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    val warning = hint.level == HintLevel.Warning
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (warning) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .clickable { open = true },
    ) {
        Row(modifier = Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp, end = 10.dp), verticalAlignment = Alignment.Top) {
            Text(
                hint.text,
                style = MaterialTheme.typography.bodySmall,
                color = if (warning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.weight(1f),
            )
            Icon(
                if (warning) Icons.Filled.Warning else Icons.Filled.Info,
                contentDescription = if (warning) "Warning, tap for details" else "Note, tap for details",
                tint = if (warning) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.padding(start = 8.dp).size(20.dp),
            )
        }
    }
    if (open) HintSheet(hint) { open = false }
}

/** The details of one hint: what is happening, why, and what would help. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HintSheet(hint: Hint, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, scrimColor = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text("What is happening", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text(hint.text, style = MaterialTheme.typography.bodyMedium)
            if (hint.why.isNotEmpty()) {
                Text("Why", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp))
                Text(hint.why, style = MaterialTheme.typography.bodyMedium)
            }
            if (hint.steps.isNotEmpty()) {
                Text("What you can do", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 10.dp))
                for (step in hint.steps) Text("\u2022  $step", style = MaterialTheme.typography.bodyMedium)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.padding(top = 8.dp).fillMaxWidth()) { Text("Got it") }
        }
    }
}

/** All the given hints as cards, one under the other. */
@Composable
fun HintStack(hints: List<Hint>) {
    for (hint in hints) HintCard(hint)
}
