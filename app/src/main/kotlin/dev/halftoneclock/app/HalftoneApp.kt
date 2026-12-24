package dev.halftoneclock.app

import android.app.Application
import dev.halftoneclock.renderer.FontLibrary

/** Runs once per process, for the app, the widget and the settings screen alike. */
class HalftoneApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FontLibrary.init(this)
    }
}
