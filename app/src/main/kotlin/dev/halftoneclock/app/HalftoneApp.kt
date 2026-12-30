package dev.halftoneclock.app

import android.app.Application
import dev.halftoneclock.renderer.FontLibrary

/** Runs once per process, for the app, the widget and the settings screen alike. */
class HalftoneApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FontLibrary.init(this)
        WhatsNew.ensureInitialised(this)
        // Opening the app (or any widget event) re-arms the minute alarm if it was lost.
        try {
            if (ClockWidgetProvider.hasWidgets(this)) MinuteAlarm.schedule(this)
        } catch (e: Exception) {
            // Not critical; the widget's own events schedule it again.
        }
    }
}
