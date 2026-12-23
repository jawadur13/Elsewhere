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
        SkyPhase.DAY -> "Daytime there now"
        SkyPhase.NIGHT -> "Night there now"
        SkyPhase.DUSK -> {
            val rising = sunElevation(point, at.plusSeconds(60)) > sunElevation(point, at)
            if (rising) "Around sunrise there now" else "Around sunset there now"
        }
    }
    val format = DateTimeFormatter.ofPattern(if (use24Hour) "HH:mm" else "h:mm a", Locale.ENGLISH).withZone(zone)
    fun clock(time: Instant) = format.format(time).lowercase(Locale.ENGLISH)
    val previous = horizonCrossing(point, at, forward = false)
    val next = horizonCrossing(point, at, forward = true)
    val light = when {
        isSunUp(point, at) -> if (next == null) "daylight all day" else "daylight until ${clock(next)}"
        next == null -> "dark all day"
        previous != null && Duration.between(previous, at) < Duration.between(at, next) -> "dark since ${clock(previous)}"
        else -> "dark until ${clock(next)}"
    }
    return "${clock(at)} there, $light"
}

fun accuracyNote(meters: Float): String {
    val distance = if (meters < 1_000) "${meters.roundToInt()} m" else "${(meters / 1_000).roundToInt()} km"
    return if (meters <= 100) "Found, exact to about $distance"
    else "Only exact to about $distance. For a closer fix, try again near a window."
}

fun runningLabel(elapsedMillis: Long): String {
    val minutes = elapsedMillis / 60_000
    return when {
        minutes < 1 -> "On"
        minutes < 60 -> "On, $minutes min"
        else -> "On, ${minutes / 60} h ${minutes % 60} min"
    }
}

private val SOURCES = linkedMapOf("gps" to "GPS", "network" to "network", "fused" to "fused", "google" to "Google")

fun sourcesTitle(failed: Set<String>): String =
    if (failed.isEmpty()) "All ${SOURCES.size} location sources working"
    else "${SOURCES.size - failed.size} of ${SOURCES.size} location sources working"

fun sourcesDetail(failed: Set<String>): String =
    if (failed.isEmpty()) "GPS, network, fused and Google"
    else "Not working: " + SOURCES.filterKeys(failed::contains).values.joinToString()
