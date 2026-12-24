package dev.halftoneclock.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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

private fun familyFor(id: String): FontFamily? = FontLibrary.typeface(id)?.let { FontFamily(it) }

/**
 * The font setting: shows the current font and opens a list of the bundled fonts, each drawn in
 * its own typeface with the time as a sample. The list sits inline so the live preview above
 * stays fully visible while you choose.
 */
@Composable
fun FontCard(clock: Clock, face: FaceInfo, onPick: (String) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    val current = FontLibrary.info(clock.font)

    SettingsCard(
        "Font",
        subtitle = "Not every font suits every clock face. Check the preview, and go back to Default if one looks off.",
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { open = !open },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    current?.label ?: "Default",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = familyFor(clock.font),
                )
                Text(
                    current?.group ?: "The face's own font",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = { open = !open }) { Text(if (open) "Close" else "Change") }
        }

        val hint = current?.hint
        if (hint != null) {
            Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
        if (face.id == "dot-matrix" && clock.options.resolution in setOf("auto", "classic")) {
            Text(
                "The Classic and Auto dot density use the clock's built-in digits. Choose Coarse, Medium, Fine or Ultra to use this font.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (open) {
            FontRow(null, selected = clock.font == FontLibrary.DEFAULT_ID) { onPick(FontLibrary.DEFAULT_ID) }
            var lastGroup = ""
            for (font in FontLibrary.fonts) {
                if (font.group != lastGroup) {
                    lastGroup = font.group
                    Text(
                        font.group,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 14.dp, bottom = 2.dp),
                    )
                }
                FontRow(font, selected = clock.font == font.id) { onPick(font.id) }
            }
        }

        TextButton(onClick = { showLicenses = true }) { Text("Font licenses") }
    }

    if (showLicenses) FontLicensesDialog { showLicenses = false }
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
