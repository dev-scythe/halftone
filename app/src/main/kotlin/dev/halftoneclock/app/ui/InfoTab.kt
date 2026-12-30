package dev.halftoneclock.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import dev.halftoneclock.renderer.FaceRegistry
import dev.halftoneclock.renderer.HintWording
import dev.halftoneclock.settings.ColorSpec
import dev.halftoneclock.settings.Element
import dev.halftoneclock.settings.Theme
import dev.halftoneclock.settings.ThemeCodec

private val TYPE_LABELS = linkedMapOf(
    "weekday" to "Weekday",
    "date" to "Date",
    "week" to "Week number",
    "dayOfYear" to "Day of year",
    "battery" to "Battery",
    "zone" to "Second time zone",
    "alarm" to "Next alarm",
    "text" to "Custom text",
)

private val ZONES = listOf(
    "UTC", "Europe/London", "Europe/Paris", "Europe/Berlin", "Europe/Istanbul", "Europe/Moscow",
    "Africa/Cairo", "Africa/Lagos", "Africa/Johannesburg", "Asia/Dubai", "Asia/Karachi", "Asia/Kolkata",
    "Asia/Dhaka", "Asia/Bangkok", "Asia/Singapore", "Asia/Shanghai", "Asia/Tokyo", "Asia/Seoul",
    "Australia/Sydney", "Pacific/Auckland", "Pacific/Honolulu", "America/Anchorage", "America/Los_Angeles",
    "America/Denver", "America/Chicago", "America/New_York", "America/Toronto", "America/Mexico_City",
    "America/Sao_Paulo",
)

private fun zoneName(id: String): String = if (id == "UTC") "UTC" else id.substringAfterLast('/').replace('_', ' ')

private val CATEGORIES = listOf("All", "Date", "Time", "Battery", "Text")

private fun categoryOf(type: String): String = when (type) {
    "weekday", "date", "week", "dayOfYear" -> "Date"
    "ampm", "zone", "alarm" -> "Time"
    "battery" -> "Battery"
    else -> "Text"
}

/** A sample of how the element looks right now, for its preview card. */
private fun previewText(el: Element): String {
    val loc = Locale.getDefault()
    val now = ZonedDateTime.now()
    val long = el.format == "long"
    val raw = when (el.type) {
        "weekday" -> now.dayOfWeek.getDisplayName(if (long) TextStyle.FULL else TextStyle.SHORT, loc)
        "date" -> now.format(
            DateTimeFormatter.ofPattern(
                when (el.format) {
                    "weekday" -> "EEE, d MMM"
                    "us" -> "MMM d"
                    "numeric" -> "dd/MM"
                    "full" -> "dd/MM/yyyy"
                    "long" -> "d MMMM yyyy"
                    else -> "d MMM"
                },
                loc,
            ),
        )
        "week" -> now.get(WeekFields.ISO.weekOfWeekBasedYear()).let { if (long) "Week $it" else "W$it" }
        "dayOfYear" -> now.dayOfYear.let { if (long) "Day $it" else "D$it" }
        "ampm" -> if (now.hour < 12) "AM" else "PM"
        "battery" -> if (el.flag) "\u25CF\u25CF\u25CF\u25CF\u25CB 78%" else "\u25CF\u25CF\u25CF\u25CF\u25CB"
        "zone" -> {
            val zone = try { ZoneId.of(el.text.ifEmpty { "UTC" }) } catch (e: Exception) { ZoneId.of("UTC") }
            val name = el.label.ifEmpty { zoneName(zone.id).take(3).uppercase(loc) }
            "$name " + ZonedDateTime.now(zone).format(DateTimeFormatter.ofPattern("HH:mm"))
        }
        "alarm" -> if (el.format == "time") "6:30" else el.label.ifEmpty { "Alarm" } + " 6:30"
        else -> el.text.ifEmpty { "Custom text" }
    }
    return if (el.caps) raw.uppercase(loc) else raw
}

/** The Elements tab: pieces of extra information around the clock, picked from preview cards. */
@Composable
fun ExtrasTab(theme: Theme, hidden: List<Element> = emptyList(), measure: ((Theme) -> Float)? = null, onChange: (Theme) -> Unit) {
    val elements = theme.elements
    fun set(list: List<Element>) = onChange(theme.copy(elements = list.mapIndexed { i, e -> e.copy(order = i) }))
    var category by rememberSaveable { mutableStateOf("All") }
    var selected by rememberSaveable { mutableStateOf(-1) }

    SettingsCard(
        "Elements",
        subtitle = "Date, battery, a second time zone and more. They sit above, below or beside the clock, " +
            "and hide by themselves when the widget is too small.",
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (c in CATEGORIES) {
                FilterChip(selected = c == category, onClick = { category = c }, label = { Text(c) })
            }
        }
    }

    // Which places leave the clock the most room for the open element; checked only while one is open.
    val bestSlots = remember(theme, selected, measure) {
        val open = elements.getOrNull(selected)
        if (open == null || measure == null) emptySet<String>() else bestSlotsFor(theme, selected, measure)
    }

    val shown = elements.withIndex().filter { category == "All" || categoryOf(it.value.type) == category }
    if (shown.isNotEmpty()) {
        SettingsCard("On the clock", subtitle = "Tap one to change how it looks and where it sits.") {
            for ((index, el) in shown) {
                ExtraCard(
                    title = TYPE_LABELS[el.type] ?: "Element",
                    preview = previewText(el),
                    fontId = el.font,
                    trailing = if (el in hidden) "Hidden at this size" else el.slot.replaceFirstChar { it.uppercase() },
                    selected = index == selected,
                    onClick = { selected = if (selected == index) -1 else index },
                )
                if (index == selected) {
                    ElementEditor(
                        element = el,
                        bestSlots = bestSlots,
                        textColor = theme.clock.textColor,
                        canMoveUp = index > 0,
                        canMoveDown = index < elements.size - 1,
                        onChange = { changed -> set(elements.toMutableList().also { it[index] = changed }) },
                        onMove = { delta ->
                            val list = elements.toMutableList()
                            val other = index + delta
                            list[index] = list[other].also { list[other] = list[index] }
                            set(list)
                            selected = other
                        },
                        onRemove = {
                            set(elements.toMutableList().also { it.removeAt(index) })
                            selected = -1
                        },
                    )
                }
            }
        }
    }

    val full = elements.size >= ThemeCodec.MAX_ELEMENTS
    // Types the face already writes by itself (the lines of the Rings face) are left out of the list.
    val faceCaps = remember(theme.clock.face) {
        FaceRegistry.faces.firstOrNull { it.id == theme.clock.face }?.capabilities ?: emptySet()
    }
    val faceShows: Set<String> =
        if ("ringLines" in faceCaps && theme.clock.showDate) setOf(theme.clock.lineAbove, theme.clock.lineBelow) else emptySet()
    val skipped = TYPE_LABELS.filter { it.key in faceShows }.values.toList()
    SettingsCard(
        "Add to the clock",
        subtitle = when {
            full -> "The clock can show up to ${ThemeCodec.MAX_ELEMENTS} elements. Remove one to add another."
            skipped.isNotEmpty() -> "This face already shows the ${HintWording.joinNames(skipped.map { it.lowercase() })}, so ${if (skipped.size > 1) "they are" else "it is"} not listed here. Change that in the Style tab."
            else -> null
        },
    ) {
        for ((type, label) in TYPE_LABELS) {
            if (type in faceShows) continue
            if (category != "All" && categoryOf(type) != category) continue
            val sample = newElement(type)
            ExtraCard(
                title = label,
                preview = previewText(sample),
                fontId = "",
                trailing = "Add",
                selected = false,
                enabled = !full,
                onClick = {
                    set(elements + sample)
                    selected = elements.size
                },
            )
        }
    }
}

/** One preview card: the element drawn in its own font, its name and where it is. */
@Composable
private fun ExtraCard(
    title: String,
    preview: String,
    fontId: String,
    trailing: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        shape = shape,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            if (selected) 2.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clickable(enabled = enabled, onClick = onClick),
    ) {
        Row(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    preview,
                    fontSize = 22.sp,
                    maxLines = 1,
                    fontFamily = familyFor(fontId),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(trailing, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
        }
    }
}

private val SLOTS = listOf("above" to "Above", "below" to "Below", "left" to "Left", "right" to "Right")

/** The places for element [index] that cost the clock the least, or none when all places are about equal. */
private fun bestSlotsFor(theme: Theme, index: Int, measure: (Theme) -> Float): Set<String> {
    val scores = SLOTS.map { (slot, _) ->
        slot to measure(theme.copy(elements = theme.elements.mapIndexed { n, e -> if (n == index) e.copy(slot = slot) else e }))
    }
    val low = scores.minOf { it.second }
    val high = scores.maxOf { it.second }
    if (high - low < 0.03f) return emptySet()
    return scores.filter { it.second <= low + 0.005f }.map { it.first }.toSet()
}

private fun newElement(type: String): Element = when (type) {
    "zone" -> Element(type = type, text = "Europe/London")
    "text" -> Element(type = type, text = "Hello")
    "battery" -> Element(type = type, size = 0.06f, flag = true)
    "weekday" -> Element(type = type, slot = "above", caps = true)
    else -> Element(type = type)
}

@Composable
private fun ElementEditor(
    element: Element,
    bestSlots: Set<String>,
    textColor: ColorSpec,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onChange: (Element) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    Column(modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)) {
        Text("Place", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
        SegmentedRow(
            options = SLOTS.map { (slot, label) -> slot to if (slot in bestSlots) "$label \u2605" else label },
            selected = element.slot,
            onSelect = { onChange(element.copy(slot = it)) },
        )
        if (bestSlots.isNotEmpty()) {
            Text(
                "\u2605 leaves the clock the most room.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        when (element.type) {
            "weekday", "week", "dayOfYear" -> {
                Text("Style", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                val labels = when (element.type) {
                    "weekday" -> listOf("short" to "Fri", "long" to "Friday")
                    "week" -> listOf("short" to "W52", "long" to "Week 52")
                    else -> listOf("short" to "D359", "long" to "Day 359")
                }
                SegmentedRow(labels, element.format.ifEmpty { "short" }) { onChange(element.copy(format = it)) }
            }
            "date" -> {
                Text("Format", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                ChipRow(
                    options = listOf(
                        "short" to "25 Dec", "weekday" to "Fri, 25 Dec", "us" to "Dec 25",
                        "numeric" to "25/12", "full" to "25/12/2026", "long" to "25 December 2026",
                    ),
                    selected = element.format.ifEmpty { "short" },
                    onSelect = { onChange(element.copy(format = it)) },
                )
            }
            "ampm" -> SwitchRow(
                title = "Also in 24 hour mode",
                subtitle = "Normally AM and PM only show when the clock is in 12 hour mode.",
                checked = element.format == "always",
                onChecked = { onChange(element.copy(format = if (it) "always" else "")) },
            )
            "battery" -> {
                Text("Dots", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                SegmentedRow(
                    options = listOf("5" to "5", "10" to "10", "20" to "20"),
                    selected = element.format.ifEmpty { "5" },
                    onSelect = { onChange(element.copy(format = it)) },
                )
                Text(
                    "Each dot grows with the charge. With 5 dots, one dot is 20%. It turns green while charging and red under 16%.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
                SwitchRow(
                    title = "Show the percentage",
                    checked = element.flag,
                    onChecked = { onChange(element.copy(flag = it)) },
                )
            }
            "zone" -> {
                Text("City", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
                var open by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { open = true }) { Text(zoneName(element.text)) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                    for (id in ZONES) {
                        DropdownMenuItem(
                            text = { Text(zoneName(id)) },
                            onClick = { open = false; onChange(element.copy(text = id)) },
                        )
                    }
                }
                OutlinedTextField(
                    value = element.label,
                    onValueChange = { onChange(element.copy(label = it.take(12))) },
                    label = { Text("Label (empty = first letters of the city)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            "alarm" -> {
                SwitchRow(
                    title = "Show only the time",
                    subtitle = "Hides the word before the time. Nothing shows when no alarm is set.",
                    checked = element.format == "time",
                    onChecked = { onChange(element.copy(format = if (it) "time" else "")) },
                )
                if (element.format != "time") {
                    OutlinedTextField(
                        value = element.label,
                        onValueChange = { onChange(element.copy(label = it.take(12))) },
                        label = { Text("Word before the time (empty = Alarm)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            "text" -> OutlinedTextField(
                value = element.text,
                onValueChange = { onChange(element.copy(text = it.take(40))) },
                label = { Text("Text") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
            )
        }

        if (element.type != "battery") {
            SwitchRow(
                title = "Capital letters",
                checked = element.caps,
                onChecked = { onChange(element.copy(caps = it)) },
            )
        }

        LabeledSlider("Size", element.size, 0.03f..0.2f, "%.0f%%".format(element.size * 100f), default = 0.07f) {
            onChange(element.copy(size = it))
        }

        Text("Font", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(top = 10.dp))
        FontField(fontId = element.font, onPick = { onChange(element.copy(font = it)) }, licensesLink = false)

        SwitchRow(
            title = "Same color as the clock text",
            checked = element.color == null,
            onChecked = { onChange(element.copy(color = if (it) null else textColor)) },
        )
        val own = element.color
        if (own != null) {
            ColorRowSheet(
                label = "Color",
                hint = "The color of this element",
                color = own,
                showAlpha = true,
                onChange = { onChange(element.copy(color = it)) },
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = { onMove(-1) }, enabled = canMoveUp) { Text("Earlier") }
            TextButton(onClick = { onMove(1) }, enabled = canMoveDown) { Text("Later") }
            TextButton(onClick = onRemove) { Text("Remove") }
        }
    }
}
