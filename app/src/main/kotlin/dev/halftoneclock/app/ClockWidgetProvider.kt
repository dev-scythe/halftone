package dev.halftoneclock.app

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.RemoteViews
import dev.halftoneclock.renderer.ClockRenderer
import java.util.Date
import kotlin.math.roundToInt
import kotlin.math.sqrt

class ClockWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        MinuteAlarm.schedule(context)
        try {
            for (id in appWidgetIds) updateWidget(context, appWidgetManager, id)
        } catch (e: Exception) {
            // Leave the old picture; the next minute tries again.
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onEnabled(context: Context) {
        MinuteAlarm.schedule(context)
    }

    override fun onDisabled(context: Context) {
        MinuteAlarm.cancel(context)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            ThemeStore.delete(context, id)
            WidgetNames.clear(context, id)
            HintPrefs.restoreAll(context, id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            MinuteAlarm.ACTION_TICK,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED -> {
                // The next alarm is set before drawing, so a failed redraw can never end the chain.
                // The chain stops only when the last widget is gone.
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
                if (ids.isNotEmpty()) MinuteAlarm.schedule(context)
                try {
                    for (id in ids) updateWidget(context, manager, id)
                } catch (e: Exception) {
                    // Leave the old picture; the next minute tries again.
                }
            }
        }
    }

    companion object {
        private val renderer = ClockRenderer()

        fun hasWidgets(context: Context): Boolean {
            val manager = AppWidgetManager.getInstance(context)
            return manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java)).isNotEmpty()
        }

        /** Redraws every placed widget. Returns how many there are. */
        fun updateAll(context: Context): Int {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
            for (id in ids) updateWidget(context, manager, id)
            return ids.size
        }

        fun updateWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
            val theme = ThemeStore.load(context, widgetId)
            val size = widgetSizePx(context, manager, widgetId)
            val bitmap = renderer.render(theme, size.w, size.h, RenderEnvFactory.forWidget(context, size.density))

            val views = RemoteViews(context.packageName, R.layout.widget_clock)
            views.setImageViewBitmap(R.id.clock_image, bitmap)

            val timeText = DateFormat.getTimeFormat(context).format(Date())
            views.setContentDescription(R.id.clock_image, context.getString(R.string.clock_description, timeText))

            if (theme.behavior.tapAction == "open-settings") {
                val open = Intent(context, ConfigureActivity::class.java)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
                    .setData(Uri.parse("halftoneclock://widget/$widgetId"))
                val pending = PendingIntent.getActivity(
                    context,
                    widgetId,
                    open,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
                views.setOnClickPendingIntent(R.id.widget_root, pending)
            }
            // "none": no click handler is set, so a tap does nothing.

            manager.updateAppWidget(widgetId, views)
        }

        private class SizePx(val w: Int, val h: Int, val density: Float)

        /**
         * The widget's size in dp as the launcher reports it for the current orientation.
         * Launchers report this approximately, so treat it as a good guess, not an exact number.
         */
        fun widgetSizeDp(context: Context, manager: AppWidgetManager, widgetId: Int): Pair<Int, Int> {
            val options = manager.getAppWidgetOptions(widgetId)
            val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            val widthDp = if (landscape) {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
            } else {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
            }
            val heightDp = if (landscape) {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
            } else {
                options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)
            }
            return (if (widthDp > 0) widthDp else DEFAULT_DP) to (if (heightDp > 0) heightDp else DEFAULT_DP)
        }

        /**
         * The widget's size in pixels, shrunk if needed to stay inside the memory limit the system puts
         * on widget bitmaps (about the pixel count of the screen is a safe size). The density says how many
         * pixels one dp became, so faces with real-size dot grids stay consistent after shrinking.
         */
        private fun widgetSizePx(context: Context, manager: AppWidgetManager, widgetId: Int): SizePx {
            val metrics = context.resources.displayMetrics
            val (widthDp, heightDp) = widgetSizeDp(context, manager, widgetId)
            var density = metrics.density
            var w = (widthDp * density).roundToInt().coerceAtLeast(1)
            var h = (heightDp * density).roundToInt().coerceAtLeast(1)

            val maxPixels = metrics.widthPixels.toLong() * metrics.heightPixels.toLong()
            val pixels = w.toLong() * h.toLong()
            if (pixels > maxPixels) {
                val scale = sqrt(maxPixels.toDouble() / pixels.toDouble())
                w = (w * scale).toInt().coerceAtLeast(1)
                h = (h * scale).toInt().coerceAtLeast(1)
                density *= scale.toFloat()
            }
            return SizePx(w, h, density)
        }

        private const val DEFAULT_DP = 160
    }
}
