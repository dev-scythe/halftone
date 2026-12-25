package dev.halftoneclock.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import dev.halftoneclock.settings.ColorSpec
import dev.halftoneclock.settings.Element
import dev.halftoneclock.settings.Theme
import dev.halftoneclock.settings.ThemeCodec

private val TYPE_LABELS = linkedMapOf(
    "weekday" to "Weekday",
    "date" to "Date",
    "week" to "Week number",
    "dayOfYear" to "Day of year",
    "ampm" to "AM / PM",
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

/** The Info tab: pieces of extra information around the clock, each with its own look and place. */
@Composable
fun InfoTab(theme: Theme, onChange: (Theme) -> Unit) {
    val elements = theme.elements
    fun set(list: List<Element>) = onChange(theme.copy(elements = list.mapIndexed { i, e -> e.copy(order = i) }))

    SettingsCard(
        "Info around the clock",
        subtitle = "Date, battery, a second time zone and more. They sit above, below or beside the clock, " +
            "and hide by themselves when the widget is too small.",
    ) {
        var menuOpen by remember { mutableStateOf(false) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { menuOpen = true },
                enabled = elements.size < ThemeCodec.MAX_ELEMENTS,
            ) { Text("Add") }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                for ((type, label) in TYPE_LABELS) {
                    DropdownMenuItem(
                        text = { Text(label) },
                        onClick = {
                            menuOpen = false
                            set(elements + newElement(type))
                        },
                    )
                }
            }
        }
        if (elements.isEmpty()) {
            Text(
                "Nothing added yet. Tap Add to put the date, weekday or battery next to your clock.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }

    elements.forEachIndexed { index, el ->
        ElementCard(
            element = el,
            textColor = theme.clock.textColor,
            canMoveUp = index > 0,
            canMoveDown = index < elements.size - 1,
            onChange = { changed -> set(elements.toMutableList().also { it[index] = changed }) },
            onMove = { delta ->
                val list = elements.toMutableList()
                val other = index + delta
                list[index] = list[other].also { list[other] = list[index] }
                set(list)
            },
            onRemove = { set(elements.toMutableList().also { it.removeAt(index) }) },
        )
    }
}

private fun newElement(type: String): Element = when (type) {
    "zone" -> Element(type = type, text = "Europe/London")
    "text" -> Element(type = type, text = "Hello")
    "battery" -> Element(type = type, size = 0.06f, flag = true)
    "weekday" -> Element(type = type, slot = "above", caps = true)
    else -> Element(type = type)
}

@Composable
private fun ElementCard(
    element: Element,
    textColor: ColorSpec,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onChange: (Element) -> Unit,
    onMove: (Int) -> Unit,
    onRemove: () -> Unit,
) {
    SettingsCard(TYPE_LABELS[element.type] ?: "Element") {
        Text("Place", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 6.dp))
        SegmentedRow(
            options = listOf("above" to "Above", "below" to "Below", "left" to "Left", "right" to "Right"),
            selected = element.slot,
            onSelect = { onChange(element.copy(slot = it)) },
        )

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
        FontField(fontId = element.font, onPick = { onChange(element.copy(font = it)) })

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
