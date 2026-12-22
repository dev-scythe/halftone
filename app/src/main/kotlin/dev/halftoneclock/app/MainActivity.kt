package dev.halftoneclock.app

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import dev.halftoneclock.renderer.ClockRenderer
import dev.halftoneclock.settings.Theme
import kotlin.math.roundToInt

/** Milestone 0 start screen: shows the default face and how to add the widget. */
class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val pad = dp(24)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(pad, pad * 2, pad, pad)
        }

        root.addView(TextView(this).apply {
            text = getString(R.string.app_name)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 26f)
        })

        val frame = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#2A2A2A")) }
        val image = ImageView(this).apply {
            setImageBitmap(ClockRenderer().render(Theme.default(), 600, 600))
            scaleType = ImageView.ScaleType.FIT_CENTER
        }
        frame.addView(image, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(frame, LinearLayout.LayoutParams(dp(280), dp(280)).apply { topMargin = dp(20) })

        root.addView(TextView(this).apply {
            text = "To add the clock, press and hold an empty spot on your home screen, " +
                "choose Widgets, and pick Halftone Clock.\n\n" +
                "Tap the widget any time to change how it looks.\n\n" +
                "Milestone 0 build: one face, two variants."
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setPadding(0, dp(20), 0, 0)
        })

        setContentView(root)
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()
}
