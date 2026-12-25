package dev.halftoneclock.app.ui

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import dev.halftoneclock.app.ClockWidgetProvider
import dev.halftoneclock.app.RenderEnvFactory
import dev.halftoneclock.renderer.ClockRenderer
import dev.halftoneclock.renderer.FaceRegistry
import dev.halftoneclock.settings.Theme
import kotlinx.coroutines.delay

/** The start screen: a live sample, a one-tap way to add the widget, and a look at the faces. */
@Composable
fun HomeScreen() {
    val context = LocalContext.current
    val renderer = remember { ClockRenderer() }
    val light = remember { RenderEnvFactory.detectLightWallpaper(context) }

    var tick by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000)
            tick++
        }
    }

    val hero = remember(tick) {
        renderer.render(Theme.default(), 700, 700, RenderEnvFactory.create(context, false, 2f))
    }
    var showLicenses by remember { mutableStateOf(false) }
    val manager = remember { AppWidgetManager.getInstance(context) }
    val canPin = remember { manager.isRequestPinAppWidgetSupported }

    Surface(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text("Halftone Clock", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Stylish clock faces for your home screen.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )

            Box(
                modifier = Modifier
                    .padding(top = 20.dp)
                    .fillMaxWidth()
                    .aspectRatio(1.4f)
                    .clip(RoundedCornerShape(28.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color(0xFF3A3A40), Color(0xFF17171A)),
                        ),
                    )
                    .padding(16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    bitmap = hero.asImageBitmap(),
                    contentDescription = "Sample clock",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            if (canPin) {
                Button(
                    onClick = {
                        manager.requestPinAppWidget(ComponentName(context, ClockWidgetProvider::class.java), null, null)
                    },
                    modifier = Modifier
                        .padding(top = 20.dp)
                        .fillMaxWidth(),
                ) { Text("Add to home screen") }
            } else {
                Text(
                    "To add the clock, press and hold an empty spot on your home screen, choose Widgets, and pick Halftone Clock.",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 20.dp),
                )
            }
            Text(
                "Tap a clock on your home screen any time to change how it looks.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )

            Text(
                "Clock faces",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .padding(top = 28.dp)
                    .fillMaxWidth(),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                for (face in FaceRegistry.faces) {
                    val sample = ThemeEdits.withFace(Theme.default(), face)
                    val bitmap = remember(face.id, light) {
                        renderer.render(sample, 320, 320, RenderEnvFactory.create(context, false, 2f))
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(120.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF262626))
                                .padding(6.dp),
                        ) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = face.label,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Text(
                            face.label,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }

            TextButton(
                onClick = { showLicenses = true },
                modifier = Modifier.padding(top = 20.dp),
            ) { Text("Font licenses") }
        }
    }
    if (showLicenses) FontLicensesDialog { showLicenses = false }
}
