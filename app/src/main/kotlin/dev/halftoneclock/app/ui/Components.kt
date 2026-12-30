package dev.halftoneclock.app.ui

import androidx.compose.material3.SegmentedButton
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.halftoneclock.settings.ColorSpec
import kotlin.math.abs

// ---------------------------------------------------------------- layout pieces

@Composable
fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 20.dp, bottom = 6.dp),
    )
}

/**
 * Where the cards of the open tab sit in the scrolling list, so a row of "jump to" chips can scroll to them.
 * [onJump] is set by the editor, which owns the scroll state.
 */
class JumpTargets {
    val offsets = mutableStateMapOf<String, Float>()
    var onJump: (Float) -> Unit = {}

    fun report(name: String, y: Float) {
        if (offsets[name] != y) offsets[name] = y
    }
}

val LocalJumpTargets = compositionLocalOf<JumpTargets?> { null }

/** Told when a slider starts and stops being dragged, so other parts of the editor can wait. */
val LocalDragReporter = compositionLocalOf<(Boolean) -> Unit> { {} }

/**
 * A rounded group of related settings with a heading. With [collapsible] the heading is a button that folds
 * the card down to its title; the choice is remembered for the card's title.
 */
@Composable
fun SettingsCard(title: String, subtitle: String? = null, collapsible: Boolean = false, content: @Composable () -> Unit) {
    var open by rememberSaveable(title) { mutableStateOf(true) }
    val targets = LocalJumpTargets.current
    val expanded = !collapsible || open
    DisposableEffect(title, targets) { onDispose { targets?.offsets?.remove(title) } }
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .onGloballyPositioned { targets?.report(title, it.positionInParent().y) },
    ) {
        Column(modifier = Modifier.animateContentSize().padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (collapsible) Modifier.clickable { open = !open } else Modifier),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                if (collapsible) {
                    Text(
                        if (open) "\u25B4" else "\u25BE",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (expanded) {
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }
                Column(modifier = Modifier.padding(top = 8.dp)) { content() }
            }
        }
    }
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

/** A row of single-choice chips that wraps onto a second line when it does not fit, so none is cut off. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun <T> ChipRow(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for ((value, label) in options) {
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) })
        }
    }
}

// ---------------------------------------------------------------- slider

/**
 * A slider that moves relative to the thumb: dragging anywhere moves it from where it already is,
 * and only a plain tap jumps to the tapped point.
 */
@Composable
fun HSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by rememberUpdatedState(value)
    val change by rememberUpdatedState(onChange)
    var widthPx by remember { mutableIntStateOf(0) }
    var dragging by remember { mutableStateOf(false) }
    val reportDrag = LocalDragReporter.current
    val density = LocalDensity.current
    val thumbR = with(density) { 11.dp.toPx() }
    val trackH = with(density) { 8.dp.toPx() }
    val primary = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val span = range.endInclusive - range.start
    val usable = (widthPx - 2f * thumbR).coerceAtLeast(1f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(36.dp)
            .onSizeChanged { widthPx = it.width }
            .pointerInput(range, widthPx) {
                detectTapGestures { offset ->
                    val f = ((offset.x - thumbR) / usable).coerceIn(0f, 1f)
                    change(range.start + f * span)
                }
            }
            .pointerInput(range, widthPx) {
                var acc = 0f
                detectHorizontalDragGestures(
                    onDragStart = {
                        acc = current
                        dragging = true
                        reportDrag(true)
                    },
                    onDragEnd = { dragging = false; reportDrag(false) },
                    onDragCancel = { dragging = false; reportDrag(false) },
                ) { pointerChange, dragAmount ->
                    pointerChange.consume()
                    acc = (acc + dragAmount / usable * span).coerceIn(range.start, range.endInclusive)
                    change(acc)
                }
            },
    ) {
        val cy = size.height / 2f
        val f = ((current - range.start) / span).coerceIn(0f, 1f)
        val x = thumbR + f * usable
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(thumbR, cy - trackH / 2f),
            size = Size(usable, trackH),
            cornerRadius = CornerRadius(trackH / 2f),
        )
        drawRoundRect(
            color = primary,
            topLeft = Offset(thumbR, cy - trackH / 2f),
            size = Size(x - thumbR, trackH),
            cornerRadius = CornerRadius(trackH / 2f),
        )
        if (dragging) drawCircle(primary.copy(alpha = 0.18f), radius = thumbR * 1.9f, center = Offset(x, cy))
        drawCircle(primary, radius = if (dragging) thumbR * 1.15f else thumbR, center = Offset(x, cy))
        drawCircle(Color.White.copy(alpha = 0.9f), radius = thumbR * 0.35f, center = Offset(x, cy))
    }
}

/**
 * A titled slider with its value in a pill and, when [default] is given, a Reset button
 * that appears once the value differs from it.
 */
@Composable
fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    valueText: String,
    default: Float? = null,
    onChange: (Float) -> Unit,
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            if (default != null && abs(value - default) > (range.endInclusive - range.start) * 0.01f) {
                TextButton(onClick = { onChange(default) }) { Text("Reset") }
            }
            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    valueText,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
        HSlider(value = value.coerceIn(range.start, range.endInclusive), range = range, onChange = onChange)
    }
}

// ---------------------------------------------------------------- colors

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

private val Palette = listOf(
    "#FFFFFF", "#F2EFE6", "#BDBDBD", "#757575", "#303030", "#000000",
    "#FF5A36", "#FF8A65", "#FFC857", "#FFE082", "#C5E1A5", "#8DEBB4",
    "#4DB6AC", "#7CC4FF", "#4F83FF", "#C3A6FF", "#FF8FB1", "#E53935",
)

/** Colors picked earlier in this session, newest first. */
object RecentColors {
    private val items = ArrayList<String>()

    fun list(): List<String> = items.toList()

    fun add(hex: String) {
        items.removeAll { it.equals(hex, ignoreCase = true) }
        items.add(0, hex.uppercase())
        while (items.size > 8) items.removeAt(items.size - 1)
    }
}

@Composable
private fun Swatch(hex: String, selected: Boolean, sizeDp: Int = 40, onClick: () -> Unit) {
    val border = if (selected) {
        BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Color(parseHex(hex)))
            .border(border, CircleShape)
            .clickable(onClick = onClick),
    )
}

/**
 * One color setting as a row: a round swatch with the current color, a name, and a line saying
 * what it changes. Tapping opens the color sheet.
 */
@Composable
fun ColorRowSheet(
    label: String,
    hint: String,
    color: ColorSpec,
    onChange: (ColorSpec) -> Unit,
    showAlpha: Boolean = false,
) {
    var open by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { open = true }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(Color(parseHex(color.hex)).copy(alpha = color.alpha.coerceIn(0.25f, 1f)))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
        )
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(color.hex.uppercase(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) {
        ColorSheet(title = label, color = color, showAlpha = showAlpha, onChange = onChange, onDismiss = { open = false })
    }
}

/** The tallest a bottom sheet may be, so the preview above it stays fully visible. null means no limit. */
val LocalSheetHeight = compositionLocalOf<Dp?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ColorSheet(
    title: String,
    color: ColorSpec,
    showAlpha: Boolean,
    onChange: (ColorSpec) -> Unit,
    onDismiss: () -> Unit,
    extraPresets: List<String> = emptyList(),
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var hsv by remember { mutableStateOf(hsvOf(color.hex)) }
    var hexText by remember { mutableStateOf(color.hex.uppercase()) }

    fun setHex(hex: String) {
        hsv = hsvOf(hex)
        hexText = hex.uppercase()
        onChange(color.copy(hex = hex.uppercase()))
    }

    fun setHsv(h: Float, s: Float, v: Float) {
        hsv = floatArrayOf(h, s, v)
        val hex = hexOf(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))
        hexText = hex
        onChange(color.copy(hex = hex))
    }

    val maxHeight = LocalSheetHeight.current
    ModalBottomSheet(
        onDismissRequest = {
            RecentColors.add(color.hex)
            onDismiss()
        },
        sheetState = sheetState,
        scrimColor = Color.Transparent,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxHeight ?: Dp.Unspecified)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(parseHex(color.hex)).copy(alpha = color.alpha.coerceIn(0.25f, 1f)))
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape),
                )
                Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(start = 14.dp))
                OutlinedTextField(
                    value = hexText,
                    onValueChange = { text ->
                        val t = if (text.startsWith("#")) text else "#$text"
                        hexText = t.uppercase().take(7)
                        if (hexText.length == 7 && hexText.drop(1).all { it.isDigit() || it in 'A'..'F' }) {
                            hsv = hsvOf(hexText)
                            onChange(color.copy(hex = hexText))
                        }
                    },
                    singleLine = true,
                    label = { Text("Hex") },
                    modifier = Modifier.weight(1.2f),
                )
            }

            Text("Palette", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 18.dp, bottom = 8.dp))
            val all = (extraPresets + Palette).distinct()
            for (row in all.chunked(6)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    for (hex in row) Swatch(hex, selected = hex.equals(color.hex, ignoreCase = true)) { setHex(hex) }
                    repeat(6 - row.size) { Box(Modifier.size(40.dp)) }
                }
            }

            Text("Mix your own", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
            SvSquare(hue = hsv[0], s = hsv[1], v = hsv[2]) { s, v -> setHsv(hsv[0], s, v) }
            LabeledSlider("Hue", hsv[0], 0f..360f, "${hsv[0].toInt()}°") { setHsv(it, hsv[1], hsv[2]) }
            if (showAlpha) {
                LabeledSlider("Opacity", color.alpha, 0f..1f, "${(color.alpha * 100).toInt()}%") {
                    onChange(color.copy(alpha = it))
                }
            }

            val recent = RecentColors.list()
            if (recent.isNotEmpty()) {
                Text("Recent", style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    for (hex in recent.take(6)) Swatch(hex, selected = false, sizeDp = 34) { setHex(hex) }
                }
            }

            Button(
                onClick = {
                    RecentColors.add(color.hex)
                    onDismiss()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
            ) { Text("Done") }
        }
    }
}

/** Saturation (left to right) and brightness (bottom to top) of one hue. */
@Composable
private fun SvSquare(hue: Float, s: Float, v: Float, onChange: (Float, Float) -> Unit) {
    val hueColor = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    var size by remember { mutableStateOf(IntSize.Zero) }
    val change by rememberUpdatedState(onChange)

    fun pick(x: Float, y: Float) {
        if (size.width <= 0 || size.height <= 0) return
        change((x / size.width).coerceIn(0f, 1f), 1f - (y / size.height).coerceIn(0f, 1f))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
            .clip(RoundedCornerShape(16.dp))
            .onSizeChanged { size = it }
            .pointerInput(size) { detectTapGestures { pick(it.x, it.y) } }
            .pointerInput(size) {
                detectDragGestures { pointerChange, _ ->
                    pointerChange.consume()
                    pick(pointerChange.position.x, pointerChange.position.y)
                }
            },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(Brush.horizontalGradient(listOf(Color.White, hueColor)))
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
            val c = Offset(s * this.size.width, (1f - v) * this.size.height)
            drawCircle(Color.Black.copy(alpha = 0.35f), radius = 12.dp.toPx(), center = c, style = Stroke(5.dp.toPx()))
            drawCircle(Color.White, radius = 11.dp.toPx(), center = c, style = Stroke(3.dp.toPx()))
        }
    }
}

// ---------------------------------------------------------------- color schemes

/** A ready-made set of colors. [card] is used by the flip clock only. */
data class ColorScheme(val name: String, val ink: String, val accent: String, val card: String? = null)

val InkSchemes = listOf(
    ColorScheme("Cream", "#F2EFE6", "#FF5A36"),
    ColorScheme("Mono", "#FFFFFF", "#FFFFFF"),
    ColorScheme("Night", "#111111", "#FF5A36"),
    ColorScheme("Sky", "#7CC4FF", "#FF8FB1"),
    ColorScheme("Mint", "#8DEBB4", "#FFFFFF"),
    ColorScheme("Sunset", "#FFC857", "#FF5A36"),
    ColorScheme("Rose", "#FF8FB1", "#FFFFFF"),
    ColorScheme("Lilac", "#C3A6FF", "#FFC857"),
)

val FlipSchemes = listOf(
    ColorScheme("Classic", "#F2EFE6", "#FF5A36", "#1E1E1E"),
    ColorScheme("Paper", "#1B1B1B", "#FF5A36", "#F2EFE6"),
    ColorScheme("Midnight", "#FCA311", "#FCA311", "#14213D"),
    ColorScheme("Sunset", "#FFC857", "#FF5A36", "#3A1C2B"),
    ColorScheme("Mint", "#8DEBB4", "#8DEBB4", "#12372A"),
    ColorScheme("Ocean", "#BDE0FE", "#BDE0FE", "#0B3C5D"),
    ColorScheme("Rose", "#FFB6C8", "#FFB6C8", "#4A1F33"),
    ColorScheme("Mono", "#FFFFFF", "#FFFFFF", "#000000"),
)

/** A row of small tappable previews of color schemes. */
@Composable
fun SchemeRow(schemes: List<ColorScheme>, isSelected: (ColorScheme) -> Boolean, onPick: (ColorScheme) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        for (scheme in schemes) {
            val selected = isSelected(scheme)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .size(58.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(parseHex(scheme.card ?: if (Color(parseHex(scheme.ink)).luminance() < 0.3f) "#E6E3DA" else "#262626")))
                        .border(
                            if (selected) 3.dp else 1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(14.dp),
                        )
                        .clickable { onPick(scheme) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("9", color = Color(parseHex(scheme.ink)), style = MaterialTheme.typography.titleLarge)
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(7.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(Color(parseHex(scheme.accent))),
                    )
                }
                Text(scheme.name, style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
}

/** A connected row of buttons for choosing one of a few short options. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun SegmentedRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    androidx.compose.material3.SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (id, label) ->
            SegmentedButton(
                selected = id == selected,
                onClick = { onSelect(id) },
                shape = androidx.compose.material3.SegmentedButtonDefaults.itemShape(index, options.size),
                icon = {},
                colors = androidx.compose.material3.SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                ),
            ) { Text(label, maxLines = 1, fontSize = 13.sp) }
        }
    }
}
