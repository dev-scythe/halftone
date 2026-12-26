package dev.halftoneclock.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A row of small tiles, one per dot pattern, each showing a miniature of the pattern.
 * Replaces the text buttons, whose labels got cut off on narrow screens.
 */
@Composable
fun PatternTiles(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (id, label) ->
            val isSelected = id == selected
            val shape = RoundedCornerShape(12.dp)
            val border = if (isSelected) {
                BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
            } else {
                BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            }
            val background = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
            val ink = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(shape)
                    .border(border, shape)
                    .clickable { onSelect(id) }
                    .padding(vertical = 8.dp, horizontal = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Canvas(modifier = Modifier.fillMaxWidth(0.8f).aspectRatio(1f)) {
                    val r = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)
                    drawCircle(color = background, radius = r, center = center)
                    for ((x, y, w) in miniature(id)) {
                        drawCircle(
                            color = ink,
                            radius = r * w,
                            center = Offset(center.x + x * r * 0.96f, center.y + y * r * 0.96f),
                        )
                    }
                }
                Text(
                    label,
                    fontSize = 12.sp,
                    maxLines = 1,
                    color = ink,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** Dot positions in a unit circle (x, y) and dot radius as a fraction of the circle's radius. */
private fun miniature(pattern: String): List<Triple<Float, Float, Float>> {
    val out = ArrayList<Triple<Float, Float, Float>>()
    val spacing = 0.2f
    fun dotFor(d: Float) = spacing * 0.5f * (0.25f + 0.75f * d)
    when (pattern) {
        "sunflower" -> {
            val n = 80
            for (i in 0 until n) {
                val d = sqrt((i + 0.5f) / n)
                val a = (i * 137.50777 * PI / 180.0)
                out.add(Triple((d * sin(a)).toFloat(), (-d * cos(a)).toFloat(), dotFor(d) * 0.9f))
            }
        }
        "grid" -> latticeInto(out, spacing, false, 0f, { d -> dotFor(d) })
        "hex" -> latticeInto(out, spacing, true, 0f, { d -> dotFor(d) })
        else -> latticeInto(out, spacing, true, 15f, { d -> dotFor(d) })
    }
    return out
}

private fun latticeInto(
    out: MutableList<Triple<Float, Float, Float>>,
    spacing: Float,
    hex: Boolean,
    tiltDegrees: Float,
    dotFor: (Float) -> Float,
) {
    val rowStep = if (hex) spacing * 0.8660254f else spacing
    val tilt = tiltDegrees * PI / 180.0
    val c = cos(tilt).toFloat()
    val s = sin(tilt).toFloat()
    val n = (1f / spacing).toInt() + 2
    for (j in -n..n) {
        val shift = if (hex && (j and 1) != 0) spacing / 2f else 0f
        for (i in -n..n) {
            val lx = i * spacing + shift
            val ly = j * rowStep
            val x = lx * c - ly * s
            val y = lx * s + ly * c
            val d = hypot(x, y)
            val r = dotFor(d.coerceAtMost(1f))
            if (d + r <= 1f) out.add(Triple(x, y, r))
        }
    }
}
