package dev.halftoneclock.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.halftoneclock.settings.ColorSpec

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
    )
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onChecked: (Boolean) -> Unit,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Switch(checked = checked, onCheckedChange = onChecked, enabled = enabled, modifier = Modifier.padding(start = 12.dp))
    }
}

@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium)
            Text(valueText, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

/** A row of single-choice chips that scrolls sideways when it does not fit. */
@Composable
fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        for ((value, label) in options) {
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

val InkPresets = listOf(
    "#F2EFE6", "#FFFFFF", "#111111", "#FF5A36", "#7CC4FF", "#8DEBB4", "#FF8FB1", "#FFC857", "#C3A6FF",
)

private fun parseHex(hex: String): Int = try {
    android.graphics.Color.parseColor(hex)
} catch (e: Exception) {
    android.graphics.Color.WHITE
}

private fun hexOf(argb: Int): String = String.format("#%06X", 0xFFFFFF and argb)

private fun hsvOf(hex: String): FloatArray {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(parseHex(hex), hsv)
    return hsv
}

@Composable
private fun Swatch(hex: String, selected: Boolean, onClick: () -> Unit) {
    val border = if (selected) {
        BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    }
    androidx.compose.foundation.layout.Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color(parseHex(hex)))
            .border(border, CircleShape)
            .clickable(onClick = onClick),
    )
}

/** Preset swatches plus a custom hue, saturation and brightness picker. */
@Composable
fun ColorField(
    title: String,
    color: ColorSpec,
    onChange: (ColorSpec) -> Unit,
    presets: List<String> = InkPresets,
    showAlpha: Boolean = false,
) {
    var open by rememberSaveable(title) { mutableStateOf(false) }
    var hsv by remember { mutableStateOf(hsvOf(color.hex)) }
    var lastHex by remember { mutableStateOf(color.hex) }

    // A preset tapped elsewhere changes the hex; follow it. Our own slider changes are ignored.
    LaunchedEffect(color.hex) {
        if (!color.hex.equals(lastHex, ignoreCase = true)) {
            hsv = hsvOf(color.hex)
            lastHex = color.hex
        }
    }

    fun emit(h: Float, s: Float, v: Float) {
        hsv = floatArrayOf(h, s, v)
        val hex = hexOf(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
        lastHex = hex
        onChange(color.copy(hex = hex))
    }

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(title, style = MaterialTheme.typography.bodyMedium)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (hex in presets) {
                Swatch(hex, selected = hex.equals(color.hex, ignoreCase = true)) {
                    onChange(color.copy(hex = hex))
                }
            }
            TextButton(onClick = { open = !open }) { Text(if (open) "Done" else "Custom") }
        }
        if (open) {
            LabeledSlider("Hue", hsv[0], 0f..360f, "${hsv[0].toInt()}") { emit(it, hsv[1], hsv[2]) }
            LabeledSlider("Saturation", hsv[1], 0f..1f, "${(hsv[1] * 100).toInt()}%") { emit(hsv[0], it, hsv[2]) }
            LabeledSlider("Brightness", hsv[2], 0f..1f, "${(hsv[2] * 100).toInt()}%") { emit(hsv[0], hsv[1], it) }
        }
        if (showAlpha) {
            LabeledSlider("Opacity", color.alpha, 0f..1f, "${(color.alpha * 100).toInt()}%") {
                onChange(color.copy(alpha = it))
            }
        }
    }
}
