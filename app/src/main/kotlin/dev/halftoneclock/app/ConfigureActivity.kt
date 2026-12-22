package dev.halftoneclock.app

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CompoundButton
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import dev.halftoneclock.renderer.ClockRenderer
import dev.halftoneclock.renderer.FaceRegistry
import dev.halftoneclock.settings.ColorSpec
import dev.halftoneclock.settings.Container
import dev.halftoneclock.settings.Theme
import kotlin.math.roundToInt

/**
 * Settings for one widget, with a live preview.
 * Opened when a widget is added, and again when the user taps the widget.
 */
class ConfigureActivity : Activity() {

    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var theme: Theme
    private val renderer = ClockRenderer()
    private lateinit var previewImage: ImageView
    private lateinit var previewFrame: FrameLayout
    private var previewOnLight = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        widgetId = intent?.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID

        // If the user backs out, the system removes the half-added widget.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))

        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        theme = ThemeStore.load(this, widgetId)
        setContentView(buildUi())
        refreshPreview()
    }

    private fun buildUi(): View {
        val pad = dp(16)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        root.addView(heading("Halftone analog clock"))

        previewImage = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER }
        previewFrame = FrameLayout(this)
        previewFrame.addView(
            previewImage,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        root.addView(previewFrame, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(260)))

        root.addView(toggle("Preview on a light background", previewOnLight) { on ->
            previewOnLight = on
            refreshPreview()
        })

        root.addView(label("Face variant"))
        val variants = FaceRegistry.variants[theme.clock.face] ?: FaceRegistry.variants.getValue("halftone-analog")
        root.addView(
            radioGroup(
                variants.map { it to variantLabel(it) },
                theme.clock.variant,
            ) { value ->
                update { it.copy(clock = it.clock.copy(variant = value)) }
            },
        )

        root.addView(label("Dot and hand color"))
        root.addView(
            radioGroup(
                COLOR_PRESETS,
                theme.clock.dotColor.hex,
            ) { hex -> update { applyColorPreset(it, hex) } },
        )

        root.addView(label("Halftone clarity (plain on the right)"))
        root.addView(
            slider((theme.clock.options.clarity * 100f).roundToInt()) { progress ->
                update { it.copy(clock = it.clock.copy(options = it.clock.options.copy(clarity = progress / 100f))) }
            },
        )

        root.addView(label("Dot size"))
        root.addView(
            slider(((theme.clock.options.dotSize - 0.5f) / 1.5f * 100f).roundToInt()) { progress ->
                update {
                    it.copy(clock = it.clock.copy(options = it.clock.options.copy(dotSize = 0.5f + progress / 100f * 1.5f)))
                }
            },
        )

        root.addView(toggle("Show a container behind the clock", theme.container != null) { on ->
            update { it.copy(container = if (on) Container() else null) }
        })

        root.addView(toggle("Tapping the widget opens these settings", theme.behavior.tapAction == "open-settings") { on ->
            update { it.copy(behavior = it.behavior.copy(tapAction = if (on) "open-settings" else "none")) }
        })

        root.addView(
            Button(this).apply {
                text = "Save"
                setOnClickListener { save() }
            },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
            },
        )

        return ScrollView(this).apply { addView(root) }
    }

    private fun update(change: (Theme) -> Theme) {
        theme = change(theme)
        refreshPreview()
    }

    private fun applyColorPreset(t: Theme, hex: String): Theme {
        val c = t.clock
        val dark = hex == "#111111"
        val orange = hex == "#FF5A36"
        return t.copy(
            clock = c.copy(
                dotColor = c.dotColor.copy(hex = hex),
                markerColor = c.markerColor.copy(hex = hex),
                accent = c.accent.copy(hex = if (orange) "#FFFFFF" else "#FF5A36"),
                hands = c.hands.copy(
                    hour = c.hands.hour.copy(color = c.hands.hour.color.copy(hex = hex)),
                    minute = c.hands.minute.copy(color = c.hands.minute.color.copy(hex = hex)),
                    // A light halo keeps dark hands readable on a dark wallpaper.
                    halo = if (dark) ColorSpec("#FFFFFF", 0.55f) else ColorSpec("#000000", 0.55f),
                ),
            ),
        )
    }

    private fun refreshPreview() {
        previewFrame.setBackgroundColor(Color.parseColor(if (previewOnLight) "#E8E4DA" else "#2A2A2A"))
        previewImage.setImageBitmap(renderer.render(theme, PREVIEW_PX, PREVIEW_PX))
    }

    private fun save() {
        ThemeStore.save(this, widgetId, theme)
        ClockWidgetProvider.updateWidget(this, AppWidgetManager.getInstance(this), widgetId)
        MinuteAlarm.schedule(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        finish()
    }

    private fun variantLabel(variant: String): String = when (variant) {
        "radial" -> "Radial dots"
        "corner" -> "Corner gradient"
        else -> variant
    }

    private fun heading(text: String) = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
        setPadding(0, 0, 0, dp(12))
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
        setPadding(0, dp(16), 0, dp(4))
    }

    private fun toggle(text: String, checked: Boolean, onChange: (Boolean) -> Unit): Switch =
        Switch(this).apply {
            this.text = text
            isChecked = checked
            setPadding(0, dp(12), 0, dp(4))
            setOnCheckedChangeListener { _: CompoundButton, isOn: Boolean -> onChange(isOn) }
        }

    private fun slider(progress: Int, onChange: (Int) -> Unit): SeekBar =
        SeekBar(this).apply {
            max = 100
            this.progress = progress.coerceIn(0, 100)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar, value: Int, fromUser: Boolean) {
                    if (fromUser) onChange(value)
                }

                override fun onStartTrackingTouch(seekBar: SeekBar) {}
                override fun onStopTrackingTouch(seekBar: SeekBar) {}
            })
        }

    private fun radioGroup(
        options: List<Pair<String, String>>,
        selected: String,
        onSelect: (String) -> Unit,
    ): RadioGroup {
        val group = RadioGroup(this).apply { orientation = RadioGroup.VERTICAL }
        for ((value, text) in options) {
            val button = RadioButton(this).apply {
                this.text = text
                id = View.generateViewId()
                tag = value
            }
            group.addView(button)
            if (value.equals(selected, ignoreCase = true)) group.check(button.id)
        }
        group.setOnCheckedChangeListener { g, checkedId ->
            val value = g.findViewById<RadioButton>(checkedId)?.tag as? String
            if (value != null) onSelect(value)
        }
        return group
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private companion object {
        const val PREVIEW_PX = 600

        val COLOR_PRESETS = listOf(
            "#F2EFE6" to "Cream",
            "#FFFFFF" to "White",
            "#111111" to "Black",
            "#FF5A36" to "Orange",
        )
    }
}
