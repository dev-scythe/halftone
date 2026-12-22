package dev.halftoneclock.app.ui

import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.halftoneclock.app.RenderEnvFactory
import dev.halftoneclock.renderer.ClockRenderer
import dev.halftoneclock.renderer.FaceInfo
import dev.halftoneclock.renderer.FaceRegistry
import dev.halftoneclock.settings.ColorSpec
import dev.halftoneclock.settings.Container
import dev.halftoneclock.settings.Fill
import dev.halftoneclock.settings.Outline
import dev.halftoneclock.settings.Theme
import dev.halftoneclock.settings.ThemeCodec
import kotlinx.coroutines.delay

private val ThemeSaver: Saver<Theme, String> = Saver(
    save = { ThemeCodec.encode(it) },
    restore = { ThemeCodec.decode(it) },
)

private enum class PreviewShape(val label: String, val aspect: Float, val w: Int, val h: Int) {
    Square("Square", 1f, 600, 600),
    Wide("Wide", 2f, 800, 400),
    Tall("Tall", 0.5f, 400, 800),
}

private val TAB_TITLES = listOf("Faces", "Style", "Container", "Behavior")

/**
 * The settings screen for one widget: a live preview that stays in view, four tabs
 * (face gallery, style, container, behavior) and a save bar.
 */
@Composable
fun EditorScreen(initial: Theme, onSave: (Theme) -> Unit, onCancel: () -> Unit) {
    var theme by rememberSaveable(stateSaver = ThemeSaver) { mutableStateOf(initial) }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var shapeIndex by rememberSaveable { mutableIntStateOf(0) }
    var lightBackground by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    OutlinedButton(onClick = onCancel, modifier = Modifier.weight(1f)) { Text("Cancel") }
                    Button(onClick = { onSave(theme) }, modifier = Modifier.weight(1f)) { Text("Save") }
                }
            }
        },
    ) { padding ->
        Column(modifier = Modifier.padding(padding).fillMaxSize()) {
            PreviewPane(theme, PreviewShape.entries[shapeIndex], lightBackground)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (shape in PreviewShape.entries) {
                    FilterChip(
                        selected = shape.ordinal == shapeIndex,
                        onClick = { shapeIndex = shape.ordinal },
                        label = { Text(shape.label) },
                    )
                }
                FilterChip(
                    selected = lightBackground,
                    onClick = { lightBackground = !lightBackground },
                    label = { Text("Light wallpaper") },
                )
            }

            TabRow(selectedTabIndex = tab) {
                TAB_TITLES.forEachIndexed { index, title ->
                    Tab(selected = tab == index, onClick = { tab = index }, text = { Text(title) })
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                when (tab) {
                    0 -> FacesTab(theme, lightBackground) { theme = it }
                    1 -> StyleTab(theme) { theme = it }
                    2 -> ContainerTab(theme) { theme = it }
                    else -> BehaviorTab(theme) { theme = it }
                }
            }
        }
    }
}

@Composable
private fun PreviewPane(theme: Theme, shape: PreviewShape, lightBackground: Boolean) {
    val context = LocalContext.current
    val renderer = remember { ClockRenderer() }

    // Redraws every 15 seconds so the preview time keeps moving.
    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            tick++
        }
    }

    val bitmap = remember(theme, shape, lightBackground, tick) {
        renderer.render(theme, shape.w, shape.h, RenderEnvFactory.create(context, lightBackground))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .background(if (lightBackground) Color(0xFFE8E4DA) else Color(0xFF262626))
            .padding(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Clock preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// ---------------------------------------------------------------- faces

@Composable
private fun FacesTab(theme: Theme, lightBackground: Boolean, onChange: (Theme) -> Unit) {
    val context = LocalContext.current
    val renderer = remember { ClockRenderer() }
    val env = remember(lightBackground) { RenderEnvFactory.create(context, lightBackground) }

    for (face in FaceRegistry.faces) {
        Text(
            face.label,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            if (face.kind == "analog") "Analog" else "Digital",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            for (variant in face.variants) {
                val selected = theme.clock.face == face.id && theme.clock.variant == variant.id
                val sample = ThemeEdits.withFace(theme, face, variant.id).copy(container = null)
                val bitmap = remember(sample.clock, lightBackground) {
                    renderer.render(sample, 320, 320, env)
                }
                FaceThumb(
                    label = variant.label,
                    selected = selected,
                    image = bitmap,
                    light = lightBackground,
                ) { onChange(ThemeEdits.withFace(theme, face, variant.id)) }
            }
        }
    }
}

@Composable
private fun FaceThumb(label: String, selected: Boolean, image: android.graphics.Bitmap, light: Boolean, onClick: () -> Unit) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(128.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (light) Color(0xFFE8E4DA) else Color(0xFF262626))
                .border(if (selected) 3.dp else 1.dp, borderColor, RoundedCornerShape(16.dp))
                .clickable(onClick = onClick)
                .padding(6.dp),
        ) {
            Image(
                bitmap = image.asImageBitmap(),
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

// ---------------------------------------------------------------- style

@Composable
private fun StyleTab(theme: Theme, onChange: (Theme) -> Unit) {
    val clock = theme.clock
    val face: FaceInfo = FaceRegistry.info(clock.face)
    val caps = face.capabilities
    val systemColors = clock.useSystemColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    SectionTitle("Variant")
    ChipRow(
        options = face.variants.map { it.id to it.label },
        selected = clock.variant,
        onSelect = { onChange(ThemeEdits.withFace(theme, face, it)) },
    )

    SectionTitle("Colors")
    if (systemColors) {
        Text(
            "Material You colors are on, so ink and accent follow your wallpaper. Turn that off in Behavior to pick your own.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    ColorField("Ink", clock.dotColor, onChange = { onChange(ThemeEdits.withInk(theme, it)) })
    ColorField("Accent", clock.accent, onChange = { onChange(theme.copy(clock = clock.copy(accent = it))) })
    if ("cards" in caps) {
        ColorField(
            "Card color",
            clock.cardColor,
            onChange = { onChange(theme.copy(clock = clock.copy(cardColor = it))) },
            presets = listOf("#1E1E1E", "#000000", "#2B2B3A", "#3A2A2A", "#F2EFE6", "#FFFFFF", "#FF5A36"),
            showAlpha = true,
        )
    }

    val hasDots = caps.any { it.startsWith("dot") || it == "clarity" }
    if (hasDots) SectionTitle("Dots")
    if ("dotShape" in caps) {
        ChipRow(
            options = listOf("circle" to "Circle", "square" to "Square", "diamond" to "Diamond", "ring" to "Ring"),
            selected = clock.options.dotShape,
            onSelect = { onChange(theme.copy(clock = clock.copy(options = clock.options.copy(dotShape = it)))) },
        )
    }
    if ("dotSize" in caps) {
        LabeledSlider("Dot size", clock.options.dotSize, 0.5f..2f, "%.1f×".format(clock.options.dotSize)) {
            onChange(theme.copy(clock = clock.copy(options = clock.options.copy(dotSize = it))))
        }
    }
    if ("dotSpacing" in caps) {
        LabeledSlider("Dot spacing", clock.options.dotSpacing, 0.03f..0.1f, "%.0f%%".format(clock.options.dotSpacing * 100f)) {
            onChange(theme.copy(clock = clock.copy(options = clock.options.copy(dotSpacing = it))))
        }
    }
    if ("clarity" in caps) {
        LabeledSlider("Clarity (halftone to plain)", clock.options.clarity, 0f..1f, "%.0f%%".format(clock.options.clarity * 100f)) {
            onChange(theme.copy(clock = clock.copy(options = clock.options.copy(clarity = it))))
        }
    }

    if ("markers" in caps) {
        SectionTitle("Hour markers")
        ChipRow(
            options = listOf("dots" to "Dots", "bars" to "Bars", "numerals" to "Numbers", "none" to "None"),
            selected = clock.markerStyle,
            onSelect = { onChange(theme.copy(clock = clock.copy(markerStyle = it))) },
        )
    }
    if ("hands" in caps) {
        SectionTitle("Hands")
        ChipRow(
            options = listOf("rounded" to "Rounded", "tapered" to "Tapered", "needle" to "Needle", "bar" to "Bar"),
            selected = clock.hands.style,
            onSelect = { onChange(theme.copy(clock = clock.copy(hands = clock.hands.copy(style = it)))) },
        )
        val thickness = ThemeEdits.handThickness(theme)
        LabeledSlider("Thickness", thickness, 0.5f..2.5f, "%.1f×".format(thickness)) {
            onChange(ThemeEdits.withHandThickness(theme, it))
        }
    }
}

// ---------------------------------------------------------------- container

@Composable
private fun ContainerTab(theme: Theme, onChange: (Theme) -> Unit) {
    val container = theme.container
    SwitchRow(
        title = "Show a container behind the clock",
        subtitle = "Off keeps the widget fully transparent.",
        checked = container != null,
        onChecked = { on -> onChange(theme.copy(container = if (on) Container() else null)) },
    )
    if (container == null) return

    fun edit(change: (Container) -> Container) = onChange(theme.copy(container = change(container)))

    SectionTitle("Shape")
    ChipRow(
        options = listOf("roundedRect" to "Rounded", "circle" to "Circle", "pill" to "Pill"),
        selected = container.shape.type,
        onSelect = { type -> edit { it.copy(shape = it.shape.copy(type = type)) } },
    )
    if (container.shape.type == "roundedRect") {
        LabeledSlider("Corner radius", container.shape.radius, 0f..0.5f, "%.0f%%".format(container.shape.radius * 100f)) { value ->
            edit { it.copy(shape = it.shape.copy(radius = value)) }
        }
    }
    LabeledSlider("Space around the clock", container.padding, 0f..0.2f, "%.0f%%".format(container.padding * 100f)) { value ->
        edit { it.copy(padding = value) }
    }

    SectionTitle("Fill")
    ChipRow(
        options = listOf("solid" to "Solid", "linear" to "Gradient"),
        selected = container.fill.type,
        onSelect = { type ->
            edit {
                val fill = it.fill
                val colors = if (type == "linear" && fill.colors.size < 2) {
                    listOf(fill.color, fill.color.copy(hex = "#3A2A5C"))
                } else {
                    fill.colors
                }
                it.copy(fill = fill.copy(type = type, colors = colors))
            }
        },
    )
    val fillPresets = listOf("#121212", "#000000", "#1F2A44", "#3A2A5C", "#F2EFE6", "#FFFFFF", "#FF5A36", "#2E7D5B")
    if (container.fill.type == "linear" && container.fill.colors.size >= 2) {
        ColorField("Start color", container.fill.colors[0], presets = fillPresets, showAlpha = true, onChange = { c ->
            edit { it.copy(fill = it.fill.copy(colors = listOf(c) + it.fill.colors.drop(1))) }
        })
        ColorField("End color", container.fill.colors[1], presets = fillPresets, showAlpha = true, onChange = { c ->
            edit { it.copy(fill = it.fill.copy(colors = listOf(it.fill.colors[0], c) + it.fill.colors.drop(2))) }
        })
        LabeledSlider("Angle", container.fill.angle, 0f..360f, "%.0f°".format(container.fill.angle)) { value ->
            edit { it.copy(fill = it.fill.copy(angle = value)) }
        }
    } else {
        ColorField("Color", container.fill.color, presets = fillPresets, showAlpha = true, onChange = { c ->
            edit { it.copy(fill = it.fill.copy(color = c)) }
        })
    }
    LabeledSlider("Overall opacity", container.opacity, 0f..1f, "%.0f%%".format(container.opacity * 100f)) { value ->
        edit { it.copy(opacity = value) }
    }

    SectionTitle("Outline")
    SwitchRow(
        title = "Outline",
        checked = container.outline != null,
        onChecked = { on -> edit { it.copy(outline = if (on) Outline() else null) } },
    )
    val outline = container.outline
    if (outline != null) {
        LabeledSlider("Width", outline.width, 0.002f..0.03f, "%.1f%%".format(outline.width * 100f)) { value ->
            edit { it.copy(outline = outline.copy(width = value)) }
        }
        ColorField("Outline color", outline.color, presets = fillPresets + "#FFFFFF", showAlpha = true, onChange = { c ->
            edit { it.copy(outline = outline.copy(color = c)) }
        })
    }

    Text(
        "Shadows, background photos and textures arrive in the next update.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 16.dp),
    )
}

// ---------------------------------------------------------------- behavior

@Composable
private fun BehaviorTab(theme: Theme, onChange: (Theme) -> Unit) {
    val clock = theme.clock
    val behavior = theme.behavior

    SectionTitle("When you tap the widget")
    ChipRow(
        options = listOf("open-settings" to "Open settings", "none" to "Do nothing"),
        selected = behavior.tapAction,
        onSelect = { onChange(theme.copy(behavior = behavior.copy(tapAction = it))) },
    )

    SectionTitle("Time format")
    ChipRow(
        options = listOf("system" to "Follow phone", "12h" to "12 hour", "24h" to "24 hour"),
        selected = clock.timeFormat,
        onSelect = { onChange(theme.copy(clock = clock.copy(timeFormat = it))) },
    )

    SectionTitle("Colors and wallpaper")
    SwitchRow(
        title = "Adapt to the wallpaper",
        subtitle = "Switches light ink to dark ink on a light wallpaper. Not used with a container or the flip clock.",
        checked = clock.autoContrast,
        onChecked = { onChange(theme.copy(clock = clock.copy(autoContrast = it))) },
    )
    val canUseSystem = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    SwitchRow(
        title = "Material You colors",
        subtitle = if (canUseSystem) {
            "Ink and accent follow your wallpaper colors."
        } else {
            "Needs Android 12 or later."
        },
        checked = clock.useSystemColors && canUseSystem,
        enabled = canUseSystem,
        onChecked = { onChange(theme.copy(clock = clock.copy(useSystemColors = it))) },
    )
    Text(
        "The widget checks your wallpaper once a minute, so it follows a wallpaper change within a minute.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 8.dp),
    )
}
