package dev.halftoneclock.app

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.halftoneclock.app.ui.EditorScreen
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import dev.halftoneclock.app.ui.HalftoneTheme
import dev.halftoneclock.app.ui.StartFromScreen
import dev.halftoneclock.app.ui.ThemeStartSaver
import dev.halftoneclock.settings.Theme

/**
 * Settings for one widget, with a live preview.
 * Opened when a widget is added, and again when the user taps the widget.
 */
class ConfigureActivity : ComponentActivity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID

        // If the user backs out, the system removes the half-added widget.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val isNew = !ThemeStore.exists(this, widgetId)
        val pending = if (isNew) PendingCopy.take(this) else null
        val widgetDp = ClockWidgetProvider.widgetSizeDp(this, AppWidgetManager.getInstance(this), widgetId)
        setContent {
            HalftoneTheme {
                // A new widget first asks where to start from, unless "Duplicate" already chose.
                var initial by rememberSaveable(stateSaver = ThemeStartSaver) {
                    mutableStateOf<Theme?>(
                        when {
                            !isNew -> ThemeStore.load(this@ConfigureActivity, widgetId)
                            pending != null -> pending
                            else -> null
                        },
                    )
                }
                val start = initial
                if (start == null) {
                    StartFromScreen(
                        currentWidgetId = widgetId,
                        onPick = { initial = it },
                        onCancel = { finish() },
                    )
                } else {
                    EditorScreen(
                        initial = start,
                        widgetDp = widgetDp,
                        widgetId = widgetId,
                        onSave = { save(it) },
                        onCancel = { finish() },
                    )
                }
            }
        }
    }

    private fun save(theme: Theme) {
        ThemeStore.save(this, widgetId, theme)
        ClockWidgetProvider.updateWidget(this, AppWidgetManager.getInstance(this), widgetId)
        MinuteAlarm.schedule(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }
}
