package dev.halftoneclock.app.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.halftoneclock.app.ClockWidgetProvider
import dev.halftoneclock.app.Look
import dev.halftoneclock.app.LookStore
import dev.halftoneclock.app.RenderEnvFactory
import dev.halftoneclock.app.ThemeStore
import dev.halftoneclock.app.WidgetNames
import dev.halftoneclock.renderer.ClockRenderer
import dev.halftoneclock.settings.Theme
import dev.halftoneclock.settings.ThemeCodec

/** Keeps a theme that may not be chosen yet across rotation. */
val ThemeStartSaver: Saver<Theme?, String> = Saver(
    save = { it?.let(ThemeCodec::encode) ?: "" },
    restore = { if (it.isEmpty()) null else ThemeCodec.decode(it) },
)

/** A widget that is on the home screen: its id, the name the user gave it and its theme. */
class WidgetEntry(val id: Int, val name: String, val theme: Theme)

/** The widgets of this app on the home screen, named "Widget 1", "Widget 2" unless the user renamed them. */
fun widgetEntries(context: Context, exceptId: Int = -1): List<WidgetEntry> {
    val manager = AppWidgetManager.getInstance(context)
    val ids = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java)).toList()
    val out = ArrayList<WidgetEntry>()
    var n = 0
    for (id in ids.sorted()) {
        n++
        if (id == exceptId) continue
        out += WidgetEntry(id, WidgetNames.get(context, id) ?: "Widget $n", ThemeStore.load(context, id))
    }
    return out
}

/** A small picture of [theme], drawn square, for cards. */
@Composable
fun ThemeThumb(theme: Theme, size: Dp = 96.dp) {
    val context = LocalContext.current
    val renderer = remember { ClockRenderer() }
    val bitmap = remember(theme) {
        renderer.render(theme, 300, 300, RenderEnvFactory.create(context, false, 2f))
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF262626))
            .padding(6.dp),
    ) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/** A card with a thumbnail and a name. */
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun ThemeCard(theme: Theme, name: String, onLongClick: (() -> Unit)? = null, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(4.dp),
    ) {
        ThemeThumb(theme)
        Text(
            name,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            modifier = Modifier.padding(top = 4.dp).size(width = 96.dp, height = 20.dp),
        )
    }
}

/**
 * Shown when a new widget is added: start from the default, copy another widget, or use a saved look.
 */
@Composable
fun StartFromScreen(currentWidgetId: Int, onPick: (Theme) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val widgets = remember { widgetEntries(context, currentWidgetId) }
    val looks = remember { LookStore.all(context) }
    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
        ) {
            Text("Start this widget from", style = MaterialTheme.typography.headlineSmall)
            Text(
                "You can change everything afterwards.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            Text("Default", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp))
            Row(modifier = Modifier.padding(top = 8.dp)) {
                ThemeCard(Theme.default(), "Default") { onPick(Theme.default()) }
            }

            if (widgets.isNotEmpty()) {
                Text("A copy of one of your widgets", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (w in widgets) ThemeCard(w.theme, w.name) { onPick(w.theme.copy(faces = emptyMap())) }
                }
            }

            if (looks.isNotEmpty()) {
                Text("My Looks", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 20.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (look in looks) ThemeCard(look.theme, look.name) { onPick(look.theme) }
                }
            }

            OutlinedButton(onClick = onCancel, modifier = Modifier.padding(top = 28.dp).fillMaxWidth()) { Text("Cancel") }
        }
    }
}

/** Asks for a name, for saving a look or renaming a look or a widget. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NameSheet(title: String, initial: String, confirm: String, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, scrimColor = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(32) },
                singleLine = true,
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth(),
            )
            Button(onClick = { onDone(name) }, modifier = Modifier.padding(top = 16.dp).fillMaxWidth()) { Text(confirm) }
            TextButton(onClick = onDismiss, modifier = Modifier.padding(top = 4.dp).fillMaxWidth()) { Text("Cancel") }
        }
    }
}

/** What can be done with one saved look: use it on a widget, rename it, or delete it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LookSheet(look: Look, onChanged: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val widgets = remember { widgetEntries(context) }
    var renaming by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text(look.name, style = MaterialTheme.typography.titleMedium)
            Box(modifier = Modifier.padding(top = 12.dp)) { ThemeThumb(look.theme, 120.dp) }
            if (widgets.isEmpty()) {
                Text(
                    "Add a widget to the home screen to use this look. New widgets can start from it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            } else {
                Text("Use on", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 16.dp))
                for (w in widgets) {
                    OutlinedButton(
                        onClick = {
                            ThemeStore.save(context, w.id, look.theme)
                            ClockWidgetProvider.updateWidget(context, AppWidgetManager.getInstance(context), w.id)
                            onChanged()
                            onDismiss()
                        },
                        modifier = Modifier.padding(top = 6.dp).fillMaxWidth(),
                    ) { Text(w.name) }
                }
            }
            OutlinedButton(onClick = { renaming = true }, modifier = Modifier.padding(top = 16.dp).fillMaxWidth()) { Text("Rename") }
            TextButton(
                onClick = {
                    LookStore.delete(context, look.id)
                    onChanged()
                    onDismiss()
                },
                modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
            ) { Text("Delete this look", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (renaming) {
        NameSheet(
            title = "Rename look",
            initial = look.name,
            confirm = "Save name",
            onDone = {
                LookStore.rename(context, look.id, LookStore.uniqueName(context, it, look.id))
                onChanged()
                renaming = false
                onDismiss()
            },
            onDismiss = { renaming = false },
        )
    }
}

/** Rename or delete a look without leaving the editor. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LookManageSheet(look: Look, onChanged: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var renaming by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, scrimColor = Color.Transparent) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding(),
        ) {
            Text(look.name, style = MaterialTheme.typography.titleMedium)
            OutlinedButton(onClick = { renaming = true }, modifier = Modifier.padding(top = 12.dp).fillMaxWidth()) { Text("Rename") }
            TextButton(
                onClick = {
                    LookStore.delete(context, look.id)
                    onChanged()
                    onDismiss()
                },
                modifier = Modifier.padding(top = 4.dp).fillMaxWidth(),
            ) { Text("Delete this look", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (renaming) {
        NameSheet(
            title = "Rename look",
            initial = look.name,
            confirm = "Save name",
            onDone = {
                LookStore.rename(context, look.id, LookStore.uniqueName(context, it, look.id))
                onChanged()
                renaming = false
                onDismiss()
            },
            onDismiss = { renaming = false },
        )
    }
}

/**
 * Saving the current design as a look. If the same design is already saved it says so; if the design
 * came from a saved look and was changed, it offers to update that look or save a new one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SaveLookSheet(theme: Theme, appliedId: String?, suggestedName: String, onSaved: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val clean = theme.copy(faces = emptyMap())
    val identical = remember { LookStore.findIdentical(context, clean) }
    val applied = remember { appliedId?.let { id -> LookStore.all(context).firstOrNull { it.id == id } } }
    var naming by remember { mutableStateOf(false) }

    fun save(name: String) {
        if (LookStore.add(context, LookStore.uniqueName(context, name), clean) == null) {
            android.widget.Toast.makeText(context, "You have saved the most looks possible. Delete one first.", android.widget.Toast.LENGTH_LONG).show()
        }
        onSaved()
    }

    if (identical != null && !naming) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, scrimColor = Color.Transparent) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
                Text("Already saved", style = MaterialTheme.typography.titleMedium)
                Text(
                    "This look is already saved as \"${identical.name}\".",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Button(onClick = onDismiss, modifier = Modifier.padding(top = 16.dp).fillMaxWidth()) { Text("OK") }
                TextButton(onClick = { naming = true }, modifier = Modifier.padding(top = 4.dp).fillMaxWidth()) { Text("Save another copy") }
            }
        }
        return
    }
    if (applied != null && !naming) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = onDismiss, sheetState = state, scrimColor = Color.Transparent) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding()) {
                Text("Save this look", style = MaterialTheme.typography.titleMedium)
                Text(
                    "You started from \"${applied.name}\" and changed it.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 8.dp),
                )
                Button(
                    onClick = {
                        LookStore.update(context, applied.id, clean)
                        onSaved()
                    },
                    modifier = Modifier.padding(top = 16.dp).fillMaxWidth(),
                ) { Text("Update \"${applied.name}\"") }
                OutlinedButton(onClick = { naming = true }, modifier = Modifier.padding(top = 4.dp).fillMaxWidth()) { Text("Save as a new look") }
                TextButton(onClick = onDismiss, modifier = Modifier.padding(top = 4.dp).fillMaxWidth()) { Text("Cancel") }
            }
        }
        return
    }
    NameSheet(
        title = "Save this look",
        initial = suggestedName,
        confirm = "Save look",
        onDone = { save(it) },
        onDismiss = onDismiss,
    )
}
