package com.elsewhere.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.elsewhere.app.core.GeoPoint
import com.elsewhere.app.core.Route
import com.elsewhere.app.core.routeLine
import kotlin.math.roundToInt

private val SPEEDS = listOf("Walk" to 5, "Run" to 10, "Bike" to 18, "Car" to 40)

/** Draws a route by tapping dots on the map. The phone then follows them in straight lines. */
@Composable
fun RouteEditor(
    start: GeoPoint,
    dots: List<GeoPoint>,
    onDots: (List<GeoPoint>) -> Unit,
    running: Boolean,
    onGo: (Route) -> Unit,
    onClose: () -> Unit,
) {
    val sky = LocalSky.current
    var kmh by rememberSaveable { mutableFloatStateOf(5f) }
    var repeat by rememberSaveable { mutableStateOf(false) }
    val speed = kmh.roundToInt()
    val route = if (dots.size > 1) Route(dots, speed.toDouble(), repeat) else null
    val meters = route?.meters ?: 0.0
    MapFrame(
        start = dots.lastOrNull() ?: start,
        onClose = onClose,
        onTap = { _, at -> onDots(dots + at) },
        dots = dots,
        overlay = {
            if (dots.isNotEmpty()) Surface(
                { onDots(dots.dropLast(1)) }, Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 34.dp),
                shape = RoundedCornerShape(50), color = sky.sheet, contentColor = sky.onSheet, shadowElevation = 3.dp,
            ) {
                Text("Undo last dot", Modifier.padding(horizontal = 18.dp, vertical = 14.dp), style = MaterialTheme.typography.labelLarge)
            }
        },
    ) {
        Label(
            if (meters > 0) routeLine(meters, speed.toDouble()) else if (dots.isEmpty()) "Tap the map where you want to start" else "Now tap where you want to go",
            "You’ll move in straight lines from dot to dot, not along roads.",
            Modifier.padding(horizontal = 24.dp),
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(8.dp)) {
            SPEEDS.forEach { (name, value) -> Chip(name, speed == value) { kmh = value.toFloat() } }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            Slider(
                kmh, { kmh = it }, Modifier.weight(1f).semantics { contentDescription = "Speed" }, valueRange = 1f..120f,
                colors = SliderDefaults.colors(thumbColor = sky.action, activeTrackColor = sky.action, inactiveTrackColor = sky.chip),
            )
            Text("$speed km/h", color = sky.onSheet, style = MaterialTheme.typography.titleMedium)
        }
        SwitchRow("Keep going", "Turns back at the end instead of stopping. If the route ends where it began, it goes round again.", repeat) { repeat = it }
        Actions { PrimaryButton(if (running) "Switch to this route" else "Start moving", enabled = meters > 0) { route?.let(onGo) } }
    }
}
