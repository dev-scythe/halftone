package dev.halftoneclock.app

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.halftoneclock.app.ui.EditorScreen
import dev.halftoneclock.app.ui.HalftoneTheme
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

        val initial: Theme = ThemeStore.load(this, widgetId)
        val widgetDp = ClockWidgetProvider.widgetSizeDp(this, AppWidgetManager.getInstance(this), widgetId)
        setContent {
            HalftoneTheme {
                EditorScreen(
                    initial = initial,
                    widgetDp = widgetDp,
                    onSave = { save(it) },
                    onCancel = { finish() },
                )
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
