package dev.halftoneclock.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.halftoneclock.renderer.FaceInfo
import dev.halftoneclock.renderer.FontInfo
import dev.halftoneclock.renderer.FontLibrary
import dev.halftoneclock.settings.Clock

internal fun familyFor(id: String): FontFamily? = FontLibrary.typeface(id)?.let { FontFamily(it) }

/**
 * The font setting: shows the current font and opens a bottom sheet (a bit taller than half the
 * screen) with the fonts sorted into style tabs. Each font is drawn in its own typeface with the time
 * as a sample. The font applies at once so the preview above the sheet updates live. "Done" keeps
 * the choice; closing the sheet any other way puts back the font from when it was opened.
 */
@Composable
fun FontCard(clock: Clock, face: FaceInfo, onPick: (String) -> Unit) {
    SettingsCard(
        "Font",
        subtitle = "Not every font suits every clock face. Check the preview, and go back to Default if one looks off.",
    ) {
        FontField(
            fontId = clock.font,
            onPick = onPick,
            note = if (face.id == "dot-matrix" && clock.options.resolution in setOf("auto", "classic")) {
                "The Classic and Auto dot density use the clock's built-in digits. Choose Coarse, Medium, Fine or Ultra to use this font."
            } else null,
        )
    }
}

/** One font choice as a row (current font and a Change button) that opens the font sheet. Used inside cards. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FontField(fontId: String, onPick: (String) -> Unit, note: String? = null, licensesLink: Boolean = true) {
    var open by rememberSaveable { mutableStateOf(false) }
    var original by rememberSaveable { mutableStateOf(fontId) }
    var showLicenses by remember { mutableStateOf(false) }
    val current = FontLibrary.info(fontId)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { original = fontId; open = true },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                current?.label ?: "Default",
                style = MaterialTheme.typography.titleMedium,
                fontFamily = familyFor(fontId),
            )
            Text(
                current?.group ?: "The face's own font",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        TextButton(onClick = { original = fontId; open = true }) { Text("Change") }
    }

    val hint = current?.hint
    if (hint != null) {
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (note != null) {
        Text(
            note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
    if (licensesLink) TextButton(onClick = { showLicenses = true }) { Text("Font licenses") }

    if (open) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sheetHeight = LocalSheetHeight.current ?: (LocalConfiguration.current.screenHeightDp * 0.58f).dp
        ModalBottomSheet(
            // Swiping down, tapping outside or going back all count as Cancel.
            onDismissRequest = { onPick(original); open = false },
            sheetState = sheetState,
            scrimColor = Color.Transparent,
        ) {
            FontSheetContent(
                selected = fontId,
                height = sheetHeight,
                onPick = onPick,
                onCancel = { onPick(original); open = false },
                onDone = { open = false },
                onLicenses = { showLicenses = true },
            )
        }
    }

    if (showLicenses) FontLicensesDialog { showLicenses = false }
}

@Composable
private fun FontSheetContent(
    selected: String,
    height: Dp,
    onPick: (String) -> Unit,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    onLicenses: () -> Unit,
) {
    val groups = remember { FontLibrary.fonts.map { it.group }.distinct() }
    val startGroup = FontLibrary.info(selected)?.group ?: groups.first()
    var group by rememberSaveable { mutableStateOf(startGroup) }
    Column(modifier = Modifier.fillMaxWidth().height(height).padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onCancel) { Text("Cancel") }
            Text(
                "Font",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
            )
            Button(onClick = onDone) { Text("Done") }
        }
        FontRow(null, selected = selected == FontLibrary.DEFAULT_ID) { onPick(FontLibrary.DEFAULT_ID) }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 8.dp),
        ) {
            for (g in groups) {
                FilterChip(selected = g == group, onClick = { group = g }, label = { Text(g) })
            }
        }
        val fonts = remember(group) { FontLibrary.fonts.filter { it.group == group } }
        LazyColumn(modifier = Modifier.weight(1f)) {
            items(fonts, key = { it.id }) { font ->
                FontRow(font, selected = selected == font.id) { onPick(font.id) }
            }
            item {
                TextButton(onClick = onLicenses) { Text("Font licenses") }
            }
        }
    }
}

@Composable
private fun FontRow(font: FontInfo?, selected: Boolean, onClick: () -> Unit) {
    val family = remember(font?.id) { if (font == null) null else familyFor(font.id) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.weight(1f)) {
            Text(font?.label ?: "Default", fontFamily = family, fontSize = 20.sp)
            if (font == null) {
                Text(
                    "Each face uses its own font",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (font.hint != null) {
                Text(font.hint!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (font != null) Text("10:45", fontFamily = family, fontSize = 20.sp)
    }
}

/** Lists every bundled font with its license. Tap a font to read the full license text. */
@Composable
fun FontLicensesDialog(onClose: () -> Unit) {
    var expanded by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
        title = { Text("Font licenses") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Every font is free and open source, and is stored inside the app. Nothing is downloaded.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                for (font in FontLibrary.fonts) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expanded = if (expanded == font.id) null else font.id }
                            .padding(vertical = 8.dp),
                    ) {
                        Text("${font.label}  ·  ${font.license}", style = MaterialTheme.typography.bodyMedium)
                        if (expanded == font.id) {
                            val text = remember(font.id) { FontLibrary.licenseText(font.id).ifBlank { "License text not found." } }
                            Text(
                                text,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                }
            }
        },
    )
}
