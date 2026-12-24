package com.elsewhere.app.core

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** Describes the light at a place. Without a known time zone it gives no clock times. */
fun skyLine(point: GeoPoint, zone: ZoneId?, at: Instant, use24Hour: Boolean): String {
    if (zone == null) return when (skyPhase(point, at)) {
        SkyPhase.DAY -> "It’s daytime there"
        SkyPhase.NIGHT -> "It’s night there"
        SkyPhase.DUSK -> {
            val rising = sunElevation(point, at.plusSeconds(60)) > sunElevation(point, at)
            if (rising) "The sun’s coming up there" else "The sun’s going down there"
        }
    }
    val format = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", Locale.ENGLISH).withZone(zone)
    fun clock(time: Instant) = format.format(time).lowercase(Locale.ENGLISH)
    val previous = horizonCrossing(point, at, forward = false)
    val next = horizonCrossing(point, at, forward = true)
    val light = when {
        isSunUp(point, at) -> if (next == null) "the sun’s up all day" else "sunset at ${clock(next)}"
        next == null -> "no sun today"
        previous != null && Duration.between(previous, at) < Duration.between(at, next) -> "sun went down at ${clock(previous)}"
        else -> "sunrise at ${clock(next)}"
    }
    return "${clock(at)} there, $light"
}

fun accuracyNote(meters: Float): String {
    val distance = if (meters < 1_000) "${meters.roundToInt()} m" else "${(meters / 1_000).roundToInt()} km"
    return if (meters <= 100) "Got it, give or take $distance"
    else "This could be off by $distance. Try again near a window to get closer."
}

fun runningLabel(elapsedMillis: Long): String {
    val minutes = elapsedMillis / 60_000
    return when {
        minutes < 1 -> "On"
        minutes < 60 -> "On for $minutes min"
        else -> "On for ${minutes / 60} h ${minutes % 60} min"
    }
}

fun distanceText(meters: Double): String = when {
    meters < 1_000 -> "${meters.roundToInt()} m"
    meters < 100_000 -> String.format(Locale.ENGLISH, "%.1f km", meters / 1_000)
    else -> "${(meters / 1_000).roundToInt()} km"
}

/** Rounds up, so a countdown never says 0 minutes. */
fun durationText(millis: Long): String {
    val minutes = (millis + 59_999) / 60_000
    return when {
        millis < 60_000 -> "under a minute"
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0L -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}

fun travelMillis(meters: Double, kmh: Double): Long = (meters / (kmh / 3.6) * 1_000).toLong()

fun routeLine(meters: Double, kmh: Double): String {
    val time = travelMillis(meters, kmh)
    if (time < 60_000) return "${distanceText(meters)}, ${durationText(time)}"
    return "${distanceText(meters)}, about ${durationText((time + 30_000) / 60_000 * 60_000)}"
}

fun stopsIn(millis: Long): String = "Stops in ${durationText(millis)}"

private val SOURCES = linkedMapOf(
    "gps" to "GPS", "network" to "network location", "fused" to "Android’s own location", "google" to "Google’s location",
)

fun sourcesTitle(failed: Set<String>): String = if (failed.isEmpty()) "It’s working" else "Only partly working"

fun sourcesDetail(failed: Set<String>): String {
    if (failed.isEmpty()) return "Apps that ask where you are will get this place"
    val names = SOURCES.filterKeys(failed::contains).values.toList()
    val list = if (names.size < 2) names.joinToString() else names.dropLast(1).joinToString() + " and " + names.last()
    return "Couldn’t change $list. Some apps may still see where you really are."
}
